package br.com.galeriadefotos;

import static br.com.galeriadefotos.Ui.*;

import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;

import br.com.galeriadefotos.Photos.Photo;

import java.util.*;

final class Viewer extends LinearLayout {
    private final MainActivity a;
    private final List<Photo> items;
    private final PanZoom image;
    private final FrameLayout stage;
    private MoviePane movie;
    private final LinearLayout top, bottom;
    private final TextView message;
    private final ProgressBar busy;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private int index;
    private volatile int sequence;
    private boolean full, playing, saving, disposed;

    Viewer(MainActivity a, List<Photo> items, int index) {
        super(a);
        this.a = a;
        this.items = items;
        this.index = index;
        setOrientation(VERTICAL);
        setBackgroundColor(BLACK);
        top = a.row();
        addView(top, a.wh(MATCH, WRAP));
        stage = new FrameLayout(a);
        addView(stage, a.flex(MATCH, 0));
        image = new PanZoom();
        stage.addView(image);
        message = a.label("", 15, DIM);
        message.setVisibility(GONE);
        stage.addView(message, a.pos(MATCH, WRAP, Gravity.CENTER));
        busy = new ProgressBar(a);
        stage.addView(busy, a.pos(a.dp(36), a.dp(36), Gravity.CENTER));
        bottom = a.column();
        addView(bottom, a.wh(MATCH, WRAP));
        load();
    }

    Photo current() {
        return items.get(index);
    }

    boolean hasOthers() {
        return items.size() > 1;
    }

    private List<Photo> one() {
        return Collections.singletonList(current());
    }

    void resize() {
        controls();
    }

