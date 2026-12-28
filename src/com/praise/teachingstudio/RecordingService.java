package com.praise.teachingstudio;
import android.app.*;import android.content.*;import android.content.pm.ServiceInfo;import android.database.Cursor;import android.graphics.PixelFormat;import android.hardware.display.*;import android.media.*;import android.media.projection.*;import android.net.Uri;import android.os.*;import android.provider.MediaStore;import android.provider.Settings;import android.util.DisplayMetrics;import android.view.*;import android.widget.*;
import java.io.File;import java.text.SimpleDateFormat;import java.util.*;
/**
 * v3.7 Recording Studio engine (compress while recording, unstoppable).
 * Transparent, user-initiated screen recording (MediaProjection + MediaRecorder):
 * countdown, pause/resume with pause-excluded timer, chapter markers, floating
 * control pill, notification Pause/Mark/Stop, mic on/off, H.264/HEVC, smart
 * bitrate, max-duration + low-storage auto-stop, pending-file safety (a failed
 * or too-short recording never leaves a corrupt MP4 in the gallery).
 * Honest limit: other apps' internal audio (Meet/Zoom) is not captured by
 * Android for this app; the microphone is.
 */
public class RecordingService extends Service{
 static boolean recording=false,paused=false,countingDown=false;
 static String lastPath="",lastName="",lastError="";
 static long startedAt=0,pausedAccum=0,pauseStart=0,lastDurationMs=0,lastSizeBytes=0;
 static int curWidth=0,curHeight=0,curBitrate=0,curAudioBitrate=0,curFps=30;
 static boolean curHevc=false,curMic=true,voiceFallback=false,codecFallback=false;static int curVoiceMode=RecorderLogic.VOICE_AUTO,curCompression=RecorderLogic.COMP_EFFICIENT;
 static final ArrayList<Long> markers=new ArrayList<>();
 static final ArrayList<String> partNames=new ArrayList<>();
 static int partNumber=1;
 MediaProjection projection;VirtualDisplay vd;MediaRecorder rec;ParcelFileDescriptor pfd;Uri outUri;
 Handler handler=new Handler(Looper.getMainLooper());
 View overlay;WindowManager wm;TextView overlayTimer;Button overlayPause;
 Runnable autoStop,storageWatch,countdownTick,overlayTick,rollover;
 long maxDurationMs=0;int countdownLeft=0;boolean storageWarned=false;
 String baseName="Lesson";int densityDpi=320;
 PowerManager.WakeLock wakeLock;
 Intent pendingIntent;
 public IBinder onBind(Intent i){return null;}
 static long elapsedMs(){return recording?RecorderLogic.elapsed(startedAt,pausedAccum,pauseStart,paused,System.currentTimeMillis()):0;}
 static long estimatedBytes(){return RecorderLogic.estimateBytes(curBitrate,curAudioBitrate,elapsedMs());}
 public int onStartCommand(Intent intent,int flags,int startId){
  String a=intent==null?"":intent.getAction();
  if("STOP".equals(a)){stopRec();stopSelf();return START_NOT_STICKY;}
  if("PAUSE".equals(a)){pauseRec();return START_STICKY;}
  if("RESUME".equals(a)){resumeRec();return START_STICKY;}
  if("MARK".equals(a)){mark();return START_STICKY;}
  if(recording||countingDown)return START_STICKY;
  pendingIntent=intent;
  try{
   NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
   nm.createNotificationChannel(new NotificationChannel("rec","Lesson recording",NotificationManager.IMPORTANCE_LOW));
   startFg(buildNotification("Preparing recording…"));
   int countdown=intent.getIntExtra("countdown",0);
   if(countdown>0){
    countingDown=true;countdownLeft=countdown;
    countdownTick=new Runnable(){public void run(){
     if(!countingDown)return;
     if(countdownLeft<=0){countingDown=false;begin();return;}
     refreshNotification("Recording starts in "+countdownLeft+"… get your board ready");
     toast("Recording in "+countdownLeft+"…");
     countdownLeft--;handler.postDelayed(this,1000);
    }};
    handler.post(countdownTick);
   }else begin();
  }catch(Exception e){fail(e);}
  return START_STICKY;
 }
 void startFg(Notification n){
  if(Build.VERSION.SDK_INT>=29){
   int type=ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
   boolean mic=pendingIntent==null||pendingIntent.getBooleanExtra("mic",true);
   if(mic&&Build.VERSION.SDK_INT>=30)type|=ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
   startForeground(7,n,type);
  }else startForeground(7,n);
 }
 void acquireWakeLock(){
  try{
   PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
   wakeLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"TeachingStudio:recording");
   wakeLock.setReferenceCounted(false);wakeLock.acquire(6L*60L*60L*1000L);
  }catch(Exception ignored){}
 }
 void releaseWakeLock(){try{if(wakeLock!=null&&wakeLock.isHeld())wakeLock.release();}catch(Exception ignored){}wakeLock=null;}
 void toast(String s){handler.post(()->Toast.makeText(this,s,Toast.LENGTH_SHORT).show());}
 void begin(){
  try{
   Intent intent=pendingIntent;if(intent==null)throw new IllegalStateException("No recording request");
   long free=getFilesDir().getFreeSpace();
   if(!RecorderLogic.canStart(free))throw new IllegalStateException("Not enough storage ("+RecorderLogic.fmtSize(free)+" free). Free space, then record.");
   int code=intent.getIntExtra("code",0);Intent data=intent.getParcelableExtra("data");
   int quality=intent.getIntExtra("quality",1080);
   curCompression=intent.getIntExtra("compression",RecorderLogic.COMP_EFFICIENT);
   curFps=RecorderLogic.effectiveFps(curCompression,intent.getIntExtra("fps",30));
   curMic=intent.getBooleanExtra("mic",true);curVoiceMode=intent.getIntExtra("voiceMode",RecorderLogic.VOICE_AUTO);voiceFallback=false;codecFallback=false;
   curAudioBitrate=curMic?RecorderLogic.effectiveAudioKbps(curCompression,intent.getIntExtra("audioBitrate",192000)/1000)*1000:0;
   boolean wantHevc=intent.getBooleanExtra("hevc",true);
   boolean floating=intent.getBooleanExtra("floating",false);
   maxDurationMs=intent.getLongExtra("maxMs",0);
   String title=intent.getStringExtra("title");
   MediaProjectionManager mpm=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
   projection=mpm.getMediaProjection(code,data);
   if(projection==null)throw new IllegalStateException("Android refused screen capture");
   projection.registerCallback(new MediaProjection.Callback(){public void onStop(){if(recording){stopRec();stopSelf();}}},null);
   DisplayMetrics dm=new DisplayMetrics();((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
   int[] size=RecorderLogic.scaledSize(dm.widthPixels,dm.heightPixels,quality);
   curWidth=size[0];curHeight=size[1];
   curHevc=wantHevc&&hevcEncoderAvailable();
   int bitrate=intent.getIntExtra("bitrate",0);
   curBitrate=bitrate>0?bitrate:RecorderLogic.smartBitrate(curWidth,curHeight,curFps,curHevc,curCompression);
   baseName=RecorderLogic.sanitize(title)+"_"+new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date());
   densityDpi=dm.densityDpi;partNumber=1;partNames.clear();storageWarned=false;
   String name=baseName+".mp4";
   Object[] made=makeRecorder(name);
   rec=(MediaRecorder)made[0];outUri=(Uri)made[1];pfd=(ParcelFileDescriptor)made[2];
   vd=projection.createVirtualDisplay("TeachingStudio",curWidth,curHeight,densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,rec.getSurface(),null,null);
   if(vd==null)throw new IllegalStateException("Could not mirror the screen");
   markers.clear();lastError="";
   acquireWakeLock();
   rec.start();
   recording=true;paused=false;pausedAccum=0;pauseStart=0;startedAt=System.currentTimeMillis();
   lastPath=outUri.toString();lastName=name;partNames.add(name);scheduleRollover();
   refreshNotification("● Recording — "+RecorderLogic.presetLabel(quality,curFps,curHevc,curBitrate,curAudioBitrate,curCompression));
   if(floating)showOverlay();
   if(maxDurationMs>0){autoStop=()->{toast("Maximum recording time reached — saved");stopRec();stopSelf();};handler.postDelayed(autoStop,maxDurationMs);}
   storageWatch=new Runnable(){public void run(){
    if(!recording)return;
    long freeNow=getFilesDir().getFreeSpace();
    if(RecorderLogic.mustStopForStorage(freeNow)){toast("Storage completely full — recording saved safely");stopRec();stopSelf();return;}
    if(!storageWarned&&RecorderLogic.warnStorage(freeNow)){storageWarned=true;toast("Storage low ("+RecorderLogic.fmtSize(freeNow)+" free) — recording continues; free space soon");refreshNotification("● Recording — storage low, free space soon");}
    handler.postDelayed(this,15000);
   }};
   handler.postDelayed(storageWatch,15000);
  }catch(Exception e){fail(e);}
 }

 // Build a prepared recorder + pending MediaStore file for one Part.
 Object[] makeRecorder(String name)throws Exception{
  ContentValues cv=new ContentValues();
  cv.put(MediaStore.Video.Media.DISPLAY_NAME,name);
  cv.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
  cv.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/TeachingStudio");
  cv.put(MediaStore.Video.Media.IS_PENDING,1);
  Uri uri=getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv);
  if(uri==null)throw new IllegalStateException("Could not create the recording file");
  ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(uri,"w");
  if(fd==null){getContentResolver().delete(uri,null,null);throw new IllegalStateException("Could not open the recording file");}
  MediaRecorder r=Build.VERSION.SDK_INT>=31?new MediaRecorder(this):new MediaRecorder();
  r.setOnErrorListener((mr,what,extra)->{if(mr==rec){lastError="Recorder error "+what;stopRec();stopSelf();}});
  // Fallback chain so compression/codec/voice choices can never stop a
  // lesson: chosen voice+codec -> basic mic+codec -> basic mic+H.264
  // (bitrate re-tuned for H.264 so the file stays efficient).
  int[][] attempts=new int[][]{
   {RecorderLogic.audioSourceForVoiceMode(curVoiceMode),curHevc?1:0},
   {MediaRecorder.AudioSource.MIC,curHevc?1:0},
   {MediaRecorder.AudioSource.MIC,0}};
  Exception last=null;boolean prepared=false;
  for(int i=0;i<attempts.length&&!prepared;i++){
   int src=attempts[i][0];boolean hevc=attempts[i][1]==1;
   if(i==1&&(!curMic||curVoiceMode==RecorderLogic.VOICE_OFF))continue;
   if(i==2&&!curHevc)continue;
   try{
    if(i>0)r.reset();
    configureRecorder(r,fd,src,hevc);
    r.prepare();prepared=true;
    if(i==1||(i==2&&curVoiceMode!=RecorderLogic.VOICE_OFF&&curMic)){voiceFallback=true;toast("Voice enhancement unavailable — using basic recording");}
    if(i==2){codecFallback=true;curHevc=false;curBitrate=RecorderLogic.smartBitrate(curWidth,curHeight,curFps,false,curCompression);toast("HEVC unavailable — recording efficiently in H.264");}
   }catch(Exception e){last=e;}
  }
  if(!prepared){try{r.release();}catch(Exception ignored){}try{fd.close();}catch(Exception ignored){}getContentResolver().delete(uri,null,null);throw last!=null?last:new IllegalStateException("Recorder could not start");}
  return new Object[]{r,uri,fd};
 }
 void configureRecorder(MediaRecorder r,ParcelFileDescriptor fd,int audioSource,boolean hevc){
  if(curMic)r.setAudioSource(audioSource);
  r.setVideoSource(MediaRecorder.VideoSource.SURFACE);
  r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
  r.setOutputFile(fd.getFileDescriptor());
  r.setVideoSize(curWidth,curHeight);
  r.setVideoEncoder(hevc?MediaRecorder.VideoEncoder.HEVC:MediaRecorder.VideoEncoder.H264);
  if(curMic){r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);r.setAudioEncodingBitRate(curAudioBitrate);r.setAudioSamplingRate(48000);r.setAudioChannels(1);}
  r.setVideoFrameRate(curFps);
  r.setVideoEncodingBitRate(RecorderLogic.smartBitrate(curWidth,curHeight,curFps,hevc,curCompression));
  try{r.setOrientationHint(rotationHint());}catch(Exception ignored){}
 }
 void scheduleRollover(){
  if(rollover!=null)handler.removeCallbacks(rollover);
  rollover=()->rolloverPart();
  handler.postDelayed(rollover,RecorderLogic.SEGMENT_MS);
 }
 // Every 30 minutes, seamlessly continue into a new Part file. The lesson
 // never stops: the new recorder starts on the same mirrored surface
 // before the old one is finalised. If anything fails, the current
 // recording simply keeps going and rollover retries in 5 minutes.
 void rolloverPart(){
  if(!recording)return;
  if(paused){handler.postDelayed(this::rolloverPart,60000);return;}
  MediaRecorder oldRec=rec;Uri oldUri=outUri;ParcelFileDescriptor oldFd=pfd;
  try{
   partNumber++;
   String name=baseName+"_Part"+partNumber+".mp4";
   Object[] made=makeRecorder(name);
   MediaRecorder newRec=(MediaRecorder)made[0];
   vd.setSurface(newRec.getSurface());
   newRec.start();
   rec=newRec;outUri=(Uri)made[1];pfd=(ParcelFileDescriptor)made[2];
   lastPath=outUri.toString();lastName=name;partNames.add(name);
   try{oldRec.stop();}catch(Exception ignored){}
   try{oldRec.release();}catch(Exception ignored){}
   try{if(oldFd!=null)oldFd.close();}catch(Exception ignored){}
   try{ContentValues cv=new ContentValues();cv.put(MediaStore.Video.Media.IS_PENDING,0);getContentResolver().update(oldUri,cv,null,null);}catch(Exception ignored){}
   toast("Recording continues — Part "+partNumber+" started (previous part saved safely)");
   refreshNotification("● Recording Part "+partNumber+" — "+RecorderLogic.fmtClock(elapsedMs()));
   scheduleRollover();
  }catch(Exception e){
   partNumber=Math.max(1,partNumber-1);
   rec=oldRec;outUri=oldUri;pfd=oldFd;
   handler.postDelayed(this::rolloverPart,5L*60L*1000L);
  }
 }
 int rotationHint(){
  int r=((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRotation();
  if(r==Surface.ROTATION_90)return 90;
  if(r==Surface.ROTATION_180)return 180;
  if(r==Surface.ROTATION_270)return 270;
  return 0;
 }
 boolean hevcEncoderAvailable(){
  try{
   MediaCodecList list=new MediaCodecList(MediaCodecList.REGULAR_CODECS);
   for(MediaCodecInfo info:list.getCodecInfos()){
    if(!info.isEncoder())continue;
    for(String t:info.getSupportedTypes())if("video/hevc".equalsIgnoreCase(t))return true;
   }
  }catch(Exception ignored){}
  return false;
 }
 Notification buildNotification(String text){
  Intent open=new Intent(this,MainActivity.class);open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
  PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent ps=PendingIntent.getService(this,1,new Intent(this,RecordingService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent pp=PendingIntent.getService(this,2,new Intent(this,RecordingService.class).setAction(paused?"RESUME":"PAUSE"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent pm=PendingIntent.getService(this,3,new Intent(this,RecordingService.class).setAction("MARK"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification.Builder b=new Notification.Builder(this,"rec")
   .setContentTitle("Teaching Studio recording")
   .setContentText(text)
   .setSmallIcon(android.R.drawable.presence_video_online)
   .setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true);
  if(recording){
   b.addAction(android.R.drawable.ic_media_pause,paused?"Resume":"Pause",pp);
   b.addAction(android.R.drawable.ic_menu_add,"Mark",pm);
   b.addAction(android.R.drawable.ic_menu_close_clear_cancel,"Stop & save",ps);
   if(!paused)b.setWhen(System.currentTimeMillis()-elapsedMs()).setUsesChronometer(true);
  }
  return b.build();
 }
 void refreshNotification(String text){
  try{NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);nm.notify(7,buildNotification(text));}catch(Exception ignored){}
 }
 void pauseRec(){
  try{if(rec!=null&&recording&&!paused){rec.pause();paused=true;pauseStart=System.currentTimeMillis();refreshNotification("❚❚ Paused at "+RecorderLogic.fmtClock(elapsedMs()));syncOverlay();}}catch(Exception e){lastError="Pause failed: "+e.getMessage();}
 }
 void resumeRec(){
  try{if(rec!=null&&recording&&paused){rec.resume();paused=false;pausedAccum+=System.currentTimeMillis()-pauseStart;pauseStart=0;refreshNotification("● Recording");syncOverlay();}}catch(Exception e){lastError="Resume failed: "+e.getMessage();}
 }
 void mark(){
  if(!recording)return;
  long t=elapsedMs();markers.add(t);
  toast("Marker "+markers.size()+" at "+RecorderLogic.fmtClock(t));
  refreshNotification("● Recording — "+markers.size()+" marker(s), last "+RecorderLogic.fmtClock(t));
 }
 void showOverlay(){
  try{
   if(!Settings.canDrawOverlays(this))return;
   wm=(WindowManager)getSystemService(WINDOW_SERVICE);
   LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
   row.setBackgroundColor(0xCC111111);row.setPadding(12,4,12,4);
   overlayTimer=new TextView(this);overlayTimer.setTextColor(0xFFFFFFFF);overlayTimer.setTextSize(15);
   overlayTimer.setPadding(8,12,8,12);
   overlayPause=new Button(this);overlayPause.setText("Pause");overlayPause.setAllCaps(false);
   overlayPause.setOnClickListener(v->{if(paused)resumeRec();else pauseRec();});
   Button mark=new Button(this);mark.setText("Mark");mark.setAllCaps(false);
   mark.setOnClickListener(v->mark());
   Button stop=new Button(this);stop.setText("Stop");stop.setAllCaps(false);
   stop.setOnClickListener(v->{stopRec();stopSelf();});
   row.addView(overlayTimer);row.addView(overlayPause);row.addView(mark);row.addView(stop);
   WindowManager.LayoutParams lp=new WindowManager.LayoutParams(
    WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
    Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE,
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
   lp.gravity=Gravity.TOP|Gravity.END;lp.x=16;lp.y=90;
   // Drag the pill by its timer label so it never covers the writing.
   final int[] drag=new int[4];
   overlayTimer.setOnTouchListener((v,ev)->{
    if(ev.getAction()==MotionEvent.ACTION_DOWN){drag[0]=lp.x;drag[1]=lp.y;drag[2]=(int)ev.getRawX();drag[3]=(int)ev.getRawY();return true;}
    if(ev.getAction()==MotionEvent.ACTION_MOVE){lp.x=Math.max(0,drag[0]-(int)(ev.getRawX()-drag[2]));lp.y=Math.max(0,drag[1]+(int)(ev.getRawY()-drag[3]));try{wm.updateViewLayout(row,lp);}catch(Exception ignored){}return true;}
    return false;
   });
   overlay=row;wm.addView(row,lp);syncOverlay();
   overlayTick=new Runnable(){public void run(){if(!recording)return;syncOverlay();handler.postDelayed(this,1000);}};
   handler.post(overlayTick);
  }catch(Exception ignored){}
 }
 void syncOverlay(){
  if(overlayTimer!=null)overlayTimer.setText((paused?"❚❚ ":"● ")+RecorderLogic.fmtClock(elapsedMs()));
  if(overlayPause!=null)overlayPause.setText(paused?"Resume":"Pause");
 }
 void fail(Exception e){
  recording=false;countingDown=false;
  lastError=e.getMessage()==null?"Recording failed":e.getMessage();
  toast("Recording failed: "+lastError);
  cleanup(true);
  stopSelf();
 }
 void cleanup(boolean deleteOutput){
  if(autoStop!=null)handler.removeCallbacks(autoStop);autoStop=null;
  if(storageWatch!=null)handler.removeCallbacks(storageWatch);storageWatch=null;
  if(countdownTick!=null)handler.removeCallbacks(countdownTick);countdownTick=null;
  if(overlayTick!=null)handler.removeCallbacks(overlayTick);overlayTick=null;
  if(rollover!=null)handler.removeCallbacks(rollover);rollover=null;
  releaseWakeLock();
  try{if(overlay!=null&&wm!=null)wm.removeView(overlay);}catch(Exception ignored){}
  overlay=null;overlayTimer=null;overlayPause=null;
  try{if(vd!=null)vd.release();}catch(Exception ignored){}vd=null;
  try{if(projection!=null)projection.stop();}catch(Exception ignored){}projection=null;
  try{if(pfd!=null)pfd.close();}catch(Exception ignored){}pfd=null;
  if(outUri!=null){
   try{
    if(deleteOutput){getContentResolver().delete(outUri,null,null);lastPath="";lastName="";}
    else{ContentValues cv=new ContentValues();cv.put(MediaStore.Video.Media.IS_PENDING,0);getContentResolver().update(outUri,cv,null,null);}
   }catch(Exception ignored){}
  }
  outUri=null;
  try{stopForeground(true);}catch(Exception ignored){}
 }
 void stopRec(){
  if(countingDown){countingDown=false;cleanup(true);return;}
  if(!recording&&rec==null)return;
  long dur=elapsedMs();boolean ok=false;
  try{if(rec!=null){if(paused){try{rec.resume();}catch(Exception ignored){}}rec.stop();ok=true;}}catch(Exception e){ok=false;}
  try{if(rec!=null)rec.release();}catch(Exception ignored){}rec=null;
  recording=false;paused=false;
  lastDurationMs=dur;
  boolean keep=ok&&!RecorderLogic.tooShort(dur);
  if(ok&&RecorderLogic.tooShort(dur))lastError="Recording was under 2 seconds, so it was discarded.";
  cleanup(!keep);
  if(keep){
   lastSizeBytes=querySize(lastPath);
   toast("Saved "+lastName+" ("+RecorderLogic.fmtClock(dur)+", "+RecorderLogic.fmtSize(lastSizeBytes)+")");
  }
 }
 long querySize(String uriStr){
  try{
   Cursor c=getContentResolver().query(Uri.parse(uriStr),new String[]{MediaStore.Video.Media.SIZE},null,null,null);
   if(c!=null){long s=c.moveToFirst()?c.getLong(0):0;c.close();return s;}
  }catch(Exception ignored){}
  return 0;
 }
 public void onDestroy(){if(recording||countingDown)stopRec();super.onDestroy();}
}
