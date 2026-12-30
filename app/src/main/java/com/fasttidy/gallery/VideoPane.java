package com.fasttidy.gallery;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.view.Gravity;
import android.view.TextureView;
import android.widget.FrameLayout;

/** TextureView-backed video playback that clips cleanly to rounded cards. */
public class VideoPane extends FrameLayout implements TextureView.SurfaceTextureListener {
    public interface Listener {
        void onPlaybackStarted();
        void onPlaybackPaused();
        void onPlaybackError();
    }

    private final TextureView texture;
    private Listener listener;
    private SurfaceTexture surfaceTexture;
    private MediaPlayer player;
    private Uri uri;
    private boolean prepared;
    private boolean playing;
    private int videoW;
    private int videoH;
    private float speed = 1f;
    /** Videos start muted; the mute button in the UI flips this. */
    private boolean muted = true;
    /** When false the player is only prepared (paused on the first frame) instead of auto-starting. */
    private boolean autoStartOnPrepared = true;

    public VideoPane(Context context) {
        super(context);
        setBackgroundColor(0xFF070A10);
        texture = new TextureView(context);
        texture.setSurfaceTextureListener(this);
        addView(texture, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER));
        setVisibility(GONE);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public boolean isPlaying() {
        return playing;
    }

    public boolean isMuted() {
        return muted;
    }

    /** Switches between silent and audible playback for the current video. */
    public void setMuted(boolean newMuted) {
        muted = newMuted;
        applyVolume();
    }

    private void applyVolume() {
        MediaPlayer p = player;
        if (p == null) return;
        try {
            float v = muted ? 0f : 1f;
            p.setVolume(v, v);
        } catch (Throwable ignored) {}
    }

    public void toggle(Uri newUri) {
        if (playing) {
            pause();
            return;
        }
        start(newUri);
    }

    /** Starts playing the given media, resuming/reusing the prepared player when possible. */
    public void play(Uri newUri) {
        if (playing) return;
        start(newUri);
    }

    /** Starts playback, preparing the player first if needed. */
    public void start(Uri newUri) {
        if (playing) return;
        if (player != null && prepared && uri != null && uri.equals(newUri)) {
            try {
                player.start();
                playing = true;
                setKeepScreenOn(true);
                if (listener != null) listener.onPlaybackStarted();
            } catch (Throwable t) {
                if (listener != null) listener.onPlaybackError();
            }
            return;
        }
        autoStartOnPrepared = true;
        uri = newUri;
        setVisibility(VISIBLE);
        if (surfaceTexture != null) prepare();
    }

    /** Prepares the media paused on the first frame (used by the gallery viewer). */
    public void preparePaused(Uri newUri) {
        if (playing) pause();
        if (player != null && prepared && uri != null && uri.equals(newUri)) return;
        autoStartOnPrepared = false;
        uri = newUri;
        setVisibility(VISIBLE);
        if (surfaceTexture != null) prepare();
    }

    /** True when a prepared player is ready for the given media. */
    public boolean isPreparedFor(Uri newUri) {
        return player != null && prepared && uri != null && uri.equals(newUri);
    }

    public int getVideoWidth() {
        return videoW;
    }

    public int getVideoHeight() {
        return videoH;
    }

    public boolean isPrepared() {
        return prepared && player != null;
    }

    public long getDuration() {
        if (player == null || !prepared) return 0;
        try {
            return Math.max(0, player.getDuration());
        } catch (Throwable t) {
            return 0;
        }
    }

    public long getPosition() {
        if (player == null || !prepared) return 0;
        try {
            return Math.max(0, player.getCurrentPosition());
        } catch (Throwable t) {
            return 0;
        }
    }

    public void seekTo(long ms) {
        if (player == null || !prepared) return;
        try {
            long dur = getDuration();
            long target = Math.max(0, Math.min(dur > 0 ? dur : ms, ms));
            player.seekTo((int) target);
        } catch (Throwable ignored) {}
    }

    /** Changes playback speed while playing (2x fast-forward). */
    public void setSpeed(float newSpeed) {
        if (player == null || !prepared || !playing) return;
        if (Math.abs(newSpeed - speed) < 0.01f) return;
        try {
            MediaPlayer p = player;
            android.media.PlaybackParams params = p.getPlaybackParams();
            params.setSpeed(newSpeed);
            p.setPlaybackParams(params);
            speed = newSpeed;
        } catch (Throwable ignored) {}
    }

    public void pause() {
        if (player != null && playing) {
            try {
                player.pause();
            } catch (Throwable ignored) {}
            playing = false;
            setKeepScreenOn(false);
            if (listener != null) listener.onPlaybackPaused();
        }
    }

    /** Stops playback and releases the decoder. */
    public void stop() {
        releasePlayer();
        uri = null;
        muted = true;
        autoStartOnPrepared = true;
        setKeepScreenOn(false);
        setVisibility(GONE);
    }

    private void prepare() {
        releasePlayer();
        if (uri == null || surfaceTexture == null) return;
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build());
            try {
                float v = muted ? 0f : 1f;
                mp.setVolume(v, v);
            } catch (Throwable ignored) {}
            mp.setDataSource(getContext(), uri);
            mp.setSurface(new android.view.Surface(surfaceTexture));
            mp.setOnPreparedListener(p -> {
                if (p != player) return;
                prepared = true;
                videoW = p.getVideoWidth();
                videoH = p.getVideoHeight();
                applyVolume();
                applyTransform();
                if (!autoStartOnPrepared) {
                    playing = false;
                    return;
                }
                try {
                    p.start();
                    playing = true;
                    setKeepScreenOn(true);
                    if (listener != null) listener.onPlaybackStarted();
                } catch (Throwable t) {
                    playing = false;
                    if (listener != null) listener.onPlaybackError();
                }
            });
            mp.setOnCompletionListener(p -> {
                if (p != player) return;
                playing = false;
                setKeepScreenOn(false);
                if (listener != null) listener.onPlaybackPaused();
            });
            mp.setOnErrorListener((p, what, extra) -> {
                if (p != player) return true;
                playing = false;
                prepared = false;
                setKeepScreenOn(false);
                if (listener != null) listener.onPlaybackError();
                return true;
            });
            player = mp;
            mp.prepareAsync();
        } catch (Throwable t) {
            releasePlayer();
            if (listener != null) listener.onPlaybackError();
        }
    }

    private void releasePlayer() {
        if (player != null) {
            try { player.stop(); } catch (Throwable ignored) {}
            try { player.release(); } catch (Throwable ignored) {}
            player = null;
        }
        prepared = false;
        playing = false;
        speed = 1f;
    }

    private void applyTransform() {
        if (videoW <= 0 || videoH <= 0) return;
        int vw = texture.getWidth();
        int vh = texture.getHeight();
        if (vw <= 0 || vh <= 0) return;
        float scale = Math.max(vw / (float) videoW, vh / (float) videoH);
        float sx = scale * videoW / vw;
        float sy = scale * videoH / vh;
        Matrix m = new Matrix();
        m.setScale(sx, sy, vw / 2f, vh / 2f);
        texture.setTransform(m);
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        surfaceTexture = surface;
        if (uri != null) prepare();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
        applyTransform();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        releasePlayer();
        surfaceTexture = null;
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture surface) {
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        texture.post(this::applyTransform);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stop();
    }
}
