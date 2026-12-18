package br.com.lume;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.provider.MediaStore.Images.Media;
import android.util.*;
import android.widget.ImageView;

import java.io.*;
import java.text.Normalizer;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

/** All full-size decodes and MediaStore queries happen on a worker. */
final class Photos {
    static final Locale BR = new Locale("pt", "BR");
    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d 'de' MMMM", BR);
    static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", BR);
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", BR);
    static final DateTimeFormatter NUM = DateTimeFormatter.ofPattern("dd/MM/yyyy", BR);
    static final Uri LIB = Media.EXTERNAL_CONTENT_URI;

    static class Photo {
        final Uri uri;
        final String id, name, folder, bucket, mime;
        final int width, height;
        final long bytes, timestamp, modified;
        final LocalDateTime when;
        final boolean picked;
        String terms, dayLabel;

        Photo(
                Uri uri,
                String name,
                String folder,
                String bucket,
                String mime,
                int w,
                int h,
                long size,
                long time,
                long modified,
                boolean picked) {
            this.uri = uri;
            id = uri.toString();
            this.name = name == null ? "Foto" : name;
            this.folder = folder == null ? "Outras fotos" : folder;
            this.bucket = bucket == null ? this.folder : bucket;
            this.mime = mime == null ? "image/*" : mime;
            width = w;
            height = h;
            bytes = size;
            timestamp = time;
            this.modified = modified;
            this.picked = picked;
            when =
                    Instant.ofEpochMilli(Math.max(0, time))
                            .atZone(ZoneId.systemDefault())
                            .toLocalDateTime();
        }

        String search() {
            if (terms == null)
                terms =
                        plain(
                                name
                                        + " "
                                        + folder
                                        + " "
                                        + when.format(FULL)
                                        + " "
                                        + when.format(NUM)
                                        + " "
                                        + mime
                                        + " "
                                        + day());
            return terms;
        }

        boolean system() {
            return "media".equals(uri.getAuthority()) && !picked;
        }

        String day() {
            if (dayLabel != null) return dayLabel;
            if (timestamp <= 0) return "Sem data";
            LocalDate today = LocalDate.now(), date = when.toLocalDate();
            if (date.equals(today)) dayLabel = "Hoje";
            else if (date.equals(today.minusDays(1))) dayLabel = "Ontem";
            else dayLabel = date.format(date.getYear() == today.getYear() ? DAY : FULL);
            return dayLabel;
        }
    }

