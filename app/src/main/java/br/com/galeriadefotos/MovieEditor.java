package br.com.galeriadefotos;

import static br.com.galeriadefotos.Ui.*;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.view.*;
import android.widget.*;

import androidx.annotation.OptIn;
import androidx.media3.common.Effect;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.*;

import java.util.*;

@OptIn(markerClass = UnstableApi.class)
final class MovieEditor {
    final MainActivity a;
    final MoviePane pane;
    final Bitmap[] frames = new Bitmap[8];
    final long duration;
    long start, end;
    boolean silent;
    private boolean mirrored;
    private int turns, crop, filter;
    private final int[] adjustments = new int[3];
    private static final String[] RATIOS = {"Original", "1:1", "9:16", "16:9", "4:5", "4:3"};
    private static final float[] ASPECTS = {0, 1, 9f / 16, 16f / 9, 4f / 5, 4f / 3};
    private static final String[] LOOKS = {
        "Original", "Preto e branco", "Quente", "Frio", "Vivo", "Suave"
    };
    private static final String[] LIGHT = {"Brilho", "Contraste", "Saturação"};
    private TrimTrack strip;
    private TextView clock, interval;
    private MovieExport export;
    private volatile boolean disposed;

    MovieEditor(MoviePane pane, long duration) {
        this.pane = pane;
        a = pane.a;
        this.duration = end = duration;
        a.large.execute(
                () ->
                        a.photos.filmstrip(
                                pane.item.uri,
                                duration,
                                (index, b) ->
                                        pane.main.post(
                                                () -> {
                                                    if (!disposed) {
                                                        frames[index] = b;
                                                        if (strip != null) strip.invalidate();
                                                    }
                                                }),
                                () -> disposed));
    }

    void controls(LinearLayout top, LinearLayout bottom) {
        a.pad(top, 6, a.shortScreen() ? 0 : 5);
        if (export != null) {
            export.controls(top, bottom);
            return;
        }
        top.addView(a.button("close", "Fechar edição", WHITE, this::back));
        top.addView(a.title("Editar vídeo", 17, WHITE), a.flex(0, WRAP));
        top.addView(a.button("undo", "Redefinir", WHITE, this::reset));
        top.addView(
                a.pill(
                        "Salvar cópia",
                        BLACK,
                        ICE,
                        () -> {
                            pane.pause();
                            a.writing(this::save);
                        }));
        a.pad(bottom, 8, a.shortScreen() ? 0 : 6);
        LinearLayout row = a.row();
        row.addView(pane.playButton());
        clock = a.label("", 14, WHITE);
        row.addView(clock, a.flex(0, WRAP));
        row.addView(
                a.button("start", "Marcar início aqui", ICE, () -> mark(true, pane.position())));
        row.addView(a.button("end", "Marcar fim aqui", ICE, () -> mark(false, pane.position())));
        row.addView(
                a.button(
                        silent ? "mute" : "sound",
                        silent ? "Manter áudio" : "Remover áudio",
                        silent ? ICE : WHITE,
                        () -> {
                            silent = !silent;
                            pane.volume();
                            pane.owner.controls();
                            a.toast(
                                    silent
                                            ? "A cópia ficará sem áudio."
                                            : "A cópia manterá o áudio.");
                        }));
        interval = a.label("", 13, ICE);
        if (a.shortScreen() && a.screenWidth > a.dp(510)) row.addView(interval, a.flex(0, WRAP));
        bottom.addView(row, a.wh(MATCH, WRAP));
        strip = new TrimTrack(this);
        bottom.addView(strip, a.wh(MATCH, a.dp(a.shortScreen() ? 39 : 57)));
        if (interval.getParent() == null) bottom.addView(interval, a.wh(MATCH, a.dp(32)));
        LinearLayout tools = a.row();
        a.addAction(
                tools,
                "rotate",
                "Girar",
                turns == 0 ? WHITE : ICE,
                () -> {
                    turns = (turns + 1) % 4;
                    changed();
                });
        a.addAction(
                tools,
                "flip",
                "Espelhar",
                mirrored ? ICE : WHITE,
                () -> {
                    mirrored = !mirrored;
                    changed();
                });
        a.addAction(
                tools,
                "crop",
                crop == 0 ? "Formato" : RATIOS[crop],
                crop == 0 ? WHITE : ICE,
                () -> choose(true));
        a.addAction(tools, "palette", "Filtros", filter == 0 ? WHITE : ICE, () -> choose(false));
        a.addAction(tools, "filter", "Ajustar", adjusted() ? ICE : WHITE, this::adjust);
        bottom.addView(tools, a.wh(MATCH, WRAP));
        tick(pane.position());
    }

    private String precise(long ms) {
        return Photos.clock(ms) + "," + (ms % 1000) / 100;
    }

    void tick(long at) {
        if (strip == null || export != null) return;
        strip.position = at;
        strip.invalidate();
        clock.setText(precise(at) + "  /  " + precise(duration));
        interval.setText(
                precise(start) + "   –   " + precise(end) + "     •     " + precise(end - start));
    }

    void mark(boolean left, long at) {
        long min = Math.min(250, duration);
        if (left) start = Math.max(0, Math.min(at, end - min));
        else end = Math.min(duration, Math.max(start + min, at));
        pane.seekTo(left ? start : Math.max(start, end - 1));
        tick(pane.position());
    }

    private boolean adjusted() {
        return adjustments[0] != 0 || adjustments[1] != 0 || adjustments[2] != 0;
    }

