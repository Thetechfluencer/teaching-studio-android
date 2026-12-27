package com.praise.teachingstudio;
import java.util.Locale;
/** Pure, unit-tested recorder maths: sizing, bitrate, estimates, naming, guards. */
class RecorderLogic{
 // Scale (w,h) so the SHORT side == quality (true 480p/720p/1080p in landscape
 // or portrait; quality<=0 = native). Never upscale. Even dims for H.264/HEVC.
 static int[] scaledSize(int w,int h,int quality){
  if(w<=0||h<=0)return new int[]{1280,720};
  int shortSide=Math.min(w,h);
  if(quality>0&&shortSide>quality){float r=(float)quality/shortSide;w=Math.round(w*r);h=Math.round(h*r);}
  w=Math.max(320,w/2*2);h=Math.max(240,h/2*2);
  return new int[]{w,h};
 }
 // Smart bitrate: ~0.09 bits/pixel/frame for board content (mostly static, sharp text),
 // clamped so files stay small but writing stays crisp. HEVC needs ~35% less.
 static int smartBitrate(int w,int h,int fps,boolean hevc){
  double bpp=hevc?0.058:0.09;
  long br=Math.round((double)w*h*Math.max(10,fps)*bpp);
  return (int)Math.max(600000,Math.min(12000000,br));
 }
 static long estimateBytes(int videoBitrate,int audioBitrate,long ms){
  if(ms<=0)return 0;
  return (long)((videoBitrate+Math.max(0,audioBitrate))/8.0*ms/1000.0);
 }
 static double mbPerMinute(int videoBitrate,int audioBitrate){
  return estimateBytes(videoBitrate,audioBitrate,60000)/1048576.0;
 }
 static String fmtClock(long ms){
  long s=Math.max(0,ms/1000);
  if(s>=3600)return String.format(Locale.US,"%d:%02d:%02d",s/3600,(s%3600)/60,s%60);
  return String.format(Locale.US,"%d:%02d",s/60,s%60);
 }
 static String fmtSize(long bytes){
  if(bytes<1024)return bytes+" B";
  if(bytes<1048576)return String.format(Locale.US,"%.0f KB",bytes/1024.0);
  if(bytes<1073741824L)return String.format(Locale.US,"%.1f MB",bytes/1048576.0);
  return String.format(Locale.US,"%.2f GB",bytes/1073741824.0);
 }
 // Lesson title -> safe file-name fragment.
 static String sanitize(String title){
  if(title==null)return "Lesson";
  String s=title.replaceAll("[^A-Za-z0-9 _-]"," ").trim().replaceAll("\\s+","_");
  if(s.length()>48)s=s.substring(0,48);
  while(s.endsWith("_")||s.endsWith("-"))s=s.substring(0,s.length()-1);
  return s.isEmpty()?"Lesson":s;
 }
 static long elapsed(long startedAt,long pausedAccum,long pauseStart,boolean paused,long now){
  if(startedAt<=0)return 0;
  long end=paused&&pauseStart>0?pauseStart:now;
  return Math.max(0,end-startedAt-Math.max(0,pausedAccum));
 }
 // Storage guard: refuse to start under 150 MB free; auto-stop under 120 MB free.
 static boolean canStart(long freeBytes){return freeBytes>150L*1048576L;}
 static boolean mustStopForStorage(long freeBytes){return freeBytes<120L*1048576L;}
 static boolean tooShort(long elapsedMs){return elapsedMs<1200;}
 static String presetLabel(int quality,int fps,boolean hevc,int videoBitrate,int audioBitrate){
  String q=quality<=0?"Native":quality+"p";
  return q+" • "+fps+" fps • "+(hevc?"HEVC":"H.264")+" • ~"+String.format(Locale.US,"%.1f",mbPerMinute(videoBitrate,audioBitrate))+" MB/min";
 }
}
