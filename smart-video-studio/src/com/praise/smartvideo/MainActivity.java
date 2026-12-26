package com.praise.smartvideo;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.InputType;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    static final String VERSION_NAME = "1.0";
    static final int VERSION_CODE = 1;
    static final String UPDATE_URL = "https://raw.githubusercontent.com/Thetechfluencer/teaching-studio-android/main/smart-video-studio/releases/version.json";
    static final int REQ_RECORD = 1, REQ_PERM = 2, REQ_PICK_EDIT = 3, REQ_PICK_COMPRESS = 4, REQ_PICK_JOIN = 5, REQ_PICK_BATCH = 6;

    LinearLayout root, content;
    TextView titleView, statusView;
    Handler handler = new Handler(Looper.getMainLooper());
    boolean dark = true;
    int BG, CARD, FG, MUTED, ACCENT;
    String screen = "home";

    // recorder choices
    int recQuality = 720, recFps = 30, recCountdown = 3, recMaxMin = 0;
    boolean recMic = true, recFloating = false;
    TextView recTimerView;
    Runnable recTick;

    // library
    static class Item { Uri uri; String name; long size, date, durationMs; int w, h; String kind; }
    List<Item> library = new ArrayList<>();
    String libFilter = "All", libSearch = "";
    int libSort = 0; // 0 newest 1 name 2 size

    // compress
    Item compItem;
    List<Item> batchQueue = new ArrayList<>();
    int compPreset = 0; //0 smart 1 high 2 balanced 3 smaller 4 custom target
    int compMaxSide = 0; //0 keep
    boolean compHevc = false, compMute = false;
    double compTargetMb = 0;

    // editor
    Item editItem;
    VideoView videoView;
    SeekBar playSeek, trimStartSeek, trimEndSeek;
    TextView playTimeView, segView;
    List<long[]> segments = new ArrayList<>(); // ms [start,end] on editItem, plus joinUri segments appended separately
    List<Transcoder.Segment> joinSegments = new ArrayList<>();
    float editSpeed = 1f;
    int editRotate = 0, editAspect = 0, editExportPreset = 0;
    boolean editFlip = false, editMute = false;
    float editCrop = 0f;
    String editOverlay = "";
    Deque<String> undoStack = new ArrayDeque<>(), redoStack = new ArrayDeque<>();
    Runnable playTick;

    SharedPreferences prefs() { return getSharedPreferences("svs", MODE_PRIVATE); }

    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dark = prefs().getBoolean("dark", true);
        applyColors();
        recQuality = prefs().getInt("recQuality", 720);
        buildShell();
        showHome();
        checkUpdates(false);
    }

    void applyColors() {
        if (dark) { BG = 0xFF0E1626; CARD = 0xFF1B2A44; FG = 0xFFFFFFFF; MUTED = 0xFFB9C6DD; ACCENT = 0xFFFFC107; }
        else { BG = 0xFFF4F7FC; CARD = 0xFFFFFFFF; FG = 0xFF12233F; MUTED = 0xFF4A5B75; ACCENT = 0xFF0D47A1; }
    }

    void buildShell() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        LinearLayout header = new LinearLayout(this); header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(8)); header.setGravity(Gravity.CENTER_VERTICAL);
        titleView = text("Smart Video Studio", 22, FG, true);
        header.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(smallBtn(dark ? "Light" : "Dark", v -> { dark = !dark; prefs().edit().putBoolean("dark", dark).apply(); applyColors(); buildShell(); refresh(); }));
        root.addView(header);
        statusView = text("", 13, MUTED, false); statusView.setPadding(dp(16), 0, dp(16), dp(6));
        root.addView(statusView);
        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(6), dp(16), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout nav = new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(CARD); nav.setPadding(dp(6), dp(6), dp(6), dp(10));
        String[][] tabs = {{"Home", "home"}, {"Record", "record"}, {"Edit", "edit"}, {"Compress", "compress"}, {"Library", "library"}};
        for (String[] t : tabs) {
            Button btn = smallBtn(t[0], v -> go(t[1]));
            nav.addView(btn, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        root.addView(nav);
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(0, in.getSystemWindowInsetTop(), 0, in.getSystemWindowInsetBottom());
            return in;
        });
    }

    void refresh() { go(screen); }
    void go(String s) {
        screen = s;
        stopPlayTick();
        switch (s) {
            case "record": showRecorder(); break;
            case "edit": showEditor(); break;
            case "compress": showCompress(); break;
            case "library": showLibrary(); break;
            case "settings": showSettings(); break;
            default: showHome();
        }
    }

    // ---------- UI helpers ----------
    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }
    Button smallBtn(String s, View.OnClickListener l) {
        Button b = new Button(this); b.setText(s); b.setTextSize(14); b.setAllCaps(false);
        b.setTextColor(FG); b.setBackground(round(CARD, 12)); b.setOnClickListener(l);
        b.setMinHeight(dp(44));
        return b;
    }
    Button bigBtn(String s, String sub, View.OnClickListener l) {
        Button b = new Button(this); b.setText(s + "\n" + sub); b.setTextSize(18); b.setAllCaps(false);
        b.setTextColor(dark ? 0xFF12233F : 0xFFFFFFFF); b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(round(ACCENT, 16)); b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(84));
        lp.setMargins(0, dp(6), 0, dp(6)); b.setLayoutParams(lp);
        return b;
    }
    GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radius)); return g;
    }
    LinearLayout card() {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(CARD, 16)); c.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(6), 0, dp(6)); c.setLayoutParams(lp);
        content.addView(c); return c;
    }
    void addText(LinearLayout c, String s, int sp, int color, boolean bold) { c.addView(text(s, sp, color, bold)); }
    Button rowBtn(LinearLayout c, String s, View.OnClickListener l) {
        Button b = smallBtn(s, l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(50));
        lp.setMargins(0, dp(4), 0, dp(4)); b.setLayoutParams(lp); c.addView(b); return b;
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    void status(String s) { statusView.setText(s); }
    void confirm(String title, String msg, Runnable yes) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg)
                .setPositiveButton("Yes", (d, w) -> yes.run()).setNegativeButton("Cancel", null).show();
    }
    void choose(String title, String[] options, java.util.function.IntConsumer pick) {
        new AlertDialog.Builder(this).setTitle(title).setItems(options, (d, w) -> pick.accept(w)).show();
    }

    // ---------- Home ----------
    void showHome() {
        content.removeAllViews();
        status(RecordingService.recording ? "● Recording " + Estimator.humanTime(RecordingService.elapsedMs()) : "Record • Edit • Compress — all on your phone, no account");
        content.addView(bigBtn("● Record Screen", "Teaching-board lessons, small files", v -> go("record")));
        content.addView(bigBtn("✂ Edit Video", "Trim, split, join, text, speed", v -> go("edit")));
        content.addView(bigBtn("⇩ Compress Video", "Smaller file, honest quality", v -> go("compress")));
        LinearLayout c = card();
        addText(c, "Your studio", 17, FG, true);
        loadLibrary();
        long total = 0; for (Item i : library) total += i.size;
        addText(c, library.size() + " videos in library • " + Estimator.humanSize(total) + " total\nFree storage: " + Estimator.humanSize(freeBytes()), 14, MUTED, false);
        rowBtn(c, "Open library", v -> go("library"));
        rowBtn(c, "Settings, storage & updates", v -> go("settings"));
        rowBtn(c, "Help & privacy", v -> helpDialog());
        if (!library.isEmpty()) {
            LinearLayout r = card();
            addText(r, "Recent", 17, FG, true);
            for (int i = 0; i < Math.min(4, library.size()); i++) addItemRow(r, library.get(i));
        }
    }

    long freeBytes() {
        try { StatFs sf = new StatFs(getFilesDir().getAbsolutePath()); return sf.getAvailableBytes(); }
        catch (Exception e) { return 0; }
    }

    void helpDialog() {
        new AlertDialog.Builder(this).setTitle("Help & privacy")
                .setMessage("Workflow: Record → Preview → Edit (optional) → Compress (optional) → Share.\n\n"
                        + "Everything happens on this phone. No account, no upload, no analytics. Screen recording always asks Android's permission first and shows a notification while recording — it can never record secretly.\n\n"
                        + "Compression truth: shrinking a video removes some information. Smart mode aims for a much smaller file that still looks excellent for teaching boards, but no app can guarantee 50% smaller with literally identical quality for every video. Compare the result; your original is never overwritten unless you choose Replace.\n\n"
                        + "Internal/device audio: Android restricts capturing other apps' sound, so v1.0 records your microphone or no audio. Student voices on a call are captured only through the speaker near your mic.\n\n"
                        + "Videos save to Movies/SmartVideoStudio and appear in your Gallery.")
                .setPositiveButton("OK", null).show();
    }

    // ---------- Recorder ----------
    void showRecorder() {
        content.removeAllViews();
        status("Screen recorder");
        LinearLayout c = card();
        recTimerView = text(RecordingService.recording
                ? (RecordingService.paused ? "❚❚ Paused " : "● Recording ") + Estimator.humanTime(RecordingService.elapsedMs())
                : "Not recording", 20, FG, true);
        c.addView(recTimerView);
        if (RecordingService.recording) {
            addText(c, RecordingService.curWidth + "×" + RecordingService.curHeight + " • est. "
                    + Estimator.humanSize(Estimator.estimateBytes(RecordingService.curBitrate, recMic ? 128000 : 0, RecordingService.elapsedMs() / 1000.0)) + " so far", 14, MUTED, false);
            rowBtn(c, RecordingService.paused ? "Resume" : "Pause", v -> { serviceAction(RecordingService.paused ? "RESUME" : "PAUSE"); handler.postDelayed(() -> showRecorder(), 400); });
            rowBtn(c, "Stop & save", v -> {
                serviceAction("STOP");
                handler.postDelayed(() -> { toast("Saved to Movies/SmartVideoStudio"); loadLibrary(); go("library"); }, 900);
            });
            startRecTick();
            return;
        }
        String preset = recQuality >= 4000 ? "Native resolution" : recQuality == 1080 ? "High 1080p" : recQuality == 480 ? "Small 480p" : "Teaching Board 720p (recommended)";
        rowBtn(c, "Preset: " + preset, v -> choose("Recording preset",
                new String[]{"Teaching Board 720p — crisp writing, small file", "High 1080p", "Small 480p — smallest file", "Native resolution"},
                w -> { recQuality = w == 0 ? 720 : w == 1 ? 1080 : w == 2 ? 480 : 4000; prefs().edit().putInt("recQuality", recQuality).apply(); showRecorder(); }));
        rowBtn(c, "Frame rate: " + recFps + " fps", v -> choose("Frame rate", new String[]{"24 fps — smaller", "30 fps — recommended", "60 fps — smoother, bigger"},
                w -> { recFps = w == 0 ? 24 : w == 1 ? 30 : 60; showRecorder(); }));
        rowBtn(c, "Audio: " + (recMic ? "Microphone" : "No audio"), v -> choose("Audio",
                new String[]{"Microphone (your voice)", "No audio", "Device/internal audio — why not?"},
                w -> {
                    if (w == 2) new AlertDialog.Builder(this).setTitle("Internal audio")
                            .setMessage("Android blocks most apps from capturing other apps' sound. Smart Video Studio v1.0 records your microphone clearly instead. For call audio, use the call app's own recording, or play sound through the speaker near the mic.")
                            .setPositiveButton("OK", null).show();
                    else { recMic = w == 0; showRecorder(); }
                }));
        rowBtn(c, "Countdown: " + recCountdown + "s", v -> choose("Countdown", new String[]{"None", "3 seconds", "5 seconds", "10 seconds"},
                w -> { recCountdown = w == 0 ? 0 : w == 1 ? 3 : w == 2 ? 5 : 10; showRecorder(); }));
        rowBtn(c, "Auto-stop: " + (recMaxMin == 0 ? "off" : recMaxMin + " min"), v -> choose("Maximum duration", new String[]{"Off", "30 minutes", "60 minutes", "90 minutes", "120 minutes"},
                w -> { recMaxMin = w == 0 ? 0 : w == 1 ? 30 : w == 2 ? 60 : w == 3 ? 90 : 120; showRecorder(); }));
        rowBtn(c, "Floating Pause/Stop button: " + (recFloating ? "on" : "off"), v -> {
            recFloating = !recFloating;
            if (recFloating && !Settings.canDrawOverlays(this)) {
                toast("Allow 'display over other apps', then come back");
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) {}
            }
            showRecorder();
        });
        int estBitrate = Estimator.smartBitrate(recQuality == 4000 ? 1080 : recQuality, recQuality == 4000 ? 2400 : recQuality * 16 / 9, recFps, 1.0);
        addText(c, "Estimated size: about " + Estimator.humanSize(Estimator.estimateBytes(estBitrate, recMic ? 128000 : 0, 600))
                + " per 10 minutes (estimate — static board scenes use less).\nFree storage: " + Estimator.humanSize(freeBytes()), 14, MUTED, false);
        content.addView(bigBtn("● Start recording", "Android will ask permission first", v -> startCountdown()));
    }

    void startRecTick() {
        if (recTick != null) handler.removeCallbacks(recTick);
        recTick = new Runnable() {
            public void run() {
                if ("record".equals(screen) && RecordingService.recording && recTimerView != null) {
                    recTimerView.setText((RecordingService.paused ? "❚❚ Paused " : "● Recording ") + Estimator.humanTime(RecordingService.elapsedMs()));
                    handler.postDelayed(this, 1000);
                }
            }
        };
        handler.postDelayed(recTick, 1000);
    }

    void serviceAction(String a) {
        Intent i = new Intent(this, RecordingService.class); i.setAction(a); startService(i);
    }

    void startCountdown() {
        if (freeBytes() < 200L * 1024 * 1024) { toast("Low storage — free some space first"); return; }
        if (recCountdown <= 0) { requestRecord(); return; }
        final int[] n = {recCountdown};
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Starting in " + n[0] + "…")
                .setMessage("Switch to your teaching board after tapping Start.").setNegativeButton("Cancel", null).show();
        Runnable tick = new Runnable() {
            public void run() {
                n[0]--;
                if (!dlg.isShowing()) return;
                if (n[0] <= 0) { dlg.dismiss(); requestRecord(); }
                else { dlg.setTitle("Starting in " + n[0] + "…"); handler.postDelayed(this, 1000); }
            }
        };
        handler.postDelayed(tick, 1000);
    }

    void requestRecord() {
        List<String> need = new ArrayList<>();
        if (recMic && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!need.isEmpty()) { requestPermissions(need.toArray(new String[0]), REQ_PERM); toast("Allow permission, then tap Start again"); return; }
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_RECORD);
    }

    // ---------- Library ----------
    void loadLibrary() {
        library.clear();
        try {
            String[] proj = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.SIZE,
                    MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.DURATION, MediaStore.Video.Media.WIDTH,
                    MediaStore.Video.Media.HEIGHT, MediaStore.Video.Media.RELATIVE_PATH};
            Cursor cur = getContentResolver().query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, proj,
                    MediaStore.Video.Media.RELATIVE_PATH + " LIKE ?", new String[]{"Movies/SmartVideoStudio%"}, MediaStore.Video.Media.DATE_ADDED + " DESC");
            if (cur != null) {
                while (cur.moveToNext()) {
                    Item i = new Item();
                    i.uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cur.getLong(0));
                    i.name = cur.getString(1); i.size = cur.getLong(2); i.date = cur.getLong(3) * 1000;
                    i.durationMs = cur.getLong(4); i.w = cur.getInt(5); i.h = cur.getInt(6);
                    i.kind = i.name.startsWith("Edited_") ? "Edited" : i.name.startsWith("Compressed_") ? "Compressed" : "Recordings";
                    library.add(i);
                }
                cur.close();
            }
        } catch (Exception ignored) {}
        // imported (persisted URIs)
        try {
            String saved = prefs().getString("imports", "");
            for (String u : saved.split("\n")) {
                if (u.trim().isEmpty()) continue;
                Uri uri = Uri.parse(u.trim());
                boolean dup = false; for (Item i : library) if (i.uri.equals(uri)) dup = true;
                if (!dup) { Item i = analyze(uri); if (i != null) { i.kind = "Imported"; library.add(i); } }
            }
        } catch (Exception ignored) {}
        if (libSort == 1) Collections.sort(library, (a, b) -> a.name.compareToIgnoreCase(b.name));
        else if (libSort == 2) Collections.sort(library, (a, b) -> Long.compare(b.size, a.size));
        else Collections.sort(library, (a, b) -> Long.compare(b.date, a.date));
    }

    Item analyze(Uri uri) {
        try {
            Item i = new Item(); i.uri = uri; i.kind = "Imported";
            i.name = queryName(uri);
            i.size = querySize(uri);
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            r.setDataSource(this, uri);
            i.durationMs = parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            i.w = (int) parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            i.h = (int) parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            int rot = (int) parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION));
            if (rot == 90 || rot == 270) { int t = i.w; i.w = i.h; i.h = t; }
            r.release();
            return i;
        } catch (Exception e) { return null; }
    }

    long parseLong(String s) { try { return s == null ? 0 : Long.parseLong(s); } catch (Exception e) { return 0; } }

    String queryName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Exception ignored) {}
        return "video.mp4";
    }

    long querySize(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !c.isNull(idx)) return c.getLong(idx);
            }
        } catch (Exception ignored) {}
        try (ParcelFileDescriptor p = getContentResolver().openFileDescriptor(uri, "r")) {
            if (p != null) return p.getStatSize();
        } catch (Exception ignored) {}
        return 0;
    }

    String codecInfo(Uri uri) {
        StringBuilder sb = new StringBuilder();
        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(this, uri, null);
            for (int t = 0; t < ex.getTrackCount(); t++) {
                MediaFormat f = ex.getTrackFormat(t);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime == null) continue;
                if (mime.startsWith("video/")) {
                    sb.append(mime.replace("video/", "").toUpperCase());
                    if (f.containsKey(MediaFormat.KEY_FRAME_RATE)) sb.append(" ").append(f.getInteger(MediaFormat.KEY_FRAME_RATE)).append("fps");
                    if (f.containsKey(MediaFormat.KEY_BIT_RATE)) sb.append(" ").append(f.getInteger(MediaFormat.KEY_BIT_RATE) / 1000).append("kbps");
                } else if (mime.startsWith("audio/")) {
                    sb.append(" + ").append(mime.replace("audio/", "").toUpperCase());
                    if (f.containsKey(MediaFormat.KEY_BIT_RATE)) sb.append(" ").append(f.getInteger(MediaFormat.KEY_BIT_RATE) / 1000).append("kbps");
                }
            }
        } catch (Exception ignored) {}
        ex.release();
        return sb.toString();
    }

    void showLibrary() {
        content.removeAllViews();
        status("Library — Movies/SmartVideoStudio + imports");
        LinearLayout tools = card();
        EditText search = new EditText(this); search.setHint("Search videos"); search.setText(libSearch); search.setTextColor(FG);
        tools.addView(search);
        rowBtn(tools, "Search", v -> { libSearch = search.getText().toString().trim(); showLibrary(); });
        rowBtn(tools, "Filter: " + libFilter, v -> choose("Filter", new String[]{"All", "Recordings", "Edited", "Compressed", "Imported"},
                w -> { libFilter = new String[]{"All", "Recordings", "Edited", "Compressed", "Imported"}[w]; showLibrary(); }));
        rowBtn(tools, "Sort: " + (libSort == 0 ? "Newest" : libSort == 1 ? "Name" : "Largest"), v -> choose("Sort", new String[]{"Newest", "Name", "Largest"},
                w -> { libSort = w; showLibrary(); }));
        rowBtn(tools, "Import video from phone", v -> pickVideo(REQ_PICK_COMPRESS, false));
        loadLibrary();
        int shown = 0;
        LinearLayout list = card();
        for (Item i : library) {
            if (!"All".equals(libFilter) && !libFilter.equals(i.kind)) continue;
            if (!libSearch.isEmpty() && !i.name.toLowerCase().contains(libSearch.toLowerCase())) continue;
            addItemRow(list, i); shown++;
        }
        if (shown == 0) addText(list, "No videos yet. Record a lesson or import a video.", 15, MUTED, false);
    }

    void addItemRow(LinearLayout parent, Item i) {
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(6), 0, dp(6)); row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView thumb = new ImageView(this);
        thumb.setLayoutParams(new LinearLayout.LayoutParams(dp(84), dp(52)));
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setBackground(round(BG, 8));
        loadThumb(i.uri, thumb);
        row.addView(thumb);
        LinearLayout texts = new LinearLayout(this); texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(10), 0, 0, 0);
        texts.addView(text(i.name, 15, FG, true));
        texts.addView(text(i.kind + " • " + Estimator.humanTime(i.durationMs) + " • " + Estimator.humanSize(i.size)
                + (i.w > 0 ? " • " + i.w + "×" + i.h : ""), 13, MUTED, false));
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        row.setOnClickListener(v -> itemActions(i));
        parent.addView(row);
    }

    void loadThumb(Uri uri, ImageView iv) {
        new Thread(() -> {
            try {
                Bitmap bmp = null;
                if (Build.VERSION.SDK_INT >= 29) {
                    try { bmp = getContentResolver().loadThumbnail(uri, new Size(240, 150), null); } catch (Exception ignored) {}
                }
                if (bmp == null) {
                    MediaMetadataRetriever r = new MediaMetadataRetriever();
                    r.setDataSource(this, uri);
                    bmp = r.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    r.release();
                }
                if (bmp != null) { Bitmap b = bmp; handler.post(() -> iv.setImageBitmap(b)); }
            } catch (Exception ignored) {}
        }).start();
    }

    void itemActions(Item i) {
        choose(i.name, new String[]{"Preview / Play", "Edit", "Compress", "Share", "Rename", "Delete"},
                w -> {
                    if (w == 0) playExternal(i.uri);
                    else if (w == 1) { setEditItem(i); go("edit"); }
                    else if (w == 2) { compItem = i; go("compress"); }
                    else if (w == 3) shareVideo(i.uri, i.name);
                    else if (w == 4) renameItem(i);
                    else confirm("Delete video?", i.name + " will be deleted from this phone.", () -> {
                        try { getContentResolver().delete(i.uri, null, null); toast("Deleted"); } catch (Exception e) { toast("Could not delete: " + e.getMessage()); }
                        removeImport(i.uri); refresh();
                    });
                });
    }

    void renameItem(Item i) {
        EditText e = new EditText(this); e.setText(i.name.replace(".mp4", ""));
        new AlertDialog.Builder(this).setTitle("Rename").setView(e)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        ContentValues cv = new ContentValues();
                        String n = e.getText().toString().trim(); if (!n.endsWith(".mp4")) n += ".mp4";
                        cv.put(MediaStore.Video.Media.DISPLAY_NAME, n);
                        getContentResolver().update(i.uri, cv, null, null);
                        toast("Renamed");
                    } catch (Exception ex) { toast("Rename not allowed for this file"); }
                    refresh();
                }).setNegativeButton("Cancel", null).show();
    }

    void playExternal(Uri uri) {
        try {
            Intent it = new Intent(Intent.ACTION_VIEW);
            it.setDataAndType(uri, "video/mp4");
            it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(it);
        } catch (Exception e) { toast("No video player found"); }
    }

    void shareVideo(Uri uri, String name) {
        try {
            Intent it = new Intent(Intent.ACTION_SEND);
            it.setType("video/mp4");
            it.putExtra(Intent.EXTRA_STREAM, uri);
            it.putExtra(Intent.EXTRA_SUBJECT, name);
            it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(it, "Share video"));
        } catch (Exception e) { toast("Share failed: " + e.getMessage()); }
    }

    void pickVideo(int req, boolean multiple) {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.setType("video/*");
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        if (multiple) it.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(it, req);
    }

    void rememberImport(Uri uri) {
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
        String saved = prefs().getString("imports", "");
        if (!saved.contains(uri.toString())) prefs().edit().putString("imports", saved + uri + "\n").apply();
    }

    void removeImport(Uri uri) {
        String saved = prefs().getString("imports", "").replace(uri + "\n", "");
        prefs().edit().putString("imports", saved).apply();
    }

    // ---------- Compressor ----------
    String[] compPresetNames = {"Smart Recommended", "High Quality", "Balanced", "Smaller File", "Custom target size"};
    double compFactor() { return compPreset == 1 ? 1.5 : compPreset == 2 ? 0.8 : compPreset == 3 ? 0.5 : 1.0; }

    void showCompress() {
        content.removeAllViews();
        status("Video compressor — original is never overwritten");
        LinearLayout c = card();
        if (compItem == null && batchQueue.isEmpty()) {
            addText(c, "Choose a video to compress.", 16, FG, true);
            rowBtn(c, "Pick one video", v -> pickVideo(REQ_PICK_COMPRESS, false));
            rowBtn(c, "Pick several (batch queue)", v -> pickVideo(REQ_PICK_BATCH, true));
            rowBtn(c, "Choose from library", v -> go("library"));
            return;
        }
        if (!batchQueue.isEmpty()) {
            addText(c, "Batch queue: " + batchQueue.size() + " videos", 17, FG, true);
            for (Item i : batchQueue) addText(c, "• " + i.name + " (" + Estimator.humanSize(i.size) + ")", 14, MUTED, false);
            rowBtn(c, "Clear queue", v -> { batchQueue.clear(); showCompress(); });
        } else {
            addText(c, compItem.name, 17, FG, true);
            addText(c, Estimator.humanTime(compItem.durationMs) + " • " + compItem.w + "×" + compItem.h + " • "
                    + Estimator.humanSize(compItem.size) + "\n" + codecInfo(compItem.uri), 14, MUTED, false);
            rowBtn(c, "Pick a different video", v -> pickVideo(REQ_PICK_COMPRESS, false));
            rowBtn(c, "Add batch videos instead", v -> pickVideo(REQ_PICK_BATCH, true));
        }
        rowBtn(c, "Preset: " + compPresetNames[compPreset], v -> choose("Compression preset", compPresetNames,
                w -> { compPreset = w; if (w == 4) askTargetMb(); else showCompress(); }));
        if (compPreset == 4) rowBtn(c, "Target size: " + (compTargetMb > 0 ? compTargetMb + " MB" : "tap to set"), v -> askTargetMb());
        rowBtn(c, "Resolution: " + (compMaxSide == 0 ? "Keep original" : compMaxSide + "p max"), v -> choose("Resolution",
                new String[]{"Keep original (recommended)", "Max 1080p", "Max 720p", "Max 480p"},
                w -> { compMaxSide = w == 0 ? 0 : w == 1 ? 1080 : w == 2 ? 720 : 480; showCompress(); }));
        boolean hevcOk = Transcoder.hevcEncoderAvailable();
        rowBtn(c, "Codec: " + (compHevc ? "HEVC/H.265 (smaller, less compatible)" : "H.264 (plays everywhere)"), v -> {
            if (!hevcOk) { toast("This phone has no HEVC encoder — H.264 will be used"); compHevc = false; }
            else compHevc = !compHevc;
            showCompress();
        });
        rowBtn(c, "Audio: " + (compMute ? "Remove audio" : "Keep audio (copied, no quality loss)"), v -> { compMute = !compMute; showCompress(); });
        Item ref = batchQueue.isEmpty() ? compItem : batchQueue.get(0);
        if (ref != null) {
            int[] out = compOutSize(ref);
            int br = compBitrate(ref, out);
            long est = Estimator.estimateBytes(br, compMute ? 0 : 128000, ref.durationMs / 1000.0);
            addText(c, "Estimated output: about " + Estimator.humanSize(est) + " (" + out[0] + "×" + out[1] + ", "
                    + (br / 1000) + " kbps) — estimate, not a promise. "
                    + (ref.size > 0 ? "That is roughly " + Math.round(Estimator.savedPercent(ref.size, est)) + "% smaller." : "")
                    + "\nSmart mode protects small writing and diagrams. If the target needs too much quality loss, choose a bigger target.", 14, MUTED, false);
        }
        content.addView(bigBtn("⇩ Compress now", batchQueue.isEmpty() ? "Keeps your original safe" : "Processes the whole queue", v -> startCompress()));
    }

    void askTargetMb() {
        EditText e = new EditText(this); e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setHint("Target size in MB, e.g. 25");
        if (compTargetMb > 0) e.setText(String.valueOf(compTargetMb));
        new AlertDialog.Builder(this).setTitle("Target file size").setView(e)
                .setPositiveButton("Set", (d, w) -> {
                    try { compTargetMb = Double.parseDouble(e.getText().toString()); } catch (Exception ex) { compTargetMb = 0; }
                    showCompress();
                }).setNegativeButton("Cancel", null).show();
    }

    int[] compOutSize(Item i) {
        if (compMaxSide == 0) return new int[]{Math.max(160, i.w / 2 * 2), Math.max(160, i.h / 2 * 2)};
        return Estimator.scaledSize(i.w, i.h, compMaxSide);
    }

    int compBitrate(Item i, int[] out) {
        if (compPreset == 4 && compTargetMb > 0) {
            int br = Estimator.bitrateForTarget((long) (compTargetMb * 1024 * 1024), compMute ? 0 : 128000, i.durationMs / 1000.0);
            if (br > 0) return br;
        }
        int br = Estimator.smartBitrate(out[0], out[1], 30, compFactor());
        if (compHevc) br = (int) (br * 0.72);
        return br;
    }

    void startCompress() {
        List<Item> jobs = batchQueue.isEmpty() ? new ArrayList<>(Collections.singletonList(compItem)) : new ArrayList<>(batchQueue);
        if (jobs.get(0) == null) { toast("Pick a video first"); return; }
        if (compPreset == 4 && compTargetMb <= 0) { askTargetMb(); return; }
        runJobs(jobs, true);
    }

    /** Shared export engine for compress + edit. */
    void runJobs(List<Item> jobs, boolean compressMode) {
        ProgressDialog dlg = new ProgressDialog(this);
        dlg.setTitle(compressMode ? "Compressing…" : "Exporting…");
        dlg.setMessage("Keep the app open. Original stays safe.");
        dlg.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        dlg.setMax(100); dlg.setCancelable(false);
        dlg.setButton(DialogInterface.BUTTON_NEGATIVE, "Cancel", (d, w) -> Transcoder.cancelRequested = true);
        dlg.show();
        Transcoder.cancelRequested = false;
        new Thread(() -> {
            List<String> results = new ArrayList<>();
            Uri lastOut = null; long lastOrig = 0, lastNew = 0;
            try {
                for (int j = 0; j < jobs.size(); j++) {
                    Item item = jobs.get(j);
                    Transcoder.Options o = new Transcoder.Options();
                    List<Transcoder.Segment> segs = new ArrayList<>();
                    String prefix;
                    if (compressMode) {
                        int[] out = compOutSize(item);
                        o.outWidth = out[0]; o.outHeight = out[1];
                        o.videoBitrate = compBitrate(item, out);
                        o.fps = 30; o.hevc = compHevc; o.muteAudio = compMute; o.speed = 1f;
                        segs.add(new Transcoder.Segment(item.uri, 0, item.durationMs * 1000L));
                        prefix = "Compressed_";
                    } else {
                        int[] out = editOutSize(item);
                        o.outWidth = out[0]; o.outHeight = out[1];
                        o.videoBitrate = editBitrate(out);
                        o.fps = 30; o.hevc = false; o.muteAudio = editMute; o.speed = editSpeed;
                        o.rotationDegrees = editRotate; o.flipHorizontal = editFlip; o.cropFraction = editCrop;
                        o.overlayText = editOverlay; o.overlayColor = 0xFFFFFFFF;
                        for (long[] s : segments) segs.add(new Transcoder.Segment(item.uri, s[0] * 1000L, s[1] * 1000L));
                        segs.addAll(joinSegments);
                        prefix = "Edited_";
                    }
                    File tmp = new File(getCacheDir(), "export_" + System.currentTimeMillis() + ".mp4");
                    final int jobIdx = j;
                    Transcoder.transcode(this, segs, o, tmp, (pct, msg) -> handler.post(() -> {
                        dlg.setProgress((jobIdx * 100 + pct) / jobs.size());
                        dlg.setMessage(msg + (jobs.size() > 1 ? " (" + (jobIdx + 1) + "/" + jobs.size() + ")" : ""));
                    }));
                    Uri saved = saveToLibrary(tmp, prefix + item.name.replaceAll("[^A-Za-z0-9._-]", "_"));
                    long newSize = tmp.length();
                    tmp.delete();
                    if (saved == null) throw new IOException("Could not save to Movies/SmartVideoStudio");
                    lastOut = saved; lastOrig = item.size; lastNew = newSize;
                    results.add(item.name + ": " + Estimator.humanSize(item.size) + " → " + Estimator.humanSize(newSize)
                            + " (" + Math.round(Estimator.savedPercent(item.size, newSize)) + "% saved)");
                }
                Uri fo = lastOut; long forg = lastOrig, fnew = lastNew;
                handler.post(() -> {
                    dlg.dismiss(); batchQueue.clear(); loadLibrary();
                    String msg = String.join("\n", results)
                            + "\n\nSaved to Movies/SmartVideoStudio. Original kept safe — compare small writing before deleting anything.";
                    new AlertDialog.Builder(this).setTitle("Done").setMessage(msg)
                            .setPositiveButton("Play result", (d, w) -> playExternal(fo))
                            .setNeutralButton("Share", (d, w) -> shareVideo(fo, "video.mp4"))
                            .setNegativeButton("Library", (d, w) -> go("library")).show();
                });
            } catch (InterruptedException e) {
                handler.post(() -> { dlg.dismiss(); toast("Cancelled — original untouched"); });
            } catch (Exception e) {
                handler.post(() -> { dlg.dismiss(); new AlertDialog.Builder(this).setTitle("Export failed")
                        .setMessage(String.valueOf(e.getMessage()) + "\n\nYour original is safe. Try H.264, keep resolution, or a larger target size.")
                        .setPositiveButton("OK", null).show(); });
            }
        }).start();
    }

    Uri saveToLibrary(File tmp, String name) throws IOException {
        if (!name.endsWith(".mp4")) name += ".mp4";
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Video.Media.DISPLAY_NAME, name);
        cv.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        cv.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/SmartVideoStudio");
        cv.put(MediaStore.Video.Media.IS_PENDING, 1);
        Uri uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) return null;
        try (InputStream in = new FileInputStream(tmp); OutputStream out = getContentResolver().openOutputStream(uri)) {
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        ContentValues done = new ContentValues(); done.put(MediaStore.Video.Media.IS_PENDING, 0);
        getContentResolver().update(uri, done, null, null);
        return uri;
    }

    // ---------- Editor ----------
    void setEditItem(Item i) {
        editItem = i;
        segments.clear(); joinSegments.clear();
        segments.add(new long[]{0, Math.max(1000, i.durationMs)});
        editSpeed = 1f; editRotate = 0; editFlip = false; editMute = false; editCrop = 0; editOverlay = ""; editAspect = 0;
        undoStack.clear(); redoStack.clear();
        saveDraft();
    }

    String editState() {
        StringBuilder sb = new StringBuilder();
        for (long[] s : segments) sb.append(s[0]).append("-").append(s[1]).append(",");
        sb.append("|").append(editSpeed).append("|").append(editRotate).append("|").append(editFlip)
          .append("|").append(editMute).append("|").append(editCrop).append("|").append(editAspect).append("|").append(editOverlay);
        return sb.toString();
    }

    void applyEditState(String st) {
        try {
            String[] p = st.split("\\|", -1);
            segments.clear();
            for (String s : p[0].split(",")) if (!s.isEmpty()) { String[] ab = s.split("-"); segments.add(new long[]{Long.parseLong(ab[0]), Long.parseLong(ab[1])}); }
            editSpeed = Float.parseFloat(p[1]); editRotate = Integer.parseInt(p[2]);
            editFlip = Boolean.parseBoolean(p[3]); editMute = Boolean.parseBoolean(p[4]);
            editCrop = Float.parseFloat(p[5]); editAspect = Integer.parseInt(p[6]); editOverlay = p.length > 7 ? p[7] : "";
        } catch (Exception ignored) {}
    }

    void pushUndo() { undoStack.push(editState()); if (undoStack.size() > 40) undoStack.removeLast(); redoStack.clear(); saveDraft(); }

    void saveDraft() {
        if (editItem == null) return;
        prefs().edit().putString("draftUri", editItem.uri.toString()).putString("draftState", editState()).apply();
    }

    void showEditor() {
        content.removeAllViews();
        status("Video editor");
        if (editItem == null) {
            String du = prefs().getString("draftUri", "");
            LinearLayout c = card();
            addText(c, "Choose a video to edit.", 16, FG, true);
            rowBtn(c, "Pick video from phone", v -> pickVideo(REQ_PICK_EDIT, false));
            rowBtn(c, "Choose from library", v -> go("library"));
            if (!du.isEmpty()) rowBtn(c, "Resume unfinished edit", v -> {
                Item i = analyze(Uri.parse(du));
                if (i == null) { toast("Draft video no longer available"); return; }
                setEditItem(i);
                applyEditState(prefs().getString("draftState", editState()));
                showEditor();
            });
            return;
        }
        LinearLayout c = card();
        addText(c, editItem.name, 16, FG, true);
        addText(c, Estimator.humanTime(editItem.durationMs) + " • " + editItem.w + "×" + editItem.h + " • " + Estimator.humanSize(editItem.size), 13, MUTED, false);
        videoView = new VideoView(this);
        videoView.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(230)));
        videoView.setVideoURI(editItem.uri);
        videoView.setOnPreparedListener(mp -> { mp.setLooping(false); updatePlayUi(); });
        c.addView(videoView);
        playSeek = new SeekBar(this); playSeek.setMax(1000);
        playSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (user && videoView != null && editItem.durationMs > 0) videoView.seekTo((int) (editItem.durationMs * p / 1000));
                updatePlayUi();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        c.addView(playSeek);
        playTimeView = text("0:00 / " + Estimator.humanTime(editItem.durationMs), 13, MUTED, false);
        c.addView(playTimeView);
        LinearLayout playRow = new LinearLayout(this); playRow.setOrientation(LinearLayout.HORIZONTAL);
        Button play = smallBtn("▶ Play / Pause", v -> { if (videoView.isPlaying()) videoView.pause(); else videoView.start(); startPlayTick(); });
        playRow.addView(play, new LinearLayout.LayoutParams(0, dp(50), 1));
        Button back = smallBtn("-10s", v -> videoView.seekTo(Math.max(0, videoView.getCurrentPosition() - 10000)));
        playRow.addView(back, new LinearLayout.LayoutParams(0, dp(50), 1));
        Button fwd = smallBtn("+10s", v -> videoView.seekTo(videoView.getCurrentPosition() + 10000));
        playRow.addView(fwd, new LinearLayout.LayoutParams(0, dp(50), 1));
        c.addView(playRow);
        startPlayTick();

        LinearLayout t = card();
        addText(t, "Trim & segments", 17, FG, true);
        addText(t, "Trim start", 13, MUTED, false);
        trimStartSeek = new SeekBar(this); trimStartSeek.setMax(1000);
        trimStartSeek.setProgress(segments.isEmpty() ? 0 : (int) (segments.get(0)[0] * 1000 / Math.max(1, editItem.durationMs)));
        t.addView(trimStartSeek);
        addText(t, "Trim end", 13, MUTED, false);
        trimEndSeek = new SeekBar(this); trimEndSeek.setMax(1000);
        trimEndSeek.setProgress(segments.isEmpty() ? 1000 : (int) (segments.get(segments.size() - 1)[1] * 1000 / Math.max(1, editItem.durationMs)));
        t.addView(trimEndSeek);
        rowBtn(t, "Apply trim", v -> {
            pushUndo();
            long s = editItem.durationMs * trimStartSeek.getProgress() / 1000;
            long e = editItem.durationMs * trimEndSeek.getProgress() / 1000;
            if (e - s < 500) { toast("Trim is too short"); return; }
            segments.clear(); segments.add(new long[]{s, e});
            videoView.seekTo((int) s); refreshSegView(); saveDraft(); toast("Trim set " + Estimator.humanTime(s) + "–" + Estimator.humanTime(e));
        });
        rowBtn(t, "Split at playhead", v -> {
            long pos = videoView.getCurrentPosition();
            for (int i = 0; i < segments.size(); i++) {
                long[] s = segments.get(i);
                if (pos > s[0] + 300 && pos < s[1] - 300) {
                    pushUndo();
                    segments.set(i, new long[]{s[0], pos});
                    segments.add(i + 1, new long[]{pos, s[1]});
                    refreshSegView(); saveDraft(); toast("Split at " + Estimator.humanTime(pos));
                    return;
                }
            }
            toast("Move playhead inside a segment first");
        });
        segView = text("", 14, MUTED, false); t.addView(segView); refreshSegView();
        rowBtn(t, "Delete a segment…", v -> {
            if (segments.size() <= 1) { toast("Only one segment — trim instead"); return; }
            String[] names = new String[segments.size()];
            for (int i = 0; i < segments.size(); i++) names[i] = "Segment " + (i + 1) + ": " + Estimator.humanTime(segments.get(i)[0]) + "–" + Estimator.humanTime(segments.get(i)[1]);
            choose("Delete segment", names, w -> { pushUndo(); segments.remove(w); refreshSegView(); saveDraft(); });
        });
        rowBtn(t, "Join another video at end" + (joinSegments.isEmpty() ? "" : " (" + joinSegments.size() + " joined)"), v -> pickVideo(REQ_PICK_JOIN, false));
        LinearLayout undoRow = new LinearLayout(this); undoRow.setOrientation(LinearLayout.HORIZONTAL);
        Button undo = smallBtn("Undo", v -> { if (!undoStack.isEmpty()) { redoStack.push(editState()); applyEditState(undoStack.pop()); showEditor(); } });
        undoRow.addView(undo, new LinearLayout.LayoutParams(0, dp(50), 1));
        Button redo = smallBtn("Redo", v -> { if (!redoStack.isEmpty()) { undoStack.push(editState()); applyEditState(redoStack.pop()); showEditor(); } });
        undoRow.addView(redo, new LinearLayout.LayoutParams(0, dp(50), 1));
        t.addView(undoRow);

        LinearLayout fx = card();
        addText(fx, "Look, sound & text", 17, FG, true);
        rowBtn(fx, "Speed: " + editSpeed + "×", v -> choose("Playback speed", new String[]{"0.5× slow", "0.75×", "1× normal", "1.25×", "1.5×", "2× fast"},
                w -> { pushUndo(); editSpeed = new float[]{0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f}[w]; showEditor(); }));
        rowBtn(fx, "Rotate: " + editRotate + "°", v -> { pushUndo(); editRotate = (editRotate + 90) % 360; showEditor(); });
        rowBtn(fx, "Flip horizontally: " + (editFlip ? "on" : "off"), v -> { pushUndo(); editFlip = !editFlip; showEditor(); });
        rowBtn(fx, "Crop edges: " + Math.round(editCrop * 100) + "% each side", v -> choose("Crop", new String[]{"No crop", "5% each side", "10% each side", "20% each side"},
                w -> { pushUndo(); editCrop = new float[]{0f, 0.05f, 0.10f, 0.20f}[w]; showEditor(); }));
        rowBtn(fx, "Aspect: " + new String[]{"Keep original", "16:9 YouTube", "9:16 Shorts/Reels", "1:1 Square", "4:5 Portrait"}[editAspect],
                v -> choose("Output aspect (letterboxed, nothing stretched)", new String[]{"Keep original", "16:9 YouTube", "9:16 Shorts/Reels", "1:1 Square", "4:5 Portrait"},
                        w -> { pushUndo(); editAspect = w; showEditor(); }));
        rowBtn(fx, "Audio: " + (editMute ? "Muted" : "Keep original"), v -> { pushUndo(); editMute = !editMute; showEditor(); });
        rowBtn(fx, "Title text: " + (editOverlay.isEmpty() ? "none" : editOverlay), v -> {
            EditText e = new EditText(this); e.setText(editOverlay); e.setHint("e.g. Chemistry — Mole Concept");
            new AlertDialog.Builder(this).setTitle("Title shown at bottom of video").setView(e)
                    .setPositiveButton("Set", (d, w) -> { pushUndo(); editOverlay = e.getText().toString().trim(); showEditor(); })
                    .setNegativeButton("Cancel", null).show();
        });
        rowBtn(fx, "Export preset: " + new String[]{"YouTube lesson (1080p high)", "WhatsApp share (720p small)", "General (keep size, balanced)"}[editExportPreset],
                v -> choose("Export preset", new String[]{"YouTube lesson (1080p high)", "WhatsApp share (720p small)", "General (keep size, balanced)"},
                        w -> { editExportPreset = w; showEditor(); }));
        rowBtn(fx, "Pick a different video", v -> pickVideo(REQ_PICK_EDIT, false));
        content.addView(bigBtn("Export edited video", "Original stays safe", v -> {
            if (segments.isEmpty()) { toast("No segments to export"); return; }
            saveDraft();
            runJobs(new ArrayList<>(Collections.singletonList(editItem)), false);
        }));
    }

    void refreshSegView() {
        if (segView == null) return;
        StringBuilder sb = new StringBuilder();
        long total = 0;
        for (int i = 0; i < segments.size(); i++) {
            sb.append("Segment ").append(i + 1).append(": ").append(Estimator.humanTime(segments.get(i)[0]))
              .append("–").append(Estimator.humanTime(segments.get(i)[1])).append("\n");
            total += segments.get(i)[1] - segments.get(i)[0];
        }
        if (!joinSegments.isEmpty()) sb.append("+ ").append(joinSegments.size()).append(" joined video(s)\n");
        sb.append("Edited length about ").append(Estimator.humanTime((long) (total / editSpeed)));
        segView.setText(sb.toString());
    }

    void updatePlayUi() {
        if (videoView == null || playTimeView == null) return;
        int pos = videoView.getCurrentPosition();
        playTimeView.setText(Estimator.humanTime(pos) + " / " + Estimator.humanTime(editItem.durationMs));
        if (playSeek != null && editItem.durationMs > 0) playSeek.setProgress((int) (pos * 1000L / editItem.durationMs));
    }

    void startPlayTick() {
        stopPlayTick();
        playTick = new Runnable() {
            public void run() {
                if ("edit".equals(screen) && videoView != null) { updatePlayUi(); handler.postDelayed(this, 500); }
            }
        };
        handler.postDelayed(playTick, 500);
    }

    void stopPlayTick() { if (playTick != null) handler.removeCallbacks(playTick); }

    int[] editOutSize(Item i) {
        int maxSide = editExportPreset == 0 ? 1920 : editExportPreset == 1 ? 1280 : Math.max(i.w, i.h);
        int[] base = Estimator.scaledSize(i.w, i.h, maxSide);
        if (editAspect == 0) return base;
        double ratio = editAspect == 1 ? 16.0 / 9 : editAspect == 2 ? 9.0 / 16 : editAspect == 3 ? 1.0 : 4.0 / 5;
        int longSide = Math.max(base[0], base[1]);
        int w, h;
        if (ratio >= 1) { w = longSide; h = (int) Math.round(longSide / ratio); }
        else { h = longSide; w = (int) Math.round(longSide * ratio); }
        return new int[]{Math.max(160, w / 2 * 2), Math.max(160, h / 2 * 2)};
    }

    int editBitrate(int[] out) {
        double f = editExportPreset == 0 ? 1.6 : editExportPreset == 1 ? 0.7 : 1.0;
        return Estimator.smartBitrate(out[0], out[1], 30, f);
    }

    // ---------- Settings ----------
    void showSettings() {
        content.removeAllViews();
        status("Settings");
        LinearLayout c = card();
        addText(c, "Storage", 17, FG, true);
        loadLibrary();
        long total = 0; for (Item i : library) total += i.size;
        addText(c, "Studio videos: " + library.size() + " • " + Estimator.humanSize(total)
                + "\nFree on phone: " + Estimator.humanSize(freeBytes())
                + "\nTip: compress big recordings, check the result, then delete originals yourself. Nothing is auto-deleted.", 14, MUTED, false);
        rowBtn(c, "Clean temporary export files", v -> {
            int n = 0; long bytes = 0;
            File[] fs = getCacheDir().listFiles();
            if (fs != null) for (File f : fs) { bytes += f.length(); if (f.delete()) n++; }
            toast("Cleaned " + n + " temp files (" + Estimator.humanSize(bytes) + ")");
        });
        LinearLayout d = card();
        addText(d, "Defaults & app", 17, FG, true);
        rowBtn(d, "Default recording preset: " + (recQuality == 1080 ? "1080p" : recQuality == 480 ? "480p" : recQuality >= 4000 ? "Native" : "Teaching Board 720p"),
                v -> go("record"));
        rowBtn(d, "Theme: " + (dark ? "Dark" : "Light"), v -> { dark = !dark; prefs().edit().putBoolean("dark", dark).apply(); applyColors(); buildShell(); go("settings"); });
        rowBtn(d, "Check for updates", v -> checkUpdates(true));
        rowBtn(d, "Help & privacy", v -> helpDialog());
        addText(d, "Smart Video Studio v" + VERSION_NAME + " • Offline, no account, no subscription.\n"
                + "Honest limits: internal call audio not captured; HEVC depends on phone encoder; "
                + "compression cannot guarantee identical quality at half size for every video.", 13, MUTED, false);
    }

    // ---------- Activity results ----------
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        if (req == REQ_RECORD) {
            Intent i = new Intent(this, RecordingService.class);
            i.putExtra("code", res); i.putExtra("data", data);
            i.putExtra("quality", recQuality); i.putExtra("fps", recFps); i.putExtra("mic", recMic);
            i.putExtra("floating", recFloating); i.putExtra("maxMs", recMaxMin * 60000L);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            toast("Recording — switch to your teaching board");
            handler.postDelayed(() -> showRecorder(), 700);
            return;
        }
        if (req == REQ_PICK_BATCH) {
            batchQueue.clear();
            if (data.getClipData() != null) {
                for (int k = 0; k < data.getClipData().getItemCount(); k++) {
                    Uri u = data.getClipData().getItemAt(k).getUri();
                    rememberImport(u);
                    Item it = analyze(u); if (it != null) batchQueue.add(it);
                }
            } else if (data.getData() != null) {
                rememberImport(data.getData());
                Item it = analyze(data.getData()); if (it != null) batchQueue.add(it);
            }
            compItem = null;
            go("compress");
            return;
        }
        Uri uri = data.getData();
        if (uri == null) return;
        rememberImport(uri);
        Item item = analyze(uri);
        if (item == null) { toast("Could not read that video (unsupported or damaged)"); return; }
        if (req == REQ_PICK_EDIT) { setEditItem(item); go("edit"); }
        else if (req == REQ_PICK_COMPRESS) { compItem = item; batchQueue.clear(); go("compress"); }
        else if (req == REQ_PICK_JOIN) {
            joinSegments.add(new Transcoder.Segment(uri, 0, item.durationMs * 1000L));
            toast("Joined: " + item.name);
            showEditor();
        }
    }

    protected void onResume() {
        super.onResume();
        if ("record".equals(screen)) showRecorder();
    }

    // ---------- Updates (GitHub, SHA-verified, user confirms install) ----------
    void checkUpdates(boolean manual) {
        new Thread(() -> {
            try {
                String json = readUrl(UPDATE_URL);
                JSONObject o = new JSONObject(json);
                int code = o.optInt("versionCode", VERSION_CODE);
                String name = o.optString("versionName", VERSION_NAME);
                String apkUrl = o.optString("apkUrl", "");
                String sha = o.optString("sha256", "");
                String notes = o.optString("notes", "");
                handler.post(() -> {
                    if (code > VERSION_CODE && !apkUrl.isEmpty()) {
                        new AlertDialog.Builder(this).setTitle("Update available: v" + name)
                                .setMessage(notes + "\n\nYour videos stay safe. Android will ask you to confirm installation.")
                                .setPositiveButton("Download & install", (d, w) -> downloadUpdate(apkUrl, sha))
                                .setNegativeButton("Later", null).show();
                    } else if (manual) toast("You have the latest version (v" + VERSION_NAME + ")");
                });
            } catch (Exception e) {
                if (manual) handler.post(() -> toast("Update check failed — check internet"));
            }
        }).start();
    }

    String readUrl(String u) throws IOException {
        try (InputStream in = new URL(u).openStream(); ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        }
    }

    void downloadUpdate(String apkUrl, String expectedSha) {
        ProgressDialog dlg = ProgressDialog.show(this, "Downloading update", "Please wait…", true, false);
        new Thread(() -> {
            try {
                String b64 = readUrl(apkUrl).replaceAll("\\s", "");
                byte[] apk = Base64.getDecoder().decode(b64);
                String sha = sha256(apk);
                if (!expectedSha.isEmpty() && !sha.equalsIgnoreCase(expectedSha)) throw new IOException("Update file failed safety check");
                File f = new File(getCacheDir(), "SmartVideoStudio-update.apk");
                try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(apk); }
                handler.post(() -> {
                    dlg.dismiss();
                    Uri uri = Uri.parse("content://com.praise.smartvideo.files/" + f.getName());
                    Intent it = new Intent(Intent.ACTION_VIEW);
                    it.setDataAndType(uri, "application/vnd.android.package-archive");
                    it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(it);
                });
            } catch (Exception e) {
                handler.post(() -> { dlg.dismiss(); toast("Update failed: " + e.getMessage()); });
            }
        }).start();
    }

    String sha256(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest(data)) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    /** Serves update APK from cache via content:// without AndroidX FileProvider. */
    public static class FileShareProvider extends ContentProvider {
        public boolean onCreate() { return true; }
        public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
        public String getType(Uri u) { return "application/vnd.android.package-archive"; }
        public Uri insert(Uri u, ContentValues v) { return null; }
        public int delete(Uri u, String s, String[] a) { return 0; }
        public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
        public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
            File f = new File(getContext().getCacheDir(), u.getLastPathSegment());
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
    }
}
