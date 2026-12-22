package br.com.galeriadefotos;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.print.*;
import android.provider.*;
import android.text.*;
import android.text.format.Formatter;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

import br.com.galeriadefotos.Photos.Photo;

import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Ui {
    private static final int READ = 1, WRITE = 2, PICK = 3, CAMERA = 4, TRASH = 5, RESTORE = 6;
    private static final int FEED = 0, ALBUMS = 1, STARS = 2, ARCHIVE = 3, BIN = 4;
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final ExecutorService large = Executors.newSingleThreadExecutor();
    Photos photos;
    private final MediaDeletion deletion = new MediaDeletion(this);
    private final Handler main = new Handler(Looper.getMainLooper());
    private int tab = FEED, density, order, loadNumber, sortedBy = -1;
    private boolean ready, searching, resumed, observerOn;
    private Uri pendingCamera;
    private Runnable afterWrite;
    private String collection, query = "", albumTarget;
    private boolean selecting;
    private final Set<String> selected = new LinkedHashSet<>();
    private Set<String> favorites, archive, albums;
    private List<Photo> library = new ArrayList<>(), visible = new ArrayList<>();
    private final Map<String, Album> groups = new LinkedHashMap<>();
    private ListView list;
    private FrameLayout content;
    private EditText field;
    private Viewer viewer;
    private int kind;
    private Editor editor;
    private final Runnable refresh = this::load;
    private final Runnable applySearch =
            () -> {
                if (searching && viewer == null && !inSelection()) {
                    filter();
                    results();
                }
            };
    private final ContentObserver observer =
            new ContentObserver(main) {
                @Override
                public void onChange(boolean self) {
                    queueRefresh();
                }
            };

    private Set<String> names(String key) {
        return new HashSet<>(prefs.getStringSet(key, Collections.emptySet()));
    }

    private void saveSet(String key, Set<String> set) {
        prefs.edit().putStringSet(key, new HashSet<>(set)).apply();
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("galeria", MODE_PRIVATE);
        palette();
        photos = new Photos(this);
        density = prefs.getInt("size", 1);
        order = prefs.getInt("order", 0);
        favorites = names("favorites");
        archive = names("archive");
        albums = names("albums");
        if (state != null) pendingCamera = state.getParcelable("camera");
        root = new FrameLayout(this);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener(
                (v, insets) -> {
                    if (Build.VERSION.SDK_INT >= 30) {
                        Insets padding =
                                insets.getInsets(
                                        WindowInsets.Type.systemBars()
                                                | WindowInsets.Type.displayCutout()
                                                | WindowInsets.Type.ime());
                        v.setPadding(padding.left, padding.top, padding.right, padding.bottom);
                    }
                    return insets;
                });
        root.addOnLayoutChangeListener(
                (v, l, t, r, b, ol, ot, or, ob) -> {
                    int w = r - l - v.getPaddingLeft() - v.getPaddingRight(),
                            h = b - t - v.getPaddingTop() - v.getPaddingBottom();
                    if (w <= 0 || h <= 0) return;
                    boolean rebuild =
                            w != screenWidth
                                    || (h != screenHeight
                                            && !searching
                                            && (screenHeight < dp(490)) != (h < dp(490)));
                    screenWidth = w;
                    screenHeight = h;
                    if (rebuild) v.post(() -> render(true));
                });
        setContentView(root);
        bars(false);
    }

    @Override
    protected void onSaveInstanceState(Bundle s) {
        super.onSaveInstanceState(s);
        s.putParcelable("camera", pendingCamera);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (!observerOn)
            try {
                getContentResolver().registerContentObserver(Photos.LIB, true, observer);
                getContentResolver().registerContentObserver(Photos.VIDEOS, true, observer);
                observerOn = true;
            } catch (SecurityException ignored) {
            }
        load();
    }

    @Override
    protected void onPause() {
        resumed = false;
        main.removeCallbacks(refresh);
        if (viewer != null) viewer.pause();
        super.onPause();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        boolean wasDark = dark;
        palette();
        if (wasDark != dark) root.post(() -> render(true));
    }

    @Override
    public void onDestroy() {
        if (observerOn) getContentResolver().unregisterContentObserver(observer);
        deletion.close();
        if (viewer != null) viewer.dispose();
        main.removeCallbacksAndMessages(null);
        photos.stop();
        large.shutdownNow();
        io.shutdown();
        super.onDestroy();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (photos != null && level >= TRIM_MEMORY_UI_HIDDEN) photos.clear();
    }

    private void queueRefresh() {
        if (!resumed || deletion.active()) return;
        main.removeCallbacks(refresh);
        main.postDelayed(refresh, 400);
    }

    private void load() {
        if (isDestroyed() || deletion.active()) return;
        final int token = ++loadNumber;
        boolean bin = tab == BIN;
        io.execute(
                () -> {
                    try {
                        List<Photo> fresh = photos.load(bin);
                        runOnUiThread(
                                () -> {
                                    if (isDestroyed()
                                            || deletion.active()
                                            || token != loadNumber
                                            || bin != (tab == BIN)) return;
                                    library = fresh;
                                    sortedBy = -1;
                                    ready = true;
                                    HashSet<String> existing = new HashSet<>();
                                    for (Photo p : fresh) existing.add(p.id);
                                    selected.retainAll(existing);
                                    if (viewer != null
                                            && !existing.contains(viewer.current().id)
                                            && editor == null) {
                                        viewer.dispose();
                                        viewer = null;
                                    }
                                    if (viewer == null && editor == null) render(true);
                                });
                    } catch (Exception ex) {
                        runOnUiThread(
                                () -> {
                                    if (!isDestroyed()) {
                                        ready = true;
                                        render(true);
                                        toast(
                                                "Não foi possível ler a galeria. Confira o acesso"
                                                        + " aos arquivos.");
                                    }
                                });
                    }
                });
    }

    private boolean granted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean full() {
        return Build.VERSION.SDK_INT < 33
                ? granted(Manifest.permission.READ_EXTERNAL_STORAGE)
                : granted(Manifest.permission.READ_MEDIA_IMAGES)
                        && granted(Manifest.permission.READ_MEDIA_VIDEO);
    }

    private boolean limited() {
        return !full()
                && Build.VERSION.SDK_INT >= 33
                && (granted(Manifest.permission.READ_MEDIA_IMAGES)
                        || granted(Manifest.permission.READ_MEDIA_VIDEO)
                        || (Build.VERSION.SDK_INT >= 34
                                && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)));
    }

    private void access() {
        if (full()) {
            pick();
            return;
        }
        if (Build.VERSION.SDK_INT >= 34)
            requestPermissions(
                    new String[] {
                        Manifest.permission.READ_MEDIA_IMAGES,
                        Manifest.permission.READ_MEDIA_VIDEO,
                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    },
                    READ);
        else if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(
                    new String[] {
                        Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO
                    },
                    READ);
        else requestPermissions(new String[] {Manifest.permission.READ_EXTERNAL_STORAGE}, READ);
    }

    void writing(Runnable next) {
        if (Build.VERSION.SDK_INT >= 29 || granted(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            next.run();
            return;
        }
        afterWrite = next;
        requestPermissions(new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE}, WRITE);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        if (code == READ) {
            if (!full() && !limited()) accessMenu();
            load();
        } else if (code == WRITE) {
            Runnable run = afterWrite;
            afterWrite = null;
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                if (run != null) run.run();
            } else toast("O Android precisa de acesso ao armazenamento para alterar arquivos.");
        }
    }

    private void accessMenu() {
        menu(
                "Acesso à galeria",
                opt("photo", "Escolher arquivos", this::pick),
                full()
                        ? null
                        : opt(
                                "album",
                                limited()
                                        ? "Alterar seleção do Android"
                                        : "Permitir acesso à galeria",
                                this::access),
                opt(
                        "lock",
                        "Permissões no Android",
                        () ->
                                startActivity(
                                        new Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.parse("package:" + getPackageName())))));
    }

    private void pick() {
        Intent i =
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*")
                        .putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"image/*", "video/*"})
                        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        .addFlags(
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(i, PICK);
        } catch (ActivityNotFoundException ex) {
            toast("Seletor de arquivos indisponível.");
        }
    }

    private void camera() {
        writing(
                () -> {
                    try {
                        pendingCamera = photos.create("Foto", false);
                        Intent i =
                                new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                                        .putExtra(MediaStore.EXTRA_OUTPUT, pendingCamera);
                        i.setClipData(
                                ClipData.newRawUri(getString(R.string.app_name), pendingCamera));
                        i.addFlags(
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        startActivityForResult(i, CAMERA);
                    } catch (Exception ex) {
                        photos.discard(pendingCamera);
                        pendingCamera = null;
                        toast("Não há câmera disponível para esta ação.");
                    }
                });
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (deletion.onResult(code, result == RESULT_OK)) return;
        if (code == CAMERA && pendingCamera != null) {
            Uri uri = pendingCamera;
            pendingCamera = null;
            if (result == RESULT_OK)
                try {
                    photos.publish(uri);
                    navigate(FEED, null);
                    toast("Foto salva em Imagens/Galeria de Fotos.");
                } catch (Exception ex) {
                    photos.discard(uri);
                    toast("Não foi possível salvar a foto.");
                }
            else photos.discard(uri);
            load();
            return;
        }
        if (result != RESULT_OK) return;
        if (code == PICK && data != null) {
            ArrayList<Uri> uris = new ArrayList<>();
            if (data.getData() != null) uris.add(data.getData());
            ClipData clip = data.getClipData();
            if (clip != null)
                for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
            int ok = 0;
            for (Uri uri : uris)
                try {
                    getContentResolver()
                            .takePersistableUriPermission(
                                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    ok++;
                } catch (SecurityException ignored) {
                }
            if (ok != uris.size()) toast("Alguns arquivos não puderam ser autorizados.");
            navigate(FEED, null);
            load();
        } else if (code == TRASH || code == RESTORE) {
            clearSelection();
            if (viewer != null) closeViewer();
            toast(code == TRASH ? "Itens na lixeira do Android." : "Itens restaurados.");
            load();
        }
    }

    private void navigate(int next, String key) {
        boolean switchingBin = (tab == BIN) != (next == BIN);
        tab = next;
        collection = key;
        query = "";
        clearSelection();
        searching = false;
        hideKeyboard();
        kind = 0;
        if (switchingBin) {
            ready = false;
            library = new ArrayList<>();
            load();
        }
        render(false);
    }

    private void hideKeyboard() {
        if (field != null) keyboard(field, false);
    }

    @Override
    public void onBackPressed() {
        if (editor != null) {
            editor.leave();
            return;
        }
        if (viewer != null) {
            if (!viewer.back()) closeViewer();
            return;
        }
        if (inSelection()) {
            cancelSelection();
            return;
        }
        if (searching) {
            hideKeyboard();
            searching = false;
            query = "";
            render(false);
            return;
        }
        if (collection != null) navigate(ALBUMS, null);
        else if (tab != FEED) navigate(FEED, null);
        else super.onBackPressed();
    }

    private static final class Album {
        final String key, name;
        final List<Photo> items = new ArrayList<>();

        Album(String key, String name) {
            this.key = key;
            this.name = name;
        }
    }

    private boolean albumList() {
        return tab == ALBUMS && collection == null;
    }

    private boolean custom() {
        return collection != null && collection.startsWith("a:");
    }

    private String heading() {
        if (collection != null && groups.containsKey(collection))
            return groups.get(collection).name;
        return new String[] {
                    getString(R.string.app_name), "Álbuns", "Favoritos", "Arquivo", "Lixeira"
                }
                [tab];
    }

    /** Build folder and personal album indexes only while the album tab is visible. */
    private void organize() {
        Comparator<Photo> sorter =
                order == 1
                        ? Comparator.comparingLong(p -> p.timestamp)
                        : order == 2
                                ? Comparator.comparing(p -> p.name, String.CASE_INSENSITIVE_ORDER)
                                : order == 3
                                        ? Comparator.<Photo>comparingLong(p -> p.bytes).reversed()
                                        : Comparator.<Photo>comparingLong(p -> p.timestamp)
                                                .reversed();
        if (sortedBy != order) {
            library.sort(sorter.thenComparing(p -> p.id));
            sortedBy = order;
        }
        groups.clear();
        if (tab != ALBUMS) return;
        Map<String, Set<String>> members = new LinkedHashMap<>();
        ArrayList<String> sorted = new ArrayList<>(albums);
        sorted.sort(String.CASE_INSENSITIVE_ORDER);
        for (String name : sorted) {
            String key = "a:" + name;
            groups.put(key, new Album(key, name));
            members.put(key, names(key));
        }
        for (Photo p : library) {
            if (archive.contains(p.id)) continue;
            for (Map.Entry<String, Set<String>> pair : members.entrySet())
                if (pair.getValue().contains(p.id)) groups.get(pair.getKey()).items.add(p);
            String key = "b:" + p.bucket;
            groups.computeIfAbsent(key, k -> new Album(k, p.folder)).items.add(p);
        }
    }

    private void filter() {
        String q = Photos.plain(query.trim());
        visible = new ArrayList<>();
        List<Photo> source = library;
        if (collection != null)
            source =
                    groups.containsKey(collection)
                            ? groups.get(collection).items
                            : Collections.emptyList();
        HashSet<String> match = new HashSet<>();
        if (!q.isEmpty())
            for (String album : albums)
                if (Photos.plain(album).contains(q)) match.addAll(names("a:" + album));
        for (Photo p : source) {
            if (tab != BIN && archive.contains(p.id) != (tab == ARCHIVE)) continue;
            if (tab == STARS && !favorites.contains(p.id)) continue;
            if ((kind == 1 && p.video()) || (kind == 2 && !p.video())) continue;
            if (!q.isEmpty() && !match.contains(p.id) && !p.search().contains(q)) continue;
            visible.add(p);
        }
    }

    private void render(boolean keep) {
        if (screenWidth <= 0 || isDestroyed()) return;
        main.removeCallbacks(applySearch);
        int position = keep && list != null ? list.getFirstVisiblePosition() : 0;
        int offset =
                keep && list != null && list.getChildCount() > 0 ? list.getChildAt(0).getTop() : 0;
        root.removeAllViews();
        bars(viewer != null);
        if (viewer != null) {
            root.addView(viewer);
            viewer.resize();
            if (editor != null) {
                root.addView(editor);
                editor.resize();
            }
            return;
        }
        list = null;
        field = null;
        LinearLayout page = column();
        root.addView(page);
        // Show the first-run permission choices without waiting for a media scan.
        if (tab == FEED
                && !inSelection()
                && library.isEmpty()
                && !full()
                && !limited()
                && (ready || getContentResolver().getPersistedUriPermissions().isEmpty())) {
            welcome(page);
            return;
        }
        if (!ready) {
            ProgressBar loading = new ProgressBar(this);
            root.addView(loading, pos(dp(42), dp(42), Gravity.CENTER));
            return;
        }
        organize();
        filter();
        if (!inSelection()) header(page);
        else selectionHeader(page);
        content = new FrameLayout(this);
        page.addView(content, flex(MATCH, 0));
        results();
        if (inSelection()) {
            if (!selected.isEmpty()) selectionActions(page);
            else {
                TextView hint = label("Toque nos itens para selecionar", 14, muted);
                page.addView(hint, wh(MATCH, dp(54)));
            }
        } else if (!searching && collection == null && tab <= STARS) nav(page);
        if (list != null && keep && position < list.getCount())
            list.setSelectionFromTop(position, offset);
    }

    private TextView appHeading() {
        TextView name = heading(getString(R.string.app_name), 26, fg);
        name.setHorizontallyScrolling(false);
        name.setAutoSizeTextTypeUniformWithConfiguration(
                12, 26, 1, android.util.TypedValue.COMPLEX_UNIT_DIP);
        return name;
    }

    private void welcome(LinearLayout page) {
        LinearLayout brand = row();
        inset(brand, 8);
        brand.addView(icon("logo", accent, 33), wh(dp(36), dp(38)));
        gap(brand, 7);
        brand.addView(appHeading(), flex(0, dp(46)));
        brand.addView(button("theme", "Aparência", muted, this::themeMenu));
        page.addView(brand);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout hero = wide() && screenWidth > screenHeight ? row() : column();
        hero.setGravity(Gravity.CENTER);
        boolean two = hero.getOrientation() == LinearLayout.HORIZONTAL;
        int maxWidth = Math.min(dp(396), screenWidth - dp(48));
        int h =
                two
                        ? Math.min(dp(310), screenHeight - dp(88))
                        : Math.min(dp(336), Math.max(dp(185), Math.round(screenHeight * .37f)));
        hero.addView(new Postcards(this), wh(two ? screenWidth / 2 - dp(32) : maxWidth, h));
        LinearLayout copy = column();
        copy.setGravity(Gravity.CENTER);
        pad(copy, 0, 18);
        TextView lead = heading("Abra sua galeria", screenWidth < dp(360) ? 27 : 31, fg);
        lead.setGravity(Gravity.CENTER);
        copy.addView(lead, wh(MATCH, WRAP));
        gap(copy, 12);
        TextView intro =
                text(
                        "Organize e edite fotos e vídeos. Escolha quais arquivos a galeria pode"
                                + " acessar.",
                        16,
                        muted);
        intro.setGravity(Gravity.CENTER);
        intro.setLineSpacing(dp(4), 1);
        copy.addView(intro, wh(MATCH, WRAP));
        gap(copy, 28);
        TextView allow = pill("Acessar fotos e vídeos", WHITE, 0xff6939c9, this::access);
        allow.setTextSize(16);
        copy.addView(allow, wh(MATCH, dp(54)));
        gap(copy, 10);
        TextView choose = pill("Escolher alguns arquivos", accent, tint, this::pick);
        choose.setTextSize(16);
        copy.addView(choose, wh(MATCH, dp(54)));
        hero.addView(
                copy,
                wh(
                        two
                                ? Math.min(dp(380), screenWidth / 2 - dp(28))
                                : Math.min(maxWidth, dp(346)),
                        WRAP));
        scroll.addView(hero);
        page.addView(scroll, flex(MATCH, 0));
        if (!shortScreen()) {
            LinearLayout privacy = row();
            privacy.setGravity(Gravity.CENTER);
            privacy.addView(icon("lock", muted, 15), wh(dp(20), dp(22)));
            gap(privacy, 5);
            privacy.addView(text("Seus arquivos ficam no aparelho", 13, muted));
            page.addView(privacy, wh(MATCH, dp(54)));
        }
    }

    private void header(LinearLayout page) {
        LinearLayout bar = row();
        inset(bar, shortScreen() ? 4 : 10);
        page.addView(bar, wh(MATCH, WRAP));
        if (searching) {
            bar.addView(button("back", "Voltar", fg, this::onBackPressed));
            field = new EditText(this);
            field.setBackground(bg(soft, 22));
            field.setTextColor(fg);
            field.setHintTextColor(muted);
            field.setSingleLine();
            field.setTextSize(16);
            field.setHint("Buscar nome, mês ou álbum");
            pad(field, 15, 6);
            field.setText(query);
            field.setSelection(query.length());
            field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            field.addTextChangedListener(
                    new TextWatcher() {
                        public void beforeTextChanged(CharSequence s, int st, int n, int a) {}

                        public void afterTextChanged(Editable e) {}

                        public void onTextChanged(CharSequence s, int st, int before, int n) {
                            query = s.toString();
                            main.removeCallbacks(applySearch);
                            main.postDelayed(applySearch, 140);
                        }
                    });
            field.setOnEditorActionListener(
                    (v, id, e) -> {
                        hideKeyboard();
                        return true;
                    });
            bar.addView(field, flex(0, dp(46)));
            bar.addView(button("close", "Limpar", fg, () -> field.setText("")));
            return;
        }
        if (collection != null || tab > STARS)
            bar.addView(button("back", "Voltar", fg, this::onBackPressed));
        else if (tab != FEED || screenWidth >= dp(360)) {
            bar.addView(icon("logo", accent, 30), wh(dp(33), dp(40)));
            gap(bar, 7);
        }
        if (tab == FEED && collection == null) bar.addView(appHeading(), flex(0, dp(46)));
        else bar.addView(heading(heading(), collection == null ? 28 : 23, fg), flex(0, WRAP));
        if (!albumList())
            bar.addView(
                    button(
                            "search",
                            "Buscar",
                            fg,
                            () -> {
                                searching = true;
                                render(false);
                                keyboard(field, true);
                            }));
        if (tab == FEED) bar.addView(button("camera", "Tirar foto", fg, this::camera));
        if (custom()) bar.addView(button("plus", "Adicionar itens", accent, this::selectForAlbum));
        if (albumList())
            bar.addView(
                    button("plus", "Criar álbum", accent, () -> newAlbum(Collections.emptyList())));
        bar.addView(button("more", "Mais opções", fg, this::more));
        if (inBin() && !visible.isEmpty()) {
            LinearLayout tray = row();
            inset(tray, shortScreen() ? 0 : 5);
            tray.addView(title(count(visible.size()), 14, muted), flex(0, WRAP));
            TextView empty =
                    pill(
                            "Esvaziar lixeira",
                            danger,
                            dark ? 0xff422529 : 0xffffe9e7,
                            this::emptyBin);
            tray.addView(empty);
            page.addView(tray, wh(MATCH, WRAP));
        }
        if (tab == FEED && !inSelection()) {
            LinearLayout chips = row();
            chips.setPadding(side(), 0, side(), dp(4));
            String[] names = {"Tudo", "Fotos", "Vídeos"};
            chips.setGravity(Gravity.CENTER_VERTICAL);
            chips.setPadding(side(),dp(2),side(),dp(4));
            for (int index = 0; index < 3; index++) {
                int target = index;
                TextView select =
                        pill(
                                names[index],
                                kind == index ? (dark ? bg : WHITE) : fg,
                                kind == index ? accent : soft,
                                () -> {
                                    kind = target;
                                    render(false);
                                });
                select.setSelected(index == kind);
                select.setTextSize(14f);
                pad(select, 9, 5);
                select.setMinHeight(dp(36));
                chips.addView(
                        select,
                        flex(0, dp(44)));
                if (index < 2) gap(chips, 6);
            }
            page.addView(chips);
            if (!visible.isEmpty() && !shortScreen()) {
                LinearLayout tools = row();
                tools.setPadding(side(),0,side(),0);
                TextView total=title(count(visible.size()),14,muted);
                tools.addView(total,flex(0,dp(48)));
                if (order<2) {
                    TextView jump=pill("Ir para mês",accent,tint,this::jumpMonth);
                    pad(jump,12,6);
                    tools.addView(jump,wh(WRAP,dp(42)));
                    gap(tools,4);
                }
                tools.addView(button("grid","Alternar tamanho das miniaturas",fg,this::cycleGrid));
                page.addView(tools);
            }
        }
        if (tab == FEED && !full() && !shortScreen()) {
            LinearLayout manage = row();
            pad(manage, 14, 5);
            ripple(manage, tint, 16);
            manage.addView(icon("lock", accent, 17), wh(dp(23), dp(25)));
            gap(manage, 6);
            boolean needVideo =
                    Build.VERSION.SDK_INT >= 33
                            && granted(Manifest.permission.READ_MEDIA_IMAGES)
                            && !granted(Manifest.permission.READ_MEDIA_VIDEO);
            manage.addView(
                    title(needVideo ? "Autorizar vídeos" : "Acesso limitado", 14, accent),
                    flex(0, WRAP));
            manage.addView(label("Gerenciar", 13, accent));
            gap(manage, 4);
            manage.addView(icon("next", accent, 16), wh(dp(17), dp(30)));
            click(manage, needVideo ? this::access : this::accessMenu);
            LinearLayout.LayoutParams p = wh(MATCH, WRAP);
            p.setMargins(side(), 0, side(), dp(4));
            page.addView(manage, p);
        }
    }

    private void nav(LinearLayout page) {
        page.addView(divider());
        LinearLayout nav = row();
        nav.setBackgroundColor(surface);
        nav.setGravity(Gravity.CENTER);
        String[] labels = {"Galeria", "Álbuns", "Favoritos"}, icons = {"photo", "album", "heart"};
        for (int i = 0; i < 3; i++) {
            int index = i, color = tab == i ? accent : muted;
            LinearLayout button = column();
            button.setGravity(Gravity.CENTER);
            Glyph glyph = icon(i == STARS && tab == i ? "love" : icons[i], color, 22);
            if (tab == i) glyph.setBackground(bg(tint, 22));
            button.addView(glyph, wh(dp(62), dp(shortScreen() ? 26 : 32)));
            gap(button, 3);
            button.addView(label(labels[i], 12, color));
            button.setSelected(tab == i);
            ripple(button, 0, 24);
            button.setContentDescription(labels[i]+(tab==i?", voltar ao topo":""));
            click(button, () -> {
                if(index==tab && list!=null && collection==null && !searching) list.setSelection(0);
                else navigate(index,null);
            });
            nav.addView(
                    button, wh(Math.min(dp(180), screenWidth / 3), dp(shortScreen() ? 52 : 70)));
        }
        page.addView(nav);
    }

    private void results() {
        if (content == null) return;
        content.removeAllViews();
        list = null;
        if (albumList() && groups.isEmpty()) {
            empty(
                    "album",
                    "Crie seu primeiro álbum",
                    "Selecione fotos e vídeos sem mover os arquivos.",
                    "Novo álbum",
                    () -> newAlbum(Collections.emptyList()));
            return;
        }
        if (!albumList() && visible.isEmpty()) {
            if (searching)
                empty(
                        "search",
                        "Nenhum resultado",
                        "Experimente outro nome, mês ou ano.",
                        "Limpar busca",
                        () -> field.setText(""));
            else if (tab == FEED && kind != 0) {
                boolean video = kind == 2;
                empty(
                        video ? "play" : "photo",
                        video ? "Nenhum vídeo" : "Nenhuma foto",
                        "Escolha mais arquivos ou confira as permissões da galeria.",
                        full() ? "Escolher arquivos" : "Gerenciar acesso",
                        full() ? this::pick : this::accessMenu);
            } else if (tab == STARS)
                empty(
                        "heart",
                        "Ainda sem favoritos",
                        "Toque no coração ao abrir uma foto ou um vídeo para encontrá-lo aqui.",
                        "Ver galeria",
                        () -> navigate(FEED, null));
            else if (custom())
                empty(
                        "album",
                        "Álbum vazio",
                        "Escolha fotos e vídeos para este álbum. Os arquivos continuam no local de"
                                + " origem.",
                        "Adicionar itens",
                        this::selectForAlbum);
            else if (tab == ALBUMS)
                empty(
                        "album",
                        "Pasta vazia",
                        "Não há itens disponíveis nesta pasta.",
                        "Ver álbuns",
                        () -> navigate(ALBUMS, null));
            else if (tab == ARCHIVE)
                empty(
                        "archive",
                        "Arquivo vazio",
                        "Os itens arquivados ficam fora da grade principal.",
                        "Ver galeria",
                        () -> navigate(FEED, null));
            else if (tab == BIN)
                empty(
                        "trash",
                        "Nenhum item na lixeira",
                        "Aqui aparecem os itens da lixeira que o Android permite acessar.",
                        "Ver galeria",
                        () -> navigate(FEED, null));
            else
                empty(
                        "photo",
                        "Sua galeria está vazia",
                        "Tire uma foto ou escolha arquivos para abrir na galeria.",
                        "Escolher arquivos",
                        this::pick);
            return;
        }
        list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, dp(14));
        list.setVerticalScrollBarEnabled(true);
        list.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        list.setAdapter(new Rows());
        content.addView(list);
    }

    private void empty(String icon, String name, String desc, String action, Runnable run) {
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        LinearLayout body = column();
        body.setGravity(Gravity.CENTER);
        pad(body, 24, 18);
        Glyph g = icon(icon, accent, 34);
        g.setBackground(bg(tint, 42));
        body.addView(g, wh(dp(76), dp(76)));
        gap(body, 20);
        TextView heading = heading(name, 22, fg);
        heading.setGravity(Gravity.CENTER);
        body.addView(heading);
        gap(body, 8);
        TextView copy = text(desc, 15, muted);
        copy.setGravity(Gravity.CENTER);
        copy.setMaxWidth(dp(325));
        copy.setLineSpacing(dp(3), 1);
        body.addView(copy, wh(WRAP, WRAP));
        gap(body, 22);
        body.addView(pill(action, accent, tint, run), wh(WRAP, WRAP));
        s.addView(body);
        content.addView(s);
    }

    private class Rows extends BaseAdapter {
        private final List<Object> rows = new ArrayList<>();
        private final boolean folders = albumList();
        private final int columns, edge, gutter, cell;

        Rows() {
            edge = folders ? side() : dp(wide() ? 20 : 12);
            gutter = dp(folders ? 14 : density==2 ? 3 : 6);
            columns =
                    folders
                            ? Math.max(2, screenWidth / dp(196))
                            : Math.max(
                                    2,
                                    Math.min(
                                            12,
                                            Math.round(
                                                    screenWidth
                                                            / (float)
                                                                    dp(
                                                                            new int[] {170, 124, 88}
                                                                                    [density]))));
            cell = (screenWidth - 2 * edge - (columns - 1) * gutter) / columns;
            if (folders) {
                for (String prefix : new String[] {"a:", "b:"}) {
                    ArrayList<Album> section = new ArrayList<>();
                    for (Album item : groups.values())
                        if (item.key.startsWith(prefix)) section.add(item);
                    if (section.isEmpty()) continue;
                    rows.add(prefix.equals("a:") ? "Meus álbuns" : "No dispositivo");
                    for (int i = 0; i < section.size(); i += columns)
                        rows.add(
                                new ArrayList<>(
                                        section.subList(i, Math.min(section.size(), i + columns))));
                }
            } else {
                String last = null;
                List<Photo> strip = null;
                Day day = null;
                for (Photo p : visible) {
                    String label =
                            order >= 2 ? (order == 2 ? "Por nome" : "Maiores arquivos") : p.day();
                    if (!label.equals(last)) {
                        last = label;
                        day = new Day();
                        day.name = label;
                        rows.add(day);
                        strip = null;
                    }
                    day.items.add(p);
                    if (strip == null || strip.size() == columns) {
                        strip = new ArrayList<>();
                        rows.add(strip);
                    }
                    strip.add(p);
                }
            }
        }

        private class Day {
            String name;
            final List<Photo> items = new ArrayList<>();
        }

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int i) {
            return rows.get(i);
        }

        @Override
        public long getItemId(int i) {
            return i;
        }

        @Override
        public boolean areAllItemsEnabled() {
            return false;
        }

        @Override
        public boolean isEnabled(int i) {
            return false;
        }

        @Override
        public View getView(int i, View old, ViewGroup parent) {
            Object data = rows.get(i);
            LinearLayout line = row();
            if (data instanceof String) {
                inset(line, 12);
                line.addView(title((String) data, 18, fg));
                return line;
            }
            if (data instanceof Day) {
                Day day = (Day) data;
                line.setPadding(side(), dp(i == 0 ? 1 : 9), dp(6), dp(1));
                line.addView(heading(day.name, 17, fg),flex(0,WRAP));
                gap(line, 10);
                line.addView(text(String.valueOf(day.items.size()), 13, muted),wh(WRAP,WRAP));
                boolean checked = true;
                for (Photo p : day.items)
                    if (!selected.contains(p.id)) {
                        checked = false;
                        break;
                    }
                boolean deselect = checked;
                Runnable mark =
                        () -> {
                            for (Photo p : day.items)
                                if (deselect) selected.remove(p.id);
                                else selected.add(p.id);
                            hideKeyboard();
                            render(true);
                        };
                if (i == 0 && !inSelection() && !searching)
                    line.addView(
                            button(
                                    "filter",
                                    "Ordenar e ajustar grade",
                                    muted,
                                    MainActivity.this::arrange));
                line.addView(
                        button(
                                checked ? "checked" : "circle",
                                "Selecionar " + day.name,
                                checked ? accent : muted,
                                mark));
                return line;
            }
            line.setPadding(edge, 0, edge, gutter);
            for (Object item : (List<?>) data) {
                if (line.getChildCount() > 0)
                    line.addView(new Space(MainActivity.this), wh(gutter, 1));
                if (folders) line.addView(cover((Album) item, cell), wh(cell, WRAP));
                else line.addView(tile((Photo) item, cell), wh(cell, cell));
            }
            return line;
        }
    }

    private ImageView photoView(Photo p, int width, int radius) {
        ImageView pic = new ImageView(this);
        pic.setBackground(bg(soft, radius));
        pic.setClipToOutline(true);
        pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.setContentDescription(p.name);
        photos.thumbnail(pic, p, width);
        return pic;
    }

    private View tile(Photo p, int cell) {
        boolean checked = selected.contains(p.id);
        FrameLayout box = new FrameLayout(this);
        box.setBackground(bg(checked ? accent : soft, 13));
        box.setClipToOutline(true);
        ImageView pic = photoView(p, cell, 12);
        if (checked) {
            pad(box, 5, 5);
            pic.setAlpha(.75f);
        }
        box.addView(pic);
        if (p.video()) {
            LinearLayout duration = row();
            pad(duration, 5, 3);
            duration.setBackground(bg(0xbd0e0d16, 12));
            duration.addView(icon("play", WHITE, 12), wh(dp(13), dp(14)));
            if (p.duration > 0) {
                gap(duration, 2);
                duration.addView(label(Photos.clock(p.duration), 10.8f, WHITE));
            }
            FrameLayout.LayoutParams where = pos(WRAP, WRAP, Gravity.BOTTOM | Gravity.END);
            where.setMargins(0, 0, dp(4), dp(4));
            box.addView(duration, where);
        }
        if (favorites.contains(p.id)) {
            Glyph heart = icon("love", WHITE, 14);
            heart.setBackground(bg(0x69000000, 15));
            FrameLayout.LayoutParams pos =
                    pos(dp(24), dp(24), (p.video() ? Gravity.TOP : Gravity.BOTTOM) | Gravity.START);
            pos.setMargins(dp(5), dp(5), 0, dp(5));
            box.addView(heart, pos);
        }
        if (inSelection()) {
            Glyph marker = icon(checked ? "check" : "circle", WHITE, checked ? 17 : 22);
            marker.setBackground(bg(checked ? 0xff7042d6 : 0x66000000, 16));
            FrameLayout.LayoutParams pos = pos(dp(25), dp(25), Gravity.TOP | Gravity.END);
            pos.setMargins(0, dp(5), dp(5), 0);
            box.addView(marker, pos);
        }
        box.setSelected(checked);
        box.setContentDescription(
                (p.video() ? "Vídeo " + Photos.clock(p.duration) + ", " : "Foto, ")
                        + p.name
                        + ", "
                        + p.day()
                        + (checked ? ", selecionada" : ""));
        click(
                box,
                () -> {
                    if (!inSelection()) open(p);
                    else toggle(p);
                });
        box.setOnLongClickListener(
                v -> {
                    toggle(p);
                    return true;
                });
        return box;
    }

    private View cover(Album a, int cell) {
        LinearLayout card = column();
        int h = Math.round(cell * .84f);
        if (a.items.isEmpty()) {
            View blank = icon("album", accent, 40);
            blank.setBackground(bg(tint, 18));
            card.addView(blank, wh(cell, h));
        } else card.addView(photoView(a.items.get(0), cell, 18), wh(cell, h));
        gap(card, 9);
        card.addView(title(a.name, 16, fg), wh(MATCH, WRAP));
        gap(card, 3);
        card.addView(text(count(a.items.size()), 13, muted));
        gap(card, 5);
        click(card, () -> navigate(ALBUMS, a.key));
        return card;
    }

    private void more() {
        menu(
                heading(),
                inBin() && !visible.isEmpty()
                        ? opt("delete", "Esvaziar lixeira", this::emptyBin)
                        : null,
                !albumList() && !visible.isEmpty()
                        ? opt(
                                "select",
                                "Selecionar itens",
                                () -> {
                                    selecting = true;
                                    render(true);
                                })
                        : null,
                !albumList() ? opt("filter", "Ordenar e ajustar grade", this::arrange) : null,
                !albumList() && visible.size() > 1
                        ? opt(
                                "play",
                                "Apresentação de slides",
                                () -> {
                                    open(visible.get(0));
                                    viewer.slides();
                                })
                        : null,
                custom() ? opt("edit", "Renomear álbum", this::renameAlbum) : null,
                custom() ? opt("trash", "Excluir álbum", this::removeAlbum) : null,
                tab != BIN && tab != ARCHIVE
                        ? opt("archive", "Arquivo", () -> navigate(ARCHIVE, null))
                        : null,
                tab != BIN && Build.VERSION.SDK_INT >= 30
                        ? opt("trash", "Lixeira do Android", () -> navigate(BIN, null))
                        : null,
                opt("photo", "Acesso à galeria", this::accessMenu),
                opt("theme", "Aparência", this::themeMenu),
                opt(
                        "info",
                        "Como usar a galeria",
                        () ->
                                note(
                                        getString(R.string.app_name) + " 1.3",
                                        "Segure um item para selecionar vários. Toque no círculo ao"
                                            + " lado da data para marcar o dia inteiro.\n\n"
                                            + "Ao abrir uma foto, deslize para navegar, use dois"
                                            + " dedos para ampliar e toque em Print para salvar o"
                                            + " enquadramento. No menu, escolha Imprimir para"
                                            + " enviar à impressora ou salvar como PDF.\n\n"
                                            + "Em vídeos, afaste dois dedos para ampliar ou use a"
                                            + " lupa. Arraste para mover a imagem. Toque duas vezes"
                                            + " para ampliar ou voltar a 1×. Print salva a parte"
                                            + " visível do quadro. O zoom não altera o vídeo"
                                            + " original. Em Editar, ajuste o trecho, a imagem e o"
                                            + " áudio.\n\n"
                                            + "No menu de um item ou de uma seleção, use Mover para"
                                            + " a lixeira para poder restaurar ou Excluir"
                                            + " permanentemente para apagar de vez. Em Lixeira do"
                                            + " Android, toque em Esvaziar lixeira para apagar os"
                                            + " itens disponíveis.\n\n"
                                            + "Álbuns, favoritos e arquivo são locais. Desinstalar"
                                            + " o app apaga essas marcações. As cópias salvas ficam"
                                            + " em Imagens/Galeria de Fotos ou Filmes/Galeria de"
                                            + " Fotos.")));
    }

    private void themeMenu() {
        ArrayList<Option> options = new ArrayList<>();
        String[] labels = {"Seguir o sistema", "Claro", "Escuro"};
        for (int i = 0; i < labels.length; i++) {
            final int pick = i;
            options.add(
                    opt(
                            prefs.getInt("theme", 0) == i ? "checked" : "circle",
                            labels[i],
                            () -> {
                                prefs.edit().putInt("theme", pick).apply();
                                palette();
                                render(true);
                            }));
        }
        menu("Aparência", options.toArray(new Option[0]));
    }

    private void jumpMonth() {
        if (list==null || !(list.getAdapter() instanceof Rows)) return;
        Rows rows=(Rows)list.getAdapter();
        Map<String,Integer> byMonth=new LinkedHashMap<>();
        java.time.format.DateTimeFormatter format=java.time.format.DateTimeFormatter.ofPattern("MMMM 'de' yyyy",new Locale("pt","BR"));
        for(int i=0;i<rows.getCount();i++){
            Object row=rows.getItem(i);
            if(row instanceof Rows.Day){
                Photo first=((Rows.Day)row).items.get(0);
                String month=first.timestamp<=0 ? "Sem data" : first.when.format(format);
                byMonth.putIfAbsent(Character.toUpperCase(month.charAt(0))+month.substring(1),i);
            }
        }
        String[] labels=byMonth.keySet().toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Ir para mês")
            .setItems(labels,(dialog,index)->{
                if(list!=null && list.getAdapter()==rows)
                    list.setSelectionFromTop(byMonth.get(labels[index]),0);
            }).setNegativeButton("Cancelar",null).show();
    }

    private void cycleGrid(){
        Photo anchor=null;
        if(list!=null){
            for(int i=list.getFirstVisiblePosition();i<list.getCount();i++){
                Object row=list.getItemAtPosition(i);
                if(row instanceof List && !((List<?>)row).isEmpty() && ((List<?>)row).get(0) instanceof Photo){
                    anchor=(Photo)((List<?>)row).get(0);
                    break;
                }
            }
        }
        density=(density+1)%3;
        prefs.edit().putInt("size",density).apply();
        render(false);
        if(anchor!=null && list!=null){
            for(int i=0;i<list.getCount();i++){
                Object row=list.getItemAtPosition(i);
                if(row instanceof List && ((List<?>)row).contains(anchor)){
                    list.setSelectionFromTop(i>0 && !(list.getItemAtPosition(i-1) instanceof List)?i-1:i,0);
                    break;
                }
            }
        }
        toast(new String[]{"Miniaturas grandes","Grade padrão","Grade compacta"}[density]);
    }

    private void arrange() {
        ArrayList<Option> options = new ArrayList<>();
        String[] sort = {"Mais recentes", "Mais antigas", "Nome do arquivo", "Maior tamanho"};
        String[] sizes = {"Miniaturas grandes", "Grade padrão", "Grade compacta"};
        for (int i = 0; i < sort.length; i++) {
            final int pick = i;
            options.add(
                    opt(
                            order == i ? "checked" : "sort",
                            sort[i],
                            () -> {
                                order = pick;
                                prefs.edit().putInt("order", pick).apply();
                                render(false);
                            }));
        }
        for (int i = 0; i < sizes.length; i++) {
            final int pick = i;
            options.add(
                    opt(
                            density == i ? "checked" : "grid",
                            sizes[i],
                            () -> {
                                density = pick;
                                prefs.edit().putInt("size", pick).apply();
                                render(false);
                            }));
        }
        menu("Organizar galeria", options.toArray(new Option[0]));
    }

    private boolean inSelection() {
        return selecting || !selected.isEmpty();
    }

    private void clearSelection() {
        selected.clear();
        selecting = false;
        albumTarget = null;
    }

    private void cancelSelection() {
        String target = albumTarget;
        clearSelection();
        if (target != null) navigate(ALBUMS, "a:" + target);
        else render(true);
    }

    private void selectForAlbum() {
        if (!custom()) return;
        String target = collection.substring(2);
        hideKeyboard();
        tab = FEED;
        collection = null;
        query = "";
        searching = false;
        clearSelection();
        kind = 0;
        albumTarget = target;
        selecting = true;
        render(false);
    }

    private void toggle(Photo p) {
        hideKeyboard();
        if (!selected.remove(p.id)) selected.add(p.id);
        render(true);
    }

    private List<Photo> selection() {
        ArrayList<Photo> items = new ArrayList<>();
        for (Photo photo : visible) if (selected.contains(photo.id)) items.add(photo);
        return items;
    }

    private void selectionHeader(LinearLayout page) {
        LinearLayout head = row();
        pad(head, 8, 6);
        head.addView(button("close", "Cancelar seleção", fg, this::cancelSelection));
        head.addView(
                title(
                        selected.isEmpty()
                                ? (albumTarget == null ? "Selecionar" : albumTarget)
                                : count(selected.size()),
                        20,
                        fg),
                flex(0, WRAP));
        boolean all = selected.size() == visible.size();
        head.addView(
                pill(
                        all ? "Limpar" : (screenWidth < dp(350) ? "Tudo" : "Selecionar tudo"),
                        accent,
                        tint,
                        () -> {
                            if (all) selected.clear();
                            else for (Photo p : visible) selected.add(p.id);
                            render(true);
                        }));
        page.addView(head);
    }

    private void selectionActions(LinearLayout page) {
        page.addView(divider());
        LinearLayout actions = row();
        pad(actions, 4, 5);
        actions.setBackgroundColor(surface);
        if (albumTarget != null) {
            String target = albumTarget;
            actions.addView(
                    pill(
                            "Adicionar ao álbum " + target,
                            WHITE,
                            0xff6939c9,
                            () -> {
                                addTo(target, selection());
                                navigate(ALBUMS, "a:" + target);
                            }),
                    flex(0, dp(48)));
        } else if (tab == BIN) {
            addAction(actions, "undo", "Restaurar", accent, () -> trash(selection(), false));
            addAction(actions, "delete", "Excluir", danger, () -> deleteForever(selection()));
        } else {
            addAction(actions, "share", "Enviar", fg, () -> share(selection()));
            addAction(actions, "album", "Álbum", fg, () -> albumMenu(selection()));
            addAction(actions, "heart", "Favoritar", fg, () -> favorite(selection()));
            addAction(actions, "print", "Imprimir", fg, () -> print(selection()));
            addAction(actions, "more", "Mais", fg, () -> itemMenu(selection()));
        }
        page.addView(actions);
    }

    private void namesDialog(
            String heading, String initial, java.util.function.Consumer<String> action) {
        EditText input = new EditText(this);
        input.setHint("Nome do álbum");
        input.setSingleLine();
        input.setText(initial);
        input.setHintTextColor(muted);
        input.setTextColor(fg);
        input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(64)});
        input.setSelection(initial.length());
        FrameLayout body = new FrameLayout(this);
        pad(body, 22, 6);
        body.addView(input);
        AlertDialog d =
                dialog(heading)
                        .setView(body)
                        .setPositiveButton("Salvar", null)
                        .setNegativeButton("Cancelar", null)
                        .create();
        d.setOnShowListener(
                x ->
                        d.getButton(AlertDialog.BUTTON_POSITIVE)
                                .setOnClickListener(
                                        v -> {
                                            String name = input.getText().toString().trim();
                                            if (name.isEmpty()) {
                                                input.setError("Digite um nome.");
                                                return;
                                            }
                                            for (String existing : albums)
                                                if (!existing.equals(initial)
                                                        && name.equalsIgnoreCase(existing)) {
                                                    input.setError(
                                                            "Já existe um álbum com esse nome.");
                                                    return;
                                                }
                                            d.dismiss();
                                            action.accept(name);
                                        }));
        d.show();
        keyboard(input, true);
    }

    private void newAlbum(List<Photo> items) {
        namesDialog(
                "Novo álbum",
                "",
                name -> {
                    albums.add(name);
                    saveSet("albums", albums);
                    if (items.isEmpty()) navigate(ALBUMS, "a:" + name);
                    else addTo(name, items);
                });
    }

    private void renameAlbum() {
        String old = collection.substring(2);
        namesDialog(
                "Renomear álbum",
                old,
                name -> {
                    if (name.equals(old)) return;
                    albums.remove(old);
                    albums.add(name);
                    prefs.edit()
                            .putStringSet("albums", new HashSet<>(albums))
                            .putStringSet("a:" + name, names(collection))
                            .remove(collection)
                            .apply();
                    collection = "a:" + name;
                    render(true);
                });
    }

    private void removeAlbum() {
        dialog("Excluir álbum?")
                .setMessage("Os arquivos vão continuar no aparelho.")
                .setPositiveButton(
                        "Excluir",
                        (d, b) -> {
                            albums.remove(collection.substring(2));
                            prefs.edit()
                                    .remove(collection)
                                    .putStringSet("albums", new HashSet<>(albums))
                                    .apply();
                            navigate(ALBUMS, null);
                        })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    void albumMenu(List<Photo> items) {
        ArrayList<Option> opts = new ArrayList<>();
        opts.add(opt("plus", "Criar novo álbum", () -> newAlbum(items)));
        ArrayList<String> names = new ArrayList<>(albums);
        names.sort(String.CASE_INSENSITIVE_ORDER);
        for (String name : names) opts.add(opt("album", name, () -> addTo(name, items)));
        menu("Adicionar ao álbum", opts.toArray(new Option[0]));
    }

    private void addTo(String name, List<Photo> items) {
        Set<String> set = names("a:" + name);
        for (Photo p : items) set.add(p.id);
        saveSet("a:" + name, set);
        finishChange(false);
        toast("Salvo em " + name + ".");
    }

    private void finishChange(boolean exitPhoto) {
        clearSelection();
        if (viewer == null) render(true);
        else if (exitPhoto) closeViewer();
        else viewer.controls();
    }

    boolean starred(Photo p) {
        return favorites.contains(p.id);
    }

    void favorite(List<Photo> items) {
        boolean remove = items.stream().allMatch(this::starred);
        for (Photo item : items)
            if (remove) favorites.remove(item.id);
            else favorites.add(item.id);
        saveSet("favorites", favorites);
        finishChange(false);
        if (items.size() > 1)
            toast(remove ? "Removidos dos favoritos." : "Adicionados aos favoritos.");
    }

    private void archive(List<Photo> items) {
        for (Photo item : items)
            if (tab == ARCHIVE) archive.remove(item.id);
            else archive.add(item.id);
        saveSet("archive", archive);
        finishChange(true);
        toast(tab == ARCHIVE ? "De volta à galeria." : "Salvo no Arquivo.");
    }

    boolean inBin() {
        return tab == BIN;
    }

    void itemMenu(List<Photo> items) {
        if (items.isEmpty()) return;
        if (tab == BIN) {
            menu(
                    "Lixeira",
                    opt("undo", "Restaurar", () -> trash(items, false)),
                    opt("delete", "Excluir permanentemente", () -> deleteForever(items)),
                    items.size() == 1 ? opt("info", "Detalhes", () -> info(items.get(0))) : null);
            return;
        }
        menu(
                count(items.size()),
                opt(
                        "print",
                        items.stream().anyMatch(Photo::video)
                                ? (viewer != null
                                        ? "Imprimir quadro atual ou salvar em PDF"
                                        : "Imprimir fotos e quadros iniciais")
                                : "Imprimir ou salvar em PDF",
                        () -> {
                            if (viewer != null && items.size() == 1 && items.get(0).video())
                                viewer.printFrame();
                            else print(items);
                        }),
                opt("album", "Adicionar ao álbum", () -> albumMenu(items)),
                custom()
                        ? opt(
                                "close",
                                "Remover deste álbum",
                                () -> {
                                    Set<String> set = names(collection);
                                    for (Photo p : items) set.remove(p.id);
                                    saveSet(collection, set);
                                    finishChange(true);
                                })
                        : null,
                viewer != null && viewer.hasOthers()
                        ? opt("play", "Apresentação de slides", viewer::slides)
                        : null,
                items.size() == 1 ? opt("info", "Detalhes", () -> info(items.get(0))) : null,
                opt(
                        tab == ARCHIVE ? "undo" : "archive",
                        tab == ARCHIVE ? "Desarquivar" : "Arquivar",
                        () -> archive(items)),
                items.stream().allMatch(p -> p.picked)
                        ? opt("close", "Remover acesso da galeria", () -> release(items))
                        : null,
                Build.VERSION.SDK_INT >= 30 && items.stream().allMatch(Photo::system)
                        ? opt("trash", "Mover para a lixeira", () -> trash(items, true))
                        : null,
                opt("delete", "Excluir permanentemente", () -> deleteForever(items)));
    }

    private void release(List<Photo> items) {
        dialog("Remover acesso?")
                .setMessage(
                        "Isso retira os itens selecionados da galeria e mantém os arquivos no"
                                + " aparelho.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(
                        "Remover",
                        (d, b) -> {
                            for (Photo p : items)
                                try {
                                    getContentResolver()
                                            .releasePersistableUriPermission(
                                                    p.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                } catch (Exception ignored) {
                                }
                            finishChange(true);
                            load();
                        })
                .show();
    }

    private ArrayList<Uri> uris(List<Photo> items) {
        ArrayList<Uri> list = new ArrayList<>();
        for (Photo p : items) list.add(p.uri);
        return list;
    }

    void trash(List<Photo> items, boolean toTrash) {
        if (Build.VERSION.SDK_INT < 30) return;
        if (items.size() > 2000) {
            toast("Selecione até 2.000 itens por vez.");
            return;
        }
        try {
            PendingIntent request =
                    MediaStore.createTrashRequest(getContentResolver(), uris(items), toTrash);
            startIntentSenderForResult(
                    request.getIntentSender(), toTrash ? TRASH : RESTORE, null, 0, 0, 0);
        } catch (Exception ex) {
            toast("O Android não permitiu essa ação.");
        }
    }

    private void emptyBin() {
        // Only the unfiltered trash can offer the bulk action.
        if (!inBin() || searching || inSelection() || !ready || library.isEmpty()) return;
        deletion.ask(library, true);
    }

    void deleteForever(List<Photo> items) {
        if (viewer != null) viewer.pause();
        deletion.ask(items, false);
    }

    void deletionFinished(Set<String> deleted, String message) {
        if (isDestroyed()) return;
        if (!deleted.isEmpty()) {
            if (favorites.removeAll(deleted)) saveSet("favorites", favorites);
            if (archive.removeAll(deleted)) saveSet("archive", archive);
            for (String album : albums) {
                String key = "a:" + album;
                Set<String> members = names(key);
                if (members.removeAll(deleted)) saveSet(key, members);
            }
            library.removeIf(p -> deleted.contains(p.id));
            photos.clear();
            finishChange(true);
        }
        if (message != null) toast(message);
        load();
    }

    void info(Photo p) {
        String date =
                p.timestamp > 0
                        ? p.when.format(Photos.FULL) + "  ·  " + p.when.format(Photos.TIME)
                        : "Data indisponível";
        String shape = p.width > 0 ? p.width + " × " + p.height + " px\n" : "";
        String size = p.bytes > 0 ? Formatter.formatFileSize(this, p.bytes) + "  ·  " : "";
        note(
                p.video() ? "Detalhes do vídeo" : "Detalhes da foto",
                p.name
                        + "\n\n"
                        + date
                        + "\n"
                        + p.folder
                        + "\n\n"
                        + shape
                        + size
                        + p.mime.replace("image/", "").replace("video/", "").toUpperCase(Photos.BR)
                        + (p.video() && p.duration > 0 ? "  ·  " + Photos.clock(p.duration) : ""));
    }

    void share(List<Photo> items) {
        if (items.isEmpty()) return;
        Intent i = new Intent(items.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE);
        i.setType(
                items.stream().allMatch(Photo::video)
                        ? "video/*"
                        : items.stream().anyMatch(Photo::video) ? "*/*" : "image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ClipData clip =
                ClipData.newUri(
                        getContentResolver(), getString(R.string.app_name), items.get(0).uri);
        for (int x = 1; x < items.size(); x++) clip.addItem(new ClipData.Item(items.get(x).uri));
        i.setClipData(clip);
        if (items.size() == 1) i.putExtra(Intent.EXTRA_STREAM, items.get(0).uri);
        else i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris(items));
        try {
            startActivity(Intent.createChooser(i, "Compartilhar arquivos"));
        } catch (Exception ex) {
            toast("Não foi possível compartilhar. Tente selecionar menos itens.");
        }
    }

    void print(List<Photo> items) {
        print(items, null);
    }

    void print(List<Photo> items, Bitmap frame) {
        if (items.isEmpty()) return;
        PrintManager pm = getSystemService(PrintManager.class);
        if (pm == null) {
            toast("Serviço de impressão indisponível.");
            return;
        }
        Photo p = items.get(0);
        PrintAttributes.MediaSize page = PrintAttributes.MediaSize.ISO_A4;
        if (frame != null ? frame.getWidth() > frame.getHeight() : p.width > p.height)
            page = page.asLandscape();
        try {
            pm.print(
                    getString(R.string.app_name) + " • " + count(items.size()),
                    new PhotoPrint(this, items, frame),
                    new PrintAttributes.Builder()
                            .setMediaSize(page)
                            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                            .build());
        } catch (Exception e) {
            toast("Não foi possível abrir a impressão.");
        }
    }

    private int scrollRow, scrollTop;

    private void open(Photo p) {
        hideKeyboard();
        scrollRow = list == null ? 0 : list.getFirstVisiblePosition();
        scrollTop = list == null || list.getChildCount() == 0 ? 0 : list.getChildAt(0).getTop();
        viewer = new Viewer(this, new ArrayList<>(visible), visible.indexOf(p));
        render(false);
    }

    void closeViewer() {
        if (viewer != null) viewer.dispose();
        viewer = null;
        editor = null;
        render(false);
        if (list != null)
            list.setSelectionFromTop(
                    Math.min(scrollRow, Math.max(0, list.getCount() - 1)), scrollTop);
    }

    void edit(Photo photo, Bitmap original) {
        editor = new Editor(this, photo, original);
        root.addView(editor);
        editor.resize();
    }

    void closeEditor() {
        if (editor != null) root.removeView(editor);
        editor = null;
    }

    void movieSaved() {
        if (isDestroyed()) return;
        toast("Vídeo salvo em Filmes/Galeria de Fotos.");
        load();
    }

    void saved(boolean edit, Uri uri) {
        if (isDestroyed()) return;
        if (edit) closeEditor();
        toast(
                edit
                        ? "Cópia salva em Imagens/Galeria de Fotos."
                        : "Print salvo em Imagens/Galeria de Fotos.");
        load();
    }
}