    private boolean dirty() {
        return start > 0
                || end < duration
                || silent
                || mirrored
                || turns != 0
                || crop != 0
                || filter != 0
                || adjusted();
    }

    private void reset() {
        start = turns = crop = filter = 0;
        end = duration;
        mirrored = silent = false;
        Arrays.fill(adjustments, 0);
        pane.volume();
        pane.preview(0);
        pane.owner.controls();
    }

    private void choose(boolean format) {
        pane.pause();
        String[] titles = format ? RATIOS : LOOKS;
        int selected = format ? crop : filter;
        Option[] options = new Option[titles.length];
        for (int i = 0; i < titles.length; i++) {
            final int which = i;
            options[i] =
                    a.opt(
                            i == selected ? "checked" : "circle",
                            titles[i],
                            () -> {
                                if (format) crop = which;
                                else filter = which;
                                changed();
                            });
        }
        a.menu(format ? "Recorte central" : "Filtro", options);
    }

    private void adjust() {
        pane.pause();
        LinearLayout content = a.column();
        a.pad(content, 20, 10);
        int[] draft = adjustments.clone();
        for (int i = 0; i < draft.length; i++) {
            final int n = i;
            TextView label = a.title(LIGHT[i] + "   " + draft[i], 15, a.fg);
            content.addView(label, a.wh(MATCH, a.dp(30)));
            SeekBar slider = new SeekBar(a);
            slider.setMax(200);
            slider.setProgress(draft[n] + 100);
            slider.setContentDescription(LIGHT[i]);
            slider.setOnSeekBarChangeListener(
                    new SeekBar.OnSeekBarChangeListener() {
                        @Override
                        public void onStartTrackingTouch(SeekBar v) {}

                        @Override
                        public void onStopTrackingTouch(SeekBar v) {}

                        @Override
                        public void onProgressChanged(SeekBar v, int value, boolean fromUser) {
                            draft[n] = value - 100;
                            label.setText(LIGHT[n] + "   " + draft[n]);
                        }
                    });
            content.addView(slider, a.wh(MATCH, a.dp(40)));
        }
        ScrollView scroll = new ScrollView(a);
        scroll.addView(content);
        new AlertDialog.Builder(
                        a,
                        a.dark
                                ? android.R.style.Theme_Material_Dialog_Alert
                                : android.R.style.Theme_Material_Light_Dialog_Alert)
                .setTitle("Luz e cor")
                .setView(scroll)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(
                        "Aplicar",
                        (d, id) -> {
                            System.arraycopy(draft, 0, adjustments, 0, draft.length);
                            changed();
                        })
                .show();
    }

    // Preview and export share the ordered transformations and the same crop.
    List<Effect> effects() {
        List<Effect> fx = new ArrayList<>();
        if (turns != 0)
            fx.add(
                    new ScaleAndRotateTransformation.Builder()
                            .setRotationDegrees(-90f * turns)
                            .build());
        if (mirrored) fx.add(new ScaleAndRotateTransformation.Builder().setScale(-1f, 1f).build());
        if (crop != 0)
            fx.add(
                    Presentation.createForAspectRatio(
                            ASPECTS[crop], Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP));
        switch (filter) {
            case 1:
                fx.add(RgbFilter.createGrayscaleFilter());
                break;
            case 2:
                fx.add(new RgbAdjustment.Builder().setRedScale(1.22f).setBlueScale(.73f).build());
                break;
            case 3:
                fx.add(new RgbAdjustment.Builder().setRedScale(.77f).setBlueScale(1.28f).build());
                break;
            case 4:
                fx.add(new HslAdjustment.Builder().adjustSaturation(32).build());
                fx.add(new Contrast(.10f));
                break;
            case 5:
                fx.add(new Contrast(-.15f));
                fx.add(new HslAdjustment.Builder().adjustSaturation(-22).build());
                break;
            default:
                break;
        }
        if (adjustments[0] != 0) fx.add(new Brightness(adjustments[0] / 300f));
        if (adjustments[1] != 0) fx.add(new Contrast(adjustments[1] / 125f));
        if (adjustments[2] != 0)
            fx.add(new HslAdjustment.Builder().adjustSaturation(adjustments[2]).build());
        return fx;
    }

    private void changed() {
        pane.preview(Math.max(start, Math.min(end - 1, pane.position())));
        pane.owner.controls();
    }

    private void save() {
        if (disposed || export != null) return;
        if (!dirty()) {
            a.toast("Corte pelas pontas da faixa ou aplique um ajuste.");
            return;
        }
        pane.stopPlayer();
        export = new MovieExport(this);
        pane.owner.controls();
        export.begin();
    }

    void finished(boolean success, String reason) {
        if (disposed) return;
        export = null;
        pane.setKeepScreenOn(false);
        if (success) {
            pane.finishEdit(start);
            a.movieSaved();
        } else {
            pane.preview(start);
            pane.owner.controls();
            if (reason != null) a.toast(reason);
        }
    }

    void back() {
        if (export != null) {
            export.confirmCancel();
            return;
        }
        long at = pane.position();
        pane.pause();
        if (!dirty()) {
            pane.finishEdit(at);
            return;
        }
        a.menu(
                "Descartar alterações?",
                a.opt("edit", "Continuar editando", () -> {}),
                a.opt("trash", "Descartar alterações", () -> pane.finishEdit(at)));
    }

    void dispose() {
        disposed = true;
        if (export != null) export.dispose();
    }
}
