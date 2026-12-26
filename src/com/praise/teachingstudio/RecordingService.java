package com.praise.teachingstudio;
import android.app.*;import android.content.*;import android.content.pm.ServiceInfo;import android.hardware.display.*;import android.media.*;import android.media.projection.*;import android.net.Uri;import android.os.*;import android.provider.MediaStore;import android.util.DisplayMetrics;import android.view.WindowManager;import java.io.*;
public class RecordingService extends Service{
 static boolean recording=false,paused=false;static String lastPath="";static long startedAt=0;
 MediaProjection projection;VirtualDisplay vd;MediaRecorder rec;ParcelFileDescriptor pfd;Uri outUri;
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent intent,int flags,int startId){
  String a=intent==null?"":intent.getAction();
  if("STOP".equals(a)){stopRec();stopSelf();return START_NOT_STICKY;}
  if("PAUSE".equals(a)){try{if(rec!=null&&!paused){rec.pause();paused=true;}}catch(Exception e){}return START_STICKY;}
  if("RESUME".equals(a)){try{if(rec!=null&&paused){rec.resume();paused=false;}}catch(Exception e){}return START_STICKY;}
  try{
   NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
   nm.createNotificationChannel(new NotificationChannel("rec","Lesson recording",NotificationManager.IMPORTANCE_LOW));
   Notification n=new Notification.Builder(this,"rec").setContentTitle("Teaching Studio recording").setContentText("Screen and microphone are being recorded").setSmallIcon(android.R.drawable.presence_video_online).build();
   if(Build.VERSION.SDK_INT>=29)startForeground(7,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(7,n);
   int code=intent.getIntExtra("code",0);Intent data=intent.getParcelableExtra("data");
   int quality=intent.getIntExtra("quality",720);int fps=intent.getIntExtra("fps",30);int bitrate=intent.getIntExtra("bitrate",3500000);
   MediaProjectionManager mpm=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
   projection=mpm.getMediaProjection(code,data);
   projection.registerCallback(new MediaProjection.Callback(){public void onStop(){stopRec();}},null);
   DisplayMetrics dm=new DisplayMetrics();((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
   int w=dm.widthPixels,h=dm.heightPixels;float ratio=(float)quality/Math.max(w,h);if(ratio<1){w=Math.round(w*ratio/2)*2;h=Math.round(h*ratio/2)*2;}
   ContentValues cv=new ContentValues();cv.put(MediaStore.Video.Media.DISPLAY_NAME,"TeachingStudio_"+System.currentTimeMillis()+".mp4");cv.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");cv.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/TeachingStudio");
   outUri=getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv);pfd=getContentResolver().openFileDescriptor(outUri,"w");
   rec=new MediaRecorder();rec.setAudioSource(MediaRecorder.AudioSource.MIC);rec.setVideoSource(MediaRecorder.VideoSource.SURFACE);
   rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);rec.setOutputFile(pfd.getFileDescriptor());
   rec.setVideoSize(w,h);rec.setVideoEncoder(MediaRecorder.VideoEncoder.H264);rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
   rec.setVideoFrameRate(fps);rec.setVideoEncodingBitRate(bitrate);rec.setAudioEncodingBitRate(128000);rec.setAudioSamplingRate(44100);
   rec.prepare();
   vd=projection.createVirtualDisplay("TeachingStudio",w,h,dm.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,rec.getSurface(),null,null);
   rec.start();recording=true;paused=false;startedAt=System.currentTimeMillis();lastPath=outUri.toString();
  }catch(Exception e){recording=false;stopSelf();}
  return START_STICKY;
 }
 void stopRec(){try{if(rec!=null){rec.stop();rec.release();}}catch(Exception e){}rec=null;try{if(vd!=null)vd.release();}catch(Exception e){}vd=null;try{if(projection!=null)projection.stop();}catch(Exception e){}projection=null;try{if(pfd!=null)pfd.close();}catch(Exception e){}recording=false;paused=false;stopForeground(true);}
 public void onDestroy(){stopRec();super.onDestroy();}
}
