package com.praise.smartvideo;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.Button;
import android.widget.LinearLayout;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Transparent, user-initiated screen recording via MediaProjection + MediaRecorder. */
public class RecordingService extends Service {
    static boolean recording = false, paused = false;
    static String lastUri = "", lastName = "";
    static long startedAt = 0, pausedAccum = 0, pauseStart = 0;
    static int curWidth = 0, curHeight = 0, curBitrate = 0;

    MediaProjection projection;
    VirtualDisplay vd;
    MediaRecorder rec;
    ParcelFileDescriptor pfd;
    Uri outUri;
    Handler handler = new Handler(Looper.getMainLooper());
    View overlay;
    WindowManager wm;
    long maxDurationMs = 0;
    Runnable autoStop;

    public IBinder onBind(Intent i) { return null; }

    public static long elapsedMs() {
        if (!recording) return 0;
        long now = paused ? pauseStart : System.currentTimeMillis();
        return Math.max(0, now - startedAt - pausedAccum);
    }

    public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent == null ? "" : intent.getAction();
        if ("STOP".equals(a)) { stopRec(); stopSelf(); return START_NOT_STICKY; }
        if ("PAUSE".equals(a)) { pauseRec(); return START_STICKY; }
        if ("RESUME".equals(a)) { resumeRec(); return START_STICKY; }
        if (recording) return START_STICKY;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.createNotificationChannel(new NotificationChannel("rec", "Screen recording", NotificationManager.IMPORTANCE_LOW));
            startForeground(11, buildNotification("Recording your screen"), Build.VERSION.SDK_INT >= 29
                    ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION : 0);

            int code = intent.getIntExtra("code", 0);
            Intent data = intent.getParcelableExtra("data");
            int quality = intent.getIntExtra("quality", 720);       // max long side
            int fps = intent.getIntExtra("fps", 30);
            int bitrate = intent.getIntExtra("bitrate", 0);
            boolean mic = intent.getBooleanExtra("mic", true);
            int audioBitrate = intent.getIntExtra("audioBitrate", 128000);
            boolean floating = intent.getBooleanExtra("floating", false);
            maxDurationMs = intent.getLongExtra("maxMs", 0);

            MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            projection = mpm.getMediaProjection(code, data);
            projection.registerCallback(new MediaProjection.Callback() {
                public void onStop() { stopRec(); stopSelf(); }
            }, null);

            DisplayMetrics dm = new DisplayMetrics();
            ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
            int[] size = Estimator.scaledSize(dm.widthPixels, dm.heightPixels, quality);
            curWidth = size[0]; curHeight = size[1];
            if (bitrate <= 0) bitrate = Estimator.smartBitrate(curWidth, curHeight, fps, 1.0);
            curBitrate = bitrate;

            String name = "Lesson_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Video.Media.DISPLAY_NAME, name);
            cv.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            cv.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/SmartVideoStudio");
            cv.put(MediaStore.Video.Media.IS_PENDING, 1);
            outUri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
            if (outUri == null) throw new IllegalStateException("Could not create output file");
            pfd = getContentResolver().openFileDescriptor(outUri, "w");

            rec = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(this) : new MediaRecorder();
            if (mic) rec.setAudioSource(MediaRecorder.AudioSource.MIC);
            rec.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            rec.setOutputFile(pfd.getFileDescriptor());
            rec.setVideoSize(curWidth, curHeight);
            rec.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            if (mic) {
                rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                rec.setAudioEncodingBitRate(audioBitrate);
                rec.setAudioSamplingRate(44100);
                rec.setAudioChannels(1);
            }
            rec.setVideoFrameRate(fps);
            rec.setVideoEncodingBitRate(bitrate);
            rec.prepare();
            vd = projection.createVirtualDisplay("SmartVideoStudio", curWidth, curHeight, dm.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, rec.getSurface(), null, null);
            rec.start();
            recording = true; paused = false; pausedAccum = 0;
            startedAt = System.currentTimeMillis();
            lastUri = outUri.toString(); lastName = name;
            if (floating) showOverlay();
            if (maxDurationMs > 0) {
                autoStop = () -> { stopRec(); stopSelf(); };
                handler.postDelayed(autoStop, maxDurationMs);
            }
        } catch (Exception e) {
            recording = false;
            cleanupPending();
            stopSelf();
        }
        return START_STICKY;
    }

    Notification buildNotification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, RecordingService.class).setAction("STOP");
        PendingIntent ps = PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_IMMUTABLE);
        Intent pause = new Intent(this, RecordingService.class).setAction(paused ? "RESUME" : "PAUSE");
        PendingIntent pp = PendingIntent.getService(this, 2, pause, PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "rec")
                .setContentTitle("Smart Video Studio recording")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setContentIntent(pi)
                .addAction(android.R.drawable.ic_media_pause, paused ? "Resume" : "Pause", pp)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", ps)
                .setOngoing(true).build();
    }

    void refreshNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(11, buildNotification(paused ? "Paused" : "Recording your screen"));
    }

    void pauseRec() {
        try { if (rec != null && !paused) { rec.pause(); paused = true; pauseStart = System.currentTimeMillis(); refreshNotification(); } }
        catch (Exception ignored) {}
    }

    void resumeRec() {
        try { if (rec != null && paused) { rec.resume(); paused = false; pausedAccum += System.currentTimeMillis() - pauseStart; refreshNotification(); } }
        catch (Exception ignored) {}
    }

    void showOverlay() {
        try {
            if (!Settings.canDrawOverlays(this)) return;
            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBackgroundColor(0xCC111111);
            Button pause = new Button(this); pause.setText("Pause");
            pause.setOnClickListener(v -> { if (paused) { resumeRec(); pause.setText("Pause"); } else { pauseRec(); pause.setText("Resume"); } });
            Button stop = new Button(this); stop.setText("Stop");
            stop.setOnClickListener(v -> { stopRec(); stopSelf(); });
            row.addView(pause); row.addView(stop);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.END; lp.x = 16; lp.y = 120;
            overlay = row;
            wm.addView(row, lp);
        } catch (Exception ignored) {}
    }

    void cleanupPending() {
        try { if (outUri != null && !recording) getContentResolver().delete(outUri, null, null); } catch (Exception ignored) {}
    }

    void stopRec() {
        boolean ok = false;
        try { if (rec != null) { rec.stop(); ok = true; } } catch (Exception ignored) {}
        try { if (rec != null) rec.release(); } catch (Exception ignored) {}
        rec = null;
        try { if (vd != null) vd.release(); } catch (Exception ignored) {}
        vd = null;
        try { if (projection != null) projection.stop(); } catch (Exception ignored) {}
        projection = null;
        try { if (pfd != null) pfd.close(); } catch (Exception ignored) {}
        pfd = null;
        if (autoStop != null) handler.removeCallbacks(autoStop);
        try { if (overlay != null && wm != null) wm.removeView(overlay); } catch (Exception ignored) {}
        overlay = null;
        if (outUri != null) {
            try {
                if (ok) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Video.Media.IS_PENDING, 0);
                    getContentResolver().update(outUri, cv, null, null);
                } else {
                    getContentResolver().delete(outUri, null, null);
                    lastUri = "";
                }
            } catch (Exception ignored) {}
        }
        recording = false; paused = false;
        try { stopForeground(true); } catch (Exception ignored) {}
    }

    public void onDestroy() { if (recording) stopRec(); super.onDestroy(); }
}