    void controls() {
        if (disposed) return;
        top.removeAllViews();
        bottom.removeAllViews();
        top.setVisibility(full ? GONE : VISIBLE);
        bottom.setVisibility(full ? GONE : VISIBLE);
        if (full) return;
        if (movie != null && movie.editing()) {
            movie.editorControls(top, bottom);
            return;
        }
        a.pad(top, 6, a.shortScreen() ? 1 : 6);
        top.addView(a.button("back", "Voltar", WHITE, a::closeViewer));
        LinearLayout caption = a.column();
        a.pad(caption, 6, 0);
        caption.addView(a.title(current().day(), 17, WHITE));
        a.gap(caption, 3);
        caption.addView(
                a.title(
                        (current().timestamp > 0
                                        ? current().when.format(Photos.TIME) + "   ·   "
                                        : "")
                                + (index + 1)
                                + " de "
                                + items.size(),
                        12,
                        DIM));
        top.addView(caption, a.flex(0, WRAP));
        if (movie != null) top.addView(movie.zoomButton());
        if (!a.inBin())
            top.addView(a.button("print", "Imprimir ou salvar em PDF", WHITE, this::printFrame));
        top.addView(
                a.button(
                        "more",
                        "Mais opções",
                        WHITE,
                        () -> {
                            pause();
                            a.itemMenu(one());
                        }));
        if (movie != null) movie.transport(bottom);
        if (hasOthers() && !a.shortScreen()) {
            LinearLayout strip = a.row();
            strip.setGravity(Gravity.CENTER);
            a.pad(strip, 0, 7);
            int n = Math.min(11, Math.max(3, (a.screenWidth - a.dp(20)) / a.dp(46)));
            if (n % 2 == 0) n--;
            int begin = Math.max(0, Math.min(items.size() - n, index - n / 2));
            for (int i = begin; i < Math.min(begin + n, items.size()); i++) {
                final int target = i;
                boolean here = i == index;
                FrameLayout box = new FrameLayout(a);
                a.pad(box, 2, 2);
                if (here) box.setBackground(a.bg(ICE, 10));
                ImageView v = new ImageView(a);
                v.setBackground(a.bg(STAGE, 8));
                v.setClipToOutline(true);
                v.setScaleType(ImageView.ScaleType.CENTER_CROP);
                v.setAlpha(here ? 1f : .67f);
                a.photos.thumbnail(v, items.get(i), a.dp(52));
                box.addView(v);
                if (items.get(i).video()) {
                    Glyph type = a.icon("play", WHITE, 12);
                    type.setBackground(a.bg(0x99000000, 8));
                    box.addView(type, a.pos(a.dp(16), a.dp(16), Gravity.END | Gravity.BOTTOM));
                }
                box.setContentDescription((items.get(i).video() ? "Vídeo " : "Foto ") + (i + 1));
                box.setSelected(here);
                a.click(box, () -> go(target));
                strip.addView(box, a.wh(a.dp(here ? 49 : 40), a.dp(here ? 52 : 43)));
                a.gap(strip, 3);
            }
            bottom.addView(strip, a.wh(MATCH, WRAP));
        }
        LinearLayout actions = a.row();
        a.pad(actions, 6, a.shortScreen() ? 0 : 7);
        if (a.inBin()) {
            a.addAction(
                    actions,
                    "undo",
                    "Restaurar",
                    ICE,
                    () -> {
                        pause();
                        a.trash(one(), false);
                    });
            a.addAction(actions, "delete", "Excluir", 0xffffa292, () -> a.deleteForever(one()));
            a.addAction(actions, "info", "Detalhes", WHITE, () -> a.info(current()));
        } else {
            boolean fav = a.starred(current());
            a.addAction(actions, "share", "Enviar", WHITE, () -> a.share(one()));
            a.addAction(
                    actions,
                    "edit",
                    "Editar",
                    WHITE,
                    () -> {
                        if (movie != null) movie.edit();
                        else if (available()) a.edit(current(), image.bitmap);
                    });
            a.addAction(
                    actions,
                    fav ? "love" : "heart",
                    fav ? "Favorita" : "Favoritar",
                    fav ? 0xffff90ac : WHITE,
                    () -> a.favorite(one()));
            a.addAction(
                    actions,
                    "capture",
                    "Print",
                    ICE,
                    () -> {
                        if (movie != null) movie.pause();
                        if (available()) a.writing(this::capture);
                    });
            a.addAction(actions, "info", "Detalhes", WHITE, () -> a.info(current()));
        }
        bottom.addView(actions);
    }

    private boolean available() {
        if (movie != null) return movie.ready();
        if (image.bitmap != null) return true;
        a.toast("Aguarde a foto carregar.");
        return false;
    }

    private void load() {
        int token = ++sequence;
        image.show(null);
        image.setContentDescription(current().name);
        busy.setVisibility(VISIBLE);
        message.setVisibility(GONE);
        Photo requested = current();
        if (movie != null) {
            movie.dispose();
            stage.removeView(movie);
            movie = null;
        }
        image.setVisibility(requested.video() ? GONE : VISIBLE);
        if (requested.video()) {
            busy.setVisibility(GONE);
            movie = new MoviePane(a, this, requested);
            stage.addView(movie, a.pos(MATCH, MATCH, Gravity.CENTER));
            if (playing) movie.play();
            return;
        }
        int limit = Runtime.getRuntime().maxMemory() >= 240L * 1024 * 1024 ? 3200 : 2200;
        a.large.execute(
                () -> {
                    if (token != sequence) return;
                    Bitmap ready = null;
                    try {
                        ready = Photos.decode(a.getContentResolver(), requested.uri, limit);
                    } catch (Exception | OutOfMemoryError error) {
                        try {
                            ready = Photos.decode(a.getContentResolver(), requested.uri, 1400);
                        } catch (Exception | OutOfMemoryError ignored) {
                        }
                    }
                    Bitmap result = ready;
                    a.runOnUiThread(
                            () -> {
                                if (a.isDestroyed() || disposed || token != sequence) return;
                                busy.setVisibility(GONE);
                                if (result == null) {
                                    message.setText("Não foi possível abrir esta foto.");
                                    message.setVisibility(VISIBLE);
                                } else image.show(result);
                                if (playing) timer.postDelayed(advance, 4000);
                            });
                });
    }

