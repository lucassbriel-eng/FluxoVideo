package br.com.galeriadefotos;

import static br.com.galeriadefotos.Ui.*;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.widget.*;

import androidx.annotation.OptIn;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.SeekParameters;

import java.util.Collections;
import java.util.List;

/** One player per open movie. The video surface and the controls are independent. */
@OptIn(markerClass = UnstableApi.class)
final class MoviePane extends FrameLayout {
    final MainActivity a;
    final Viewer owner;
    final Photos.Photo item;
    final Handler main = new Handler(Looper.getMainLooper());
    private final TextureView texture;
    private final ProgressBar wait;
    private final TextView error;
    private final Glyph center;
    private ExoPlayer player;
    private MovieEditor editor;
    private boolean rendered, muted, dragging, failed, effectsOn;
    boolean disposed;
    private int videoW, videoH;
    private float speed = 1;
    private Glyph toggle;
    private TextView time;
    private SeekBar seek;
    private long duration;

    MoviePane(MainActivity a, Viewer owner, Photos.Photo item) {
        super(a);
        this.a = a;
        this.owner = owner;
        this.item = item;
        duration = item.duration;
        texture = new TextureView(a);
        addView(texture, a.pos(MATCH, MATCH, Gravity.CENTER));
        wait = new ProgressBar(a);
        addView(wait, a.pos(a.dp(36), a.dp(36), Gravity.CENTER));
        error = a.label("Não foi possível reproduzir este vídeo.", 15, DIM);
        error.setVisibility(GONE);
        addView(error, a.pos(MATCH, WRAP, Gravity.CENTER));
        center = a.button("play", "Reproduzir", WHITE, this::play);
        a.ripple(center, 0x99000000, 36);
        center.setVisibility(GONE);
        addView(center, a.pos(a.dp(64), a.dp(64), Gravity.CENTER));
        setContentDescription(item.name);
        setOnClickListener(
                v -> {
                    if (editor == null) owner.movieTap();
                    else togglePlayback();
                });
        taps = new GestureDetector(a, new Taps());
        taps.setIsLongpressEnabled(false);
        pinch = new ScaleGestureDetector(a, new Pinch());
        pinch.setQuickScaleEnabled(false);
        startPlayer(0, Collections.emptyList());
    }

    private final VideoViewport viewport = new VideoViewport();
    private final GestureDetector taps;
    private final ScaleGestureDetector pinch;
    private float downX, downY, lastX, lastY;
    private boolean navigationBlocked;
    private Glyph zoomIcon;
    private TextView zoomValue;

    private final class Taps extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onDown(MotionEvent event) {
            return true;
        }

        @Override
        public boolean onSingleTapConfirmed(MotionEvent e) {
            if (disposed || editor != null) return false;
            if (center.getVisibility() == VISIBLE
                    && e.getX() >= center.getLeft()
                    && e.getX() < center.getRight()
                    && e.getY() >= center.getTop()
                    && e.getY() < center.getBottom()) {
                return center.performClick();
            }
            return performClick();
        }