    static String plain(String s) {
        return Normalizer.normalize(s.toLowerCase(BR), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
    }

    final ContentResolver cr;
    private final ExecutorService loaders = Executors.newFixedThreadPool(3);
    private final LruCache<String, Bitmap> cache =
            new LruCache<String, Bitmap>(
                    (int) Math.min(48L << 20, Runtime.getRuntime().maxMemory() / 6)) {
                @Override
                protected int sizeOf(String key, Bitmap b) {
                    return b.getAllocationByteCount();
                }
            };

    Photos(Context c) {
        cr = c.getApplicationContext().getContentResolver();
    }

    void stop() {
        loaders.shutdownNow();
        cache.evictAll();
    }

    void clear() {
        cache.evictAll();
    }

    private static String[] projection() {
        return new String[] {
            Media._ID,
            Media.DISPLAY_NAME,
            Media.BUCKET_DISPLAY_NAME,
            Media.BUCKET_ID,
            Media.MIME_TYPE,
            Media.WIDTH,
            Media.HEIGHT,
            Media.SIZE,
            Media.DATE_TAKEN,
            Media.DATE_ADDED,
            Media.DATE_MODIFIED
        };
    }

    List<Photo> load(boolean trash) {
        LinkedHashMap<String, Photo> photos = new LinkedHashMap<>();
        Bundle args = new Bundle();
        if (Build.VERSION.SDK_INT >= 30)
            args.putInt(
                    MediaStore.QUERY_ARG_MATCH_TRASHED,
                    trash ? MediaStore.MATCH_ONLY : MediaStore.MATCH_EXCLUDE);
        if (Build.VERSION.SDK_INT >= 29)
            args.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, Media.IS_PENDING + "=0");
        try (Cursor c = cr.query(LIB, projection(), args, null)) {
            if (c != null)
                while (c.moveToNext()) {
                    Uri uri = ContentUris.withAppendedId(LIB, c.getLong(0));
                    long when = c.getLong(8);
                    if (when <= 0) when = c.getLong(9) * 1000;
                    if (c.getLong(7) == 0) continue;
                    Photo item =
                            new Photo(
                                    uri,
                                    c.getString(1),
                                    c.getString(2),
                                    c.getString(3),
                                    c.getString(4),
                                    c.getInt(5),
                                    c.getInt(6),
                                    c.getLong(7),
                                    when,
                                    c.getLong(10),
                                    false);
                    photos.put(item.id, item);
                }
        } catch (SecurityException denied) {
            /* The document picker works without library access. */
        }
        if (!trash)
            for (UriPermission grant : cr.getPersistedUriPermissions()) {
                if (!grant.isReadPermission()) continue;
                Uri uri = grant.getUri();
                try {
                    if ("com.android.providers.media.documents".equals(uri.getAuthority())) {
                        String doc = DocumentsContract.getDocumentId(uri);
                        if (doc.startsWith("image:")
                                && photos.containsKey(LIB + "/" + doc.substring(6))) continue;
                    }
                    Photo picked = readPicked(uri);
                    if (picked != null) photos.put(picked.id, picked);
                } catch (Exception unavailable) {
                    /* A removable disk may be missing. */
                }
            }
        return new ArrayList<>(photos.values());
    }

    Photo readPicked(Uri uri) {
        String mime = cr.getType(uri);
        if (mime == null || !mime.startsWith("image/")) return null;
        try (Cursor c = cr.query(uri, null, null, null, null)) {
            if (c == null || !c.moveToFirst()) return null;
            int title = c.getColumnIndex(OpenableColumns.DISPLAY_NAME),
                    size = c.getColumnIndex(OpenableColumns.SIZE);
            int date = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
            long time = date < 0 ? 0 : c.getLong(date);
            return new Photo(
                    uri,
                    title < 0 ? "Foto" : c.getString(title),
                    "Selecionadas",
                    "picker",
                    mime,
                    0,
                    0,
                    size < 0 ? 0 : c.getLong(size),
                    time,
                    time,
                    true);
        }
    }

    void thumbnail(ImageView view, Photo item, int target) {
        int size = target < 280 ? 280 : target < 500 ? 500 : 768;
        String key = item.id + "#" + item.modified + "@" + size;
        view.setTag(key);
        Bitmap found = cache.get(key);
        view.setImageBitmap(found);
        if (found != null || loaders.isShutdown()) return;
        java.util.concurrent.atomic.AtomicBoolean cancel =
                new java.util.concurrent.atomic.AtomicBoolean();
        ViewCancel watcher = new ViewCancel(cancel);
        view.addOnAttachStateChangeListener(watcher);
        loaders.execute(
                () -> {
                    if (cancel.get()) return;
                    Bitmap image;
                    try {
                        if (Build.VERSION.SDK_INT >= 29 && item.system())
                            image = cr.loadThumbnail(item.uri, new Size(size, size), null);
                        else image = decode(cr, item.uri, size);
                    } catch (Exception | OutOfMemoryError ex) {
                        try {
                            image = decode(cr, item.uri, size);
                        } catch (Exception | OutOfMemoryError error) {
                            image = null;
                        }
                    }
                    Bitmap ready = image;
                    if (ready != null) cache.put(key, ready);
                    if (!cancel.get())
                        view.post(
                                () -> {
                                    view.removeOnAttachStateChangeListener(watcher);
                                    if (key.equals(view.getTag())) {
                                        if (ready != null) view.setImageBitmap(ready);
                                        else
                                            view.setImageResource(
                                                    android.R.drawable.ic_menu_report_image);
                                    }
                                });
                });
    }

