package br.com.galeriadefotos;

import static br.com.galeriadefotos.Ui.*;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;

import java.util.*;

/** Non-destructive edits in normalized coordinates after rotation and reflection. */
final class Editor extends LinearLayout {
    private static final String[] FILTERS = {"Natural", "Dourado", "Frio", "P&B", "Retrô", "Vivo"};
    private static final String[] LEVELS = {"Brilho", "Contraste", "Saturação"};
    private final MainActivity a;
    private final Photos.Photo photo;
    private final Bitmap src;
    private final Preview preview;
    private final LinearLayout top, tools, options;
    private final ArrayDeque<State> history = new ArrayDeque<>();
    private State state = new State();
    private int section, adjustment;
    private boolean saving, original;
    private TextView save;

    static final class State {
        int turns, filter;
        boolean mirror;
        int[] levels = {0, 0, 0};
        RectF crop = new RectF(0, 0, 1, 1);

        State() {}

        State(State o) {
            turns = o.turns;
            filter = o.filter;
            mirror = o.mirror;
            levels = o.levels.clone();
            crop = new RectF(o.crop);
        }

        void rotate() {
            turns = (turns + (mirror ? 3 : 1)) % 4;
            crop.set(1 - crop.bottom, crop.left, 1 - crop.top, crop.right);
        }

        void flip() {
            mirror = !mirror;
            crop.set(1 - crop.right, crop.top, 1 - crop.left, crop.bottom);
        }

        ColorMatrixColorFilter color() {
            float contrast = 1f + levels[1] / 125f;
            float lift = levels[0] * 1.4f + 128 * (1 - contrast);
            float sat = 1 + levels[2] / 100f, r = 0, g = 0, b = 0;
            switch (filter) {
                case 1:
                    r = 15;
                    g = 5;
                    b = -13;
                    sat *= 1.08f;
                    break;
                case 2:
                    r = -12;
                    g = 2;
                    b = 18;
                    break;
                case 3:
                    sat = 0;
                    break;
                case 4:
                    sat *= .72f;
                    r = 25;
                    g = 12;
                    b = 7;
                    contrast *= .90f;
                    break;
                case 5:
                    sat *= 1.45f;
                    contrast *= 1.09f;
                    lift -= 8;
                    break;
            }
            ColorMatrix m = new ColorMatrix();
            m.setSaturation(sat);
            m.postConcat(
                    new ColorMatrix(
                            new float[] {
                                contrast, 0, 0, 0, lift + r, 0, contrast, 0, 0, lift + g, 0, 0,
                                contrast, 0, lift + b, 0, 0, 0, 1, 0
                            }));
            return new ColorMatrixColorFilter(m);
        }

        Matrix matrix(int w, int h) {
            Matrix m = new Matrix();
            m.setRotate(90 * turns);
            if (mirror) m.postScale(-1, 1);
            RectF box = new RectF(0, 0, w, h);
            m.mapRect(box);
            m.postTranslate(-box.left, -box.top);
            return m;
        }

        int width(Bitmap b) {
            return turns % 2 == 0 ? b.getWidth() : b.getHeight();
        }

        int height(Bitmap b) {
            return turns % 2 == 0 ? b.getHeight() : b.getWidth();
        }

        RectF bounds(Bitmap b) {
            int w = width(b), h = height(b);
            return new RectF(crop.left * w, crop.top * h, crop.right * w, crop.bottom * h);
        }

        Bitmap export(Bitmap b) {
            RectF rect = bounds(b);
            Bitmap out =
                    Bitmap.createBitmap(
                            Math.max(1, Math.round(rect.width())),
                            Math.max(1, Math.round(rect.height())),
                            Bitmap.Config.ARGB_8888);
            Matrix m = matrix(b.getWidth(), b.getHeight());
            m.postTranslate(-rect.left, -rect.top);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            p.setColorFilter(color());
            new Canvas(out).drawBitmap(b, m, p);
            return out;
        }
    }

