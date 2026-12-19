package br.com.galeriadefotos;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.RecoverableSecurityException;
import android.content.DialogInterface;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import br.com.galeriadefotos.Photos.Photo;

import java.util.*;

/** A single confirmation freezes the selection. Each Android prompt covers one exact batch. */
final class MediaDeletion {
    private static final int DELETE = 7, LEGACY_CONSENT = 8;
    private static final int BATCH_SIZE = 500;
    private final MainActivity a;
    private final Set<String> deleted = new HashSet<>();
    private List<Photo> targets;
    private List<Photo> pending;
    private int offset;
    private boolean fromBin;
    private volatile boolean stopped;
    private AlertDialog progress;

    MediaDeletion(MainActivity a) {
        this.a = a;
    }

    boolean active() {
        return targets != null;
    }

    void ask(List<Photo> items, boolean emptyBin) {
        if (active() || items.isEmpty() || (emptyBin && !a.inBin())) return;
        Map<String, Photo> unique = new LinkedHashMap<>();
        int readOnly = 0;
        for (Photo p : items) {
            if (p.system()) unique.put(p.id, p);
            else readOnly++;
        }
        if (unique.isEmpty()) {
            a.note(
                    "Arquivo somente para leitura",
                    "O seletor permitiu apenas a leitura. Abra o arquivo pela galeria do"
                            + " aparelho para excluí-lo.");
            return;
        }
        List<Photo> snapshot = new ArrayList<>(unique.values());
        boolean trash = a.inBin();
        int n = snapshot.size();
        String subject = n == 1 ? "O arquivo “" + snapshot.get(0).name + "”" : "Os " + Ui.count(n);
        String message =
                subject
                        + (n == 1 ? " será excluído" : " serão excluídos")
                        + " permanentemente do aparelho"
                        + (trash ? "." : ", sem passar pela lixeira.")
                        + " Não é possível desfazer.";
        if (emptyBin)
            message +=
                    "\n\n"
                            + "Isso inclui todas as fotos e vídeos desta lixeira que o app pode"
                            + " acessar.";
        if (readOnly > 0)
            message +=
                    "\n\n"
                            + Ui.count(readOnly)
                            + (readOnly == 1
                                    ? " somente para leitura ficará de fora."
                                    : " somente para leitura ficarão de fora.");
        if (Build.VERSION.SDK_INT >= 30 && n > BATCH_SIZE)
            message +=
                    "\n\nO Android pedirá confirmação em "
                            + ((n - 1) / BATCH_SIZE + 1)
                            + " etapas. Cancelar uma etapa não recupera arquivos já excluídos.";
        AlertDialog dialog =
                a.dialog(emptyBin ? "Esvaziar lixeira?" : "Excluir permanentemente?")
                        .setMessage(message)
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton(
                                emptyBin ? "Esvaziar" : "Excluir",
                                (d, b) -> a.writing(() -> begin(snapshot, trash)))
                        .show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setTextColor(a.danger);
    }

    private void begin(List<Photo> snapshot, boolean trash) {
        if (active() || a.isDestroyed() || a.inBin() != trash) return;
        targets = snapshot;
        fromBin = trash;
        stopped = false;
        offset = 0;
        deleted.clear();
        next();
    }

    private void next() {
        if (stopped || offset == targets.size()) {
            finish(null);
            return;
        }
        int end = Math.min(offset + BATCH_SIZE, targets.size());
        List<Photo> part = targets.subList(offset, end);
        offset = end;
        showProgress("Conferindo arquivos…");
        a.io.execute(
                () -> {
                    try {
                        // Recheck trash membership in case another app has restored or moved an
                        // item.
                        Set<String> same = a.photos.checkItems(part, fromBin);
                        List<Photo> eligible = new ArrayList<>();
                        for (Photo p : part) if (same.contains(p.id)) eligible.add(p);
                        post(
                                () -> {
                                    if (stopped || eligible.isEmpty()) {
                                        next();
                                        return;
                                    }
                                    pending = eligible;
                                    if (Build.VERSION.SDK_INT >= 30) requestBatch();
                                    else legacy(false);
                                });
                    } catch (RuntimeException ex) {
                        post(() -> finish("Não foi possível conferir os arquivos."));
                    }
                });
    }

    @android.annotation.TargetApi(30)
    private void requestBatch() {
        ArrayList<Uri> uris = new ArrayList<>(pending.size());
        for (Photo p : pending) uris.add(p.uri);
        try {
            PendingIntent request = MediaStore.createDeleteRequest(a.getContentResolver(), uris);
            launch(request, DELETE);
        } catch (Exception e) {
            finish("O Android não permitiu a exclusão.");
        }
    }