    private void go(int page) {
        if (page < 0 || page >= items.size() || page == index) return;
        timer.removeCallbacks(advance);
        index = page;
        load();
        controls();
    }

    void movieTap() {
        if (playing) pause();
        else immersive(!full);
    }

    void movieSwipe(int direction) {
        if (playing) pause();
        go(index + direction);
    }

    void movieEnded() {
        if (playing) timer.post(advance);
    }

    private final Runnable advance = this::advanceSlide;

    private void advanceSlide() {
        if (playing) go((index + 1) % items.size());
    }

    void slides() {
        if (!hasOthers()) return;
        playing = true;
        setKeepScreenOn(true);
        immersive(true);
        image.reset();
        if (movie != null) movie.resetZoom();
        a.toast("Toque para encerrar a apresentação.");
        if (movie != null) movie.play();
        else if (busy.getVisibility() != VISIBLE) timer.postDelayed(advance, 4000);
    }

    void pause() {
        if (movie != null) movie.pause();
        if (playing) {
            playing = false;
            timer.removeCallbacks(advance);
            setKeepScreenOn(false);
            immersive(false);
        }
    }

    private void immersive(boolean value) {
        full = value;
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = a.getWindow().getInsetsController();
            if (controller != null) {
                if (full) {
                    controller.setSystemBarsBehavior(
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    controller.hide(WindowInsets.Type.systemBars());
                } else controller.show(WindowInsets.Type.systemBars());
            }
        }
        controls();
    }

    boolean back() {
        if (movie != null && movie.editing()) {
            movie.leaveEdit();
            return true;
        }
        if (playing) {
            pause();
            return true;
        }
        if (full) {
            immersive(false);
            return true;
        }
        if (movie != null && movie.resetZoom()) return true;
        if (image.zoom > 1.01f) {
            image.reset();
            return true;
        }
        return false;
    }

    void dispose() {
        disposed = true;
        if (movie != null) movie.dispose();
        sequence++;
        timer.removeCallbacksAndMessages(null);
        if (full) immersive(false);
        image.show(null);
        setKeepScreenOn(false);
    }

    void printFrame() {
        if (movie == null) {
            a.print(one());
            return;
        }
        if (!available()) return;
        Bitmap frame = movie.frame();
        if (frame != null) a.print(one(), frame);
    }

    private void capture() {
        if (saving || disposed || !available()) return;
        final Bitmap screenshot;
        try {
            screenshot = movie == null ? image.visibleFrame() : movie.frame();
            if (screenshot == null) return;
        } catch (OutOfMemoryError | Exception ex) {
            a.toast("Memória insuficiente para o print.");
            return;
        }
        saving = true;
        a.io.execute(
                () -> {
                    Uri result = null;
                    try {
                        result = a.photos.save(screenshot, "Print", true);
                    } catch (Exception | OutOfMemoryError ignored) {
                    } finally {
                        screenshot.recycle();
                    }
                    Uri saved = result;
                    a.runOnUiThread(
                            () -> {
                                saving = false;
                                if (saved == null) a.toast("Não foi possível salvar o print.");
                                else a.saved(false, saved);
                            });
                });
    }

    private final class PanZoom extends View {
        private Bitmap bitmap;
        private float zoom = 1, dx, dy, startX, startY, lastX, lastY;
        private boolean multi;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final ScaleGestureDetector pinch;
        private final GestureDetector taps;