        @Override
        public boolean onDoubleTap(MotionEvent e) {
            if (disposed || editor != null || !rendered || failed) return false;
            navigationBlocked = true;
            viewport.scaleTo(viewport.zoomed() ? 1f : 2.5f, e.getX(), e.getY());
            applyZoom();
            return true;
        }
    }

    private final class Pinch extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        private float focusX, focusY;

        @Override
        public boolean onScaleBegin(ScaleGestureDetector d) {
            focusX = d.getFocusX();
            focusY = d.getFocusY();
            return rendered && !failed && editor == null;
        }

        @Override
        public void onScaleEnd(ScaleGestureDetector d) {
            if (viewport.zoom < 1.05f) resetZoom();
        }

        @Override
        public boolean onScale(ScaleGestureDetector d) {
            viewport.transform(
                    viewport.zoom * d.getScaleFactor(),
                    focusX,
                    focusY,
                    d.getFocusX(),
                    d.getFocusY());
            focusX = d.getFocusX();
            focusY = d.getFocusY();
            applyZoom();
            return true;
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        // Taps on the central play icon can also begin a pinch or double-tap.
        return editor == null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (disposed) return false;
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = lastX = e.getX();
            downY = lastY = e.getY();
            navigationBlocked = viewport.zoomed();
        } else if (action == MotionEvent.ACTION_POINTER_DOWN) {
            navigationBlocked = true;
        }
        if (editor != null) {
            if (action == MotionEvent.ACTION_UP
                    && !navigationBlocked
                    && Math.abs(e.getX() - downX) + Math.abs(e.getY() - downY) < a.dp(20)) {
                performClick();
            }
            return true;
        }
        pinch.onTouchEvent(e);
        taps.onTouchEvent(e);
        if (action == MotionEvent.ACTION_POINTER_UP && e.getPointerCount() == 2) {
            int remaining = 1 - e.getActionIndex();
            lastX = e.getX(remaining);
            lastY = e.getY(remaining);
        } else if (action == MotionEvent.ACTION_MOVE
                && e.getPointerCount() == 1
                && viewport.zoomed()) {
            viewport.pan(e.getX() - lastX, e.getY() - lastY);
            lastX = e.getX();
            lastY = e.getY();
            texture.setTranslationX(viewport.dx);
            texture.setTranslationY(viewport.dy);
        } else if (action == MotionEvent.ACTION_UP && !navigationBlocked && !viewport.zoomed()) {
            float dx = e.getX() - downX, dy = e.getY() - downY;
            if (Math.abs(dx) > a.dp(54) && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                owner.movieSwipe(dx < 0 ? 1 : -1);
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return !disposed && super.performClick();
    }

    private void fit() {
        if (videoW <= 0 || videoH <= 0 || getWidth() == 0 || getHeight() == 0) return;
        viewport.resize(getWidth(), getHeight(), videoW, videoH);
        int w = viewport.baseWidth, h = viewport.baseHeight;
        if (texture.getLayoutParams().width != w || texture.getLayoutParams().height != h)
            texture.setLayoutParams(a.pos(w, h, Gravity.CENTER));
        applyZoom();
    }

    boolean resetZoom() {
        if (!viewport.zoomed()) return false;
        viewport.reset();
        applyZoom();
        return true;
    }

    private void applyZoom() {
        texture.setScaleX(viewport.zoom);
        texture.setScaleY(viewport.zoom);
        texture.setTranslationX(viewport.dx);
        texture.setTranslationY(viewport.dy);
        updateCenter();
        updateZoomButton();
    }

    private void updateCenter() {
        boolean paused = player != null && !player.getPlayWhenReady();
        center.setVisibility(
                !failed && rendered && paused && editor == null && !dragging && !viewport.zoomed()
                        ? VISIBLE
                        : GONE);
    }

    View zoomButton() {
        FrameLayout slot = new FrameLayout(a);
        zoomIcon = a.button("zoom", "Zoom do vídeo", WHITE, this::zoomMenu);
        slot.addView(zoomIcon, a.pos(a.dp(46), a.dp(46), Gravity.CENTER));
        zoomValue = a.label("", 14, ICE);
        zoomValue.setHorizontallyScrolling(false);
        zoomValue.setAutoSizeTextTypeUniformWithConfiguration(
                11, 15, 1, android.util.TypedValue.COMPLEX_UNIT_DIP);
        a.ripple(zoomValue, STAGE, 23);
        a.click(zoomValue, this::zoomMenu);
        slot.addView(zoomValue, a.pos(a.dp(48), a.dp(42), Gravity.CENTER));
        slot.setLayoutParams(a.wh(a.dp(48), a.dp(46)));
        updateZoomButton();
        return slot;
    }

    private void updateZoomButton() {
        if (zoomIcon == null) return;
        boolean active = viewport.zoomed();
        zoomIcon.setVisibility(active ? GONE : VISIBLE);
        zoomValue.setVisibility(active ? VISIBLE : GONE);
        if (active) {
            float rounded = Math.max(1.1f, Math.round(viewport.zoom * 10f) / 10f);
            String label = factorText(rounded);
            if (!label.contentEquals(zoomValue.getText())) {
                zoomValue.setText(label);
                zoomValue.setContentDescription("Zoom do vídeo, " + label);
            }
        }
    }

    private void zoomMenu() {
        if (!ready()) return;
        float[] levels = {1f, 1.5f, 2f, 3f, 5f, VideoViewport.MAX_ZOOM};
        Option[] choices = new Option[levels.length];
        int i = 0;
        for (float level : levels) {
            choices[i++] =
                    a.opt(
                            Math.abs(level - viewport.zoom) < .01f ? "checked" : "circle",
                            level == 1f ? "1×  ·  Tamanho original" : factorText(level),
                            () -> {
                                if (disposed || editor != null) return;
                                viewport.scaleTo(level, getWidth() * .5f, getHeight() * .5f);
                                applyZoom();
                            });
        }
        a.menu("Zoom do vídeo", choices);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        fit();
    }

    private void startPlayer(long at, List<Effect> effects) {
        stopPlayer();
        if (disposed) return;
        failed = false;
        wait.setVisibility(VISIBLE);
        error.setVisibility(GONE);
        texture.setVisibility(VISIBLE);
        ExoPlayer p = new ExoPlayer.Builder(a).build();
        player = p;
        p.addListener(
                new Player.Listener() {
                    @Override
                    public void onVideoSizeChanged(VideoSize size) {
                        if (p != player || size.width <= 0 || size.height <= 0) return;
                        videoW = Math.round(size.width * size.pixelWidthHeightRatio);
                        videoH = size.height;
                        fit();
                    }

                    @Override
                    public void onRenderedFirstFrame() {
                        if (p != player) return;
                        rendered = true;
                        wait.setVisibility(GONE);
                        update();
                    }

                    @Override
                    public void onPlaybackStateChanged(int state) {
                        if (p != player) return;
                        if (p.getDuration() > 0) duration = p.getDuration();
                        if (state == Player.STATE_ENDED) {
                            p.pause();
                            owner.movieEnded();
                        }
                        wait.setVisibility(
                                state == Player.STATE_BUFFERING && !rendered ? VISIBLE : GONE);
                        update();
                    }

                    @Override
                    public void onPlayWhenReadyChanged(boolean ready, int reason) {
                        if (p == player) update();
                    }

                    @Override
                    public void onPlayerError(PlaybackException ex) {
                        if (p != player) return;
                        failed = true;
                        wait.setVisibility(GONE);
                        center.setVisibility(GONE);
                        error.setText(
                                effectsOn
                                        ? "Prévia indisponível. Redefina os ajustes."
                                        : "Não foi possível reproduzir este vídeo.");
                        error.setVisibility(VISIBLE);
                        setKeepScreenOn(false);
                        owner.movieEnded();
                    }
                });
        p.setVideoTextureView(texture);
        p.setSeekParameters(SeekParameters.EXACT);
        effectsOn = !effects.isEmpty();
        if (effectsOn) p.setVideoEffects(effects);
        p.setMediaItem(MediaItem.fromUri(item.uri), Math.max(0, at));
        volume();
        p.setPlaybackSpeed(editor == null ? speed : 1f);
        p.prepare();
        update();
    }

    void stopPlayer() {
        main.removeCallbacks(tick);
        ExoPlayer old = player;
        player = null;
        if (old != null) old.release();
        rendered = false;
        center.setVisibility(GONE);
        wait.setVisibility(GONE);
        setKeepScreenOn(false);
    }

    boolean ready() {
        if (!failed && rendered && texture.isAvailable() && player != null) return true;
        a.toast(failed ? "Vídeo indisponível." : "Aguarde o vídeo carregar.");
        return false;
    }

    Bitmap frame() {
        pause();
        if (!ready()) return null;
        try {
            int w = videoW > 0 ? videoW : texture.getWidth(),
                    h = videoH > 0 ? videoH : texture.getHeight();
            int cap = Runtime.getRuntime().maxMemory() >= 240L * 1024 * 1024 ? 3840 : 2160;
            float k = Math.min(1f, (float) cap / Math.max(w, h));
            Bitmap b =
                    texture.getBitmap(
                            Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
            if (b != null) {
                if (!viewport.zoomed()) return b;
                // getBitmap reads the entire TextureView, before the View's scale and translation.
                int[] rect = viewport.crop(b.getWidth(), b.getHeight());
                Bitmap visible = null;
                try {
                    visible = Bitmap.createBitmap(b, rect[0], rect[1], rect[2], rect[3]);
                    return visible;
                } finally {
                    if (visible != b) b.recycle();
                }
            }
        } catch (OutOfMemoryError | RuntimeException ignored) {
        }
        a.toast("Não foi possível capturar o quadro.");
        return null;
    }

    long position() {
        return player == null ? 0 : player.getCurrentPosition();
    }

    void pause() {
        if (player != null) player.pause();
    }

    void play() {
        if (player == null || failed) {
            owner.movieEnded();
            return;
        }
        long from = editor == null ? 0 : editor.start,
                until = editor == null ? duration : editor.end;
        if (player.getPlaybackState() == Player.STATE_ENDED
                || position() < from
                || (until > 0 && position() >= until - 20)) player.seekTo(from);
        player.play();
    }

    void seekTo(long value) {
        if (player == null) return;
        pause();
        player.seekTo(Math.max(0, Math.min(duration - 1, value)));
        update();
    }

    void volume() {
        if (player != null) player.setVolume((editor != null ? editor.silent : muted) ? 0f : 1f);
    }

    private void togglePlayback() {
        if (player == null) return;
        if (player.getPlayWhenReady()) pause();
        else play();
    }

    private void step(int direction) {
        if (!ready()) return;
        Format format = player.getVideoFormat();
        float fps = format != null && format.frameRate > 0 ? format.frameRate : 30;
        seekTo(position() + direction * Math.max(1, Math.round(1000 / fps)));
    }

    private final Runnable tick = this::update;

    private void update() {
        main.removeCallbacks(tick);
        if (player == null || disposed) return;
        boolean running = player.getPlayWhenReady() && !failed;
        long at = position();
        if (running && editor != null && at >= editor.end) {
            pause();
            return;
        }
        setKeepScreenOn(running);
        updateCenter();
        if (toggle != null) {
            toggle.symbol(running ? "pause" : "play");
            String label = running ? "Pausar" : "Reproduzir";
            if (!label.equals(toggle.getContentDescription())) {
                toggle.setContentDescription(label);
                toggle.setTooltipText(label);
            }
        }
        if (editor != null) editor.tick(at);
        else if (time != null) {
            time.setText(Photos.clock(at) + "  /  " + Photos.clock(duration));
            if (!dragging && duration > 0) seek.setProgress((int) (at * 10000 / duration));
        }
        if (running) main.postDelayed(tick, editor != null ? 45 : 160);
    }

    Glyph playButton() {
        toggle = a.button("play", "Reproduzir", WHITE, this::togglePlayback);
        return toggle;
    }

    void transport(LinearLayout bottom) {
        LinearLayout row = a.row();
        a.pad(row, 6, 0);
        row.addView(playButton());
        time = a.label("", 13, WHITE);
        row.addView(time, a.flex(0, WRAP));
        row.addView(a.button("start", "Quadro anterior", WHITE, () -> step(-1)));
        row.addView(a.button("end", "Próximo quadro", WHITE, () -> step(1)));
        TextView rate = a.pill(factorText(speed), ICE, STAGE, this::speeds);
        a.pad(rate, 9, 3);
        row.addView(rate);
        row.addView(
                a.button(
                        muted ? "mute" : "sound",
                        muted ? "Ativar som" : "Silenciar",
                        WHITE,
                        () -> {
                            muted = !muted;
                            volume();
                            owner.controls();
                        }));
        seek = new SeekBar(a);
        seek.setContentDescription("Posição do vídeo");
        seek.setMax(10000);
        seek.setProgressTintList(ColorStateList.valueOf(ICE));
        seek.setThumbTintList(ColorStateList.valueOf(ICE));
        seek.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    boolean resume;

                    @Override
                    public void onStartTrackingTouch(SeekBar s) {
                        resume = player != null && player.getPlayWhenReady();
                        dragging = true;
                        pause();
                    }

                    @Override
                    public void onProgressChanged(SeekBar s, int v, boolean user) {
                        if (user && duration > 0) seekTo(v * duration / 10000);
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar s) {
                        dragging = false;
                        if (resume) play();
                        update();
                    }
                });
        if (a.shortScreen() && a.screenWidth > a.dp(520)) {
            row.addView(seek, 1, a.flex(0, a.dp(44)));
            time.setLayoutParams(a.wh(a.dp(110), WRAP));
        } else bottom.addView(seek, a.wh(MATCH, a.dp(36)));
        bottom.addView(row, a.wh(MATCH, WRAP));
        update();
    }

    private String factorText(float value) {
        return (value == (int) value
                        ? Integer.toString((int) value)
                        : Float.toString(value).replace('.', ','))
                + "×";
    }

    private void speeds() {
        float[] rates = {.25f, .5f, .75f, 1, 1.25f, 1.5f, 2};
        Option[] choices = new Option[rates.length];
        int i = 0;
        for (float rate : rates) {
            choices[i++] =
                    a.opt(
                            rate == speed ? "checked" : "circle",
                            factorText(rate),
                            () -> {
                                speed = rate;
                                if (player != null) player.setPlaybackSpeed(rate);
                                owner.controls();
                            });
        }
        a.menu("Velocidade de reprodução", choices);
    }

    boolean editing() {
        return editor != null;
    }

    void edit() {
        if (!ready()) return;
        if (duration <= 0) {
            a.toast("Duração indisponível.");
            return;
        }
        pause();
        resetZoom();
        player.setPlaybackSpeed(1);
        editor = new MovieEditor(this, duration);
        volume();
        owner.controls();
    }

    void editorControls(LinearLayout top, LinearLayout bottom) {
        editor.controls(top, bottom);
        update();
    }

    void preview(long at) {
        if (disposed || editor == null) return;
        List<Effect> fx = editor.effects();
        if (failed || player == null || effectsOn != !fx.isEmpty()) {
            startPlayer(at, fx);
        } else {
            pause();
            if (effectsOn) player.setVideoEffects(fx);
            seekTo(at);
        }
    }

    void leaveEdit() {
        editor.back();
    }

    void finishEdit(long at) {
        if (disposed) return;
        editor.dispose();
        editor = null;
        if (effectsOn || player == null) startPlayer(at, Collections.emptyList());
        else {
            seekTo(at);
            volume();
            player.setPlaybackSpeed(speed);
        }
        owner.controls();
    }

    void dispose() {
        disposed = true;
        if (editor != null) editor.dispose();
        main.removeCallbacksAndMessages(null);
        stopPlayer();
    }
}
