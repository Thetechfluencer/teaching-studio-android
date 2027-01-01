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
 // Compression while recording (v3.7): the phone's hardware encoder
 // compresses every frame as it is captured (HEVC/H.264 + AAC), so the
 // file is already small when Stop is tapped -- no compressor afterwards
 // and no second pass draining battery/storage. Board writing is mostly
 // still, so Efficient mode spends far fewer bits than camera video
 // while keeping handwriting/text readable; Balanced keeps more headroom
 // for fast panning/simulations; Maximum is the old quality-first rate.
 static final int COMP_EFFICIENT=0,COMP_BALANCED=1,COMP_MAXIMUM=2;
 static int smartBitrate(int w,int h,int fps,boolean hevc){return smartBitrate(w,h,fps,hevc,COMP_MAXIMUM);}
 static int smartBitrate(int w,int h,int fps,boolean hevc,int mode){
  double bpp;
  if(mode==COMP_EFFICIENT)bpp=hevc?0.032:0.050;
  else if(mode==COMP_BALANCED)bpp=hevc?0.055:0.085;
  else bpp=hevc?0.085:0.13;
  long br=Math.round((double)w*h*Math.max(10,fps)*bpp);
  long floor=mode==COMP_EFFICIENT?500000:800000;
  return (int)Math.max(floor,Math.min(20000000,br));
 }
 // Efficient caps frame rate/audio for size; the user's own settings are
 // untouched and return in Balanced/Maximum.
 static int effectiveFps(int mode,int fps){return mode==COMP_EFFICIENT?Math.min(Math.max(10,fps),24):fps;}
 static int effectiveAudioKbps(int mode,int kbps){
  if(mode==COMP_EFFICIENT)return Math.min(Math.max(64,kbps),96);
  if(mode==COMP_BALANCED)return Math.min(Math.max(64,kbps),128);
  return kbps;
 }
 // v3.9 board-direct aspect presets. quality = short side (480/720/1080).
 static final int ASPECT_16_9=0,ASPECT_9_16=1,ASPECT_1_1=2,ASPECT_4_5=3;
 static int[] aspectSize(int aspect,int quality){
  int q=quality<=0?1080:quality;int w,h;
  switch(aspect){
   case ASPECT_9_16:w=q;h=Math.round(q*16f/9f);break;
   case ASPECT_1_1:w=q;h=q;break;
   case ASPECT_4_5:w=q;h=Math.round(q*5f/4f);break;
   default:w=Math.round(q*16f/9f);h=q;
  }
  return new int[]{Math.max(320,w/2*2),Math.max(240,h/2*2)};
 }
 static String aspectLabel(int aspect){
  switch(aspect){
   case ASPECT_9_16:return "Portrait 9:16 (Shorts/TikTok/Reels)";
   case ASPECT_1_1:return "Square 1:1 (social feed)";
   case ASPECT_4_5:return "Portrait 4:5 (Facebook/Instagram feed)";
   default:return "Landscape 16:9 (YouTube lesson)";
  }
 }
 static String compressionLabel(int mode){
  return mode==COMP_BALANCED?"Balanced":mode==COMP_MAXIMUM?"Maximum quality":"Efficient (compress while recording)";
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
 // Storage guard: efficient files are small, so 200 MB free is enough to
 // start; during recording, only save-and-stop at the last 40 MB so a long
 // lesson is never cut early, yet the file is always finalised safely.
 static boolean canStart(long freeBytes){return freeBytes>200L*1048576L;}
 static boolean mustStopForStorage(long freeBytes){return freeBytes<40L*1048576L;}
 static boolean warnStorage(long freeBytes){return freeBytes<800L*1048576L;}
 // Safety rollover: a fresh Part file every 30 minutes protects a long
 // lesson (a crash/battery death can only ever affect the current part).
 static final long SEGMENT_MS=30L*60L*1000L;
 static boolean tooShort(long elapsedMs){return elapsedMs<1200;}
 // Voice Isolation (v3.6): Auto uses Android's voice-communication capture
 // path, which on supported phones applies device echo/noise processing
 // offline before encoding. Off uses the plain microphone. This is honest
 // device processing, not guaranteed single-speaker extraction.
 static final int VOICE_AUTO=0,VOICE_OFF=1;
 static int audioSourceForVoiceMode(int mode){return mode==VOICE_OFF?1:7;} // MIC / VOICE_COMMUNICATION
 static String voiceModeLabel(int mode){return mode==VOICE_OFF?"Off (basic recording)":"Auto (voice enhancement)";}
 static String presetLabel(int quality,int fps,boolean hevc,int videoBitrate,int audioBitrate){
  return presetLabel(quality,fps,hevc,videoBitrate,audioBitrate,COMP_MAXIMUM);
 }
 static String presetLabel(int quality,int fps,boolean hevc,int videoBitrate,int audioBitrate,int mode){
  String q=quality<=0?"Native":quality+"p";
  return q+" • "+fps+" fps • "+(hevc?"HEVC":"H.264")+" • "+compressionLabel(mode)+" • ~"+String.format(Locale.US,"%.1f",mbPerMinute(videoBitrate,audioBitrate))+" MB/min";
 }
}
