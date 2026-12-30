package com.fasttidy.gallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Full-screen in-app preview used from both the organizer and the gallery.
 * Images support pinch/double-tap zoom, single tap to restore/close and
 * horizontal swipe paging (gallery). Videos support tap play/pause,
 * long-press 2x speed and horizontal drag scrubbing.
 */
public class ViewerOverlay extends FrameLayout implements ZoomImageView.Host {
    public interface Listener {
        void onClosed();
    }

    private static final int VIEWER_PX = 2048;

    private final float density;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final FrameLayout imageLayer;
    private final ZoomImageView curView;
    private final ZoomImageView peekView;
    private final VideoPane videoPane;
    private final ImageView poster;
    private final FrameLayout playOverlay;
    private final ProgressBar loadingView;
    private final LinearLayout topBar;
    private final FrameLayout backBtn;
    private final FrameLayout infoBtn;
    private final FrameLayout muteBtn;
    private final ImageView muteIconView;
    private final TextView titleView;
    private final TextView speedBadge;
    private final LinearLayout seekHud;
    private final TextView seekTime;
    private final ThinProgressView seekProgress;
    private final TextView hintView;
    private final TextView videoHint;

    private final VideoGestures videoGestures;

    private List<MediaItem> items = new ArrayList<>();
    private int index = 0;
    private MediaRepository repo;
    private Listener listener;
    private boolean open = false;
    private boolean autoPlayVideo = false;
    private boolean collapseOnVideoPause = false;
    private boolean initialMuted = true;
    private boolean suppressCollapse = false;
    private int generation = 0;
    private int insetTop = 0;
    private int insetBottom = 0;

    private boolean draggingImage = false;
    private boolean paging = false;
    private float dragDx = 0f;
    private float peekSide = 1f;
    private int peekShownIndex = -1;

    // Paused-video horizontal swipe state
    private boolean pMoved = false;
    private boolean pDragging = false;
    private float pDownX = 0f;
    private float pDownY = 0f;
    private int pActivePointer = -1;
    private float pendingEnterDx = 0f;

    private final Runnable hintFadeRunnable = new Runnable() {
        @Override
        public void run() {
            fadeOut(hintView);
            fadeOut(videoHint);
        }
    };

