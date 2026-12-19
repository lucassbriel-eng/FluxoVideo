package br.com.galeriadefotos;

import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.graphics.*;
import android.media.ExifInterface;
import android.media.MediaMetadataRetriever;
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

    static final Uri VIDEOS = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;

    static String clock(long ms) {
        long seconds = Math.max(0, ms) / 1000;
        if (seconds >= 3600)
            return String.format(
                    BR, "%d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
        return String.format(BR, "%d:%02d", seconds / 60, seconds % 60);
    }

    static class Photo {
        final Uri uri;
        final String id, name, folder, bucket, mime;
        final int width, height;
        final long bytes, timestamp, modified;
        final LocalDateTime when;
        final boolean picked;
        final long duration;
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
                boolean picked,
                long duration) {
            this.duration = duration;
            this.uri = uri;
            id = uri.toString();
            this.name = name == null ? "Mídia" : name;
            this.folder = folder == null ? "Outros" : folder;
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

        boolean video() {
            return mime.startsWith("video/");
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
                                        + day()
                                        + (video() ? " vídeo filme" : " foto imagem"));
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

    private static String[] projection(boolean video) {
        String[] cols =
                new String[] {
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
        if (!video) return cols;
        String[] all = Arrays.copyOf(cols, cols.length + 1);
        all[cols.length] = MediaStore.Video.Media.DURATION;
        return all;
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
        for (Uri store : new Uri[] {LIB, VIDEOS}) {
            boolean movie = store.equals(VIDEOS);
            try (Cursor c = cr.query(store, projection(movie), args, null)) {
                if (c != null)
                    while (c.moveToNext()) {
                        Uri uri = ContentUris.withAppendedId(store, c.getLong(0));
                        long when = c.getLong(8);
                        if (when <= 0) when = c.getLong(9) * 1000;
                        if (c.getLong(7) == 0) continue;
                        Photo item =
                                new Photo(
                                        uri,
                                        c.getString(1),
                                        c.getString(2),
                                        c.getString(3),
                                        c.isNull(4)
                                                ? (movie ? "video/*" : "image/*")
                                                : c.getString(4),
                                        c.getInt(5),
                                        c.getInt(6),
                                        c.getLong(7),
                                        when,
                                        c.getLong(10),
                                        false,
                                        movie ? c.getLong(11) : 0);
                        photos.put(item.id, item);
                    }
            } catch (SecurityException | IllegalArgumentException denied) {
                // The two collections have independent permissions on Android 13+.
            }
        }
        if (!trash)
            for (UriPermission grant : cr.getPersistedUriPermissions()) {
                if (!grant.isReadPermission()) continue;
                Uri uri = grant.getUri();
                try {
                    if ("com.android.providers.media.documents".equals(uri.getAuthority())) {
                        String doc = DocumentsContract.getDocumentId(uri);
                        if (doc.startsWith("video:")
                                && photos.containsKey(VIDEOS + "/" + doc.substring(6))) continue;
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

    /** A null state checks presence in either collection state after a system delete. */
    Set<String> checkItems(List<Photo> batch, Boolean expectedTrash) {
        Set<String> found = new HashSet<>();
        for (Uri store : new Uri[] {LIB, VIDEOS}) {
            Map<Long, Photo> rows = new HashMap<>();
            for (Photo p : batch) {
                if (!p.system() || p.video() != store.equals(VIDEOS)) continue;
                long id = ContentUris.parseId(p.uri);
                if (!ContentUris.withAppendedId(store, id).equals(p.uri))
                    throw new IllegalArgumentException("URI de mídia inválida");
                rows.put(id, p);
            }
            if (rows.isEmpty()) continue;
            boolean modern = Build.VERSION.SDK_INT >= 30;
            String[] columns =
                    modern
                            ? new String[] {
                                Media._ID, Media.SIZE, Media.DATE_MODIFIED, Media.IS_TRASHED
                            }
                            : new String[] {Media._ID, Media.SIZE, Media.DATE_MODIFIED};
            Bundle query = new Bundle();
            if (modern) query.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE);
            String selection =
                    Media._ID + " IN (" + android.text.TextUtils.join(",", rows.keySet()) + ")";
            if (Build.VERSION.SDK_INT >= 29 && expectedTrash != null)
                selection += " AND " + Media.IS_PENDING + "=0";
            query.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection);
            try (Cursor c = cr.query(store, columns, query, null)) {
                if (c == null) throw new IllegalStateException("Falha na consulta de mídia");
                while (c.moveToNext()) {
                    Photo p = rows.get(c.getLong(0));
                    if (p == null) continue;
                    if (expectedTrash == null
                            || ((modern && c.getInt(3) != 0) == expectedTrash
                                    && p.bytes == c.getLong(1)
                                    && p.modified == c.getLong(2))) found.add(p.id);
                }
            }
        }
        return found;
    }

    Photo readPicked(Uri uri) {
        String mime = cr.getType(uri);
        if (mime == null || !(mime.startsWith("image/") || mime.startsWith("video/"))) return null;
        long duration = 0;
        if (mime.startsWith("video/")) {
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                source(cr, r, uri);
                duration =
                        Long.parseLong(
                                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            } catch (Exception ignored) {
            } finally {
                release(r);
            }
        }
        try (Cursor c = cr.query(uri, null, null, null, null)) {
            if (c == null || !c.moveToFirst()) return null;
            int title = c.getColumnIndex(OpenableColumns.DISPLAY_NAME),
                    size = c.getColumnIndex(OpenableColumns.SIZE);
            int date = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
            long time = date < 0 ? 0 : c.getLong(date);
            return new Photo(
                    uri,
                    title < 0 ? "Mídia" : c.getString(title),
                    "Selecionadas",
                    "picker",
                    mime,
                    0,
                    0,
                    size < 0 ? 0 : c.getLong(size),
                    time,
                    time,
                    true,
                    duration);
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
                        else
                            image =
                                    item.video()
                                            ? videoFrame(cr, item.uri, 0, size)
                                            : decode(cr, item.uri, size);
                    } catch (Exception | OutOfMemoryError ex) {
                        try {
                            image =
                                    item.video()
                                            ? videoFrame(cr, item.uri, 0, size)
                                            : decode(cr, item.uri, size);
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

    private static void source(ContentResolver cr, MediaMetadataRetriever r, Uri uri)
            throws IOException {
        try (AssetFileDescriptor fd = cr.openAssetFileDescriptor(uri, "r")) {
            if (fd == null) throw new FileNotFoundException();
            if (fd.getDeclaredLength() >= 0)
                r.setDataSource(
                        fd.getFileDescriptor(), fd.getStartOffset(), fd.getDeclaredLength());
            else r.setDataSource(fd.getFileDescriptor());
        }
    }

    private static void release(MediaMetadataRetriever r) {
        try {
            r.release();
        } catch (Exception ignored) {
        }
    }

    static Bitmap videoFrame(ContentResolver cr, Uri uri, long ms, int max) throws IOException {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            source(cr, r, uri);
            return still(r, ms, max);
        } finally {
            release(r);
        }
    }

    static Bitmap still(MediaMetadataRetriever r, long ms, int max) throws IOException {
        Bitmap frame;
        if (Build.VERSION.SDK_INT >= 27) {
            frame =
                    r.getScaledFrameAtTime(
                            Math.max(0, ms) * 1000L,
                            MediaMetadataRetriever.OPTION_CLOSEST,
                            max,
                            max);
        } else {
            frame =
                    r.getFrameAtTime(
                            Math.max(0, ms) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST);
            if (frame != null && Math.max(frame.getWidth(), frame.getHeight()) > max) {
                float f = (float) max / Math.max(frame.getWidth(), frame.getHeight());
                Bitmap small =
                        Bitmap.createScaledBitmap(
                                frame,
                                Math.max(1, Math.round(frame.getWidth() * f)),
                                Math.max(1, Math.round(frame.getHeight() * f)),
                                true);
                if (frame != small) frame.recycle();
                frame = small;
            }
        }
        if (frame == null) throw new IOException("Quadro indisponível");
        return frame;
    }

    void filmstrip(
            Uri uri,
            long duration,
            java.util.function.BiConsumer<Integer, Bitmap> receive,
            java.util.function.BooleanSupplier stopped) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            source(cr, r, uri);
            for (int i = 0; i < 8 && !stopped.getAsBoolean(); i++) {
                Bitmap b;
                if (Build.VERSION.SDK_INT >= 27)
                    b =
                            r.getScaledFrameAtTime(
                                    duration * (2 * i + 1) * 1000 / 16,
                                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                                    164,
                                    164);
                else b = still(r, duration * i / 8, 164);
                if (b != null) receive.accept(i, b);
            }
        } catch (Exception | OutOfMemoryError ignored) {
        } finally {
            release(r);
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
            v.put(Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Galeria de Fotos");
            v.put(Media.IS_PENDING, 1);
        } else {
            File dir =
                    new File(
                            Environment.getExternalStoragePublicDirectory(
                                    Environment.DIRECTORY_PICTURES),
                            "Galeria de Fotos");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Pasta indisponível");
            v.put(Media.DATA, new File(dir, name).getAbsolutePath());
        }
        Uri uri = cr.insert(LIB, v);
        if (uri == null) throw new IOException("Falha ao criar imagem");
        return uri;
    }

    Uri saveMovie(File file) throws IOException {
        if (!file.isFile() || file.length() == 0) throw new IOException("Vídeo vazio");
        String name = "Video_" + System.currentTimeMillis() + ".mp4";
        ContentValues v = new ContentValues();
        v.put(Media.DISPLAY_NAME, name);
        v.put(Media.MIME_TYPE, "video/mp4");
        v.put(Media.DATE_TAKEN, System.currentTimeMillis());
        if (Build.VERSION.SDK_INT >= 29) {
            v.put(Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Galeria de Fotos");
            v.put(Media.IS_PENDING, 1);
        } else {
            File dir =
                    new File(
                            Environment.getExternalStoragePublicDirectory(
                                    Environment.DIRECTORY_MOVIES),
                            "Galeria de Fotos");
            if (!dir.isDirectory() && !dir.mkdirs())
                throw new IOException("Pasta de vídeos indisponível");
            v.put(Media.DATA, new File(dir, name).getAbsolutePath());
        }
        Uri dest = cr.insert(VIDEOS, v);
        if (dest == null) throw new IOException("Falha ao criar vídeo");
        boolean ok = false;
        try {
            try (InputStream input = new BufferedInputStream(new FileInputStream(file));
                    OutputStream output = cr.openOutputStream(dest, "w")) {
                if (output == null) throw new IOException("Não foi possível gravar o arquivo");
                byte[] bytes = new byte[131072];
                int n;
                while ((n = input.read(bytes)) != -1) output.write(bytes, 0, n);
            }
            publish(dest);
            ok = true;
            return dest;
        } finally {
            if (!ok) discard(dest);
        }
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
