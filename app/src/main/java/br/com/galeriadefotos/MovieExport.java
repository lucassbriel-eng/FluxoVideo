package br.com.galeriadefotos;

import static br.com.galeriadefotos.Ui.*;

import android.view.*;
import android.widget.*;

import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.*;

import java.io.File;
import java.util.Collections;
import java.util.UUID;

/** Publish only a completed MP4. Cancellation leaves the input and the draft intact. */
@OptIn(markerClass = UnstableApi.class)
final class MovieExport {
    private final MovieEditor editor;
    private final MoviePane pane;
    private final MainActivity a;
    private final File file;
    private final ProgressHolder progress = new ProgressHolder();
    private final Runnable timer = this::update;
    private ProgressBar bar;
    private TextView label;
    private Transformer transformer;
    private boolean copying, closed;

    MovieExport(MovieEditor editor) {
        this.editor = editor;
        pane = editor.pane;
        a = editor.a;
        file = new File(a.getCacheDir(), "galeria-" + UUID.randomUUID() + ".mp4");
    }

    void controls(LinearLayout top, LinearLayout bottom) {
        top.addView(a.title("Salvando cópia", 18, WHITE), a.flex(0, a.dp(48)));
        if (!copying) top.addView(a.pill("Cancelar", WHITE, STAGE, this::confirmCancel));
        bottom.removeAllViews();
        a.pad(bottom, 20, 22);
        label = a.label(copying ? "Finalizando…" : "Preparando vídeo…", 15, ICE);
        bottom.addView(label, a.wh(MATCH, a.dp(42)));
        bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setIndeterminate(true);
        bottom.addView(bar, a.wh(MATCH, WRAP));
        bottom.addView(
                a.label("Mantenha a galeria aberta até concluir.", 13, DIM), a.wh(MATCH, a.dp(44)));
    }

    void begin() {
        pane.setKeepScreenOn(true);
        try {
            MediaItem.ClippingConfiguration.Builder clip =
                    new MediaItem.ClippingConfiguration.Builder().setStartPositionMs(editor.start);
            if (editor.end < editor.duration) clip.setEndPositionMs(editor.end);
            MediaItem source =
                    new MediaItem.Builder()
                            .setUri(pane.item.uri)
                            .setClippingConfiguration(clip.build())
                            .build();
            EditedMediaItem item =
                    new EditedMediaItem.Builder(source)
                            .setRemoveAudio(editor.silent)
                            .setEffects(new Effects(Collections.emptyList(), editor.effects()))
                            .build();
            transformer =
                    new Transformer.Builder(a)
                            .setVideoMimeType(MimeTypes.VIDEO_H264)
                            .setAudioMimeType(MimeTypes.AUDIO_AAC)
                            .addListener(
                                    new Transformer.Listener() {
                                        @Override
                                        public void onCompleted(
                                                Composition composition, ExportResult result) {
                                            if (closed) return;
                                            transformer = null;
                                            pane.main.removeCallbacks(timer);
                                            copying = true;
                                            pane.owner.controls();
                                            a.io.execute(
                                                    () -> {
                                                        String error = null;
                                                        try {
                                                            a.photos.saveMovie(file);
                                                        } catch (Exception e) {
                                                            error =
                                                                    "Falha ao salvar. Verifique o"
                                                                            + " espaço disponível.";
                                                        } finally {
                                                            file.delete();
                                                        }
                                                        String message = error;
                                                        pane.main.post(
                                                                () -> {
                                                                    if (closed) return;
                                                                    closed = true;
                                                                    editor.finished(
                                                                            message == null,
                                                                            message);
                                                                });
                                                    });
                                        }

                                        @Override
                                        public void onError(
                                                Composition composition,
                                                ExportResult result,
                                                ExportException ex) {
                                            if (closed) return;
                                            transformer = null;
                                            fail(ex);
                                        }
                                    })
                            .build();
            transformer.start(item, file.getAbsolutePath());
            update();
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    private void update() {
        if (closed || transformer == null) return;
        if (transformer.getProgress(progress) == Transformer.PROGRESS_STATE_AVAILABLE) {
            bar.setIndeterminate(false);
            bar.setProgress(progress.progress);
            label.setText("Exportando vídeo   " + progress.progress + "%");
        }
        pane.main.postDelayed(timer, 420);
    }

    private void fail(Exception ex) {
        android.util.Log.w("Galeria", "Falha ao exportar MP4", ex);
        dispose();
        editor.finished(
                false, "Erro ao exportar. Confira o espaço disponível e o formato do vídeo.");
    }

    void confirmCancel() {
        if (copying) {
            a.toast("Finalizando a cópia…");
            return;
        }
        a.menu(
                "Cancelar exportação?",
                a.opt("play", "Continuar salvando", () -> {}),
                a.opt(
                        "close",
                        "Cancelar e voltar à edição",
                        () -> {
                            if (closed || copying) return;
                            dispose();
                            editor.finished(false, null);
                        }));
    }

    void dispose() {
        if (closed) return;
        closed = true;
        pane.main.removeCallbacks(timer);
        if (transformer != null) transformer.cancel();
        if (!copying) file.delete();
        pane.setKeepScreenOn(false);
    }
}
