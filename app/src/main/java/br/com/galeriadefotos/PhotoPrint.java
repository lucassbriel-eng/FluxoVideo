package br.com.galeriadefotos;

import android.content.Context;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.os.*;
import android.print.*;
import android.print.pdf.PrintedPdfDocument;

import br.com.galeriadefotos.Photos.Photo;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** One photo or video frame per page. Fit the printable rectangle without cropping. */
final class PhotoPrint extends PrintDocumentAdapter {
    private final Context context;
    private final List<Photo> sources;
    private final Bitmap current;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private PrintAttributes paper;

    PhotoPrint(Context context, List<Photo> sources, Bitmap current) {
        this.current = current;
        this.context = context.getApplicationContext();
        this.sources = new ArrayList<>(sources);
    }

    @Override
    public void onLayout(
            PrintAttributes old,
            PrintAttributes next,
            CancellationSignal cancel,
            LayoutResultCallback callback,
            Bundle extras) {
        if (cancel.isCanceled()) {
            callback.onLayoutCancelled();
            return;
        }
        paper = next;
        PrintDocumentInfo doc =
                new PrintDocumentInfo.Builder("Galeria de Fotos.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                        .setPageCount(sources.size())
                        .build();
        callback.onLayoutFinished(doc, !next.equals(old));
    }

    @Override
    public void onWrite(
            PageRange[] pages,
            ParcelFileDescriptor dest,
            CancellationSignal cancel,
            WriteResultCallback callback) {
        PrintAttributes format = paper;
        executor.execute(
                () -> {
                    ArrayList<PageRange> sent = new ArrayList<>();
                    PrintedPdfDocument pdf = new PrintedPdfDocument(context, format);
                    try (OutputStream output =
                            new ParcelFileDescriptor.AutoCloseOutputStream(dest)) {
                        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                        if (format.getColorMode() == PrintAttributes.COLOR_MODE_MONOCHROME) {
                            ColorMatrix grey = new ColorMatrix();
                            grey.setSaturation(0);
                            paint.setColorFilter(new ColorMatrixColorFilter(grey));
                        }
                        for (int i = 0; i < sources.size(); i++) {
                            if (cancel.isCanceled()) {
                                main.post(callback::onWriteCancelled);
                                return;
                            }
                            boolean include = false;
                            for (PageRange range : pages)
                                if (i >= range.getStart() && i <= range.getEnd()) include = true;
                            if (!include) continue;
                            Bitmap bmp =
                                    current != null
                                            ? current
                                            : sources.get(i).video()
                                                    ? Photos.videoFrame(
                                                            context.getContentResolver(),
                                                            sources.get(i).uri,
                                                            0,
                                                            2800)
                                                    : Photos.decode(
                                                            context.getContentResolver(),
                                                            sources.get(i).uri,
                                                            2800);
                            PdfDocument.Page page = pdf.startPage(i);
                            try {
                                Rect rect = page.getInfo().getContentRect();
                                RectF bounds = new RectF(0, 0, rect.width(), rect.height());
                                Matrix m = new Matrix();
                                m.setRectToRect(
                                        new RectF(0, 0, bmp.getWidth(), bmp.getHeight()),
                                        bounds,
                                        Matrix.ScaleToFit.CENTER);
                                page.getCanvas().drawBitmap(bmp, m, paint);
                            } finally {
                                pdf.finishPage(page);
                                if (bmp != current) bmp.recycle();
                            }
                            sent.add(new PageRange(i, i));
                        }
                        if (cancel.isCanceled()) {
                            main.post(callback::onWriteCancelled);
                            return;
                        }
                        pdf.writeTo(output);
                    } catch (Exception | OutOfMemoryError e) {
                        main.post(
                                () ->
                                        callback.onWriteFailed(
                                                "Não foi possível imprimir. Tente menos itens de"
                                                        + " cada vez."));
                        return;
                    } finally {
                        pdf.close();
                    }
                    main.post(() -> callback.onWriteFinished(sent.toArray(new PageRange[0])));
                });
    }

    @Override
    public void onFinish() {
        executor.shutdown();
    }
}
