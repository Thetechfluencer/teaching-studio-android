package com.praise.smartvideo;

/** Pure size/bitrate maths. No Android imports so it is unit-testable on a PC. */
public class Estimator {
    /** Teaching-board friendly video bitrate (bits/sec) for a resolution/fps/quality factor. */
    public static int smartBitrate(int width, int height, int fps, double qualityFactor) {
        double pixels = (double) width * height;
        // ~0.055 bits per pixel per frame suits mostly-static board content with crisp lines;
        // qualityFactor: 0.55 smaller, 0.8 balanced, 1.0 smart, 1.5 high quality.
        double bpp = 0.055 * qualityFactor;
        long br = Math.round(pixels * Math.max(12, fps) * bpp);
        if (br < 250_000) br = 250_000;
        if (br > 16_000_000) br = 16_000_000;
        return (int) br;
    }

    public static long estimateBytes(int videoBitrate, int audioBitrate, double durationSec) {
        if (durationSec <= 0) return 0;
        return Math.round((videoBitrate + audioBitrate) / 8.0 * durationSec * 1.03); // container overhead
    }

    /** Video bitrate needed to hit a target file size; returns -1 if impossible/too low. */
    public static int bitrateForTarget(long targetBytes, int audioBitrate, double durationSec) {
        if (targetBytes <= 0 || durationSec <= 0) return -1;
        double total = targetBytes * 8.0 / durationSec / 1.03;
        long video = Math.round(total - audioBitrate);
        if (video < 150_000) return -1;
        if (video > 20_000_000) video = 20_000_000;
        return (int) video;
    }

    public static double savedPercent(long original, long output) {
        if (original <= 0) return 0;
        return (original - output) * 100.0 / original;
    }

    public static String humanSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format("%.0f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format("%.1f MB", mb);
        return String.format("%.2f GB", mb / 1024.0);
    }

    public static String humanTime(long ms) {
        long s = ms / 1000;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    /** Even dimension, at least 160, scaled so the long side is at most maxSide. */
    public static int[] scaledSize(int w, int h, int maxSide) {
        if (w <= 0 || h <= 0) return new int[]{1280, 720};
        double scale = Math.min(1.0, (double) maxSide / Math.max(w, h));
        int ow = Math.max(160, (int) Math.round(w * scale / 2) * 2);
        int oh = Math.max(160, (int) Math.round(h * scale / 2) * 2);
        return new int[]{ow, oh};
    }
}