        PanZoom() {
            super(a);
            setClickable(true);
            setFocusable(true);
            pinch =
                    new ScaleGestureDetector(
                            a,
                            new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                @Override
                                public boolean onScale(ScaleGestureDetector d) {
                                    setZoom(
                                            zoom * d.getScaleFactor(),
                                            d.getFocusX(),
                                            d.getFocusY());
                                    return true;
                                }
                            });
            pinch.setQuickScaleEnabled(false);
            taps =
                    new GestureDetector(
                            a,
                            new GestureDetector.SimpleOnGestureListener() {
                                @Override
                                public boolean onDown(MotionEvent e) {
                                    return true;
                                }

                                @Override
                                public boolean onSingleTapConfirmed(MotionEvent e) {
                                    performClick();
                                    return true;
                                }

                                @Override
                                public boolean onDoubleTap(MotionEvent e) {
                                    if (playing) {
                                        pause();
                                        return true;
                                    }
                                    if (zoom > 1.01f) reset();
                                    else setZoom(2.5f, e.getX(), e.getY());
                                    return true;
                                }
                            });
        }

        @Override
        public boolean performClick() {
            super.performClick();
            if (playing) pause();
            else immersive(!full);
            return true;
        }

        void show(Bitmap b) {
            bitmap = b;
            reset();
        }

        void reset() {
            zoom = 1;
            dx = dy = 0;
            invalidate();
        }

        private float scale() {
            return Math.min(
                            getWidth() / (float) bitmap.getWidth(),
                            getHeight() / (float) bitmap.getHeight())
                    * zoom;
        }

        private void setZoom(float next, float x, float y) {
            if (bitmap == null) return;
            next = Math.min(10, Math.max(1, next));
            float k = next / zoom;
            dx = (dx + getWidth() / 2f - x) * k + x - getWidth() / 2f;
            dy = (dy + getHeight() / 2f - y) * k + y - getHeight() / 2f;
            zoom = next;
            clamp();
            invalidate();
        }

        private void clamp() {
            if (bitmap == null) return;
            float s = scale(),
                    x = Math.max(0, (bitmap.getWidth() * s - getWidth()) / 2),
                    y = Math.max(0, (bitmap.getHeight() * s - getHeight()) / 2);
            dx = Math.min(x, Math.max(-x, dx));
            dy = Math.min(y, Math.max(-y, dy));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            clamp();
        }

        private RectF bounds() {
            float s = scale(), w = bitmap.getWidth() * s, h = bitmap.getHeight() * s;
            float left = (getWidth() - w) / 2 + dx, top = (getHeight() - h) / 2 + dy;
            return new RectF(left, top, left + w, top + h);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (bitmap != null) canvas.drawBitmap(bitmap, null, bounds(), paint);
        }

        Bitmap visibleFrame() {
            RectF b = bounds();
            b.intersect(0, 0, getWidth(), getHeight());
            Bitmap out =
                    Bitmap.createBitmap(
                            Math.max(1, Math.round(b.width())),
                            Math.max(1, Math.round(b.height())),
                            Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.translate(-b.left, -b.top);
            c.drawBitmap(bitmap, null, bounds(), paint);
            return out;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            pinch.onTouchEvent(e);
            taps.onTouchEvent(e);
            float x = e.getX(), y = e.getY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startX = lastX = x;
                    startY = lastY = y;
                    multi = false;
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    multi = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (e.getPointerCount() == 1 && zoom > 1.01f && !multi) {
                        dx += x - lastX;
                        dy += y - lastY;
                        clamp();
                        invalidate();
                    }
                    lastX = x;
                    lastY = y;
                    break;
                case MotionEvent.ACTION_UP:
                    if (!multi && zoom <= 1.01f) {
                        float dist = x - startX, drop = y - startY;
                        if (Math.abs(dist) > a.dp(48) && Math.abs(dist) > Math.abs(drop) * 1.3f)
                            go(index + (dist < 0 ? 1 : -1));
                        else if (drop > a.dp(100) && drop > Math.abs(dist) * 1.5f) a.closeViewer();
                    }
                    break;
            }
            return true;
        }
    }
}