    Editor(MainActivity a, Photos.Photo photo, Bitmap src) {
        super(a);
        this.a = a;
        this.photo = photo;
        this.src = src;
        setOrientation(VERTICAL);
        setClickable(true);
        setBackgroundColor(BLACK);
        top = a.row();
        addView(top, a.wh(MATCH, WRAP));
        preview = new Preview();
        addView(preview, a.flex(MATCH, 0));
        options = a.column();
        options.setGravity(Gravity.CENTER);
        addView(options, a.wh(MATCH, WRAP));
        tools = a.row();
        addView(tools, a.wh(MATCH, WRAP));
    }

    private void remember() {
        if (history.size() >= 40) history.removeFirst();
        history.addLast(new State(state));
    }

    private void update(Runnable change) {
        if (saving) return;
        remember();
        change.run();
        preview.invalidate();
        panel();
    }

    void resize() {
        top.removeAllViews();
        a.pad(top, 5, a.shortScreen() ? 0 : 5);
        top.addView(a.button("close", "Fechar editor", WHITE, this::leave));
        top.addView(
                a.button(
                        "undo",
                        "Desfazer",
                        WHITE,
                        () -> {
                            if (saving) return;
                            if (!history.isEmpty()) {
                                state = history.removeLast();
                                preview.invalidate();
                                panel();
                            } else a.toast("Nenhum ajuste para desfazer.");
                        }));
        Glyph before = a.button("eye", "Ver original", WHITE, () -> {});
        before.setOnTouchListener(
                (v, e) -> {
                    original =
                            e.getActionMasked() == MotionEvent.ACTION_DOWN
                                    || e.getActionMasked() == MotionEvent.ACTION_MOVE;
                    preview.invalidate();
                    return true;
                });
        top.addView(before);
        a.spacer(top);
        save =
                a.pill(
                        saving ? "Salvando…" : "Salvar cópia",
                        BLACK,
                        ICE,
                        () -> a.writing(this::saveCopy));
        top.addView(save);
        a.gap(top, 5);
        tools.removeAllViews();
        a.pad(tools, 10, a.shortScreen() ? 0 : 6);
        String[] icons = {"crop", "filter", "palette"}, names = {"Cortar", "Ajustar", "Filtros"};
        for (int i = 0; i < 3; i++) {
            int j = i;
            LinearLayout option =
                    a.action(
                            icons[i],
                            names[i],
                            section == i ? ICE : WHITE,
                            () -> {
                                if (!saving) {
                                    section = j;
                                    resize();
                                }
                            });
            if (section == i) option.setBackground(a.bg(0xff30273f, 16));
            tools.addView(option, a.flex(0, a.dp(a.shortScreen() ? 48 : 57)));
        }
        panel();
        preview.invalidate();
    }

