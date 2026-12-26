package com.praise.smartvideo;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.os.Handler;
import android.os.HandlerThread;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Surface;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Native (no AndroidX, no external dependencies) video transcoder.
 *
 * Pipeline, grafika-style:
 *   MediaExtractor -> MediaCodec decoder -> SurfaceTexture (OES texture)
 *     -> OpenGL ES 2.0 (rotation / flip / crop / letterbox / text overlay)
 *     -> MediaCodec encoder input Surface -> MediaMuxer (MP4)
 *
 * Audio is copied through untouched (no decode/re-encode) on a separate
 * thread into the same muxer, when the first segment has an audio track
 * and audio is not muted. Later segments whose audio format differs from
 * the first segment's are skipped (their video is still transcoded).
 *
 * Segments are concatenated: each segment is trimmed to [startUs, endUs),
 * timestamps are scaled by 1/speed and offset by the accumulated output
 * duration of the previous segments.
 *
 * Call {@link #transcode} from a background thread; it blocks until done.
 * Set {@link #cancelRequested} to true from another thread to cancel.
 */
public class Transcoder {

    public static class Segment {
        public android.net.Uri uri;
        public long startUs, endUs;

        public Segment(android.net.Uri u, long s, long e) {
            uri = u;
            startUs = s;
            endUs = e;
        }
    }

    public static class Options {
        public int outWidth, outHeight, videoBitrate, fps;
        public boolean hevc, muteAudio, flipHorizontal;
        public int rotationDegrees;
        public float speed;
        public String overlayText;
        public int overlayColor;
        public float cropFraction; /* 0..0.4 crop each side */
    }

    public interface Listener {
        void onProgress(int percent, String msg);
    }

    public static volatile boolean cancelRequested;

    private static final String MIME_AVC = "video/avc";
    private static final String MIME_HEVC = "video/hevc";
    private static final int EGL_RECORDABLE_ANDROID = 0x3142;
    private static final long AUDIO_AHEAD_LIMIT_US = 2_000_000L;
    private static final long STALL_TIMEOUT_MS = 15_000L;

    /** True if some encoder on this device claims to encode HEVC. */
    public static boolean hevcEncoderAvailable() {
        try {
            MediaCodecList list = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
            for (MediaCodecInfo info : list.getCodecInfos()) {
                if (!info.isEncoder()) continue;
                for (String type : info.getSupportedTypes()) {
                    if (MIME_HEVC.equalsIgnoreCase(type)) return true;
                }
            }
        } catch (RuntimeException e) {
            return false;
        }
        return false;
    }

    /**
     * Transcodes/concatenates {@code segs} into {@code outFile} (MP4).
     * Returns outFile on success. On cancel, throws InterruptedException
     * and deletes the partial output. On any other failure the partial
     * output is also deleted and the exception rethrown.
     */
    public static java.io.File transcode(android.content.Context ctx,
                                         java.util.List<Segment> segs,
                                         Options o,
                                         java.io.File outFile,
                                         Listener l) throws Exception {
        if (ctx == null) throw new IllegalArgumentException("ctx is null");
        if (segs == null || segs.isEmpty()) {
            throw new IllegalArgumentException("no segments");
        }
        if (outFile == null) throw new IllegalArgumentException("outFile is null");
        cancelRequested = false;
        return new Job(ctx, segs, o == null ? new Options() : o, outFile, l).run();
    }

    // ------------------------------------------------------------------
    // Segment probing
    // ------------------------------------------------------------------

    private static class SegmentInfo {
        Segment seg;
        long startUs;
        long endUs;          // effective, clamped to the real duration
        long durationUs;     // endUs - startUs
        int videoTrack = -1;
        int audioTrack = -1;
        int srcWidth;
        int srcHeight;
        int rotation;        // metadata rotation, degrees clockwise
        String videoMime;
        MediaFormat audioFormat; // only meaningful for the first segment
        String audioMime;
        int audioSampleRate;
        int audioChannels;
        int audioMaxInputSize;
    }

    private static SegmentInfo probe(Context ctx, Segment seg, int index)
            throws IOException {
        if (seg == null || seg.uri == null) {
            throw new IllegalArgumentException("segment " + index + " has no uri");
        }
        SegmentInfo info = new SegmentInfo();
        info.seg = seg;
        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(ctx, seg.uri, null);
            long trackDurationUs = 0;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime == null) continue;
                if (mime.startsWith("video/") && info.videoTrack < 0) {
                    info.videoTrack = i;
                    info.videoMime = mime;
                    info.srcWidth = displayWidth(f);
                    info.srcHeight = displayHeight(f);
                    if (f.containsKey(MediaFormat.KEY_ROTATION)) {
                        info.rotation = normalizeRotation(
                                f.getInteger(MediaFormat.KEY_ROTATION));
                    }
                    if (f.containsKey(MediaFormat.KEY_DURATION)) {
                        trackDurationUs = f.getLong(MediaFormat.KEY_DURATION);
                    }
                } else if (mime.startsWith("audio/") && info.audioTrack < 0) {
                    info.audioTrack = i;
                    info.audioFormat = f;
                    info.audioMime = mime;
                    if (f.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        info.audioSampleRate =
                                f.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    }
                    if (f.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        info.audioChannels =
                                f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    }
                    if (f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        info.audioMaxInputSize =
                                f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE);
                    }
                }
            }
            if (info.videoTrack < 0) {
                throw new IOException("no video track in segment " + index);
            }
            if (info.srcWidth <= 0 || info.srcHeight <= 0) {
                throw new IOException("bad video size in segment " + index);
            }
            long start = Math.max(0L, seg.startUs);
            long end = seg.endUs;
            if (end <= start || (trackDurationUs > 0 && end > trackDurationUs)) {
                end = trackDurationUs;
            }
            if (end <= start) {
                throw new IOException("bad trim range in segment " + index
                        + " (start=" + seg.startUs + ", end=" + seg.endUs
                        + ", duration=" + trackDurationUs + ")");
            }
            info.startUs = start;
            info.endUs = end;
            info.durationUs = end - start;
            return info;
        } finally {
            ex.release();
        }
    }

    private static int displayWidth(MediaFormat f) {
        if (f.containsKey(MediaFormat.KEY_CROP_LEFT)
                && f.containsKey(MediaFormat.KEY_CROP_RIGHT)) {
            int w = f.getInteger(MediaFormat.KEY_CROP_RIGHT)
                    - f.getInteger(MediaFormat.KEY_CROP_LEFT) + 1;
            if (w > 0) return w;
        }
        return f.containsKey(MediaFormat.KEY_WIDTH)
                ? f.getInteger(MediaFormat.KEY_WIDTH) : 0;
    }

    private static int displayHeight(MediaFormat f) {
        if (f.containsKey(MediaFormat.KEY_CROP_TOP)
                && f.containsKey(MediaFormat.KEY_CROP_BOTTOM)) {
            int h = f.getInteger(MediaFormat.KEY_CROP_BOTTOM)
                    - f.getInteger(MediaFormat.KEY_CROP_TOP) + 1;
            if (h > 0) return h;
        }
        return f.containsKey(MediaFormat.KEY_HEIGHT)
                ? f.getInteger(MediaFormat.KEY_HEIGHT) : 0;
    }

    private static int normalizeRotation(int degrees) {
        int r = ((degrees % 360) + 360) % 360;
        return ((r + 45) / 90 * 90) % 360; // snap to 0/90/180/270
    }

    // ------------------------------------------------------------------
    // One transcode job
    // ------------------------------------------------------------------

    private static class Job {
        private final Context ctx;
        private final List<Segment> segs;
        private final File outFile;
        private final Listener listener;

        // Normalised options.
        private final int outWidth;
        private final int outHeight;
        private final int videoBitrate;
        private final int fps;
        private final boolean hevc;
        private final boolean muteAudio;
        private final boolean flipHorizontal;
        private final int rotationDegrees;
        private final float speed;
        private final String overlayText;
        private final int overlayColor;
        private final float cropFraction;

        private List<SegmentInfo> infos;
        private long totalDurationUs; // raw (unscaled) sum of segment durations

        private MediaMuxer muxer;
        private int videoTrackIndex = -1;
        private int audioTrackIndex = -1;
        private boolean audioEnabled;
        private boolean muxerStopped;

        private MediaCodec encoder;
        private Surface encoderInputSurface;
        private EglCore egl;
        private TextureRenderer renderer;
        private SurfaceTexture surfaceTexture;
        private Surface decoderSurface;
        private HandlerThread frameThread;

        private final Object frameLock = new Object();
        private boolean frameAvailable;

        private final Object muxerLock = new Object();
        private volatile boolean muxerStarted;
        private boolean muxerReleased; // guarded by muxerLock
        private volatile boolean abort;
        private volatile boolean videoDone;
        private volatile long latestVideoPtsUs = -1;
        private long lastVideoPtsUs = -1;  // video thread only, under muxerLock
        private long lastAudioPtsUs = -1;  // audio thread only, under muxerLock
        private volatile Exception audioError;
        private Thread audioThread;

        private long accumulatedOffsetUs;  // output timeline offset, video thread
        private long processedBaseUs;      // raw duration of finished segments
        private long lastRenderedPtsUs = Long.MIN_VALUE / 2;
        private int framesRendered;
        private int lastProgressPercent = -1;

        Job(Context ctx, List<Segment> segs, Options o, File outFile,
            Listener listener) {
            this.ctx = ctx.getApplicationContext() != null
                    ? ctx.getApplicationContext() : ctx;
            this.segs = segs;
            this.outFile = outFile;
            this.listener = listener;

            outWidth = evenClamp(o.outWidth > 0 ? o.outWidth : 1280);
            outHeight = evenClamp(o.outHeight > 0 ? o.outHeight : 720);
            fps = o.fps > 0 ? Math.min(o.fps, 60) : 30;
            if (o.videoBitrate > 0) {
                videoBitrate = Math.min(o.videoBitrate, 50_000_000);
            } else {
                long est = (long) outWidth * outHeight * fps / 10L;
                videoBitrate = (int) Math.max(500_000L,
                        Math.min(est, 20_000_000L));
            }
            hevc = o.hevc;
            muteAudio = o.muteAudio;
            flipHorizontal = o.flipHorizontal;
            rotationDegrees = normalizeRotation(o.rotationDegrees);
            float s = o.speed;
            if (!(s > 0f) || Float.isNaN(s) || Float.isInfinite(s)) s = 1f;
            speed = Math.max(0.25f, Math.min(s, 4f));
            overlayText = o.overlayText;
            overlayColor = o.overlayColor;
            float c = o.cropFraction;
            if (Float.isNaN(c)) c = 0f;
            cropFraction = Math.max(0f, Math.min(c, 0.4f));
        }

        private static int evenClamp(int v) {
            v = Math.max(16, Math.min(v, 7680));
            return v & ~1; // H.264/HEVC need even dimensions
        }

        File run() throws Exception {
            boolean success = false;
            try {
                infos = new ArrayList<>();
                for (int i = 0; i < segs.size(); i++) {
                    checkCancel();
                    SegmentInfo info = probe(ctx, segs.get(i), i);
                    infos.add(info);
                    totalDurationUs += info.durationUs;
                }

                File parent = outFile.getAbsoluteFile().getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                if (outFile.exists()) outFile.delete();

                muxer = new MediaMuxer(outFile.getAbsolutePath(),
                        MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

                // Audio track is added up front (format known from the
                // first segment); the muxer itself starts later, when the
                // encoder reports its output format.
                SegmentInfo first = infos.get(0);
                if (!muteAudio && first.audioTrack >= 0
                        && first.audioFormat != null) {
                    try {
                        audioTrackIndex = muxer.addTrack(first.audioFormat);
                        audioEnabled = true;
                    } catch (RuntimeException e) {
                        // Muxer cannot carry this audio codec (e.g. some
                        // exotic formats in MP4): fall back to silent video
                        // rather than failing the whole transcode.
                        audioTrackIndex = -1;
                        audioEnabled = false;
                        report(0, "Audio format not supported in MP4, "
                                + "continuing without audio");
                    }
                }

                setupEncoderAndGl();

                if (audioEnabled) startAudioThread();

                for (int i = 0; i < infos.size(); i++) {
                    checkCancel();
                    reportProgress(processedBaseUs,
                            "Transcoding segment " + (i + 1) + " of "
                                    + infos.size());
                    processSegment(infos.get(i));
                    processedBaseUs += infos.get(i).durationUs;
                    accumulatedOffsetUs +=
                            (long) (infos.get(i).durationUs / speed);
                    reportProgress(processedBaseUs, null);
                }

                if (framesRendered == 0) {
                    throw new IOException("no video frames were decoded");
                }

                reportProgress(totalDurationUs, "Finishing");
                encoder.signalEndOfInputStream();
                drainEncoder(true);

                synchronized (muxerLock) {
                    videoDone = true;
                    muxerLock.notifyAll();
                }
                joinAudioThread();
                if (audioError != null) {
                    throw new IOException("audio passthrough failed: "
                            + audioError.getMessage(), audioError);
                }
                if (!muxerStarted) {
                    throw new IOException("encoder never produced output");
                }
                synchronized (muxerLock) {
                    if (!muxerStopped) {
                        muxer.stop();
                        muxerStopped = true;
                    }
                }
                if (!outFile.exists() || outFile.length() <= 0) {
                    throw new IOException("output file is empty");
                }
                report(100, "Done");
                success = true;
                return outFile;
            } finally {
                cleanup();
                if (!success && outFile.exists()) {
                    // Partial output (including on cancel) is useless.
                    outFile.delete();
                }
            }
        }

        // ---------------- encoder + EGL + renderer ----------------

        private void setupEncoderAndGl() throws IOException {
            String mime = MIME_AVC;
            if (hevc) {
                if (hevcEncoderAvailable()) {
                    mime = MIME_HEVC;
                } else {
                    report(0, "HEVC encoder unavailable, using H.264");
                }
            }
            MediaFormat format = MediaFormat.createVideoFormat(
                    mime, outWidth, outHeight);
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
            format.setInteger(MediaFormat.KEY_BIT_RATE, videoBitrate);
            format.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2);

            // Pick the first encoder for this mime ourselves so the
            // bitrate-mode check applies to the codec we actually use.
            MediaCodecInfo chosen = null;
            boolean vbrSupported = false;
            try {
                MediaCodecList list =
                        new MediaCodecList(MediaCodecList.REGULAR_CODECS);
                for (MediaCodecInfo info : list.getCodecInfos()) {
                    if (!info.isEncoder()) continue;
                    boolean supports = false;
                    for (String type : info.getSupportedTypes()) {
                        if (mime.equalsIgnoreCase(type)) supports = true;
                    }
                    if (!supports) continue;
                    chosen = info;
                    try {
                        MediaCodecInfo.EncoderCapabilities caps =
                                info.getCapabilitiesForType(mime)
                                        .getEncoderCapabilities();
                        vbrSupported = caps != null && caps
                                .isBitrateModeSupported(
                                        MediaCodecInfo.EncoderCapabilities
                                                .BITRATE_MODE_VBR);
                    } catch (RuntimeException ignored) {
                        vbrSupported = false;
                    }
                    break;
                }
            } catch (RuntimeException ignored) {
                chosen = null;
            }
            if (vbrSupported) {
                format.setInteger(MediaFormat.KEY_BITRATE_MODE,
                        MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR);
            }

            encoder = chosen != null
                    ? MediaCodec.createByCodecName(chosen.getName())
                    : MediaCodec.createEncoderByType(mime);
            encoder.configure(format, null, null,
                    MediaCodec.CONFIGURE_FLAG_ENCODE);
            encoderInputSurface = encoder.createInputSurface();
            encoder.start();

            egl = new EglCore(encoderInputSurface);
            egl.makeCurrent();

            renderer = new TextureRenderer();
            renderer.init(overlayText, overlayColor, outWidth, outHeight);

            frameThread = new HandlerThread("smartvideo-frame");
            frameThread.start();
            surfaceTexture = new SurfaceTexture(renderer.textureId());
            surfaceTexture.setOnFrameAvailableListener(
                    st -> {
                        synchronized (frameLock) {
                            frameAvailable = true;
                            frameLock.notifyAll();
                        }
                    },
                    new Handler(frameThread.getLooper()));
            decoderSurface = new Surface(surfaceTexture);
        }

        // ---------------- video segment ----------------

        private void processSegment(SegmentInfo info) throws Exception {
            MediaExtractor extractor = new MediaExtractor();
            MediaCodec decoder = null;
            try {
                extractor.setDataSource(ctx, info.seg.uri, null);
                extractor.selectTrack(info.videoTrack);
                MediaFormat format = extractor.getTrackFormat(info.videoTrack);
                int srcW = displayWidth(format);
                int srcH = displayHeight(format);
                if (srcW > 0 && srcH > 0) {
                    info.srcWidth = srcW;
                    info.srcHeight = srcH;
                }
                if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                    info.rotation = normalizeRotation(
                            format.getInteger(MediaFormat.KEY_ROTATION));
                }
                surfaceTexture.setDefaultBufferSize(
                        info.srcWidth, info.srcHeight);

                decoder = MediaCodec.createDecoderByType(info.videoMime);
                decoder.configure(format, decoderSurface, null, 0);
                decoder.start();

                if (info.startUs > 0) {
                    extractor.seekTo(info.startUs,
                            MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                }

                MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();
                boolean inputDone = false;
                boolean outputDone = false;
                long lastActivityMs = System.currentTimeMillis();
                long minFrameIntervalUs = (long) (1_000_000L / fps * 0.9);

                while (!outputDone) {
                    checkCancel();
                    if (audioError != null
                            && !(audioError instanceof InterruptedException)) {
                        throw new IOException("audio passthrough failed: "
                                + audioError.getMessage(), audioError);
                    }
                    if (System.currentTimeMillis() - lastActivityMs
                            > STALL_TIMEOUT_MS) {
                        throw new IOException("decoder stalled");
                    }

                    // Feed decoder input.
                    if (!inputDone) {
                        int inIndex = decoder.dequeueInputBuffer(10_000);
                        if (inIndex >= 0) {
                            lastActivityMs = System.currentTimeMillis();
                            ByteBuffer inBuf =
                                    decoder.getInputBuffer(inIndex);
                            long sampleTime = extractor.getSampleTime();
                            // Feed a little past endUs: with B-frames,
                            // samples arrive in decode order, so a sample
                            // past the end can precede frames still inside
                            // the trim range. Rendering is gated on pts.
                            boolean pastEnd = sampleTime < 0
                                    || sampleTime > info.endUs + 2_000_000L;
                            if (pastEnd || inBuf == null) {
                                decoder.queueInputBuffer(inIndex, 0, 0,
                                        info.endUs,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                                inputDone = true;
                            } else {
                                inBuf.clear();
                                int size = extractor.readSampleData(inBuf, 0);
                                if (size < 0) {
                                    decoder.queueInputBuffer(inIndex, 0, 0,
                                            info.endUs,
                                            MediaCodec
                                                    .BUFFER_FLAG_END_OF_STREAM);
                                    inputDone = true;
                                } else {
                                    decoder.queueInputBuffer(inIndex, 0, size,
                                            sampleTime, 0);
                                    extractor.advance();
                                }
                            }
                        }
                    }

                    // Drain decoder output.
                    int outIndex =
                            decoder.dequeueOutputBuffer(bufferInfo, 10_000);
                    if (outIndex >= 0) {
                        lastActivityMs = System.currentTimeMillis();
                        boolean eos = (bufferInfo.flags
                                & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                        boolean codecConfig = (bufferInfo.flags
                                & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0;
                        long pts = bufferInfo.presentationTimeUs;
                        boolean inRange = pts >= info.startUs
                                && pts < info.endUs;
                        boolean render = inRange && !codecConfig
                                && !(eos && bufferInfo.size == 0);
                        // Enforce the requested frame rate by dropping
                        // frames that arrive too close together.
                        long outPts = accumulatedOffsetUs
                                + (long) ((pts - info.startUs) / speed);
                        if (render && framesRendered > 0
                                && outPts - lastRenderedPtsUs
                                        < minFrameIntervalUs) {
                            render = false;
                        }
                        if (render) {
                            synchronized (frameLock) {
                                frameAvailable = false;
                            }
                            decoder.releaseOutputBuffer(outIndex, true);
                            awaitFrame();
                            surfaceTexture.updateTexImage();
                            float[] stMatrix = new float[16];
                            surfaceTexture.getTransformMatrix(stMatrix);
                            long renderPts = Math.max(outPts, 0L);
                            if (renderPts <= lastVideoPtsUs) {
                                renderPts = lastVideoPtsUs + 1;
                            }
                            int totalRotation = normalizeRotation(
                                    info.rotation + rotationDegrees);
                            renderer.drawFrame(stMatrix, totalRotation,
                                    flipHorizontal, cropFraction,
                                    info.srcWidth, info.srcHeight,
                                    outWidth, outHeight);
                            EGLExt.eglPresentationTimeANDROID(
                                    egl.display(), egl.surface(),
                                    renderPts * 1000L);
                            if (!egl.swapBuffers()) {
                                throw new IOException(
                                        "eglSwapBuffers failed");
                            }
                            lastRenderedPtsUs = renderPts;
                            framesRendered++;
                            reportProgress(processedBaseUs
                                    + clamp(pts - info.startUs, 0,
                                            info.durationUs), null);
                            drainEncoder(false);
                        } else {
                            decoder.releaseOutputBuffer(outIndex, false);
                        }
                        if (eos) outputDone = true;
                    } else if (outIndex
                            == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        // Decoder format change: dimensions were already
                        // taken from the extractor; nothing to do.
                        lastActivityMs = System.currentTimeMillis();
                    }
                }
                drainEncoder(false);
            } finally {
                if (decoder != null) {
                    try {
                        decoder.stop();
                    } catch (RuntimeException ignored) {
                    }
                    decoder.release();
                }
                extractor.release();
            }
        }

        private void awaitFrame() throws InterruptedException {
            synchronized (frameLock) {
                long deadline = System.currentTimeMillis() + 1000L;
                while (!frameAvailable && !cancelRequested && !abort) {
                    long wait = deadline - System.currentTimeMillis();
                    if (wait <= 0) break;
                    frameLock.wait(wait);
                }
            }
            checkCancel();
        }

        /**
         * Drains encoder output into the muxer. With endOfStream, blocks
         * until the encoder's EOS buffer arrives.
         */
        private void drainEncoder(boolean endOfStream) throws Exception {
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long lastActivityMs = System.currentTimeMillis();
            while (true) {
                checkCancel();
                int index = encoder.dequeueOutputBuffer(info,
                        endOfStream ? 10_000 : 0);
                if (index == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (!endOfStream) return;
                    if (System.currentTimeMillis() - lastActivityMs
                            > STALL_TIMEOUT_MS) {
                        throw new IOException("encoder stalled");
                    }
                    continue;
                }
                lastActivityMs = System.currentTimeMillis();
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (videoTrackIndex < 0) {
                        MediaFormat newFormat = encoder.getOutputFormat();
                        synchronized (muxerLock) {
                            videoTrackIndex = muxer.addTrack(newFormat);
                            muxer.start();
                            muxerStarted = true;
                            muxerLock.notifyAll();
                        }
                    }
                    continue;
                }
                if (index < 0) continue; // other INFO_* codes

                ByteBuffer buffer = encoder.getOutputBuffer(index);
                boolean codecConfig = (info.flags
                        & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0;
                boolean eos = (info.flags
                        & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                if (buffer != null && info.size > 0 && !codecConfig
                        && muxerStarted) {
                    buffer.position(info.offset);
                    buffer.limit(info.offset + info.size);
                    synchronized (muxerLock) {
                        if (info.presentationTimeUs <= lastVideoPtsUs) {
                            info.presentationTimeUs = lastVideoPtsUs + 1;
                        }
                        muxer.writeSampleData(videoTrackIndex, buffer, info);
                        lastVideoPtsUs = info.presentationTimeUs;
                        latestVideoPtsUs = info.presentationTimeUs;
                        muxerLock.notifyAll();
                    }
                }
                encoder.releaseOutputBuffer(index, false);
                if (eos) {
                    if (endOfStream) return;
                    // EOS without being asked: nothing more will come.
                    return;
                }
                if (!endOfStream) {
                    // Keep draining while buffers are ready; the
                    // TRY_AGAIN_LATER branch above returns.
                    continue;
                }
            }
        }

        // ---------------- audio passthrough thread ----------------

        private void startAudioThread() {
            audioThread = new Thread(this::audioLoop, "smartvideo-audio");
            audioThread.setDaemon(true);
            audioThread.start();
        }

        private void audioLoop() {
            SegmentInfo first = infos.get(0);
            long audioOffsetUs = 0;
            try {
                for (SegmentInfo info : infos) {
                    checkCancel();
                    boolean compatible = info.audioTrack >= 0
                            && first.audioMime != null
                            && first.audioMime.equals(info.audioMime)
                            && first.audioSampleRate == info.audioSampleRate
                            && first.audioChannels == info.audioChannels;
                    if (compatible) {
                        copyAudioSegment(info, audioOffsetUs);
                    }
                    // Even a skipped segment advances the timeline, so
                    // later audio stays in sync with the video.
                    audioOffsetUs += (long) (info.durationUs / speed);
                }
            } catch (InterruptedException e) {
                audioError = e;
            } catch (Exception e) {
                audioError = e;
            } finally {
                synchronized (muxerLock) {
                    muxerLock.notifyAll();
                }
            }
        }

        private void copyAudioSegment(SegmentInfo info, long audioOffsetUs)
                throws Exception {
            MediaExtractor extractor = new MediaExtractor();
            try {
                extractor.setDataSource(ctx, info.seg.uri, null);
                extractor.selectTrack(info.audioTrack);
                if (info.startUs > 0) {
                    extractor.seekTo(info.startUs,
                            MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                }
                int capacity = info.audioMaxInputSize > 0
                        ? info.audioMaxInputSize : 256 * 1024;
                ByteBuffer buffer = ByteBuffer.allocateDirect(capacity);
                MediaCodec.BufferInfo bufferInfo =
                        new MediaCodec.BufferInfo();

                while (true) {
                    checkCancel();
                    if (abort) throw new InterruptedException("aborted");
                    long sampleTime = extractor.getSampleTime();
                    if (sampleTime < 0 || sampleTime >= info.endUs) break;
                    int sampleSize = extractor.getSampleSize() > Integer.MAX_VALUE
                            ? -1 : (int) extractor.getSampleSize();
                    if (sampleSize > buffer.capacity()) {
                        buffer = ByteBuffer.allocateDirect(sampleSize);
                    }
                    buffer.clear();
                    int size = extractor.readSampleData(buffer, 0);
                    int flags = extractor.getSampleFlags();
                    extractor.advance();
                    if (size < 0) break;
                    if (sampleTime < info.startUs) continue;
                    if ((flags & MediaExtractor.SAMPLE_FLAG_ENCRYPTED) != 0) {
                        continue; // cannot mux encrypted samples
                    }
                    long outPts = audioOffsetUs
                            + (long) ((sampleTime - info.startUs) / speed);
                    waitForMuxerAndTurn(outPts);
                    bufferInfo.set(0, size, outPts,
                            (flags & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                                    ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0);
                    synchronized (muxerLock) {
                        if (muxerReleased) {
                            throw new InterruptedException("aborted");
                        }
                        if (bufferInfo.presentationTimeUs
                                <= lastAudioPtsUs) {
                            bufferInfo.presentationTimeUs =
                                    lastAudioPtsUs + 1;
                        }
                        muxer.writeSampleData(audioTrackIndex, buffer,
                                bufferInfo);
                        lastAudioPtsUs = bufferInfo.presentationTimeUs;
                    }
                }
            } finally {
                extractor.release();
            }
        }

        /**
         * Audio samples are buffered in this thread until the muxer has
         * started (video format known), and throttled so audio does not
         * run far ahead of the video in the file (keeps samples roughly
         * interleaved). Released immediately once the video is done.
         */
        private void waitForMuxerAndTurn(long outPts)
                throws InterruptedException {
            synchronized (muxerLock) {
                while (true) {
                    if (cancelRequested || abort) {
                        throw new InterruptedException("cancelled");
                    }
                    if (muxerStarted
                            && (videoDone
                                    || outPts <= latestVideoPtsUs
                                            + AUDIO_AHEAD_LIMIT_US)) {
                        return;
                    }
                    muxerLock.wait(100L);
                }
            }
        }

        private void joinAudioThread() throws InterruptedException {
            if (audioThread == null) return;
            while (audioThread.isAlive()) {
                checkCancel();
                audioThread.join(100L);
            }
        }

        // ---------------- progress / cancel / cleanup ----------------

        private void reportProgress(long processedRawUs, String msg) {
            int percent = totalDurationUs > 0
                    ? (int) (clamp(processedRawUs, 0, totalDurationUs)
                            * 99L / totalDurationUs)
                    : 0;
            report(percent, msg);
        }

        private void report(int percent, String msg) {
            if (listener == null) return;
            if (percent == lastProgressPercent && msg == null) return;
            lastProgressPercent = percent;
            try {
                listener.onProgress(percent, msg == null ? "" : msg);
            } catch (RuntimeException ignored) {
                // A broken listener must not break the transcode.
            }
        }

        private void checkCancel() throws InterruptedException {
            if (cancelRequested) throw new InterruptedException("cancelled");
        }

        private static long clamp(long v, long lo, long hi) {
            return Math.max(lo, Math.min(v, hi));
        }

        private void cleanup() {
            synchronized (muxerLock) {
                abort = true;
                videoDone = true;
                muxerLock.notifyAll();
            }
            synchronized (frameLock) {
                frameLock.notifyAll();
            }
            if (audioThread != null && audioThread.isAlive()) {
                audioThread.interrupt();
                try {
                    audioThread.join(2000L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            if (renderer != null) {
                try {
                    renderer.release();
                } catch (RuntimeException ignored) {
                }
                renderer = null;
            }
            if (decoderSurface != null) {
                decoderSurface.release();
                decoderSurface = null;
            }
            if (surfaceTexture != null) {
                surfaceTexture.release();
                surfaceTexture = null;
            }
            if (egl != null) {
                egl.release();
                egl = null;
            }
            if (encoder != null) {
                try {
                    encoder.stop();
                } catch (RuntimeException ignored) {
                }
                encoder.release();
                encoder = null;
            }
            if (encoderInputSurface != null) {
                encoderInputSurface.release();
                encoderInputSurface = null;
            }
            if (muxer != null) {
                synchronized (muxerLock) {
                    muxerReleased = true;
                }
                try {
                    muxer.release();
                } catch (RuntimeException ignored) {
                }
                muxer = null;
            }
            if (frameThread != null) {
                frameThread.quitSafely();
                frameThread = null;
            }
        }
    }

    // ------------------------------------------------------------------
    // EGL14 wrapper around the encoder input surface
    // ------------------------------------------------------------------

    private static class EglCore {
        private EGLDisplay display = EGL14.EGL_NO_DISPLAY;
        private EGLContext context = EGL14.EGL_NO_CONTEXT;
        private EGLSurface surface = EGL14.EGL_NO_SURFACE;

        EglCore(Surface windowSurface) throws IOException {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            if (display == EGL14.EGL_NO_DISPLAY) {
                throw new IOException("eglGetDisplay failed");
            }
            int[] version = new int[2];
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                throw new IOException("eglInitialize failed");
            }
            EGLConfig config = chooseConfig(true);
            if (config == null) config = chooseConfig(false);
            if (config == null) {
                throw new IOException("no suitable EGL config");
            }
            int[] contextAttribs = {
                    EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                    EGL14.EGL_NONE
            };
            context = EGL14.eglCreateContext(display, config,
                    EGL14.EGL_NO_CONTEXT, contextAttribs, 0);
            if (context == EGL14.EGL_NO_CONTEXT) {
                throw new IOException("eglCreateContext failed");
            }
            int[] surfaceAttribs = {EGL14.EGL_NONE};
            surface = EGL14.eglCreateWindowSurface(display, config,
                    windowSurface, surfaceAttribs, 0);
            if (surface == EGL14.EGL_NO_SURFACE) {
                throw new IOException("eglCreateWindowSurface failed");
            }
        }

        private EGLConfig chooseConfig(boolean recordable) {
            int[] attribs = recordable
                    ? new int[]{
                            EGL14.EGL_RED_SIZE, 8,
                            EGL14.EGL_GREEN_SIZE, 8,
                            EGL14.EGL_BLUE_SIZE, 8,
                            EGL14.EGL_ALPHA_SIZE, 8,
                            EGL14.EGL_RENDERABLE_TYPE,
                            EGL14.EGL_OPENGL_ES2_BIT,
                            EGL_RECORDABLE_ANDROID, 1,
                            EGL14.EGL_NONE}
                    : new int[]{
                            EGL14.EGL_RED_SIZE, 8,
                            EGL14.EGL_GREEN_SIZE, 8,
                            EGL14.EGL_BLUE_SIZE, 8,
                            EGL14.EGL_ALPHA_SIZE, 8,
                            EGL14.EGL_RENDERABLE_TYPE,
                            EGL14.EGL_OPENGL_ES2_BIT,
                            EGL14.EGL_NONE};
            EGLConfig[] configs = new EGLConfig[1];
            int[] numConfigs = new int[1];
            boolean ok = EGL14.eglChooseConfig(display, attribs, 0,
                    configs, 0, 1, numConfigs, 0);
            return ok && numConfigs[0] > 0 ? configs[0] : null;
        }

        void makeCurrent() throws IOException {
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                throw new IOException("eglMakeCurrent failed");
            }
        }

        boolean swapBuffers() {
            return EGL14.eglSwapBuffers(display, surface);
        }

        EGLDisplay display() {
            return display;
        }

        EGLSurface surface() {
            return surface;
        }

        void release() {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                if (surface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(display, surface);
                }
                if (context != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(display, context);
                }
                EGL14.eglTerminate(display);
            }
            display = EGL14.EGL_NO_DISPLAY;
            context = EGL14.EGL_NO_CONTEXT;
            surface = EGL14.EGL_NO_SURFACE;
        }
    }

    // ------------------------------------------------------------------
    // OpenGL ES 2.0 renderer: OES frame + optional bitmap text overlay
    // ------------------------------------------------------------------

    private static class TextureRenderer {
        private static final String VERTEX_SHADER =
                "uniform mat4 uTexMatrix;\n"
                        + "attribute vec4 aPosition;\n"
                        + "attribute vec4 aTexCoord;\n"
                        + "varying vec2 vTexCoord;\n"
                        + "void main() {\n"
                        + "  gl_Position = aPosition;\n"
                        + "  vTexCoord = (uTexMatrix * aTexCoord).xy;\n"
                        + "}\n";

        private static final String FRAGMENT_OES =
                "#extension GL_OES_EGL_image_external : require\n"
                        + "precision mediump float;\n"
                        + "varying vec2 vTexCoord;\n"
                        + "uniform samplerExternalOES sTexture;\n"
                        + "void main() {\n"
                        + "  gl_FragColor = texture2D(sTexture, vTexCoord);\n"
                        + "}\n";

        private static final String FRAGMENT_2D =
                "precision mediump float;\n"
                        + "varying vec2 vTexCoord;\n"
                        + "uniform sampler2D sTexture;\n"
                        + "void main() {\n"
                        + "  gl_FragColor = texture2D(sTexture, vTexCoord);\n"
                        + "}\n";

        private static final float[] IDENTITY = {
                1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};

        private static class Program {
            int id;
            int aPosition;
            int aTexCoord;
            int uTexMatrix;
            int sTexture;
        }

        private Program oesProgram;
        private Program overlayProgram;
        private int textureId;
        private int overlayTextureId;
        private Bitmap overlayBitmap;

        private final FloatBuffer positionBuffer = makeBuffer(8);
        private final FloatBuffer texCoordBuffer = makeBuffer(8);

        private static FloatBuffer makeBuffer(int floats) {
            return ByteBuffer.allocateDirect(floats * 4)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
        }

        int textureId() {
            return textureId;
        }

        void init(String overlayText, int overlayColor,
                  int outWidth, int outHeight) throws IOException {
            oesProgram = buildProgram(FRAGMENT_OES);
            int[] textures = new int[1];
            GLES20.glGenTextures(1, textures, 0);
            textureId = textures[0];
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                    textureId);
            setTextureParams(GLES11Ext.GL_TEXTURE_EXTERNAL_OES);
            checkGlError("OES texture setup");

            if (overlayText != null && !overlayText.trim().isEmpty()) {
                overlayBitmap = makeOverlayBitmap(overlayText, overlayColor,
                        outWidth, outHeight);
                if (overlayBitmap != null) {
                    overlayProgram = buildProgram(FRAGMENT_2D);
                    GLES20.glGenTextures(1, textures, 0);
                    overlayTextureId = textures[0];
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,
                            overlayTextureId);
                    setTextureParams(GLES20.GL_TEXTURE_2D);
                    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0,
                            overlayBitmap, 0);
                    checkGlError("overlay texture upload");
                }
            }
        }

        private static void setTextureParams(int target) {
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER,
                    GLES20.GL_LINEAR);
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER,
                    GLES20.GL_LINEAR);
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S,
                    GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T,
                    GLES20.GL_CLAMP_TO_EDGE);
        }

        /**
         * Draws one decoded frame, letterboxed into the output size so the
         * source aspect ratio is preserved, plus the text overlay if any.
         * Rotation is applied by rotating the quad vertices; flip mirrors
         * the final image horizontally; crop insets the texture coords.
         */
        void drawFrame(float[] stMatrix, int totalRotation,
                       boolean flipHorizontal, float cropFraction,
                       int srcWidth, int srcHeight,
                       int outWidth, int outHeight) throws IOException {
            GLES20.glViewport(0, 0, outWidth, outHeight);
            GLES20.glClearColor(0f, 0f, 0f, 1f);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
            GLES20.glDisable(GLES20.GL_BLEND);

            float srcAspect = (totalRotation == 90 || totalRotation == 270)
                    ? srcHeight / (float) srcWidth
                    : srcWidth / (float) srcHeight;
            float outAspect = outWidth / (float) outHeight;
            int viewW, viewH;
            if (outAspect > srcAspect) {
                viewH = outHeight;
                viewW = Math.max(2, Math.round(outHeight * srcAspect));
            } else {
                viewW = outWidth;
                viewH = Math.max(2, Math.round(outWidth / srcAspect));
            }
            GLES20.glViewport((outWidth - viewW) / 2,
                    (outHeight - viewH) / 2, viewW, viewH);

            float[] positions = {
                    -1f, -1f,   // bottom-left
                    1f, -1f,    // bottom-right
                    -1f, 1f,    // top-left
                    1f, 1f};    // top-right
            for (int i = 0; i < 4; i++) {
                float x = positions[i * 2];
                float y = positions[i * 2 + 1];
                float rx, ry;
                switch (totalRotation) {
                    case 90:  // clockwise: (x,y) -> (y,-x)
                        rx = y;
                        ry = -x;
                        break;
                    case 180:
                        rx = -x;
                        ry = -y;
                        break;
                    case 270: // clockwise 270: (x,y) -> (-y,x)
                        rx = -y;
                        ry = x;
                        break;
                    default:
                        rx = x;
                        ry = y;
                        break;
                }
                if (flipHorizontal) rx = -rx;
                positions[i * 2] = rx;
                positions[i * 2 + 1] = ry;
            }
            float c = cropFraction;
            float[] texCoords = {
                    c, c,
                    1f - c, c,
                    c, 1f - c,
                    1f - c, 1f - c};
            drawQuad(oesProgram, GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                    textureId, positions, texCoords, stMatrix);

            if (overlayBitmap != null && overlayProgram != null) {
                GLES20.glViewport(0, 0, outWidth, outHeight);
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,
                        GLES20.GL_ONE_MINUS_SRC_ALPHA);
                float halfW = overlayBitmap.getWidth() / (float) outWidth;
                float halfH = overlayBitmap.getHeight() / (float) outHeight;
                float centreY = -1f + 0.08f + halfH; // bottom margin
                float[] overlayPositions = {
                        -halfW, centreY - halfH,
                        halfW, centreY - halfH,
                        -halfW, centreY + halfH,
                        halfW, centreY + halfH};
                // Bitmap row 0 is the top; flip V so text is upright.
                float[] overlayTexCoords = {
                        0f, 1f,
                        1f, 1f,
                        0f, 0f,
                        1f, 0f};
                drawQuad(overlayProgram, GLES20.GL_TEXTURE_2D,
                        overlayTextureId, overlayPositions,
                        overlayTexCoords, IDENTITY);
                GLES20.glDisable(GLES20.GL_BLEND);
            }
            checkGlError("drawFrame");
        }

        private void drawQuad(Program program, int target, int texId,
                              float[] positions, float[] texCoords,
                              float[] texMatrix) {
            GLES20.glUseProgram(program.id);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(target, texId);
            GLES20.glUniform1i(program.sTexture, 0);
            GLES20.glUniformMatrix4fv(program.uTexMatrix, 1, false,
                    texMatrix, 0);

            positionBuffer.clear();
            positionBuffer.put(positions);
            positionBuffer.position(0);
            GLES20.glEnableVertexAttribArray(program.aPosition);
            GLES20.glVertexAttribPointer(program.aPosition, 2,
                    GLES20.GL_FLOAT, false, 0, positionBuffer);

            texCoordBuffer.clear();
            texCoordBuffer.put(texCoords);
            texCoordBuffer.position(0);
            GLES20.glEnableVertexAttribArray(program.aTexCoord);
            GLES20.glVertexAttribPointer(program.aTexCoord, 2,
                    GLES20.GL_FLOAT, false, 0, texCoordBuffer);

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

            GLES20.glDisableVertexAttribArray(program.aPosition);
            GLES20.glDisableVertexAttribArray(program.aTexCoord);
        }

        private Program buildProgram(String fragmentShader)
                throws IOException {
            int vertex = compileShader(GLES20.GL_VERTEX_SHADER,
                    VERTEX_SHADER);
            int fragment = compileShader(GLES20.GL_FRAGMENT_SHADER,
                    fragmentShader);
            int id = GLES20.glCreateProgram();
            if (id == 0) throw new IOException("glCreateProgram failed");
            GLES20.glAttachShader(id, vertex);
            GLES20.glAttachShader(id, fragment);
            GLES20.glLinkProgram(id);
            int[] status = new int[1];
            GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0);
            GLES20.glDeleteShader(vertex);
            GLES20.glDeleteShader(fragment);
            if (status[0] == 0) {
                String log = GLES20.glGetProgramInfoLog(id);
                GLES20.glDeleteProgram(id);
                throw new IOException("GL program link failed: " + log);
            }
            Program p = new Program();
            p.id = id;
            p.aPosition = GLES20.glGetAttribLocation(id, "aPosition");
            p.aTexCoord = GLES20.glGetAttribLocation(id, "aTexCoord");
            p.uTexMatrix = GLES20.glGetUniformLocation(id, "uTexMatrix");
            p.sTexture = GLES20.glGetUniformLocation(id, "sTexture");
            return p;
        }

        private int compileShader(int type, String source)
                throws IOException {
            int id = GLES20.glCreateShader(type);
            if (id == 0) throw new IOException("glCreateShader failed");
            GLES20.glShaderSource(id, source);
            GLES20.glCompileShader(id);
            int[] status = new int[1];
            GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0);
            if (status[0] == 0) {
                String log = GLES20.glGetShaderInfoLog(id);
                GLES20.glDeleteShader(id);
                throw new IOException("GL shader compile failed: " + log);
            }
            return id;
        }

        /**
         * Renders the overlay text into a bitmap: coloured text on a
         * semi-transparent dark rounded background, sized relative to the
         * output height and shrunk/ellipsised to fit the output width.
         */
        private Bitmap makeOverlayBitmap(String text, int color,
                                         int outWidth, int outHeight) {
            String[] lines = text.trim().split("\n");
            if (lines.length > 4) {
                String[] trimmed = new String[4];
                System.arraycopy(lines, 0, trimmed, 0, 4);
                lines = trimmed;
            }
            TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            paint.setTypeface(Typeface.create(Typeface.SANS_SERIF,
                    Typeface.BOLD));
            float textSize = Math.max(24f,
                    Math.min(outHeight * 0.05f, 72f));
            paint.setTextSize(textSize);

            float maxBitmapWidth = outWidth * 0.92f;
            float paddingX = textSize * 0.6f;
            float maxTextWidth = maxBitmapWidth - 2f * paddingX;
            float widest = 0f;
            for (String line : lines) {
                widest = Math.max(widest, paint.measureText(line));
            }
            if (widest > maxTextWidth && widest > 0) {
                textSize = Math.max(14f, textSize * maxTextWidth / widest);
                paint.setTextSize(textSize);
                paddingX = textSize * 0.6f;
                maxTextWidth = maxBitmapWidth - 2f * paddingX;
                widest = 0f;
                for (int i = 0; i < lines.length; i++) {
                    lines[i] = TextUtils.ellipsize(lines[i], paint,
                            maxTextWidth, TextUtils.TruncateAt.END)
                            .toString();
                    widest = Math.max(widest, paint.measureText(lines[i]));
                }
            }
            float paddingY = textSize * 0.45f;
            float lineHeight = textSize * 1.25f;
            int bmpWidth = (int) Math.ceil(widest + 2f * paddingX);
            int bmpHeight = (int) Math.ceil(
                    lineHeight * lines.length + 2f * paddingY);
            bmpWidth = Math.max(2, Math.min(bmpWidth, outWidth));
            bmpHeight = Math.max(2, Math.min(bmpHeight, outHeight / 2));

            Bitmap bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight,
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(Color.argb(150, 0, 0, 0));
            float radius = textSize * 0.4f;
            canvas.drawRoundRect(0f, 0f, bmpWidth, bmpHeight,
                    radius, radius, bg);

            int textColor = color;
            if (textColor == 0) {
                textColor = Color.WHITE;
            } else if ((textColor >>> 24) == 0) {
                textColor |= 0xFF000000; // colour given without alpha
            }
            paint.setColor(textColor);
            paint.setTextAlign(Paint.Align.CENTER);
            float baseline = paddingY - paint.ascent();
            for (String line : lines) {
                canvas.drawText(line, bmpWidth / 2f, baseline, paint);
                baseline += lineHeight;
            }
            return bitmap;
        }

        void release() {
            if (textureId != 0) {
                GLES20.glDeleteTextures(1, new int[]{textureId}, 0);
                textureId = 0;
            }
            if (overlayTextureId != 0) {
                GLES20.glDeleteTextures(1, new int[]{overlayTextureId}, 0);
                overlayTextureId = 0;
            }
            if (oesProgram != null) {
                GLES20.glDeleteProgram(oesProgram.id);
                oesProgram = null;
            }
            if (overlayProgram != null) {
                GLES20.glDeleteProgram(overlayProgram.id);
                overlayProgram = null;
            }
            if (overlayBitmap != null) {
                overlayBitmap.recycle();
                overlayBitmap = null;
            }
        }

        private static void checkGlError(String where) throws IOException {
            int error = GLES20.glGetError();
            if (error != GLES20.GL_NO_ERROR) {
                throw new IOException("GL error 0x"
                        + Integer.toHexString(error) + " at " + where);
            }
        }
    }
}
