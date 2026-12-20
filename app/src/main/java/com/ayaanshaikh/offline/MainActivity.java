package com.ayaanshaikh.offline;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int BG = MusicStyle.BACKGROUND;
    private static final int PANEL = 0xFF181824;
    private static final int LINE = MusicStyle.LINE;
    private static final int INK = MusicStyle.TEXT;
    private static final int MUTED = MusicStyle.MUTED;
    private static final int GREEN = MusicStyle.ACCENT;
    private static final int AMBER = 0xFFE6BF95;
    private static final ExecutorService ACCOUNT_IO = Executors.newSingleThreadExecutor();

    private static final int TRACK_PAGE_SIZE = 60;

    private enum Page { SOURCES, VAULT, LOG, SETTINGS }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat time = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private OfflineStore store;
    private SpotifySource spotify;
    private Page page = Page.SOURCES;
    private OfflineStore.Playlist selected;
    private Object rendered;
    private TextView network, pulse, downloadLabel;
    private LinearLayout body, tabs, downloadRow;
    private GlassPlayer player, expandedPlayer;
    private Dialog nowPlaying;
    private DownloadRing downloadRing;
    private SyncJob.DownloadProgress renderedDownload;
    private ScrollView scroll;
    private PlaybackService playback;
    private boolean bound;
    private int trackPage;
    private String libraryQuery = "";

    private final ServiceConnection playerConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            playback = ((PlaybackService.LocalBinder) binder).service();
            updatePlayer();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            playback = null;
            updatePlayer();
        }
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateChrome();
            updateBody(false);
            updatePlayer();
            main.postDelayed(this, 1400);
        }
    };

    private final Runnable downloadTick = new Runnable() {
        @Override public void run() {
            updateDownload();
            main.postDelayed(this, 300);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setSystemUiVisibility(0);
        store = OfflineStore.get(this);
        spotify = new SpotifySource(this);
        setContentView(screen());
        if (state != null) {
            page = Page.valueOf(state.getString("page", "SOURCES"));
            libraryQuery = state.getString("libraryQuery", "");
            String key = state.getString("playlist");
            for (var playlist : store.playlists()) if (playlist.link().key().equals(key)) selected = playlist;
        }
        selectPage(page, selected);
        handleCallback(getIntent());
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("page", page.name());
        state.putString("libraryQuery", libraryQuery);
        if (selected != null) state.putString("playlist", selected.link().key());
        super.onSaveInstanceState(state);
    }

    @Override protected void onStart() {
        super.onStart();
        bound = bindService(new Intent(this, PlaybackService.class), playerConnection, Context.BIND_AUTO_CREATE);
        SyncJob.onOpen(this);
        main.post(tick);
        main.post(downloadTick);
    }

    @Override protected void onStop() {
        main.removeCallbacks(tick);
        main.removeCallbacks(downloadTick);
        if (bound) unbindService(playerConnection);
        bound = false;
        playback = null;
        if (nowPlaying != null) nowPlaying.dismiss();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (nowPlaying != null) nowPlaying.dismiss();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (selected != null || page != Page.SOURCES) selectPage(Page.SOURCES, null);
        else super.onBackPressed();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleCallback(intent);
    }

    private void handleCallback(Intent intent) {
        Uri callback = intent.getData();
        if (!Intent.ACTION_VIEW.equals(intent.getAction()) || callback == null) return;
        intent.setData(null);
        ACCOUNT_IO.execute(() -> {
            try {
                spotify.complete(callback);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    toast("Spotify connected");
                    SyncJob.request(this, true);
                    selectPage(Page.SETTINGS, null);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isDestroyed()) toast(e instanceof java.io.IOException ? e.getMessage() : "Spotify connection failed");
                });
            }
        });
    }

    private View screen() {
        LinearLayout root = column();
        root.setBackground(MusicStyle.atmosphere());
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int left, top, right, bottom;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                var bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(left, top, right, bottom);
            return insets;
        });

        LinearLayout header = row();
        header.setPadding(dp(24), dp(8), dp(18), dp(8));
        TextView brand = label("offline", 23, INK, true);
        brand.setLetterSpacing(-.035f);
        LinearLayout identity = row();
        identity.addView(brand);
        TextView version = label("  /  " + BuildConfig.VERSION_NAME, 10, MUTED, false);
        identity.addView(version);
        header.addView(identity, weighted());
        network = label("", 10, GREEN, false);
        network.setPadding(dp(8), dp(6), dp(8), dp(6));
        header.addView(network);
        header.addView(iconButton("settings", "Settings", () -> selectPage(Page.SETTINGS, null)));
        root.addView(header);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        body = column();
        body.setPadding(dp(24), dp(18), dp(24), dp(24));
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        player = new GlassPlayer(this, () -> playback, false, this::showNowPlaying);
        player.setVisibility(View.GONE);
        var playerLayout = new LinearLayout.LayoutParams(-1, -2);
        playerLayout.setMargins(dp(12), dp(4), dp(12), dp(8));
        root.addView(player, playerLayout);
        tabs = row();
        tabs.setBackground(MusicStyle.glass(this, true));
        tabs.setPadding(dp(8), dp(4), dp(8), dp(4));
        var dockLayout = new LinearLayout.LayoutParams(-1, dp(68));
        dockLayout.setMargins(dp(24), dp(4), dp(24), dp(12));
        root.addView(tabs, dockLayout);
        return root;
    }

    private void selectPage(Page target, OfflineStore.Playlist playlist) {
        View focus = getCurrentFocus();
        if (focus instanceof EditText) getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(), 0);
        page = target;
        selected = playlist;
        trackPage = 0;
        rendered = null;
        tabs.removeAllViews();
        nav("Discover", "home", Page.SOURCES);
        nav("Library", "library", Page.VAULT);
        FrameLayout center = new FrameLayout(this);
        RecordArt disc = new RecordArt(this, false);
        disc.setTrack("Offline");
        center.addView(disc, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
        center.setContentDescription("Now playing");
        click(center, this::showNowPlaying);
        tabs.addView(center, new LinearLayout.LayoutParams(dp(52), dp(56)));
        nav("Activity", "activity", Page.LOG);
        nav("Settings", "settings", Page.SETTINGS);
        scroll.scrollTo(0, 0);
        updateChrome();
        updateBody(true);
        updatePlayer();
        MusicStyle.enter(body);
    }

    private void nav(String text, String icon, Page target) {
        LinearLayout item = column();
        item.setGravity(Gravity.CENTER);
        boolean active = page == target;
        if (active) item.setBackground(MusicStyle.ripple(this, 0x229F85E5, 20));
        android.widget.ImageView image = new android.widget.ImageView(this);
        image.setImageDrawable(new MusicIcon(icon, active ? GREEN : MUTED));
        item.addView(image, new LinearLayout.LayoutParams(dp(21), dp(21)));
        TextView caption = label(text, 9, active ? INK : MUTED, active);
        caption.setPadding(0, dp(4), 0, 0);
        item.addView(caption);
        item.setContentDescription(text);
        item.setSelected(active);
        click(item, () -> selectPage(target, null));
        tabs.addView(item, new LinearLayout.LayoutParams(0, dp(56), 1));
    }

    private void updateChrome() {
        boolean wifi = SyncJob.wifi(this);
        network.setText(wifi ? "● Wi-Fi" : "○ Offline");
        network.setTextColor(wifi ? GREEN : MUTED);
        if (pulse != null) {
            pulse.setText(SyncJob.status(wifi));
        }
    }

    private void updateBody(boolean force) {
        List<?> state;
        if (page == Page.SOURCES && selected != null) {
            var refreshed = store.playlists().stream().filter(p -> p.link().equals(selected.link())).findFirst();
            if (refreshed.isEmpty()) {
                selectPage(Page.SOURCES, null);
                return;
            }
            selected = refreshed.get();
            state = List.of(selected, store.songs(selected.link().key()));
        } else if (page == Page.SOURCES) {
            state = store.playlists();
        } else if (page == Page.VAULT) {
            state = store.library();
        } else if (page == Page.LOG) {
            state = store.events();
        } else {
            state = List.of(spotify.connected(), spotify.clientId());
        }
        if (!force && state.equals(rendered)) return;
        rendered = state;
        body.removeAllViews();
        pulse = null;
        downloadRow = null;
        renderedDownload = null;
        switch (page) {
            case SOURCES -> {
                if (selected == null) sources();
                else playlist();
            }
            case VAULT -> vault();
            case LOG -> log();
            case SETTINGS -> settings();
        }
        updateChrome();
        updateDownload();
    }

    private void addDownloadIndicator(LinearLayout parent) {
        downloadRow = row();
        downloadRow.setPadding(0, dp(8), 0, 0);
        downloadRing = new DownloadRing(this, GREEN, LINE);
        downloadRing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        downloadRow.addView(downloadRing, new LinearLayout.LayoutParams(dp(28), dp(28)));
        downloadLabel = label("", 12, INK, false);
        downloadLabel.setPadding(dp(10), 0, 0, 0);
        downloadLabel.setMaxLines(2);
        downloadLabel.setEllipsize(TextUtils.TruncateAt.END);
        downloadRow.addView(downloadLabel, weighted());
        downloadRow.setVisibility(View.GONE);
        parent.addView(downloadRow);
    }

    private void updateDownload() {
        if (downloadRow == null) return;
        var progress = SyncJob.downloadProgress();
        if (java.util.Objects.equals(progress, renderedDownload)) return;
        renderedDownload = progress;
        downloadRow.setVisibility(progress == null ? View.GONE : View.VISIBLE);
        if (progress == null) return;
        int percent = progress.percent();
        downloadRing.setProgress(percent);
        String amount = percent >= 0 ? percent + "%" : progress.received() > 0
                ? android.text.format.Formatter.formatShortFileSize(this, progress.received()) : "Connecting…";
        downloadLabel.setText(String.format(Locale.ROOT, "%s · %s", amount, progress.title()));
    }

    private void sources() {
        heading("YOUR DAILY SOUNDTRACK", "Music, uninterrupted.", "Your playlists. Always within reach.");
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(MusicStyle.glass(this, true));
        hero.setPadding(dp(20), dp(20), dp(12), dp(20));
        RecordArt art = new RecordArt(this, true);
        art.setTrack("Offline collection");
        hero.addView(art, new FrameLayout.LayoutParams(dp(136), dp(136), Gravity.END | Gravity.CENTER_VERTICAL));
        LinearLayout copy = column();
        TextView kicker = label("MADE TO GO WITH YOU", 9, GREEN, true);
        kicker.setLetterSpacing(.10f);
        copy.addView(kicker);
        TextView title = label("Your music.\nNo limits on where.", 23, INK, true);
        title.setPadding(0, dp(12), 0, dp(10));
        copy.addView(title);
        TextView stats = label(store.library().size() + " songs saved", 12, MUTED, false);
        copy.addView(stats);
        copy.addView(button("Open library  →", false, () -> selectPage(Page.VAULT, null)));
        hero.addView(copy, new FrameLayout.LayoutParams(-1, -2));
        // Reserve room for the record at large text sizes instead of drawing text over it.
        copy.setPadding(0, 0, dp(112), 0);
        body.addView(hero, cardLayout());
        LinearLayout actions = row();
        actions.addView(button("+ Add playlist", true, this::addPlaylist), weighted());
        actions.addView(button("Sync now", false, this::syncNow), weighted());
        body.addView(actions, cardLayout());
        section("Your playlists", store.playlists().size() + " connected");
        var playlists = store.playlists();
        if (playlists.isEmpty()) empty("Your collection starts here", "Add a public YouTube Music or Spotify playlist. New songs will be saved on Wi-Fi.");
        for (var entry : playlists) {
            LinearLayout tile = row();
            tile.setPadding(dp(12), dp(12), dp(14), dp(12));
            tile.setBackground(MusicStyle.glass(this, false));
            RecordArt cover = new RecordArt(this, false); cover.setTrack(entry.title());
            tile.addView(cover, new LinearLayout.LayoutParams(dp(60), dp(60)));
            LinearLayout meta = column(); meta.setPadding(dp(12), 0, dp(8), 0);
            TextView source = label(entry.link().source().equals("spotify") ? "SPOTIFY" : "YOUTUBE MUSIC", 9, GREEN, true);
            source.setLetterSpacing(.10f); meta.addView(source);
            TextView name = label(entry.title(), 17, INK, true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);meta.addView(name);
            String status = entry.checked() == 0 ? "Waiting for first sync" : entry.status().equals("synced") ? "Updated " + when(entry.checked()) : entry.status();
            meta.addView(label(status, 11, MUTED, false));
            tile.addView(meta, weighted());tile.addView(label("›", 24, MUTED, false));
            click(tile, () -> selectPage(Page.SOURCES, entry));body.addView(tile, cardLayout());
        }
        LinearLayout status = card();
        status.addView(label("Playlist sync", 13, INK, true));
        pulse = label("", 12, MUTED, false);pulse.setMaxLines(2);status.addView(pulse);
        addDownloadIndicator(status);body.addView(status, cardLayout());
    }

    private void playlist() {
        String status = selected.checked() == 0 ? "Awaiting first sync" : selected.status();
        body.addView(button("‹  Your playlists", false, () -> selectPage(Page.SOURCES, null)), cardLayout());
        RecordArt cover = new RecordArt(this, false);cover.setTrack(selected.title());
        var coverLayout = new LinearLayout.LayoutParams(dp(142), dp(142));coverLayout.gravity = Gravity.CENTER_HORIZONTAL;coverLayout.bottomMargin = dp(18);body.addView(cover, coverLayout);
        heading(selected.link().source().equals("spotify") ? "SPOTIFY PLAYLIST" : "YOUTUBE MUSIC PLAYLIST", selected.title(), status);
        var songs = store.songs(selected.link().key());
        long saved = songs.stream().filter(s -> s.file() != null).count();
        if (selected.checked() != 0) {
            body.addView(label(saved + " / " + songs.size() + " available offline", 12, GREEN, true), cardLayout());
        }
        LinearLayout actions = row();
        actions.addView(button("← Playlists", false, () -> selectPage(Page.SOURCES, null)), weighted());
        actions.addView(button("Open source", false, () -> launch(Uri.parse(selected.link().url()))), weighted());
        actions.addView(button("Untrack", false, this::untrack), weighted());
        body.addView(actions, cardLayout());
        LinearLayout syncStatus = card();
        pulse = label("", 12, MUTED, false);
        syncStatus.addView(pulse);
        addDownloadIndicator(syncStatus);
        body.addView(syncStatus, cardLayout());
        body.addView(button("Sync now", true, this::syncNow), cardLayout());
        if (songs.isEmpty() && "synced".equals(selected.status())) {
            empty("No tracks found", "This playlist returned no available tracks.");
        }
        tracks(songs);
    }

    private void vault() {
        var all = store.library();
        heading("YOUR COLLECTION", "Library", all.size() + " songs · available offline");
        LinearLayout search = row();
        search.setPadding(dp(12), dp(2), dp(12), dp(2));
        search.setBackground(MusicStyle.glass(this, false));
        android.widget.ImageView searchIcon = new android.widget.ImageView(this);
        searchIcon.setImageDrawable(new MusicIcon("search", MUTED));
        searchIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        search.addView(searchIcon, new LinearLayout.LayoutParams(dp(22), dp(22)));
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setTextSize(14);
        field.setTextColor(INK);
        field.setHintTextColor(MUTED);
        field.setBackgroundColor(Color.TRANSPARENT);
        field.setPadding(dp(12), dp(14), dp(8), dp(14));
        field.setHint("Search songs or artists");
        field.setContentDescription("Search library");
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        field.setText(libraryQuery);
        search.addView(field, weighted());
        body.addView(search, cardLayout());
        if (!all.isEmpty()) body.addView(button("Play collection", true, () -> playSong(all.get(0))), cardLayout());
        LinearLayout results = column();
        body.addView(results);
        renderLibraryResults(results, all);
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                libraryQuery = text.toString();
                trackPage = 0;
                renderLibraryResults(results, all);
            }
            @Override public void afterTextChanged(android.text.Editable text) { }
        });
        field.setOnEditorActionListener((view, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(), 0);
            field.clearFocus();
            return true;
        });
        body.setFocusableInTouchMode(true);
        body.requestFocus();
    }

    private void renderLibraryResults(LinearLayout results, List<OfflineStore.Song> all) {
        var songs = all.stream().filter(song -> libraryQuery.isBlank() ||
                (song.title() + " " + song.artist()).toLowerCase(Locale.ROOT).contains(libraryQuery.trim().toLowerCase(Locale.ROOT))).toList();
        results.removeAllViews();
        section(libraryQuery.isBlank() ? "All songs" : "Search results", Integer.toString(songs.size()), results);
        if (all.isEmpty()) empty("A little quiet in here", "Add a playlist on Discover. Your downloaded music will live here, ready for wherever you go.", results);
        else if (songs.isEmpty()) empty("No songs found", "Try another song title or artist.", results);
        tracks(songs, results);
    }

    private void tracks(List<OfflineStore.Song> songs) { tracks(songs, body); }

    private void tracks(List<OfflineStore.Song> songs, LinearLayout parent) {
        if (songs.isEmpty()) return;
        int pages = (songs.size() + TRACK_PAGE_SIZE - 1) / TRACK_PAGE_SIZE;
        trackPage = Math.min(trackPage, pages - 1);
        int start = trackPage * TRACK_PAGE_SIZE;
        int end = Math.min(start + TRACK_PAGE_SIZE, songs.size());
        for (int i = start; i < end; i++) trackRow(songs.get(i), parent);
        if (pages == 1) return;
        var controls = row();
        var earlier = button("‹ previous", false, () -> changeTrackPage(-1));
        earlier.setEnabled(trackPage > 0);
        if (!earlier.isEnabled()) earlier.setAlpha(.4f);
        controls.addView(earlier, weighted());
        var count = label((trackPage + 1) + " / " + pages, 11, MUTED, true);
        controls.addView(count);
        var later = button("next ›", false, () -> changeTrackPage(1));
        later.setEnabled(trackPage + 1 < pages);
        if (!later.isEnabled()) later.setAlpha(.4f);
        controls.addView(later, weighted());
        parent.addView(controls);
    }

    private void changeTrackPage(int direction) {
        trackPage += direction;
        updateBody(true);
        scroll.scrollTo(0, 0);
    }

    private void trackRow(OfflineStore.Song song, LinearLayout parent) {
        LinearLayout tile = row();
        tile.setPadding(0, dp(8), 0, dp(8));
        RecordArt cover = new RecordArt(this, false);
        cover.setTrack(song.title());
        var coverLayout = new LinearLayout.LayoutParams(dp(48), dp(48));
        coverLayout.rightMargin = dp(12);
        tile.addView(cover, coverLayout);
        LinearLayout meta = column();
        var title = label(song.title(), 14, INK, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        meta.addView(title);
        var subtitle = label(song.artist().isEmpty() ? song.status() : song.artist(), 12, MUTED, false);
        subtitle.setMaxLines(1);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        meta.addView(subtitle);
        tile.addView(meta, weighted());
        boolean match = "match needed".equals(song.status());
        if (song.file() != null) {
            tile.addView(iconButton("play", "Play " + song.title(), () -> playSong(song)));
            click(tile, () -> playSong(song));
        } else if (match) {
            tile.addView(button("match", false, () -> match(song)));
        } else {
            var status = label("retry queued".equals(song.status()) ? "RETRY" : "QUEUED", 10, AMBER, true);
            status.setPadding(dp(8), 0, 0, 0);
            tile.addView(status);
        }
        parent.addView(tile);
        parent.addView(rule());
    }

    private void log() {
        heading("KEEPING YOU UP TO DATE", "Activity", "Downloads, playlist updates, and anything that needs your attention.");
        var events = store.events();
        if (events.isEmpty()) empty("No events yet", "Sync activity will appear here.");
        for (var event : events) {
            LinearLayout line = row();
            line.setGravity(Gravity.TOP);
            line.setPadding(0, dp(8), 0, dp(8));
            TextView timestamp = label(when(event.at()), 11, GREEN, true);
            line.addView(timestamp, new LinearLayout.LayoutParams(dp(61), -2));
            line.addView(label(event.message(), 12, INK, false), weighted());
            body.addView(line);
            body.addView(rule());
        }
    }

    private void settings() {
        heading("MAKE IT YOURS", "Settings", "Your accounts, downloads, and listening preferences.");
        LinearLayout account = card();
        account.addView(label("Spotify  ·  " + (spotify.connected() ? "Connected" : "Connect your account"), 13, GREEN, true));
        account.addView(label("Create a Spotify developer app, register this redirect URI, and enter its Client ID.", 13, MUTED, false));
        TextView redirect = label(SpotifySource.REDIRECT, 12, INK, false);
        redirect.setTextIsSelectable(true);
        account.addView(redirect);
        account.addView(button(spotify.connected() ? "Reconnect Spotify" : "Connect Spotify", false, this::connectSpotify));
        if (spotify.connected()) account.addView(button("Disconnect Spotify", false, this::disconnectSpotify));
        body.addView(account, cardLayout());
        LinearLayout sync = card();
        sync.addView(label("Smart downloads", 13, GREEN, true));
        sync.addView(label("Checks about once an hour. Android may defer checks on low battery or low storage.", 13, MUTED, false));
        sync.addView(button("Retry failed downloads", false, () -> {
            store.retry();
            SyncJob.request(this, false);
            toast("Retries queued for Wi-Fi");
        }));
        body.addView(sync, cardLayout());
    }

    private ImageButton iconButton(String icon, String description, Runnable action) {
        ImageButton button = new ImageButton(this);
        button.setImageDrawable(new MusicIcon(icon, INK));
        button.setContentDescription(description);
        button.setPadding(dp(13), dp(13), dp(13), dp(13));
        button.setBackground(MusicStyle.ripple(this, 0, 24));
        button.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        click(button, action);
        return button;
    }

    private void section(String title, String detail) { section(title, detail, body); }

    private void section(String title, String detail, LinearLayout parent) {
        LinearLayout row = row();
        row.setPadding(0, dp(14), 0, dp(16));
        row.addView(label(title, 20, INK, true), weighted());
        row.addView(label(detail, 11, MUTED, false));
        parent.addView(row);
    }

    private void heading(String eyebrow, String title, String detail) {
        TextView overline = label(eyebrow, 11, GREEN, true);
        overline.setLetterSpacing(.12f);
        overline.setPadding(0, 0, 0, dp(10));
        body.addView(overline);
        TextView name = label(title, 32, INK, true);
        name.setPadding(0, dp(4), 0, dp(2));
        name.setMaxLines(3);
        name.setEllipsize(TextUtils.TruncateAt.END);
        body.addView(name);
        TextView summary = label(detail, 13, MUTED, false);
        summary.setPadding(0, dp(8), 0, dp(24));
        body.addView(summary);
    }

    private void empty(String title, String detail) { empty(title, detail, body); }

    private void empty(String title, String detail, LinearLayout parent) {
        LinearLayout panel = card();
        RecordArt art = new RecordArt(this, false);
        art.setTrack(title);
        var artParams = new LinearLayout.LayoutParams(dp(64), dp(64));
        artParams.bottomMargin = dp(12);
        panel.addView(art, artParams);
        panel.addView(label(title, 19, INK, true));
        panel.addView(label(detail, 13, MUTED, false));
        parent.addView(panel, cardLayout());
    }

    private void showNowPlaying() {
        if (nowPlaying != null) return;
        if (playback == null) { toast("Choose a downloaded song from Library to start listening"); return; }
        var state = playback.now();
        if (state.file().isEmpty() && state.error().isEmpty()) { toast("Choose a downloaded song from Library to start listening"); return; }

        Dialog dialog = new Dialog(this, R.style.OfflinePlayerSheet);
        GlassPlayer sheet = new GlassPlayer(this, () -> playback, true, dialog::dismiss);
        ScrollView content = new ScrollView(this);
        content.setFillViewport(true);
        content.addView(sheet, new ScrollView.LayoutParams(-1, -2));
        dialog.setContentView(content);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(ignored -> {
            nowPlaying = null;
            expandedPlayer = null;
        });
        nowPlaying = dialog;
        expandedPlayer = sheet;
        sheet.render(state);

        var window = dialog.getWindow();
        window.setBackgroundDrawable(MusicStyle.atmosphere());
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(.7f);
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        var attributes = window.getAttributes();
        attributes.y = 0;
        window.setAttributes(attributes);
        window.setLayout(-1, -1);

        dialog.show();
        window.setLayout(-1, -1);
        content.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        content.requestApplyInsets();
        MusicStyle.enter(sheet);
    }

    private void updatePlayer() {
        var state = playback == null ? null : playback.now();
        if (state == null || (state.file().isEmpty() && state.error().isEmpty())) {
            player.setVisibility(View.GONE);
            if (nowPlaying != null) nowPlaying.dismiss();
            return;
        }
        if (player.getVisibility() != View.VISIBLE) { player.setVisibility(View.VISIBLE); MusicStyle.enter(player); }
        player.render(state);
        if (expandedPlayer != null) expandedPlayer.render(state);
    }

    private void addPlaylist() {
        input("Add playlist", "Paste a playlist URL", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
                value -> {
                    PlaylistLink link = PlaylistLink.parse(value);
                    if (!store.add(link)) throw new IllegalArgumentException("Playlist already tracked");
                    SyncJob.request(this, false);
                    updateBody(true);
                    if (PlaylistLink.SPOTIFY.equals(link.source()) && !spotify.connected()) {
                        toast("Playlist added. Connect Spotify in Settings.");
                    } else {
                        toast(SyncJob.wifi(this) ? "Starting playlist sync" : "Waiting for unmetered Wi-Fi");
                    }
                });
    }

    private void untrack() {
        var playlist = selected;
        new AlertDialog.Builder(this).setTitle("Untrack playlist?")
                .setMessage("Saved audio stays in your vault.")
                .setNegativeButton("Cancel", null).setPositiveButton("Untrack", (dialog, which) -> {
                    store.remove(playlist.link());
                    SyncJob.cancelIfEmpty(this);
                    selectPage(Page.SOURCES, null);
                }).show();
    }

    private void match(OfflineStore.Song song) {
        input("Match " + song.title(), "Paste a YouTube video URL", "", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI, value -> {
            String video = PlaylistLink.videoId(value);
            if (video == null) throw new IllegalArgumentException("Paste a valid YouTube video URL");
            if (!store.setMatch(song, video)) throw new IllegalStateException("This match has already changed.");
            SyncJob.request(this, false);
            updateBody(true);
        });
    }

    private void connectSpotify() {
        input("Connect Spotify", "Spotify Client ID", spotify.clientId(),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
                value -> launch(spotify.authorize(value)));
    }

    private void disconnectSpotify() {
        new AlertDialog.Builder(this).setTitle("Disconnect Spotify?")
                .setMessage("Your Spotify playlists are removed from Offline. Saved audio stays in your vault.")
                .setNegativeButton("Cancel", null).setPositiveButton("Disconnect", (dialog, which) -> {
                    spotify.disconnect(store);
                    SyncJob.cancelIfEmpty(this);
                    updateBody(true);
                }).show();
    }

    private void syncNow() {
        if (store.playlists().isEmpty()) {
            toast("Add a playlist first");
            return;
        }
        SyncJob.request(this, true);
        updateChrome();
        toast(SyncJob.wifi(this) ? "Starting sync" : "Waiting for unmetered Wi-Fi");
    }

    private void playSong(OfflineStore.Song song) {
        startForegroundService(new Intent(this, PlaybackService.class).setAction(PlaybackService.PLAY)
                .putExtra(PlaybackService.FILE, song.file()).putExtra(PlaybackService.PLAYLIST, song.playlist()));
        main.postDelayed(this::updatePlayer, 200);
    }

    private void launch(Uri uri) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
        catch (android.content.ActivityNotFoundException e) { toast("Install a browser to open this link"); }
    }

    private interface InputAction { void submit(String value) throws Exception; }

    private void input(String title, String hint, String initial, int type, InputAction action) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(type);
        field.setHint(hint);
        field.setText(initial);
        LinearLayout padding = column();
        padding.setPadding(dp(20), dp(5), dp(20), 0);
        padding.addView(field);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setView(padding)
                .setNegativeButton("Cancel", null).setPositiveButton("Continue", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                action.submit(field.getText().toString().trim());
                dialog.dismiss();
            } catch (Exception e) {
                field.setError(e.getMessage() == null ? "Could not complete this request" : e.getMessage());
            }
        }));
        dialog.show();
    }

    private String when(long millis) { return millis == 0 ? "pending" : time.format(new Date(millis)); }
    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout column() {
        var view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }
    private LinearLayout row() {
        var view = new LinearLayout(this);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }
    private LinearLayout.LayoutParams weighted() { return new LinearLayout.LayoutParams(0, -2, 1); }
    private LinearLayout.LayoutParams cardLayout() {
        var params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(10);
        return params;
    }
    private View rule() {
        View line = new View(this);
        line.setBackgroundColor(LINE);
        line.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(1)));
        return line;
    }
    private LinearLayout card() {
        var view = column();
        view.setPadding(dp(13), dp(12), dp(13), dp(12));
        view.setBackground(MusicStyle.glass(this, false));
        return view;
    }
    private GradientDrawable box(int color, int stroke) {
        var shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(22));
        shape.setStroke(dp(1), stroke);
        return shape;
    }
    private TextView label(String text, int size, int color, boolean bold) {
        var view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        view.setIncludeFontPadding(false);
        return view;
    }
    private TextView button(String text, boolean primary, Runnable action) {
        var view = label(text, 13, primary ? GREEN : INK, true);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(48));
        view.setPadding(dp(8), dp(5), dp(8), dp(5));
        if (primary) view.setBackground(MusicStyle.glass(this, false));
        click(view, action);
        return view;
    }
    private void click(View view, Runnable action) {
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
        MusicStyle.pressFeedback(view);
        view.setForeground(MusicStyle.ripple(this, 0, 24));
    }
}