    static final class ViewCancel implements android.view.View.OnAttachStateChangeListener {
        final java.util.concurrent.atomic.AtomicBoolean flag;

        ViewCancel(java.util.concurrent.atomic.AtomicBoolean flag) {
            this.flag = flag;
        }

        public void onViewAttachedToWindow(android.view.View v) {}

        public void onViewDetachedFromWindow(android.view.View v) {
            flag.set(true);
            v.removeOnAttachStateChangeListener(this);
        }
    }

    static Bitmap decode(ContentResolver cr, Uri uri, int max) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.Source source = ImageDecoder.createSource(cr, uri);
            return ImageDecoder.decodeBitmap(
                    source,
                    (decoder, info, src) -> {
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                        double k = Math.min(1.0, max / (double) Math.max(w, h));
                        if (k < 1)
                            decoder.setTargetSize(
                                    Math.max(1, (int) (w * k)), Math.max(1, (int) (h * k)));
                    });
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        try (InputStream input = cr.openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, opts);
        }
        int sample = 1;
        while (Math.max(opts.outWidth, opts.outHeight) / sample > max) sample *= 2;
        opts.inJustDecodeBounds = false;
        opts.inSampleSize = sample;
        Bitmap b;
        try (InputStream input = cr.openInputStream(uri)) {
            b = BitmapFactory.decodeStream(input, null, opts);
        }
        if (b == null) throw new IOException("Formato sem suporte");
        int orientation = 1;
        try (InputStream input = cr.openInputStream(uri)) {
            orientation =
                    new ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
        } catch (Exception ignored) {
        }
        Matrix m = new Matrix();
        switch (orientation) {
            case 2:
                m.setScale(-1, 1);
                break;
            case 3:
                m.setRotate(180);
                break;
            case 4:
                m.setScale(1, -1);
                break;
            case 5:
                m.setRotate(90);
                m.postScale(-1, 1);
                break;
            case 6:
                m.setRotate(90);
                break;
            case 7:
                m.setRotate(270);
                m.postScale(-1, 1);
                break;
            case 8:
                m.setRotate(270);
                break;
            default:
                return b;
        }
        return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
    }

    Uri create(String prefix, boolean png) throws IOException {
        String name = prefix + "_" + System.currentTimeMillis() + (png ? ".png" : ".jpg");
        ContentValues v = new ContentValues();
        v.put(Media.DISPLAY_NAME, name);
        v.put(Media.MIME_TYPE, png ? "image/png" : "image/jpeg");
        v.put(Media.DATE_TAKEN, System.currentTimeMillis());
        if (Build.VERSION.SDK_INT >= 29) {
            v.put(Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Lume");
            v.put(Media.IS_PENDING, 1);
        } else {
            File dir =
                    new File(
                            Environment.getExternalStoragePublicDirectory(
                                    Environment.DIRECTORY_PICTURES),
                            "Lume");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Pasta indisponível");
            v.put(Media.DATA, new File(dir, name).getAbsolutePath());
        }
        Uri uri = cr.insert(LIB, v);
        if (uri == null) throw new IOException("Falha ao criar imagem");
        return uri;
    }

    void publish(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(Media.IS_PENDING, 0);
            if (cr.update(uri, v, null, null) != 1) throw new IOException("Imagem indisponível");
        }
    }

    void discard(Uri uri) {
        if (uri != null)
            try {
                cr.delete(uri, null, null);
            } catch (Exception ignored) {
            }
    }

    Uri save(Bitmap image, String prefix, boolean png) throws IOException {
        Uri uri = create(prefix, png);
        boolean ok = false;
        try {
            try (OutputStream out = cr.openOutputStream(uri, "w")) {
                if (out == null
                        || !image.compress(
                                png ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG,
                                96,
                                out)) throw new IOException("Falha ao gravar");
            }
            publish(uri);
            ok = true;
            return uri;
        } finally {
            if (!ok) discard(uri);
        }
    }
}