    public ViewerOverlay(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setVisibility(GONE);
        setBackgroundColor(Color.BLACK);
        setClickable(true);
        setFocusable(true);

        imageLayer = new FrameLayout(context);
        addView(imageLayer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        peekView = new ZoomImageView(context);
        peekView.setInteractive(false);
        peekView.setHost(null);
        peekView.setVisibility(INVISIBLE);
        imageLayer.addView(peekView, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        curView = new ZoomImageView(context);
        curView.setHost(this);
        imageLayer.addView(curView, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        videoPane = new VideoPane(context);
        videoPane.setVisibility(GONE);
        addView(videoPane, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        poster = new ImageView(context);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        poster.setBackgroundColor(Color.BLACK);
        poster.setVisibility(GONE);
        addView(poster, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        playOverlay = new FrameLayout(context);
        playOverlay.setBackground(Ui.circle(0xCCFFFFFF));
        playOverlay.setElevation(dp(6));
        ImageView playIcon = Ui.icon(context, R.drawable.ic_play, Ui.TEXT, 32);
        playIcon.setPadding(dp(4), 0, 0, 0);
        playOverlay.addView(playIcon, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        playOverlay.setVisibility(GONE);
        LayoutParams playLp = new LayoutParams(dp(76), dp(76), Gravity.CENTER);
        addView(playOverlay, playLp);

        loadingView = new ProgressBar(context);
        loadingView.setIndeterminate(true);
        loadingView.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        loadingView.setVisibility(GONE);
        addView(loadingView, new LayoutParams(dp(36), dp(36), Gravity.CENTER));

        speedBadge = Ui.text(context, "2.0× 倍速播放中", 12.5f, Color.WHITE, Ui.BOLD);
        speedBadge.setBackground(Ui.round(0xCC0B1220, 100, context));
        speedBadge.setPadding(dp(14), dp(8), dp(14), dp(9));
        speedBadge.setGravity(Gravity.CENTER);
        speedBadge.setVisibility(GONE);
        LayoutParams speedLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        speedLp.topMargin = dp(82);
        addView(speedBadge, speedLp);

        seekHud = new LinearLayout(context);
        seekHud.setOrientation(LinearLayout.VERTICAL);
        seekHud.setGravity(Gravity.CENTER_HORIZONTAL);
        seekHud.setBackground(Ui.round(0xC70B1220, 20, context));
        seekHud.setPadding(dp(18), dp(12), dp(18), dp(6));
        seekHud.setVisibility(GONE);
        seekTime = Ui.text(context, "00:00 / 00:00", 13f, Color.WHITE, Ui.MEDIUM);
        seekTime.setGravity(Gravity.CENTER);
        seekHud.addView(seekTime, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        seekProgress = new ThinProgressView(context);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(dp(236), dp(24));
        spLp.topMargin = dp(2);
        seekHud.addView(seekProgress, spLp);
        LayoutParams seekLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        seekLp.bottomMargin = dp(96);
        addView(seekHud, seekLp);

        hintView = Ui.text(context, "左右滑动切换 · 点击图片返回", 12f, 0xD9FFFFFF, Ui.MEDIUM);
        hintView.setGravity(Gravity.CENTER);
        hintView.setBackground(Ui.round(0x66000000, 100, context));
        hintView.setPadding(dp(14), dp(7), dp(14), dp(8));
        hintView.setVisibility(GONE);
        LayoutParams hintLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hintLp.bottomMargin = dp(30);
        addView(hintView, hintLp);

        videoHint = Ui.text(context, "轻点播放 · 暂停时左右滑动切换 · 播放中长按 2× 倍速", 11.5f, 0xD9FFFFFF, Ui.MEDIUM);
        videoHint.setGravity(Gravity.CENTER);
        videoHint.setBackground(Ui.round(0x66000000, 100, context));
        videoHint.setPadding(dp(14), dp(7), dp(14), dp(8));
        videoHint.setVisibility(GONE);
        LayoutParams vhLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        vhLp.bottomMargin = dp(30);
        addView(videoHint, vhLp);

        topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(10), dp(8), dp(10), dp(12));
        GradientDrawable topBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB3000000, 0x4D000000, 0x00000000});
        topBar.setBackground(topBg);
        addView(topBar, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        backBtn = buildCircleButton(context, R.drawable.ic_back, new OnClickListener() {
            @Override
            public void onClick(View v) {
                close();
            }
        });
        topBar.addView(backBtn, new LinearLayout.LayoutParams(dp(42), dp(42)));

        titleView = Ui.text(context, "", 13.5f, Color.WHITE, Ui.MEDIUM);
        titleView.setGravity(Gravity.CENTER);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = dp(10);
        titleLp.rightMargin = dp(10);
        topBar.addView(titleView, titleLp);

        muteBtn = new FrameLayout(context);
        muteBtn.setBackground(Ui.circle(0x33000000));
        muteIconView = Ui.icon(context, R.drawable.ic_volume_off, Color.WHITE, 21);
        muteBtn.addView(muteIconView, new FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER));
        muteBtn.setClickable(true);
        Ui.pressable(muteBtn);
        muteBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                videoPane.setMuted(!videoPane.isMuted());
                updateMuteUi();
            }
        });
        muteBtn.setVisibility(GONE);
        LinearLayout.LayoutParams muteLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        muteLp.rightMargin = dp(8);
        topBar.addView(muteBtn, muteLp);

        infoBtn = buildCircleButton(context, R.drawable.ic_info, new OnClickListener() {
            @Override
            public void onClick(View v) {
                showInfo();
            }
        });
        topBar.addView(infoBtn, new LinearLayout.LayoutParams(dp(42), dp(42)));

        videoPane.setListener(new VideoPane.Listener() {
            @Override
            public void onPlaybackStarted() {
                playOverlay.setVisibility(GONE);
                poster.animate().cancel();
                poster.setVisibility(GONE);
            }

            @Override
            public void onPlaybackPaused() {
                hideVideoHuds();
                if (!open || !currentIsVideo()) return;
                if (collapseOnVideoPause && !suppressCollapse) {
                    close();
                    return;
                }
                playOverlay.setVisibility(VISIBLE);
            }

            @Override
            public void onPlaybackError() {
                hideVideoHuds();
                if (open && currentIsVideo()) playOverlay.setVisibility(VISIBLE);
                android.widget.Toast.makeText(getContext(), "这个视频暂时无法播放", android.widget.Toast.LENGTH_SHORT).show();
            }
        });

        videoGestures = new VideoGestures(context, videoPane, new VideoGestures.Host() {
            @Override
            public void onVideoTap() {
                if (!open || !currentIsVideo()) return;
                if (videoPane.isPlaying()) {
                    videoPane.pause();
                } else {
                    playOverlay.setVisibility(GONE);
                    videoPane.start(items.get(index).uri);
                }
            }

            @Override
            public void onSpeedChanged(float speed, boolean boosting) {
                if (boosting) {
                    speedBadge.setVisibility(VISIBLE);
                    speedBadge.setScaleX(0.82f);
                    speedBadge.setScaleY(0.82f);
                    speedBadge.animate().scaleX(1f).scaleY(1f).setDuration(160)
                            .setInterpolator(Ui.EASE_OUT).start();
                } else {
                    speedBadge.setVisibility(GONE);
                }
            }

            @Override
            public void onSeeking(boolean active, long positionMs, long durationMs) {
                if (active) {
                    seekHud.setVisibility(VISIBLE);
                    seekTime.setText(Ui.formatDuration(positionMs) + " / " + Ui.formatDuration(durationMs));
                    seekProgress.setProgress(durationMs > 0 ? positionMs / (float) durationMs : 0f, false);
                } else {
                    seekHud.setVisibility(GONE);
                }
            }
        });
    }

    private FrameLayout buildCircleButton(Context context, int iconRes, OnClickListener l) {
        FrameLayout btn = new FrameLayout(context);
        btn.setBackground(Ui.circle(0x33000000));
        ImageView icon = Ui.icon(context, iconRes, Color.WHITE, 21);
        btn.addView(icon, new FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER));
        btn.setClickable(true);
        Ui.pressable(btn);
        btn.setOnClickListener(l);
        return btn;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public boolean isOpen() {
        return open;
    }

    public void applyInsets(int top, int bottom) {
        insetTop = Math.max(0, top);
        insetBottom = Math.max(0, bottom);
        if (topBar != null) topBar.setPadding(dp(10), insetTop + dp(8), dp(10), dp(12));
        if (speedBadge != null) {
            LayoutParams lp = (LayoutParams) speedBadge.getLayoutParams();
            lp.topMargin = insetTop + dp(74);
            speedBadge.setLayoutParams(lp);
        }
        if (seekHud != null) {
            LayoutParams lp = (LayoutParams) seekHud.getLayoutParams();
            lp.bottomMargin = insetBottom + dp(96);
            seekHud.setLayoutParams(lp);
        }
        if (hintView != null) {
            LayoutParams lp = (LayoutParams) hintView.getLayoutParams();
            lp.bottomMargin = insetBottom + dp(30);
            hintView.setLayoutParams(lp);
        }
        if (videoHint != null) {
            LayoutParams lp = (LayoutParams) videoHint.getLayoutParams();
            lp.bottomMargin = insetBottom + dp(30);
            videoHint.setLayoutParams(lp);
        }
    }

    public void show(List<MediaItem> list, int startIndex, MediaRepository repository, Listener l) {
        show(list, startIndex, repository, l, false, false, true);
    }

    /**
     * @param autoPlayVideo        start videos immediately (organizer full-screen playback)
     * @param collapseOnVideoPause close the viewer as soon as the video pauses (back to card size)
     * @param initialMuted         mute state for the first video opened
     */
    public void show(List<MediaItem> list, int startIndex, MediaRepository repository, Listener l,
                     boolean autoPlayVideo, boolean collapseOnVideoPause, boolean initialMuted) {
        if (list == null || list.isEmpty()) return;
        this.repo = repository;
        this.listener = l;
        this.autoPlayVideo = autoPlayVideo;
        this.collapseOnVideoPause = collapseOnVideoPause;
        this.initialMuted = initialMuted;
        this.suppressCollapse = false;
        this.items = new ArrayList<>(list);
        this.index = Math.max(0, Math.min(startIndex, items.size() - 1));
        this.open = true;
        pendingEnterDx = 0f;
        animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(0f);
        animate().alpha(1f).setDuration(200).start();
        renderCurrent();
    }

    public void close() {
        if (!open) return;
        open = false;
        generation++;
        handler.removeCallbacks(hintFadeRunnable);
        curView.animate().cancel();
        peekView.animate().cancel();
        videoGestures.cancel();
        videoPane.stop();
        videoPane.animate().cancel();
        videoPane.setTranslationX(0f);
        poster.animate().cancel();
        poster.setTranslationX(0f);
        poster.setVisibility(GONE);
        hideVideoHuds();
        playOverlay.setVisibility(GONE);
        animate().cancel();
        animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (open) return;
                setVisibility(GONE);
                curView.clearBitmap();
                peekView.clearBitmap();
                loadingView.setVisibility(GONE);
                peekShownIndex = -1;
                if (listener != null) listener.onClosed();
            }
        }).start();
    }

    public void onHostPause() {
        if (!open) return;
        if (currentIsVideo()) {
            suppressCollapse = true;
            videoPane.pause();
            suppressCollapse = false;
            if (pDragging) {
                pDragging = false;
                pMoved = false;
                resetVideoTranslation();
                if (!videoPane.isPlaying()) playOverlay.setVisibility(VISIBLE);
            }
        }
        if (draggingImage) {
            draggingImage = false;
            springBack();
        }
    }

    private boolean currentIsVideo() {
        return index >= 0 && index < items.size() && items.get(index).isVideo;
    }

    private void updateTitle() {
        if (index < 0 || index >= items.size()) return;
        if (items.size() > 1) {
            titleView.setText((index + 1) + " / " + items.size());
        } else {
            titleView.setText(items.get(index).displayName);
        }
    }

    private void renderCurrent() {
        final int gen = ++generation;
        paging = false;
        draggingImage = false;
        dragDx = 0f;
        peekShownIndex = -1;
        handler.removeCallbacks(hintFadeRunnable);

        curView.animate().cancel();
        peekView.animate().cancel();
        videoPane.animate().cancel();
        poster.animate().cancel();
        playOverlay.animate().cancel();
        playOverlay.setTranslationX(0f);
        imageLayer.animate().cancel();
        imageLayer.setTranslationX(0f);
        pMoved = false;
        pDragging = false;
        pActivePointer = -1;
        curView.setTranslationX(0f);
        curView.setScaleX(1f);
        curView.setScaleY(1f);
        curView.setAlpha(1f);
        peekView.setVisibility(INVISIBLE);
        peekView.setTranslationX(0f);
        peekView.setScaleX(1f);
        peekView.setScaleY(1f);
        peekView.setAlpha(1f);
        peekView.clearBitmap();

        hideVideoHuds();
        playOverlay.setVisibility(GONE);
        loadingView.setVisibility(GONE);
        hintView.animate().cancel();
        videoHint.animate().cancel();
        hintView.setAlpha(1f);
        videoHint.setAlpha(1f);

        if (index < 0 || index >= items.size()) return;
        MediaItem it = items.get(index);
        updateTitle();

        if (it.isVideo) {
            imageLayer.setVisibility(GONE);
            curView.clearBitmap();
            hintView.setVisibility(GONE);
            videoHint.setVisibility(VISIBLE);
            videoPane.setVisibility(VISIBLE);
            videoPane.setTranslationX(0f);
            poster.setTranslationX(0f);
            muteBtn.setVisibility(VISIBLE);
            videoPane.setMuted(initialMuted);
            updateMuteUi();
            // Show the cover frame and prepare the player paused — no autoplay from the gallery.
            poster.setVisibility(VISIBLE);
            poster.setAlpha(1f);
            poster.setImageDrawable(null);
            Bitmap cachedPoster = repo.peek(it, 1024);
            if (cachedPoster != null) {
                poster.setImageBitmap(cachedPoster);
            } else {
                repo.loadPreview(it, 1024, new MediaRepository.Callback<Bitmap>() {
                    @Override
                    public void onResult(Bitmap value) {
                        if (gen != generation || !open || value == null || value.isRecycled()) return;
                        if (index < 0 || index >= items.size() || !items.get(index).isVideo) return;
                        if (videoPane.isPlaying()) return;
                        poster.setImageBitmap(value);
                    }
                });
            }
            if (autoPlayVideo) {
                playOverlay.setVisibility(GONE);
                videoPane.start(it.uri);
            } else {
                videoPane.preparePaused(it.uri);
                playOverlay.setVisibility(VISIBLE);
            }
        } else {
            videoPane.stop();
            videoPane.animate().cancel();
            videoPane.setTranslationX(0f);
            poster.animate().cancel();
            poster.setTranslationX(0f);
            poster.setVisibility(GONE);
            poster.setImageDrawable(null);
            videoPane.setVisibility(GONE);
            muteBtn.setVisibility(GONE);
            imageLayer.setVisibility(VISIBLE);
            hintView.setVisibility(VISIBLE);
            videoHint.setVisibility(GONE);
            Bitmap cached = repo.peek(it, VIEWER_PX);
            if (cached != null) {
                curView.setBitmap(cached);
            } else {
                curView.clearBitmap();
                loadingView.setVisibility(VISIBLE);
                repo.loadPreview(it, VIEWER_PX, new MediaRepository.Callback<Bitmap>() {
                    @Override
                    public void onResult(Bitmap value) {
                        if (gen != generation || !open || value == null || value.isRecycled()) return;
                        if (index < 0 || index >= items.size() || items.get(index).isVideo) return;
                        loadingView.setVisibility(GONE);
                        curView.setBitmap(value);
                    }
                });
            }
            prefetch(index + 1);
            prefetch(index - 1);
        }
        if (pendingEnterDx != 0f) {
            final float off = pendingEnterDx;
            pendingEnterDx = 0f;
            final View moving;
            final View moving2;
            if (it.isVideo) {
                moving = videoPane;
                moving2 = poster;
            } else {
                moving = imageLayer;
                moving2 = null;
            }
            moving.setTranslationX(off);
            if (moving2 != null) moving2.setTranslationX(off);
            if (it.isVideo) playOverlay.setTranslationX(off);
            moving.animate().translationX(0f).setDuration(200).setInterpolator(Ui.EASE_OUT).start();
            if (moving2 != null) {
                moving2.animate().translationX(0f).setDuration(200).setInterpolator(Ui.EASE_OUT).start();
                playOverlay.animate().translationX(0f).setDuration(200).setInterpolator(Ui.EASE_OUT).start();
            }
        }
        handler.postDelayed(hintFadeRunnable, 2800);
    }

    private void prefetch(int i) {
        if (i < 0 || i >= items.size()) return;
        MediaItem nb = items.get(i);
        if (nb.isVideo) return;
        if (repo.peek(nb, VIEWER_PX) != null) return;
        repo.loadPreview(nb, VIEWER_PX, new MediaRepository.Callback<Bitmap>() {
            @Override
            public void onResult(Bitmap value) {}
        });
    }

    private void ensurePeek(final int nb) {
        if (nb < 0 || nb >= items.size()) return;
        if (peekShownIndex == nb) return;
        peekShownIndex = nb;
        final MediaItem nbItem = items.get(nb);
        Bitmap b = repo.peek(nbItem, VIEWER_PX);
        peekView.setBitmap(b);
        if (b == null) {
            final int gen = generation;
            repo.loadPreview(nbItem, VIEWER_PX, new MediaRepository.Callback<Bitmap>() {
                @Override
                public void onResult(Bitmap value) {
                    if (value == null || !open || gen != generation || peekShownIndex != nb) return;
                    peekView.setBitmap(value);
                    peekView.setVisibility(VISIBLE);
                }
            });
        }
    }

    private void fadeOut(final View v) {
        if (v.getVisibility() != VISIBLE) return;
        v.animate().cancel();
        v.animate().alpha(0f).setDuration(220).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (v.getAlpha() < 0.05f) v.setVisibility(INVISIBLE);
            }
        }).start();
    }

    private void updateMuteUi() {
        muteIconView.setImageResource(videoPane.isMuted() ? R.drawable.ic_volume_off : R.drawable.ic_volume_on);
    }

    private void hideVideoHuds() {
        speedBadge.animate().cancel();
        speedBadge.setVisibility(GONE);
        seekHud.setVisibility(GONE);
    }

    private void showInfo() {
        if (!open || index < 0 || index >= items.size()) return;
        MediaItem it = items.get(index);
        int bw = 0;
        int bh = 0;
        if (it.isVideo) {
            bw = videoPane.getVideoWidth();
            bh = videoPane.getVideoHeight();
            if (bw <= 0 || bh <= 0) {
                bw = it.width;
                bh = it.height;
            }
        } else {
            bw = curView.getBitmapWidth();
            bh = curView.getBitmapHeight();
        }
        Dialogs.fileInfo(getContext(), it, bw, bh);
    }

    // ------------------------------------------------------------------
    // ZoomImageView.Host (image mode)
    // ------------------------------------------------------------------

    @Override
    public void onSingleTap() {
        if (!open || paging) return;
        close();
    }

    @Override
    public void onHostDrag(float fingerDx) {
        if (!open || paging || currentIsVideo() || items.size() <= 1) return;
        if (!draggingImage) {
            draggingImage = true;
            dragDx = 0f;
        }
        dragDx += fingerDx;
        int dir = dragDx < 0 ? 1 : -1;
        int nb = index + dir;
        boolean hasNb = nb >= 0 && nb < items.size();
        float eff = hasNb ? dragDx : dragDx * 0.22f;
        int w = Math.max(1, getWidth());
        // Plain 1:1 horizontal follow — the adjacent photo slides in without scaling or fading.
        curView.setTranslationX(eff);
        if (hasNb) {
            ensurePeek(nb);
            peekSide = dir;
            peekView.setVisibility(VISIBLE);
            peekView.setTranslationX(dir > 0 ? w + eff : -w + eff);
        } else {
            peekView.setVisibility(INVISIBLE);
        }
    }

    @Override
    public void onHostDragEnd(float velocityX) {
        if (!draggingImage) return;
        draggingImage = false;
        int w = Math.max(1, getWidth());
        float dx = curView.getTranslationX();
        int dir = dragDx < 0 ? 1 : -1;
        int nb = index + dir;
        boolean hasNb = nb >= 0 && nb < items.size();
        boolean pass = hasNb && (Math.abs(dx) > w * 0.22f
                || (dragDx != 0 && Math.signum(velocityX) == Math.signum(dragDx) && Math.abs(velocityX) > dp(560)));
        if (pass) {
            settleTo(nb, dir, w);
        } else {
            springBack();
        }
    }

    @Override
    public void onHostDragCancel() {
        if (!draggingImage) return;
        draggingImage = false;
        springBack();
    }

    private void settleTo(final int nb, int dir, int w) {
        paging = true;
        ensurePeek(nb);
        peekView.setVisibility(VISIBLE);
        peekView.animate().cancel();
        peekView.setTranslationX(dir > 0 ? w + dragDx : -w + dragDx);
        peekView.setAlpha(1f);
        peekView.setScaleX(1f);
        peekView.setScaleY(1f);
        float finalPeekX = 0f;
        float finalCurX = dir > 0 ? -w : w;
        peekView.animate().translationX(finalPeekX).setDuration(200)
                .setInterpolator(Ui.EASE_OUT).start();
        curView.animate().cancel();
        curView.animate().translationX(finalCurX).setDuration(200)
                .setInterpolator(Ui.EASE_OUT)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!open) return;
                        index = nb;
                        renderCurrent();
                    }
                }).start();
    }

    private void springBack() {
        paging = true;
        curView.animate().cancel();
        curView.animate().translationX(0f).setDuration(180).setInterpolator(Ui.EASE_OUT)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!open) return;
                        paging = false;
                        peekView.setVisibility(INVISIBLE);
                        peekView.setTranslationX(0f);
                        peekShownIndex = -1;
                    }
                }).start();
        if (peekView.getVisibility() == VISIBLE) {
            int w = Math.max(1, getWidth());
            peekView.animate().cancel();
            peekView.animate().translationX(peekSide > 0 ? w : -w).setDuration(180)
                    .setInterpolator(Ui.EASE_OUT).start();
        }
    }

    // ------------------------------------------------------------------
    // Paused video: tap to play, horizontal swipe to switch previous / next
    // ------------------------------------------------------------------

    private boolean handlePausedVideoTouch(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                videoPane.animate().cancel();
                poster.animate().cancel();
                pDownX = ev.getX();
                pDownY = ev.getY();
                pMoved = false;
                pDragging = false;
                pActivePointer = ev.getPointerId(0);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (pDragging) {
                    pDragging = false;
                    resetVideoTranslation();
                    if (open && currentIsVideo() && !videoPane.isPlaying()) playOverlay.setVisibility(VISIBLE);
                }
                pMoved = true;
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (pMoved && !pDragging) return true;
                int idx = ev.findPointerIndex(pActivePointer);
                if (idx < 0) return true;
                float x = ev.getX(idx);
                float y = ev.getY(idx);
                float dx = x - pDownX;
                float dy = y - pDownY;
                if (!pMoved && (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6))) {
                    if (Math.abs(dx) > Math.abs(dy)) {
                        pMoved = true;
                        pDragging = true;
                        playOverlay.setVisibility(GONE);
                        hideVideoHuds();
                    } else {
                        pMoved = true;
                    }
                }
                if (pDragging) {
                    int w = Math.max(1, getWidth());
                    int dir = dx < 0 ? 1 : -1;
                    int nb = index + dir;
                    boolean hasNb = nb >= 0 && nb < items.size();
                    float eff = hasNb ? dx : dx * 0.22f;
                    videoPane.setTranslationX(eff);
                    poster.setTranslationX(eff);
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (pDragging) {
                    float dx = ev.getX() - pDownX;
                    int w = Math.max(1, getWidth());
                    int dir = dx < 0 ? 1 : -1;
                    int nb = index + dir;
                    boolean hasNb = nb >= 0 && nb < items.size();
                    boolean pass = hasNb && Math.abs(dx) > w * 0.22f;
                    pDragging = false;
                    pMoved = false;
                    pActivePointer = -1;
                    if (pass) slideVideoTo(nb, dir, w);
                    else springVideoBack();
                } else if (!pMoved) {
                    pMoved = false;
                    pActivePointer = -1;
                    playOverlay.setVisibility(GONE);
                    videoPane.start(items.get(index).uri);
                } else {
                    pMoved = false;
                    pActivePointer = -1;
                    if (open && currentIsVideo() && !videoPane.isPlaying()) playOverlay.setVisibility(VISIBLE);
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                if (pDragging) springVideoBack();
                pDragging = false;
                pMoved = false;
                pActivePointer = -1;
                return true;
            default:
                return true;
        }
    }

    private void resetVideoTranslation() {
        videoPane.animate().cancel();
        poster.animate().cancel();
        videoPane.setTranslationX(0f);
        poster.setTranslationX(0f);
    }

    private void springVideoBack() {
        videoPane.animate().cancel();
        poster.animate().cancel();
        videoPane.animate().translationX(0f).setDuration(170).setInterpolator(Ui.EASE_OUT).start();
        poster.animate().translationX(0f).setDuration(170).setInterpolator(Ui.EASE_OUT).start();
        if (open && currentIsVideo() && !videoPane.isPlaying()) playOverlay.setVisibility(VISIBLE);
    }

    private void slideVideoTo(final int nb, int dir, int w) {
        paging = true;
        float outX = dir > 0 ? -w : w;
        final float enterDx = dir > 0 ? w : -w;
        videoPane.animate().cancel();
        poster.animate().cancel();
        playOverlay.setVisibility(GONE);
        poster.animate().translationX(outX).setDuration(190).setInterpolator(Ui.EASE_OUT).start();
        videoPane.animate().translationX(outX).setDuration(190).setInterpolator(Ui.EASE_OUT)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!open) return;
                        pendingEnterDx = enterDx;
                        paging = false;
                        index = nb;
                        renderCurrent();
                    }
                }).start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!open) return false;
        if (currentIsVideo()) {
            if (videoPane.isPlaying()) return videoGestures.onTouchEvent(this, ev);
            return handlePausedVideoTouch(ev);
        }
        return true;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacks(hintFadeRunnable);
        videoPane.stop();
    }
}
