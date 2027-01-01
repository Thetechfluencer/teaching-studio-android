package com.praise.teachingstudio;
import android.content.*;import android.graphics.*;import android.media.*;import android.net.Uri;import android.os.*;import android.provider.MediaStore;import android.view.Surface;
import java.text.SimpleDateFormat;import java.util.*;
/**
 * v3.9 Board-Direct Clean Recording.
 * Only the teaching board is rendered into the encoder surface; app controls,
 * toolbars, notifications and other apps can never appear in the video,
 * even when Pause/Stop controls are revealed on screen. MediaRecorder
 * handles audio/video muxing and pause/resume. Screen recording remains
 * available for Meet/other-app capture.
 * Honest limits: activity must stay foreground (it does while teaching);
 * long recordings are single-file here (screen mode keeps 30-min Parts).
 */
class BoardRecorder{
 interface Listener{void onStopped(Uri uri,String name,long durationMs,long sizeBytes,String error);}
 static boolean recording=false,paused=false;
 static long startedAt=0,pausedAccum=0,pauseStart=0;
 static String lastName="";
 private final Context ctx;private final BoardView board;private final Listener listener;
 private MediaRecorder rec;private Uri outUri;private ParcelFileDescriptor pfd;
 private Thread feeder;private volatile boolean feeding=false;
 private volatile Bitmap snapshot=null;private final Handler main=new Handler(Looper.getMainLooper());
 private Runnable snapTick;private PowerManager.WakeLock wake;
 private int outW,outH,fps;private String name;
 BoardRecorder(Context c,BoardView b,Listener l){ctx=c;board=b;listener=l;}
 static long elapsedMs(){return recording?RecorderLogic.elapsed(startedAt,pausedAccum,pauseStart,paused,System.currentTimeMillis()):0;}
 void start(String title,int aspect,int quality,int fpsIn,boolean mic,int voiceMode,int audioKbps,boolean hevc,int compression)throws Exception{
  if(recording)throw new IllegalStateException("Already recording");
  int[] size=RecorderLogic.aspectSize(aspect,quality);outW=size[0];outH=size[1];
  fps=RecorderLogic.effectiveFps(compression,fpsIn);
  name=RecorderLogic.sanitize(title)+"_"+new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date())+".mp4";
  ContentValues cv=new ContentValues();
  cv.put(MediaStore.Video.Media.DISPLAY_NAME,name);
  cv.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
  cv.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/TeachingStudio");
  cv.put(MediaStore.Video.Media.IS_PENDING,1);
  outUri=ctx.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv);
  if(outUri==null)throw new IllegalStateException("Could not create the recording file");
  pfd=ctx.getContentResolver().openFileDescriptor(outUri,"w");
  if(pfd==null){ctx.getContentResolver().delete(outUri,null,null);throw new IllegalStateException("Could not open the recording file");}
  int bitrate=RecorderLogic.smartBitrate(outW,outH,fps,hevc,compression);
  Exception last=null;boolean ok=false;
  // Fallback chain: chosen voice+codec -> basic mic+codec -> basic mic+H.264
  int[][] attempts={{RecorderLogic.audioSourceForVoiceMode(voiceMode),hevc?1:0},{MediaRecorder.AudioSource.MIC,hevc?1:0},{MediaRecorder.AudioSource.MIC,0}};
  for(int i=0;i<attempts.length&&!ok;i++){
   if(i==1&&(!mic||voiceMode==RecorderLogic.VOICE_OFF))continue;
   if(i==2&&!hevc)continue;
   try{
    if(rec!=null){try{rec.release();}catch(Exception ignored){}}
    rec=Build.VERSION.SDK_INT>=31?new MediaRecorder(ctx):new MediaRecorder();
    if(mic)rec.setAudioSource(attempts[i][0]);
    rec.setVideoSource(MediaRecorder.VideoSource.SURFACE);
    rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
    rec.setOutputFile(pfd.getFileDescriptor());
    rec.setVideoSize(outW,outH);
    rec.setVideoEncoder(attempts[i][1]==1?MediaRecorder.VideoEncoder.HEVC:MediaRecorder.VideoEncoder.H264);
    if(mic){rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
     rec.setAudioEncodingBitRate(RecorderLogic.effectiveAudioKbps(compression,audioKbps)*1000);
     rec.setAudioSamplingRate(48000);rec.setAudioChannels(1);}
    rec.setVideoFrameRate(fps);
    rec.setVideoEncodingBitRate(attempts[i][1]==1?bitrate:RecorderLogic.smartBitrate(outW,outH,fps,false,compression));
    rec.prepare();ok=true;
   }catch(Exception e){last=e;}
  }
  if(!ok){cleanupPending();throw last!=null?last:new IllegalStateException("Recorder could not start");}
  takeSnapshot();
  rec.start();
  recording=true;paused=false;pausedAccum=0;pauseStart=0;startedAt=System.currentTimeMillis();lastName=name;
  try{PowerManager pm=(PowerManager)ctx.getSystemService(Context.POWER_SERVICE);
   wake=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"TeachingStudio:boardrec");wake.setReferenceCounted(false);wake.acquire(6L*60*60*1000);}catch(Exception ignored){}
  // Refresh board snapshot on main thread ~12x/s (cheap, only board pixels);
  // feeder thread presents frames to encoder at fps.
  snapTick=new Runnable(){public void run(){if(!recording)return;takeSnapshot();main.postDelayed(this,80);}};
  main.post(snapTick);
  feeding=true;
  final Surface surface=rec.getSurface();
  feeder=new Thread(()->feed(surface),"board-recorder-feed");
  feeder.setDaemon(true);feeder.start();
 }
 private void takeSnapshot(){
  try{
   int w=Math.max(2,board.getWidth()),h=Math.max(2,board.getHeight());
   Bitmap bm=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
   Canvas c=new Canvas(bm);board.draw(c);
   Bitmap old=snapshot;snapshot=bm;
   // old bitmap may be in use by feeder; let GC handle it (no recycle).
  }catch(Exception ignored){}
 }
 private void feed(Surface surface){
  Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
  long frameMs=Math.max(16,1000/Math.max(10,fps));
  while(feeding){
   long t0=System.currentTimeMillis();
   if(!paused){
    Canvas c=null;
    try{
     c=surface.lockCanvas(null);
     if(c!=null){
      Bitmap bm=snapshot;
      c.drawColor(board.page().bgColor);
      if(bm!=null){
       float s=Math.min((float)outW/bm.getWidth(),(float)outH/bm.getHeight());
       float dw=bm.getWidth()*s,dh=bm.getHeight()*s;
       RectF dst=new RectF((outW-dw)/2,(outH-dh)/2,(outW+dw)/2,(outH+dh)/2);
       c.drawBitmap(bm,null,dst,p);
      }
     }
    }catch(Exception ignored){}
    finally{if(c!=null){try{surface.unlockCanvasAndPost(c);}catch(Exception ignored){}}}
   }
   long spent=System.currentTimeMillis()-t0;
   try{Thread.sleep(Math.max(1,frameMs-spent));}catch(InterruptedException e){return;}
  }
 }
 void pause(){if(recording&&!paused){try{rec.pause();paused=true;pauseStart=System.currentTimeMillis();}catch(Exception ignored){}}}
 void resume(){if(recording&&paused){try{rec.resume();pausedAccum+=System.currentTimeMillis()-pauseStart;paused=false;}catch(Exception ignored){}}}
 void stop(){
  if(!recording)return;
  long dur=elapsedMs();recording=false;feeding=false;
  if(snapTick!=null)main.removeCallbacks(snapTick);
  try{if(feeder!=null)feeder.join(600);}catch(Exception ignored){}
  String error=null;
  try{rec.stop();}catch(Exception e){error="Recording too short or encoder error — file discarded";}
  try{rec.release();}catch(Exception ignored){}rec=null;
  try{if(pfd!=null)pfd.close();}catch(Exception ignored){}pfd=null;
  try{if(wake!=null&&wake.isHeld())wake.release();}catch(Exception ignored){}wake=null;
  paused=false;
  if(error!=null||RecorderLogic.tooShort(dur)){
   cleanupPending();
   listener.onStopped(null,name,dur,0,error!=null?error:"Recording under 2 seconds discarded");
   return;
  }
  long size=0;
  try{
   ContentValues cv=new ContentValues();cv.put(MediaStore.Video.Media.IS_PENDING,0);
   ctx.getContentResolver().update(outUri,cv,null,null);
   android.database.Cursor cur=ctx.getContentResolver().query(outUri,new String[]{MediaStore.Video.Media.SIZE},null,null,null);
   if(cur!=null){if(cur.moveToFirst())size=cur.getLong(0);cur.close();}
  }catch(Exception ignored){}
  listener.onStopped(outUri,name,dur,size,null);
 }
 private void cleanupPending(){
  try{if(outUri!=null)ctx.getContentResolver().delete(outUri,null,null);}catch(Exception ignored){}
  try{if(pfd!=null)pfd.close();}catch(Exception ignored){}pfd=null;
 }
}