    private void launch(PendingIntent request, int code)
            throws android.content.IntentSender.SendIntentException {
        hideProgress();
        a.startIntentSenderForResult(request.getIntentSender(), code, null, 0, 0, 0);
    }

    boolean onResult(int code, boolean granted) {
        if (code != DELETE && code != LEGACY_CONSENT) return false;
        // A recreated activity has no prior selection. Never infer or repeat a deletion.
        if (!active() || pending == null) return true;
        if (!granted) {
            stopped = true;
            finish(null);
        } else if (code == DELETE) {
            // MediaStore already performed the deletion. Check the result without deleting again.
            List<Photo> approved = pending;
            pending = null;
            showProgress("Verificando a exclusão…");
            a.io.execute(
                    () -> {
                        try {
                            Set<String> stillThere = a.photos.checkItems(approved, null);
                            post(
                                    () -> {
                                        for (Photo p : approved)
                                            if (!stillThere.contains(p.id)) deleted.add(p.id);
                                        next();
                                    });
                        } catch (RuntimeException ex) {
                            post(
                                    () ->
                                            finish(
                                                    "Não foi possível verificar o resultado."
                                                            + " Confira a galeria."));
                        }
                    });
        } else legacy(true);
        return true;
    }

    // Android 8–10 only. Android 10 may require a separate write grant for each original URI.
    private void legacy(boolean retry) {
        showProgress("Excluindo arquivos…");
        List<Photo> part = pending;
        a.io.execute(
                () -> {
                    Set<String> removed = new HashSet<>();
                    for (int i = 0; i < part.size() && !stopped; i++) {
                        Photo p = part.get(i);
                        try {
                            if (a.getContentResolver().delete(p.uri, null, null) > 0)
                                removed.add(p.id);
                        } catch (SecurityException ex) {
                            if (Build.VERSION.SDK_INT == 29
                                    && !(retry && i == 0)
                                    && ex instanceof RecoverableSecurityException) {
                                PendingIntent grant =
                                        ((RecoverableSecurityException) ex)
                                                .getUserAction()
                                                .getActionIntent();
                                List<Photo> remaining = part.subList(i, part.size());
                                post(
                                        () -> {
                                            deleted.addAll(removed);
                                            if (stopped) {
                                                finish(null);
                                                return;
                                            }
                                            pending = remaining;
                                            try {
                                                launch(grant, LEGACY_CONSENT);
                                            } catch (Exception error) {
                                                finish("Não foi possível pedir acesso ao arquivo.");
                                            }
                                        });
                                return;
                            }
                        } catch (RuntimeException ex) {
                            // Keep this entry out of the success count and continue with the other
                            // files.
                        }
                    }
                    post(
                            () -> {
                                deleted.addAll(removed);
                                pending = null;
                                next();
                            });
                });
    }

    private void post(Runnable callback) {
        a.runOnUiThread(
                () -> {
                    if (active() && !a.isDestroyed()) callback.run();
                });
    }

    private void showProgress(String label) {
        if (progress == null) {
            progress =
                    a.dialog("Exclusão permanente")
                            .setMessage(label)
                            .setCancelable(false)
                            .setNegativeButton("Parar", null)
                            .show();
            progress.getButton(DialogInterface.BUTTON_NEGATIVE)
                    .setOnClickListener(
                            v -> {
                                stopped = true;
                                v.setEnabled(false);
                                progress.setMessage("Interrompendo…");
                            });
        } else progress.setMessage(label);
    }

    private void hideProgress() {
        if (progress != null) progress.dismiss();
        progress = null;
    }

    private void finish(String error) {
        int n = deleted.size(), total = targets.size();
        String message;
        if (error != null)
            message = (n > 0 ? "O Android confirmou " + Ui.count(n) + ". " : "") + error;
        else if (stopped && n == 0) message = "Exclusão cancelada.";
        else if (n == total)
            message =
                    n == 1
                            ? "Item excluído permanentemente."
                            : n + " itens excluídos permanentemente.";
        else
            message =
                    (stopped ? "Exclusão interrompida. " : "")
                            + n
                            + " de "
                            + Ui.count(total)
                            + " excluídos. Confira os itens restantes.";
        close();
        a.deletionFinished(deleted, message);
        deleted.clear();
    }

    void close() {
        stopped = true;
        hideProgress();
        targets = null;
        pending = null;
    }
}