    private void panel() {
        options.removeAllViews();
        a.pad(options, 0, a.shortScreen() ? 1 : 9);
        HorizontalScrollView scroll = new HorizontalScrollView(a);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        LinearLayout strip = a.row();
        strip.setGravity(Gravity.CENTER);
        a.pad(strip, 8, 2);
        if (section == 0) {
            strip.addView(a.button("rotate", "Girar 90 graus", WHITE, () -> update(state::rotate)));
            strip.addView(a.button("flip", "Espelhar", WHITE, () -> update(state::flip)));
            String[] labels = {"Livre", "1:1", "4:5", "16:9", "3:2"};
            float[] ratios = {0, 1, .8f, 16 / 9f, 1.5f};
            for (int i = 0; i < labels.length; i++) {
                float ratio = ratios[i];
                a.gap(strip, 6);
                strip.addView(
                        a.pill(
                                labels[i],
                                WHITE,
                                STAGE,
                                () ->
                                        update(
                                                () -> {
                                                    float w = 1, h = 1;
                                                    if (ratio > 0) {
                                                        float fraction =
                                                                ratio
                                                                        * state.height(src)
                                                                        / state.width(src);
                                                        if (fraction < 1) w = fraction;
                                                        else h = 1f / fraction;
                                                    }
                                                    state.crop.set(
                                                            (1 - w) / 2,
                                                            (1 - h) / 2,
                                                            (1 + w) / 2,
                                                            (1 + h) / 2);
                                                })));
            }
        } else if (section == 1) {
            LinearLayout row = a.row();
            a.pad(row, 16, 0);
            TextView value = a.label(Integer.toString(state.levels[adjustment]), 15, ICE);
            SeekBar levels = new SeekBar(a);
            levels.setMax(200);
            levels.setProgress(100 + state.levels[adjustment]);
            levels.setContentDescription(LEVELS[adjustment]);
            levels.setThumbTintList(ColorStateList.valueOf(ICE));
            levels.setProgressTintList(ColorStateList.valueOf(ICE));
            levels.setOnSeekBarChangeListener(
                    new SeekBar.OnSeekBarChangeListener() {
                        public void onStartTrackingTouch(SeekBar b) {
                            remember();
                        }

                        public void onStopTrackingTouch(SeekBar b) {}

                        public void onProgressChanged(SeekBar b, int v, boolean human) {
                            if (human && !saving) {
                                state.levels[adjustment] = v - 100;
                                value.setText(Integer.toString(v - 100));
                                preview.invalidate();
                            }
                        }
                    });
            row.addView(levels, a.flex(0, a.dp(40)));
            row.addView(value, a.wh(a.dp(46), WRAP));
            options.addView(row, a.wh(MATCH, WRAP));
            for (int i = 0; i < LEVELS.length; i++) {
                int pick = i;
                a.gap(strip, 4);
                strip.addView(
                        a.pill(
                                LEVELS[i],
                                adjustment == i ? BLACK : WHITE,
                                adjustment == i ? ICE : STAGE,
                                () -> {
                                    adjustment = pick;
                                    panel();
                                }));
            }
        } else {
            for (int i = 0; i < FILTERS.length; i++) {
                int pick = i;
                LinearLayout sample = a.column();
                sample.setGravity(Gravity.CENTER);
                a.pad(sample, 4, 0);
                ImageView thumb = new ImageView(a);
                thumb.setImageBitmap(src);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                thumb.setBackground(a.bg(STAGE, 9));
                thumb.setClipToOutline(true);
                State effect = new State(state);
                effect.filter = i;
                thumb.setColorFilter(effect.color());
                sample.addView(thumb, a.wh(a.dp(62), a.dp(a.shortScreen() ? 34 : 52)));
                a.gap(sample, 4);
                sample.addView(a.label(FILTERS[i], 12, state.filter == i ? ICE : WHITE));
                a.click(sample, () -> update(() -> state.filter = pick));
                strip.addView(sample);
            }
        }
        scroll.addView(strip);
        options.addView(scroll, a.wh(MATCH, WRAP));
        if (section == 2)
            scroll.post(
                    () ->
                            scroll.scrollTo(
                                    Math.max(
                                            0,
                                            a.dp(70 * state.filter + 35) - scroll.getWidth() / 2),
                                    0));
    }

    void leave() {
        if (saving) return;
        if (history.isEmpty()) {
            a.closeEditor();
            return;
        }
        a.dialog("Descartar ajustes?")
                .setMessage("A foto original será mantida.")
                .setPositiveButton("Descartar", (d, b) -> a.closeEditor())
                .setNegativeButton("Continuar editando", null)
                .show();
    }

    private void saveCopy() {
        if (saving) return;
        saving = true;
        save.setText("Salvando…");
        State snapshot = new State(state);
        a.io.execute(
                () -> {
                    Uri output = null;
                    Bitmap ready = null;
                    try {
                        ready = snapshot.export(src);
                        output = a.photos.save(ready, "Foto", src.hasAlpha());
                    } catch (OutOfMemoryError | Exception ignored) {
                    } finally {
                        if (ready != null) ready.recycle();
                    }
                    Uri result = output;
                    a.runOnUiThread(
                            () -> {
                                if (a.isDestroyed()) return;
                                saving = false;
                                save.setText("Salvar cópia");
                                if (result == null)
                                    a.toast("Não foi possível salvar. Confira o espaço livre.");
                                else a.saved(true, result);
                            });
                });
    }

    private final class Preview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF bounds = new RectF(), box = new RectF(), anchor = new RectF();
        private final State untouched = new State();
        private final RectF area = new RectF();
        private int corner;
        private float startX, startY;

        Preview() {
            super(a);
            setContentDescription(
                    "Prévia. Arraste os cantos para recortar ou o centro para mover.");
        }

