package com.fasttidy.gallery;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One swipeable photo / video card. */
public class MediaCardView extends FrameLayout {
    public interface TapListener {
        void onCardTapped(MediaItem item);
        void onVideoError(MediaItem item);
        void onCardInfo(MediaItem item);
    }

    private final MediaRepository repository;
    private final int radiusPx;
    private final float density;

    private final ImageView bgImage;
    private final ImageView mainImage;
    private final FrameLayout placeholder;
    private final VideoPane videoPane;
    private final View scrim;
    private final TextView typePill;
    private final FrameLayout playButton;
    private final ImageView playIcon;
    private final LinearLayout bottomBar;
    private final TextView nameView;
    private final TextView metaView;
    private final TextView hintView;
    private final FrameLayout deleteOverlay;
    private final LinearLayout deleteContent;
    private final TextView speedBadge;
    private final LinearLayout seekHud;
    private final TextView seekTime;
    private final ThinProgressView seekProgress;
    private final FrameLayout infoBtn;
    private final FrameLayout muteBtn;
    private final ImageView muteIcon;
    private VideoGestures videoGestures;

    private MediaItem item;
    private int generation;
    private boolean boundOnce;
    private TapListener tapListener;

    public MediaCardView(Context context, MediaRepository repository) {
        super(context);
        this.repository = repository;
        this.density = context.getResources().getDisplayMetrics().density;
        this.radiusPx = Ui.dp(context, 28);
        setClickable(true);
        setFocusable(true);
        setElevation(Ui.dp(context, 10));
        setBackground(Ui.round(0xFF0E131B, 28, context));
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        setClipToOutline(true);

        bgImage = new ImageView(context);
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgImage.setAlpha(0f);
        addView(bgImage, match());

        mainImage = new ImageView(context);
        mainImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mainImage.setAlpha(0f);
        addView(mainImage, match());

        placeholder = new FrameLayout(context);
        placeholder.setBackgroundColor(0xFF0E131B);
        ImageView ph = Ui.icon(context, R.drawable.ic_photo, 0x40FFFFFF, 48);
        placeholder.addView(ph, new LayoutParams(Ui.dp(context, 48), Ui.dp(context, 48), Gravity.CENTER));
        addView(placeholder, match());

        videoPane = new VideoPane(context);
        addView(videoPane, match());

        scrim = new View(context);
        GradientDrawable sg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x7A0B1220, 0xE60B1220});
        scrim.setBackground(sg);
        LayoutParams scrimLp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(context, 190), Gravity.BOTTOM);
        addView(scrim, scrimLp);

        typePill = Ui.text(context, "", 11.5f, Color.WHITE, Ui.MEDIUM);
        typePill.setBackground(Ui.round(0x730B1220, 100, context));
        typePill.setPadding(Ui.dp(context, 11), Ui.dp(context, 5), Ui.dp(context, 11), Ui.dp(context, 6));
        LayoutParams pillLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        pillLp.leftMargin = Ui.dp(context, 14);
        pillLp.topMargin = Ui.dp(context, 14);
        addView(typePill, pillLp);

        playButton = new FrameLayout(context);
        playButton.setBackground(Ui.circle(0xF2FFFFFF));
        playButton.setElevation(Ui.dp(context, 8));
        playIcon = Ui.icon(context, R.drawable.ic_play, Ui.TEXT, 28);
        playIcon.setPadding(Ui.dp(context, 4), 0, 0, 0);
        playButton.addView(playIcon, new LayoutParams(Ui.dp(context, 30), Ui.dp(context, 30), Gravity.CENTER));
        LayoutParams playLp = new LayoutParams(Ui.dp(context, 64), Ui.dp(context, 64), Gravity.CENTER);
        addView(playButton, playLp);
        playButton.setVisibility(GONE);

        bottomBar = new LinearLayout(context);
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setPadding(Ui.dp(context, 16), 0, Ui.dp(context, 16), Ui.dp(context, 15));
        LayoutParams barLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        addView(bottomBar, barLp);

        FrameLayout infoRow = new FrameLayout(context);
        bottomBar.addView(infoRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams textsLp = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        textsLp.rightMargin = Ui.dp(context, 118);
        infoRow.addView(texts, textsLp);

        nameView = Ui.text(context, "", 15.5f, Color.WHITE, Ui.BOLD);
        nameView.setSingleLine(true);
        nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(nameView, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        metaView = Ui.text(context, "", 12f, 0xD9FFFFFF, Ui.MEDIUM);
        metaView.setSingleLine(true);
        metaView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = Ui.dp(context, 5);
        texts.addView(metaView, metaLp);

        hintView = Ui.text(context, "点按放大 · 上滑删除", 11f, 0xF2FFFFFF, Ui.MEDIUM);
        hintView.setBackground(Ui.roundStroke(0x33FFFFFF, 100, 0x47FFFFFF, 0.8f, context));
        hintView.setPadding(Ui.dp(context, 10), Ui.dp(context, 6), Ui.dp(context, 10), Ui.dp(context, 6));
        hintView.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        hintLp.bottomMargin = Ui.dp(context, 1);
        infoRow.addView(hintView, hintLp);

        speedBadge = Ui.text(context, "2.0× 倍速播放中", 11.5f, Color.WHITE, Ui.BOLD);
        speedBadge.setBackground(Ui.round(0xCC0B1220, 100, context));
        speedBadge.setPadding(Ui.dp(context, 12), Ui.dp(context, 6), Ui.dp(context, 12), Ui.dp(context, 7));
        speedBadge.setGravity(Gravity.CENTER);
        speedBadge.setVisibility(GONE);
        LayoutParams speedLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        speedLp.topMargin = Ui.dp(context, 18);
        addView(speedBadge, speedLp);

        seekHud = new LinearLayout(context);
        seekHud.setOrientation(LinearLayout.VERTICAL);
        seekHud.setGravity(Gravity.CENTER_HORIZONTAL);
        seekHud.setBackground(Ui.round(0xC70B1220, 18, context));
        seekHud.setPadding(Ui.dp(context, 14), Ui.dp(context, 10), Ui.dp(context, 14), Ui.dp(context, 4));
        seekHud.setVisibility(GONE);
        seekTime = Ui.text(context, "00:00 / 00:00", 12.5f, Color.WHITE, Ui.MEDIUM);
        seekTime.setGravity(Gravity.CENTER);
        seekHud.addView(seekTime, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        seekProgress = new ThinProgressView(context);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(Ui.dp(context, 188), Ui.dp(context, 22));
        spLp.topMargin = Ui.dp(context, 2);
        seekHud.addView(seekProgress, spLp);
        LayoutParams seekLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        seekLp.bottomMargin = Ui.dp(context, 92);
        addView(seekHud, seekLp);

        // Top-right overlay buttons: file info for photos, mute toggle for videos.
        infoBtn = new FrameLayout(context);
        infoBtn.setBackground(Ui.circle(0x590B1220));
        ImageView infoIcon = Ui.icon(context, R.drawable.ic_info, 0xF2FFFFFF, 19);
        infoBtn.addView(infoIcon, new LayoutParams(Ui.dp(context, 19), Ui.dp(context, 19), Gravity.CENTER));
        infoBtn.setClickable(true);
        Ui.pressable(infoBtn);
        infoBtn.setOnClickListener(v -> {
            if (item != null && tapListener != null) tapListener.onCardInfo(item);
        });
        LayoutParams infoLp = new LayoutParams(Ui.dp(context, 36), Ui.dp(context, 36), Gravity.TOP | Gravity.END);
        infoLp.topMargin = Ui.dp(context, 12);
        infoLp.rightMargin = Ui.dp(context, 12);
        addView(infoBtn, infoLp);
        infoBtn.setVisibility(GONE);

        muteBtn = new FrameLayout(context);
        muteBtn.setBackground(Ui.circle(0x590B1220));
        muteIcon = Ui.icon(context, R.drawable.ic_volume_off, 0xF2FFFFFF, 19);
        muteBtn.addView(muteIcon, new LayoutParams(Ui.dp(context, 19), Ui.dp(context, 19), Gravity.CENTER));
        muteBtn.setClickable(true);
        Ui.pressable(muteBtn);
        muteBtn.setOnClickListener(v -> {
            videoPane.setMuted(!videoPane.isMuted());
            updateMuteIcon();
        });
        LayoutParams muteLp = new LayoutParams(Ui.dp(context, 36), Ui.dp(context, 36), Gravity.TOP | Gravity.END);
        muteLp.topMargin = Ui.dp(context, 12);
        muteLp.rightMargin = Ui.dp(context, 12);
        addView(muteBtn, muteLp);
        muteBtn.setVisibility(GONE);

        deleteOverlay = new FrameLayout(context);
        deleteOverlay.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFF2555F, 0xFFD92D3A}));
        deleteOverlay.setAlpha(0f);
        deleteOverlay.setVisibility(INVISIBLE);
        addView(deleteOverlay, match());

        deleteContent = new LinearLayout(context);
        deleteContent.setOrientation(LinearLayout.VERTICAL);
        deleteContent.setGravity(Gravity.CENTER_HORIZONTAL);
        deleteOverlay.addView(deleteContent, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        FrameLayout delCircle = new FrameLayout(context);
        delCircle.setBackground(Ui.circle(0x33FFFFFF));
        ImageView delIcon = Ui.icon(context, R.drawable.ic_trash, Color.WHITE, 28);
        delCircle.addView(delIcon, new LayoutParams(Ui.dp(context, 28), Ui.dp(context, 28), Gravity.CENTER));
        deleteContent.addView(delCircle, new LinearLayout.LayoutParams(Ui.dp(context, 66), Ui.dp(context, 66)));

        TextView delTitle = Ui.text(context, "松开移入待删除", 17f, Color.WHITE, Ui.BOLD);
        LinearLayout.LayoutParams dtLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        dtLp.topMargin = Ui.dp(context, 16);
        deleteContent.addView(delTitle, dtLp);

        TextView delSub = Ui.text(context, "稍后仍可确认删除或恢复", 12.5f, 0xE6FFFFFF, Ui.MEDIUM);
        LinearLayout.LayoutParams dsLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        dsLp.topMargin = Ui.dp(context, 7);
        deleteContent.addView(delSub, dsLp);

        videoPane.setListener(new VideoPane.Listener() {
            @Override
            public void onPlaybackStarted() {
                hidePlayButton();
            }

            @Override
            public void onPlaybackPaused() {
                showPlayButton();
            }

            @Override
            public void onPlaybackError() {
                showPlayButton();
                if (tapListener != null && item != null) tapListener.onVideoError(item);
            }
        });

        videoGestures = new VideoGestures(context, videoPane, new VideoGestures.Host() {
            @Override
            public void onVideoTap() {
                handleTap();
            }

            @Override
            public void onSpeedChanged(float speed, boolean boosting) {
                if (boosting) {
                    speedBadge.setVisibility(VISIBLE);
                    speedBadge.setScaleX(0.82f);
                    speedBadge.setScaleY(0.82f);
                    speedBadge.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(Ui.EASE_OUT).start();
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
        super.setOnClickListener(v -> handleTap());
    }

    /** Videos now always open in the full-screen player, so the card never owns playback gestures. */
    public boolean isVideoInteracting() {
        return false;
    }

    /** Current mute preference; carried into full-screen playback when the card is tapped. */
    public boolean isMuted() {
        return videoPane.isMuted();
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent ev) {
        return super.onTouchEvent(ev);
    }

    private LayoutParams match() {
        return new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
    }

    public void setTapListener(TapListener listener) {
        this.tapListener = listener;
    }

    public MediaItem getItem() {
        return item;
    }

    public void bind(MediaItem newItem, boolean current) {
        if (boundOnce && newItem == this.item) {
            // Already showing this exact media (e.g. it just became the active card
            // after a swipe). Keep the loaded bitmap visible to avoid a flash, but
            // refresh the metadata in case the item was just moved / restored.
            metaView.setText(newItem.bucketName + " · " + Ui.formatDate(newItem.dateMs));
            typePill.setText(newItem.typeLabel());
            if (!current) pausePlayback();
            return;
        }
        boundOnce = true;
        this.item = newItem;
        final int gen = ++generation;
        stopPlayback();
        setDeleteProgress(0f);

        bgImage.animate().cancel();
        mainImage.animate().cancel();
        bgImage.setImageDrawable(null);
        mainImage.setImageDrawable(null);
        bgImage.setAlpha(0f);
        mainImage.setAlpha(0f);
        bgImage.setVisibility(VISIBLE);

        placeholder.setVisibility(VISIBLE);
        typePill.setText(newItem.typeLabel());
        nameView.setText(newItem.displayName);
        metaView.setText(newItem.bucketName + " · " + Ui.formatDate(newItem.dateMs));
        hintView.setText(newItem.isVideo ? "点按全屏播放 · 上滑删除" : "点按放大 · 上滑删除");
        hintView.setVisibility(VISIBLE);
        playButton.animate().cancel();
        playButton.setAlpha(1f);
        playButton.setScaleX(1f);
        playButton.setScaleY(1f);
        playButton.setVisibility(newItem.isVideo ? VISIBLE : GONE);
        infoBtn.setVisibility(VISIBLE);
        LayoutParams infoLpNow = (LayoutParams) infoBtn.getLayoutParams();
        infoLpNow.rightMargin = Ui.dp(getContext(), newItem.isVideo ? 56 : 12);
        infoBtn.setLayoutParams(infoLpNow);
        muteBtn.setVisibility(newItem.isVideo ? VISIBLE : GONE);
        updateMuteIcon();

        if (newItem.isVideo) {
            mainImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
            repository.loadPreview(newItem, 1024, bmp -> {
                if (gen != generation || bmp == null || bmp.isRecycled()) return;
                showCover(bmp, false);
            });
        } else {
            mainImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
            repository.loadPreview(newItem, 1440, bmp -> {
                if (gen != generation || bmp == null || bmp.isRecycled()) return;
                showCover(bmp, true);
            });
        }
    }

    private void showCover(Bitmap bmp, boolean withBackdrop) {
        placeholder.setVisibility(GONE);
        mainImage.setImageBitmap(bmp);
        mainImage.setAlpha(0f);
        mainImage.animate().alpha(1f).setDuration(240).start();
        if (withBackdrop) {
            bgImage.setImageBitmap(bmp);
            bgImage.setAlpha(0f);
            bgImage.animate().alpha(0.30f).setDuration(280).start();
        }
    }

    private void handleTap() {
        if (item == null) return;
        if (tapListener != null) tapListener.onCardTapped(item);
    }

    private void hidePlayButton() {
        playButton.animate().cancel();
        playButton.animate().alpha(0f).scaleX(0.82f).scaleY(0.82f).setDuration(140)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (!videoPane.isPlaying()) return;
                        playButton.setVisibility(INVISIBLE);
                    }
                }).start();
    }

    private void showPlayButton() {
        if (item == null || !item.isVideo) return;
        playButton.animate().cancel();
        playButton.setVisibility(VISIBLE);
        playButton.setAlpha(0f);
        playButton.setScaleX(0.8f);
        playButton.setScaleY(0.8f);
        playButton.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180)
                .setInterpolator(Ui.EASE_OUT).start();
    }

    private void updateMuteIcon() {
        muteIcon.setImageResource(videoPane.isMuted() ? R.drawable.ic_volume_off : R.drawable.ic_volume_on);
    }

    public void pausePlayback() {
        if (videoGestures != null) videoGestures.cancel();
        if (videoPane.isPlaying()) videoPane.pause();
        speedBadge.setVisibility(GONE);
        seekHud.setVisibility(GONE);
    }

    public void stopPlayback() {
        if (videoGestures != null) videoGestures.cancel();
        videoPane.stop();
        speedBadge.setVisibility(GONE);
        seekHud.setVisibility(GONE);
        playButton.animate().cancel();
        playButton.setAlpha(1f);
        playButton.setScaleX(1f);
        playButton.setScaleY(1f);
        playButton.setVisibility(item != null && item.isVideo ? VISIBLE : GONE);
        updateMuteIcon();
    }

    public void setDeleteProgress(float progress) {
        float p = Ui.clamp(progress, 0f, 1f);
        if (p <= 0.001f) {
            deleteOverlay.setVisibility(INVISIBLE);
            deleteOverlay.setAlpha(0f);
            return;
        }
        deleteOverlay.setVisibility(VISIBLE);
        deleteOverlay.setAlpha(Math.min(1f, p * 1.15f));
        float s = 0.84f + 0.16f * p;
        deleteContent.setScaleX(s);
        deleteContent.setScaleY(s);
        deleteContent.setAlpha(Math.min(1f, Math.max(0f, (p - 0.2f) / 0.55f)));
        deleteContent.setTranslationY((1f - p) * 20f * density);
    }
}