        @Override
        protected void onDraw(Canvas c) {
            if (getWidth() < 1 || getHeight() < 1) return;
            State s = original ? untouched : state;
            boolean cut = section == 0 && !original;
            if (cut) area.set(0, 0, s.width(src), s.height(src));
            else area.set(s.bounds(src));
            float pad = a.dp(cut ? 17 : 2);
            float scale =
                    Math.max(
                            .001f,
                            Math.min(
                                    (getWidth() - pad * 2) / area.width(),
                                    (getHeight() - pad * 2) / area.height()));
            float x = (getWidth() - scale * area.width()) / 2,
                    y = (getHeight() - scale * area.height()) / 2;
            bounds.set(x, y, x + area.width() * scale, y + area.height() * scale);
            Matrix m = s.matrix(src.getWidth(), src.getHeight());
            m.postTranslate(-area.left, -area.top);
            m.postScale(scale, scale);
            m.postTranslate(x, y);
            paint.setColor(WHITE);
            paint.setStyle(Paint.Style.FILL);
            paint.setColorFilter(s.color());
            c.save();
            c.clipRect(bounds);
            c.drawBitmap(src, m, paint);
            c.restore();
            if (!cut) return;
            paint.setColorFilter(null);
            RectF crop = s.crop;
            box.set(
                    x + crop.left * bounds.width(),
                    y + crop.top * bounds.height(),
                    x + crop.right * bounds.width(),
                    y + crop.bottom * bounds.height());
            c.save();
            c.clipOutRect(box);
            c.drawColor(0x98000000);
            c.restore();
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0x9affffff);
            paint.setStrokeWidth(a.dp(1));
            c.drawRect(box, paint);
            for (int i = 1; i <= 2; i++) {
                float vx = box.left + i * box.width() / 3, hy = box.top + i * box.height() / 3;
                c.drawLine(vx, box.top, vx, box.bottom, paint);
                c.drawLine(box.left, hy, box.right, hy, paint);
            }
            paint.setColor(WHITE);
            paint.setStrokeWidth(a.dp(3));
            for (int i = 0; i < 4; i++) {
                float left = i % 2 == 0 ? box.left : box.right, top = i < 2 ? box.top : box.bottom;
                c.drawLine(left, top, left + (i % 2 == 0 ? 1 : -1) * a.dp(15), top, paint);
                c.drawLine(left, top, left, top + (i < 2 ? 1 : -1) * a.dp(15), paint);
            }
        }

        private float limit(float v, float min, float max) {
            return Math.max(min, Math.min(max, v));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (section != 0 || saving || bounds.isEmpty()) return false;
            float x = e.getX(), y = e.getY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    corner = -1;
                    startX = x;
                    startY = y;
                    anchor.set(state.crop);
                    for (int i = 0; i < 4; i++)
                        if (Math.hypot(
                                        x - (i % 2 == 0 ? box.left : box.right),
                                        y - (i < 2 ? box.top : box.bottom))
                                < a.dp(32)) {
                            corner = i;
                            break;
                        }
                    if (corner < 0 && !box.contains(x, y)) return false;
                    remember();
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = (x - startX) / bounds.width(), dy = (y - startY) / bounds.height();
                    RectF r = state.crop;
                    r.set(anchor);
                    if (corner == -1)
                        r.offset(
                                limit(dx, -anchor.left, 1 - anchor.right),
                                limit(dy, -anchor.top, 1 - anchor.bottom));
                    else {
                        float minX =
                                Math.min(anchor.width(), Math.min(.18f, a.dp(46) / bounds.width()));
                        float minY =
                                Math.min(
                                        anchor.height(),
                                        Math.min(.18f, a.dp(46) / bounds.height()));
                        if (corner % 2 == 0) r.left = limit(anchor.left + dx, 0, r.right - minX);
                        else r.right = limit(anchor.right + dx, r.left + minX, 1);
                        if (corner < 2) r.top = limit(anchor.top + dy, 0, r.bottom - minY);
                        else r.bottom = limit(anchor.bottom + dy, r.top + minY, 1);
                    }
                    invalidate();
                    break;
            }
            return true;
        }
    }
}
