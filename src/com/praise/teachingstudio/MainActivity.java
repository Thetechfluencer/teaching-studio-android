package com.praise.teachingstudio;
import android.Manifest;import android.app.*;import android.content.*;import android.content.pm.PackageManager;import android.content.pm.ActivityInfo;import android.graphics.*;import android.graphics.pdf.*;import android.hardware.input.InputManager;import android.hardware.usb.*;import android.media.projection.MediaProjectionManager;import android.net.Uri;import android.os.*;import android.provider.MediaStore;import android.text.Editable;import android.text.InputType;import android.text.TextUtils;import android.text.TextWatcher;import android.graphics.drawable.GradientDrawable;import android.content.res.Configuration;import android.view.*;import android.widget.*;
import java.io.*;import java.text.SimpleDateFormat;import java.util.*;import java.util.zip.*;import java.net.*;import android.media.*;
public class MainActivity extends Activity{
 BoardView board;TextView titleView,statusView,pageView;LinearLayout topBar,toolBar,primaryBar,homePanel,titleRow,shell,column,pageNav;FrameLayout root,boardFrame;boolean fullScreenWriting=true,autoHideOverlays=true,landscapeOnly=true;Runnable overlayRestore;HorizontalScrollView topScroll,toolScroll;Button colourBtn,moreBtn;java.util.HashMap<String,Button> toolBtns=new java.util.HashMap<>();String currentTool="pen";boolean moreTools=false;TextView pageNavLabel;
 boolean dark=true,live=false,focusMode=false,studentView=false,laptopMode=false,cleanRec=false,recPortrait=false;LinearLayout cleanBar;Button cleanEdge;BoardScrollSlider scrollSlider;Button studentExitBtn;TextView studentPageChip;Button focusExitBtn;Handler handler=new Handler(Looper.getMainLooper());Runnable autosave;
 TextView timerView;long timerEnd=0,timerLeft=0;boolean timerRunning=false,countUp=false;long countStart=0,countElapsed=0;Runnable timerTick;
 MediaRecorder voiceRec;MediaPlayer voicePlayer;File voiceFile;boolean voiceRecording=false;
 static final String UPDATE_URL="https://raw.githubusercontent.com/Thetechfluencer/teaching-studio-android/main/releases/version.json";
 static final int REQ_IMAGE=10,REQ_PDF=11,REQ_SLIDES=12,REQ_RECORD=13,REQ_PERM=14,REQ_IMPORT=15,REQ_VOICE_PERM=16,REQ_QUESTION_IMPORT=17,REQ_CALL_SCREENING=18;
 static final int VERSION_CODE=27;static final String VERSION_NAME="4.3";
 TextView liveChip,livePageLabel;LinearLayout liveNav;boolean meetLaunched=false;String timerName="";Runnable recTick;boolean highContrast=false,compactBar=false,leftHanded=false;
 ArrayList<Analysis.Q> customQs=new ArrayList<>();
 boolean teachFocusEnabled=true,teachFocusEmergency=false,teachFocusActive=false,focusPromptBypassOnce=false;int focusPrevFilter=0,focusAppliedFilter=0;Button focusBtn;
 int recordQuality=1080,recAspect=0;boolean recBoardDirect=true;BoardRecorder boardRec;boolean recMic=true,recHevc=true,recFloating=false;int recFps=30,recCountdown=3,recMaxMin=0,recAudioKbps=192,recVoiceMode=RecorderLogic.VOICE_AUTO,recCompression=RecorderLogic.COMP_EFFICIENT;
 protected void onCreate(Bundle b){
  super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  // v3.1: landscape by default so writing is large; Settings can release it.
  landscapeOnly=prefs().getBoolean("landscapeOnly",true);applyOrientationRequest();
  board=new BoardView(this);board.listener=new BoardView.Listener(){public void changed(){scheduleSave();updateLabels();}public void status(String s){statusView.setText(s);}public void shapeSuggested(Obj stroke,String shape){shapeSuggestDialog(stroke,shape);}public void writing(boolean active){onWriting(active);}public void boardMoved(){if(scrollSlider!=null)scrollSlider.invalidate();}};
  // Vertical layout: bars never overlay the board, status bar or nav bar.
  column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);
  shell=new LinearLayout(this);shell.setOrientation(LinearLayout.HORIZONTAL);shell.addView(column,new LinearLayout.LayoutParams(0,-1,1));
  root=new FrameLayout(this);root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
  topBar=bar();toolBar=bar();primaryBar=bar();
  topScroll=wrapScroll(topBar);column.addView(topScroll,new LinearLayout.LayoutParams(-1,dp(52)));
  titleRow=new LinearLayout(this);titleRow.setOrientation(LinearLayout.HORIZONTAL);titleRow.setGravity(Gravity.CENTER_VERTICAL);titleRow.setPadding(dp(12),0,dp(12),0);
  titleView=new TextView(this);titleView.setTextSize(14);titleView.setSingleLine(true);titleView.setEllipsize(TextUtils.TruncateAt.END);
  titleRow.addView(titleView,new LinearLayout.LayoutParams(0,-2,1));
  pageView=new TextView(this);pageView.setTextSize(13);pageView.setSingleLine(true);
  titleRow.addView(pageView,new LinearLayout.LayoutParams(-2,-2));
  column.addView(titleRow,new LinearLayout.LayoutParams(-1,dp(30)));
  statusView=new TextView(this);statusView.setTextSize(11);statusView.setSingleLine(true);statusView.setEllipsize(TextUtils.TruncateAt.END);statusView.setPadding(dp(12),0,dp(12),0);
  column.addView(statusView,new LinearLayout.LayoutParams(-1,dp(18)));
  boardFrame=new FrameLayout(this);boardFrame.addView(board,new FrameLayout.LayoutParams(-1,-1));
  column.addView(boardFrame,new LinearLayout.LayoutParams(-1,0,1));
  focusExitBtn=new Button(this);focusExitBtn.setText("Exit focus");focusExitBtn.setAllCaps(false);focusExitBtn.setContentDescription("Exit exam focus mode");focusExitBtn.setVisibility(View.GONE);focusExitBtn.setOnClickListener(v->setFocusMode(false));
  FrameLayout.LayoutParams focusLp=new FrameLayout.LayoutParams(-2,dp(48),Gravity.TOP|Gravity.RIGHT);focusLp.setMargins(dp(8),dp(8),dp(8),dp(8));boardFrame.addView(focusExitBtn,focusLp);
  toolScroll=wrapScroll(toolBar);column.addView(toolScroll,new LinearLayout.LayoutParams(-1,dp(52)));
  column.addView(primaryBar,new LinearLayout.LayoutParams(-1,dp(56)));
  // Safe insets: keep all chrome clear of status bar, nav bar/gesture bar and cutout.
  root.setOnApplyWindowInsetsListener((v,insets)->{int t=insets.getSystemWindowInsetTop(),bt=insets.getSystemWindowInsetBottom(),l=insets.getSystemWindowInsetLeft(),r=insets.getSystemWindowInsetRight();
   if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){t=Math.max(t,insets.getDisplayCutout().getSafeInsetTop());bt=Math.max(bt,insets.getDisplayCutout().getSafeInsetBottom());l=Math.max(l,insets.getDisplayCutout().getSafeInsetLeft());r=Math.max(r,insets.getDisplayCutout().getSafeInsetRight());}
   if(fullScreenWriting){t=0;bt=Math.min(bt,dp(24));}v.setPadding(l,t,r,bt);return insets;});
  dark=prefs().getBoolean("dark",true);board.color=prefs().getInt("color",Color.BLACK);board.strokeWidth=prefs().getFloat("size",5);board.grid=prefs().getFloat("grid",48);board.pressureOn=prefs().getBoolean("pressure",true);recordQuality=prefs().getInt("quality",1080);recMic=prefs().getBoolean("recMic",true);recHevc=prefs().getBoolean("recHevc",true);recFloating=prefs().getBoolean("recFloating",false);recFps=prefs().getInt("recFps",30);recCountdown=prefs().getInt("recCountdown",3);recMaxMin=prefs().getInt("recMaxMin",0);recAudioKbps=prefs().getInt("recAudioKbps",192);recVoiceMode=prefs().getInt("recVoiceMode",RecorderLogic.VOICE_AUTO);recCompression=prefs().getInt("recCompression",RecorderLogic.COMP_EFFICIENT);recPortrait=prefs().getBoolean("recPortrait",false);recAspect=prefs().getInt("recAspect",recPortrait?1:0);recBoardDirect=prefs().getBoolean("recBoardDirect",true);board.continuousScroll=prefs().getBoolean("continuousScroll",false);teachFocusEnabled=prefs().getBoolean("teachFocusEnabled",true);teachFocusEmergency=prefs().getBoolean("teachFocusEmergency",false);recoverStaleFocus();
  // v4.1 one-time writing repair: v4.0 could leave continuous mode + saved
  // tool/settings that stopped finger/Deco writing completely. Reset only
  // the writing blockers once; lessons and all other settings are kept.
  if(!prefs().getBoolean("writingRepairV41",false)){
   board.continuousScroll=false;board.stylusOnly=false;board.palmGuard=false;
   board.split=false;board.alpha=1;
   if(board.color==Color.WHITE)board.color=Color.BLACK;
   prefs().edit().putBoolean("writingRepairV41",true).putBoolean("continuousScroll",false)
    .putBoolean("stylusOnly",false).putBoolean("palmGuard",false)
    .putInt("color",board.color).putString("tool","pen").apply();
  }
  // v3.5 one-time quality-first migration (Praise: recording must not stop,
  // large clear file, efficient codec, no compressor needed afterwards).
  if(!prefs().getBoolean("qualityFirstV35",false)){
   recordQuality=1080;recHevc=true;recAudioKbps=192;recFps=30;recMaxMin=0;
   prefs().edit().putBoolean("qualityFirstV35",true).putInt("quality",1080).putBoolean("recHevc",true)
    .putInt("recAudioKbps",192).putInt("recFps",30).putInt("recMaxMin",0).apply();
  }
  // v3.7 one-time efficient-recording migration (Praise: compress while
  // recording). Efficient becomes the default; Balanced/Maximum remain
  // one tap away in Record and restore the larger-file settings.
  if(!prefs().getBoolean("efficientRecV37",false)){
   recCompression=RecorderLogic.COMP_EFFICIENT;recHevc=true;
   prefs().edit().putBoolean("efficientRecV37",true).putInt("recCompression",recCompression).putBoolean("recHevc",true).apply();
  }
  board.eraserMode=prefs().getString("eraserMode","stroke");board.eraserSize=prefs().getFloat("eraserSize",36);board.pressureCurve=prefs().getString("pressureCurve","natural");board.pressureExp=prefs().getFloat("pressureExp",1f);board.smoothing=prefs().getInt("smoothing",1);
  board.palmReject=prefs().getBoolean("palmReject",true);board.stylusOnly=prefs().getBoolean("stylusOnly",false);board.recognizeShapes=prefs().getBoolean("recognize",false);
  board.tiltOn=prefs().getBoolean("tiltOn",true);board.predictionOn=prefs().getBoolean("predictionOn",true);board.decoProfile=prefs().getString("decoProfile","best");
  board.stabilization=prefs().getInt("stabilization",1);board.guidesOn=prefs().getBoolean("guidesOn",false);board.baselineSnap=prefs().getBoolean("baselineSnap",false);board.guideSpacing=prefs().getFloat("guideSpacing",64);
  board.splitFrac=prefs().getFloat("splitFrac",0.60f);board.splitZoom=prefs().getFloat("splitZoom",1f);board.btn1Action=prefs().getString("btn1","toggle-eraser");board.btn2Action=prefs().getString("btn2","undo");
  // v2.8 one-time natural-writing repair: Praise's screenshot showed the
  // selection box + auto-align restructuring writing. Force the interfering
  // helpers off once (he can re-enable any in Settings afterwards).
  if(!prefs().getBoolean("naturalWritingV28",false)){
   board.recognizeShapes=false;board.baselineSnap=false;board.guidesOn=false;
   if(board.stabilization>1)board.stabilization=1;
   board.selected=null;board.selection.clear();
   prefs().edit().putBoolean("naturalWritingV28",true).putBoolean("recognize",false)
    .putBoolean("baselineSnap",false).putBoolean("guidesOn",false)
    .putInt("stabilization",board.stabilization).putString("tool","pen").apply();
  }
  if(!prefs().getBoolean("landscapeV31",false)){
   board.recognizeShapes=false;board.baselineSnap=false;board.guidesOn=false;
   if(board.stabilization>1)board.stabilization=1;
   board.selected=null;board.selection.clear();
   prefs().edit().putBoolean("landscapeV31",true).putBoolean("landscapeOnly",true)
    .putBoolean("fullScreenWriting",true).putBoolean("autoHideOverlays",true).putBoolean("palmGuard",true)
    .putBoolean("recognize",false).putBoolean("baselineSnap",false).putBoolean("guidesOn",false)
    .putInt("stabilization",board.stabilization).putString("tool","pen").apply();
   landscapeOnly=true;fullScreenWriting=true;autoHideOverlays=true;board.palmGuard=true;applyOrientationRequest();
  }
  Expr.degMode=prefs().getBoolean("degMode",false);highContrast=prefs().getBoolean("highContrast",false);compactBar=prefs().getBoolean("compactBar",false);leftHanded=prefs().getBoolean("leftHanded",false);board.highContrast=highContrast;fullScreenWriting=prefs().getBoolean("fullScreenWriting",true);autoHideOverlays=prefs().getBoolean("autoHideOverlays",true);board.palmGuard=prefs().getBoolean("palmGuard",true);board.palmGuardPx=dp(72);
  loadCalibration();loadCustomQuestions();
  timerView=new TextView(this);timerView.setTextSize(30);timerView.setTypeface(Typeface.DEFAULT_BOLD);timerView.setTextColor(Color.WHITE);timerView.setBackground(chip(Color.argb(220,13,27,48)));timerView.setPadding(dp(16),dp(6),dp(16),dp(6));timerView.setVisibility(View.GONE);
  FrameLayout.LayoutParams tlp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);tlp.setMargins(dp(8),dp(8),dp(8),dp(8));boardFrame.addView(timerView,tlp);
  timerView.setOnClickListener(v->timerDialog());timerView.setContentDescription("Lesson timer. Tap for timer options.");
  liveChip=new TextView(this);liveChip.setText("● LIVE — sharing ready");liveChip.setTextSize(14);liveChip.setTypeface(Typeface.DEFAULT_BOLD);liveChip.setTextColor(Color.WHITE);liveChip.setBackground(chip(Color.rgb(198,40,40)));liveChip.setPadding(dp(12),dp(6),dp(12),dp(6));liveChip.setVisibility(View.GONE);liveChip.setContentDescription("Live teaching mode is on");
  FrameLayout.LayoutParams llp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);llp.setMargins(dp(8),dp(8),dp(8),dp(8));boardFrame.addView(liveChip,llp);
  liveNav=new LinearLayout(this);liveNav.setOrientation(LinearLayout.VERTICAL);liveNav.setVisibility(View.GONE);liveNav.setBackground(chip(Color.argb(225,13,27,48)));liveNav.setPadding(dp(6),dp(6),dp(6),dp(6));
  LinearLayout liveRow1=new LinearLayout(this);liveRow1.setOrientation(LinearLayout.HORIZONTAL);liveNav.addView(liveRow1);
  LinearLayout liveRow2=new LinearLayout(this);liveRow2.setOrientation(LinearLayout.HORIZONTAL);liveRow2.setGravity(Gravity.CENTER_VERTICAL);liveNav.addView(liveRow2);
  liveOverlayBtn(liveRow1,"Pen",v->setTool("pen"));
  liveOverlayBtn(liveRow1,"Eraser",v->setTool("eraser"));
  liveOverlayBtn(liveRow1,"Undo",v->{board.undo();updateLabels();});
  liveOverlayBtn(liveRow1,"Redo",v->{board.redo();updateLabels();});
  liveOverlayBtn(liveRow2,"◀ Page",v->{if(board.lesson.current>0){board.lesson.current--;board.invalidate();updateLabels();scheduleSave();}});
  livePageLabel=new TextView(this);livePageLabel.setTextColor(Color.WHITE);livePageLabel.setTextSize(13);livePageLabel.setTypeface(Typeface.DEFAULT_BOLD);livePageLabel.setPadding(dp(6),0,dp(6),0);liveRow2.addView(livePageLabel);
  liveOverlayBtn(liveRow2,"Page ▶",v->{if(board.lesson.current<board.lesson.pages.size()-1){board.lesson.current++;board.invalidate();updateLabels();scheduleSave();}});
  liveOverlayBtn(liveRow2,"Timer",v->timerDialog());
  liveOverlayBtn(liveRow2,"Meet",v->{String saved=prefs().getString("meetLink","");if(saved==null||saved.isEmpty())liveDialog();else launchMeet(saved);});
  liveOverlayBtn(liveRow2,"Exit",v->{setLive(false);toast("Live mode off");});
  FrameLayout.LayoutParams nlp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.END);nlp.setMargins(dp(8),dp(8),dp(8),dp(8));boardFrame.addView(liveNav,nlp);
  // OpenBoard-style page controls always on the board: previous / page / next / new page.
  pageNav=new LinearLayout(this);pageNav.setOrientation(LinearLayout.HORIZONTAL);pageNav.setGravity(Gravity.CENTER_VERTICAL);
  pageNav.setBackground(chip(Color.argb(210,13,27,48)));pageNav.setPadding(dp(4),dp(4),dp(4),dp(4));
  liveOverlayBtn(pageNav,"◀",v->{if(board.lesson.current>0){board.lesson.current--;board.selected=null;board.selection.clear();board.invalidate();updateLabels();scheduleSave();}});
  pageNavLabel=new TextView(this);pageNavLabel.setTextColor(Color.WHITE);pageNavLabel.setTextSize(13);pageNavLabel.setTypeface(Typeface.DEFAULT_BOLD);pageNavLabel.setPadding(dp(6),0,dp(6),0);pageNav.addView(pageNavLabel);
  liveOverlayBtn(pageNav,"▶",v->{if(board.lesson.current<board.lesson.pages.size()-1){board.lesson.current++;board.selected=null;board.selection.clear();board.invalidate();updateLabels();scheduleSave();}});
  liveOverlayBtn(pageNav,"+ Page",v->{board.pushUndo();board.lesson.pages.add(board.lesson.current+1,new Page());board.lesson.current++;board.selected=null;board.selection.clear();setTool("pen");board.invalidate();updateLabels();scheduleSave();toast("New page — write");});
  FrameLayout.LayoutParams plp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.START);plp.setMargins(dp(8),dp(8),dp(8),dp(8));boardFrame.addView(pageNav,plp);
  // v4.1 slim side slider (radio-volume style): a very thin track with a
  // small round thumb at the extreme right edge. Drag thumb down to keep
  // going down the board without a new page; drag up for previous steps.
  // Only a 30dp strip is touchable, so writing space is not obstructed.
  // Board-direct recording never captures it.
  scrollSlider=new BoardScrollSlider(this);
  FrameLayout.LayoutParams sclp=new FrameLayout.LayoutParams(dp(30),-1,Gravity.END);
  sclp.setMargins(0,dp(64),dp(2),dp(64));boardFrame.addView(scrollSlider,sclp);
  // v3.2 Student View: only a tiny Show chip + discreet page label remain on the shared screen.
  studentExitBtn=new Button(this);studentExitBtn.setText("Show controls");studentExitBtn.setAllCaps(false);studentExitBtn.setTextSize(11);studentExitBtn.setTextColor(Color.WHITE);studentExitBtn.setBackground(chip(Color.argb(150,13,27,48)));studentExitBtn.setPadding(dp(10),0,dp(10),0);studentExitBtn.setVisibility(View.GONE);studentExitBtn.setContentDescription("Exit student view and show controls");studentExitBtn.setOnClickListener(v->setStudentView(false));
  FrameLayout.LayoutParams selp=new FrameLayout.LayoutParams(-2,dp(36),Gravity.TOP|Gravity.END);selp.setMargins(dp(6),dp(6),dp(6),dp(6));boardFrame.addView(studentExitBtn,selp);
  studentPageChip=new TextView(this);studentPageChip.setTextSize(11);studentPageChip.setTextColor(Color.argb(200,255,255,255));studentPageChip.setBackground(chip(Color.argb(130,13,27,48)));studentPageChip.setPadding(dp(8),dp(3),dp(8),dp(3));studentPageChip.setVisibility(View.GONE);
  FrameLayout.LayoutParams spcp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.END);spcp.setMargins(dp(6),dp(6),dp(6),dp(6));boardFrame.addView(studentPageChip,spcp);
  cleanEdge=new Button(this);cleanEdge.setText("");cleanEdge.setContentDescription("Show clean recording controls");cleanEdge.setBackgroundColor(Color.TRANSPARENT);cleanEdge.setVisibility(View.GONE);cleanEdge.setOnClickListener(v->{cleanBar.setVisibility(View.VISIBLE);cleanEdge.setVisibility(View.GONE);handler.postDelayed(()->{if(cleanRec){cleanBar.setVisibility(View.GONE);cleanEdge.setVisibility(View.VISIBLE);}},6000);});
  FrameLayout.LayoutParams celp=new FrameLayout.LayoutParams(dp(56),dp(56),Gravity.TOP|Gravity.END);boardFrame.addView(cleanEdge,celp);
  cleanBar=new LinearLayout(this);cleanBar.setOrientation(LinearLayout.HORIZONTAL);cleanBar.setGravity(Gravity.CENTER);cleanBar.setBackground(chip(Color.argb(235,7,26,53)));cleanBar.setPadding(dp(6),dp(6),dp(6),dp(6));cleanBar.setVisibility(View.GONE);
  liveOverlayBtn(cleanBar,"Pen",v->setTool("pen"));liveOverlayBtn(cleanBar,"Eraser",v->setTool("eraser"));liveOverlayBtn(cleanBar,"Undo",v->{board.undo();updateLabels();});
  liveOverlayBtn(cleanBar,"◀",v->{if(board.lesson.current>0){board.lesson.current--;board.invalidate();updateLabels();scheduleSave();}});
  liveOverlayBtn(cleanBar,"▶",v->{if(board.lesson.current<board.lesson.pages.size()-1){board.lesson.current++;board.invalidate();updateLabels();scheduleSave();}});
  liveOverlayBtn(cleanBar,"Redo",v->{board.redo();updateLabels();});liveOverlayBtn(cleanBar,"+ Board",v->addBoardPage());liveOverlayBtn(cleanBar,"Reveal ▶",v->revealNext());liveOverlayBtn(cleanBar,"Pause/Resume",v->{if(BoardRecorder.recording){if(BoardRecorder.paused)boardRec.resume();else boardRec.pause();}else serviceAction(RecordingService.paused?"RESUME":"PAUSE");});
  liveOverlayBtn(cleanBar,"Stop & save",v->{if(BoardRecorder.recording){boardRec.stop();}else{serviceAction("STOP");stopRecTimer();handler.postDelayed(this::afterRecording,900);}});
  liveOverlayBtn(cleanBar,"Hide",v->{cleanBar.setVisibility(View.GONE);if(cleanRec)cleanEdge.setVisibility(View.VISIBLE);});
  FrameLayout.LayoutParams cblp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);cblp.setMargins(dp(8),dp(8),dp(8),dp(8));boardFrame.addView(cleanBar,cblp);
  buildBars();buildHome();setContentView(root);applyTheme();
  Lesson last=loadLesson(prefs().getString("lastId",""));
  if(last!=null)board.setLesson(last);else{board.lesson.title="My first lesson";insertWelcome();}
  if(landscapeOnly){int lw=Math.max(getResources().getConfiguration().screenWidthDp,getResources().getConfiguration().screenHeightDp);board.largeWritingView(StudioTools.largeWritingScale(lw));}
  updateLabels();setTool(prefs().getBoolean("openBoardV29",false)?prefs().getString("tool","pen"):"pen");prefs().edit().putBoolean("openBoardV29",true).apply();showHome(false);applyChrome();applyBarPrefs();applyOrientationLayout();applyImmersive();checkUpdates(false);
  if(!prefs().getBoolean("onboarded",false))onboardingDialog();
 }
 SharedPreferences prefs(){return getSharedPreferences("studio",MODE_PRIVATE);}
 int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 LinearLayout bar(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);l.setPadding(dp(4),dp(4),dp(4),dp(4));return l;}
 GradientDrawable chip(int fill){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(10));g.setStroke(dp(1),Color.argb(90,255,255,255));return g;}
 void styleBtn(Button b,boolean selected){int fill=selected?Color.rgb(0,150,136):(highContrast?Color.rgb(40,40,40):(dark?Color.rgb(30,52,84):Color.rgb(214,226,240)));b.setBackground(chip(fill));b.setTextColor(selected||dark||highContrast?Color.WHITE:Color.rgb(13,27,48));}
 void refreshToolButtons(){for(java.util.Map.Entry<String,Button> e:toolBtns.entrySet())styleBtn(e.getValue(),e.getKey().equals(currentTool));if(colourBtn!=null){int c=board.color;colourBtn.setBackground(chip(c));double lum=(0.299*Color.red(c)+0.587*Color.green(c)+0.114*Color.blue(c));colourBtn.setTextColor(lum>150?Color.BLACK:Color.WHITE);}}
 HorizontalScrollView wrapScroll(View v){HorizontalScrollView s=new HorizontalScrollView(this);s.setHorizontalScrollBarEnabled(false);s.addView(v);return s;}
 Button btn(LinearLayout parent,String label,View.OnClickListener click){Button b=new Button(this);b.setText(label);b.setContentDescription(label);b.setTextSize(13);b.setAllCaps(false);b.setSingleLine(true);b.setMinHeight(dp(44));b.setMinWidth(0);b.setPadding(dp(12),0,dp(12),0);b.setOnClickListener(click);styleBtn(b,false);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(44));lp.setMargins(dp(3),0,dp(3),0);parent.addView(b,lp);return b;}
 Button primaryBtn(String label,View.OnClickListener click){Button b=new Button(this);b.setText(label);b.setContentDescription(label+" (always visible)");b.setTextSize(12);b.setAllCaps(false);b.setSingleLine(true);b.setEllipsize(TextUtils.TruncateAt.END);b.setTypeface(Typeface.DEFAULT_BOLD);b.setMinHeight(dp(48));b.setMinWidth(0);b.setPadding(dp(1),0,dp(1),0);b.setOnClickListener(click);styleBtn(b,false);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(2),0,dp(2),0);primaryBar.addView(b,lp);return b;}
 Button liveOverlayBtn(LinearLayout parent,String label,View.OnClickListener click){Button b=new Button(this);b.setText(label);b.setContentDescription("Live overlay: "+label);b.setTextSize(13);b.setAllCaps(false);b.setSingleLine(true);b.setTypeface(Typeface.DEFAULT_BOLD);b.setMinHeight(dp(48));b.setMinWidth(0);b.setPadding(dp(10),0,dp(10),0);b.setOnClickListener(click);styleBtn(b,false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(48));lp.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(b,lp);return b;}
 void buildBars(){
  btn(topBar,"Home",v->showHome(homePanel.getVisibility()!=View.VISIBLE));
  btn(topBar,"Find tool",v->findToolDialog());
  btn(topBar,"New",v->newLesson());
  btn(topBar,"Lessons",v->lessonsDialog());
  btn(topBar,"PDF",v->pickFile(REQ_PDF,"application/pdf"));
  btn(topBar,"Slides",v->pickFile(REQ_SLIDES,"*/*"));
  btn(topBar,"Image",v->pickFile(REQ_IMAGE,"image/*"));
  btn(topBar,"Record",v->recordDialog());
  focusBtn=btn(topBar,"Focus DND",v->teachFocusDialog());
  btn(topBar,"Laptop mode",v->laptopModeDialog());
  btn(topBar,"Student view",v->setStudentView(true));
  btn(topBar,"LIVE Meet",v->liveDialog());
  btn(topBar,"Export",v->exportDialog());
  btn(topBar,"Tools",v->toolsDialog());
  btn(topBar,"Timer",v->timerDialog());
  btn(topBar,"Lesson Pack",v->lessonPackDialog());
  btn(topBar,"Class tools",v->classToolsDialog());
  btn(topBar,"Split",v->splitDialog());
  btn(topBar,"Formulas",v->formulaDialog());
  btn(topBar,"Questions",v->questionDialog());
  btn(topBar,"Voice notes",v->voiceDialog());
  btn(topBar,"Lesson details",v->lessonDetailsDialog());
  btn(topBar,"Diagnostics",v->diagnosticsDialog());
  btn(topBar,"Settings",v->settingsDialog());
  btn(topBar,"Deco 640 setup",v->decoWizard());
  btn(topBar,"PDF studio",v->pdfStudioDialog());
  btn(topBar,"Help",v->helpDialog());
  // Primary bar: always fully visible, never scrolls. Pen/Eraser/Colour/Undo/Redo/More.
  toolBtns.put("pen",primaryBtn("Pen",v->setTool("pen")));
  toolBtns.put("highlighter",primaryBtn("Mark",v->setTool("highlighter")));toolBtns.get("highlighter").setContentDescription("Highlight (always visible)");
  toolBtns.put("eraser",primaryBtn("Eraser",v->setTool("eraser")));
  colourBtn=primaryBtn("Colour",v->colourDialog());
  primaryBtn("Undo",v->{board.undo();updateLabels();statusView.setText("Undo");});
  primaryBtn("Redo",v->{board.redo();updateLabels();statusView.setText("Redo");});
  moreBtn=primaryBtn("Menu",v->{moreTools=!moreTools;applyChrome();});
  // Secondary bar: scrolls sideways for the rest.
  btn(toolBar,"Black",v->quickColour(Color.BLACK,"Black"));btn(toolBar,"Blue",v->quickColour(Color.BLUE,"Blue"));btn(toolBar,"Red",v->quickColour(Color.RED,"Red"));btn(toolBar,"Green",v->quickColour(Color.rgb(0,150,0),"Green"));btn(toolBar,"Thin",v->quickSize(2.5f));btn(toolBar,"Medium",v->quickSize(5));btn(toolBar,"Thick",v->quickSize(10));
  String[][] tools={{"Lasso","lasso"},{"Fine","fine"},{"Marker","marker"},{"Pencil","pencil"},{"Brush","brush"},{"Select (finger)","select"},{"Hand","pan"},{"Laser","laser"},{"Line","line"},{"Arrow","arrow"},{"Rect","rect"},{"Circle","circle"},{"Triangle","triangle"}};
  for(String[] t:tools)toolBtns.put(t[1],btn(toolBar,t[0],v->setTool(t[1])));
  String[][] shapes2={{"Diamond","diamond"},{"Hexagon","hexagon"},{"Cube","cube"},{"Cylinder","cylinder"},{"Sphere","sphere"},{"Angle","angle"},{"Ruler","ruler"},{"Protractor","protractor"},{"Beaker","beaker"},{"Flask","flask"},{"Atom","atom"},{"Magnet","magnet"},{"Bulb","bulb"},{"Spring","spring"}};
  for(String[] t:shapes2)toolBtns.put(t[1],btn(toolBar,t[0],v->setTool(t[1])));
  btn(toolBar,"Size",v->sizeDialog());
  btn(toolBar,"Eraser settings",v->eraserDialog());
  btn(toolBar,"Selection",v->selectedDialog());
  btn(toolBar,"Text",v->textDialog(""));
  btn(toolBar,"Page -",v->{if(board.lesson.current>0){board.lesson.current--;board.invalidate();updateLabels();scheduleSave();}});
  btn(toolBar,"Page +",v->{if(board.lesson.current<board.lesson.pages.size()-1){board.lesson.current++;board.invalidate();updateLabels();scheduleSave();}});
  btn(toolBar,"Add page",v->{board.pushUndo();board.lesson.pages.add(board.lesson.current+1,new Page());board.lesson.current++;board.invalidate();updateLabels();scheduleSave();});
  btn(toolBar,"Pages",v->pagesDialog());
  btn(toolBar,"Board",v->backgroundDialog());
  btn(toolBar,"Align now",v->{board.pushUndo();int n=board.alignPageNow();scheduleSave();toast(n==0?"Writing already aligned":"Aligned "+n+" stroke(s) to the lines");});
  btn(toolBar,"Zoom +",v->{board.scale=Math.min(8,board.scale*1.25f);board.invalidate();updateLabels();});
  btn(toolBar,"Zoom -",v->{board.scale=Math.max(0.15f,board.scale/1.25f);board.invalidate();updateLabels();});
  btn(toolBar,"Fit",v->{board.fit();updateLabels();});
  btn(toolBar,"Large writing",v->{int lw=Math.max(getResources().getConfiguration().screenWidthDp,getResources().getConfiguration().screenHeightDp);board.largeWritingView(StudioTools.largeWritingScale(lw));updateLabels();toast("Large writing — pinch to zoom, two fingers to move");});
  btn(toolBar,"Clear",v->confirm("Clear this page?","All objects on this page will be removed. Undo can restore them.",()->{board.pushUndo();board.page().objs.clear();board.selected=null;board.invalidate();scheduleSave();}));
 }
 void buildHome(){
  homePanel=new LinearLayout(this);homePanel.setOrientation(LinearLayout.VERTICAL);homePanel.setPadding(dp(16),dp(12),dp(16),dp(12));
  TextView h=new TextView(this);h.setText("Teaching Studio v"+VERSION_NAME+"  •  Home");h.setTextSize(24);h.setTypeface(Typeface.DEFAULT_BOLD);homePanel.addView(h);
  TextView s=new TextView(this);s.setText("Start in one tap. Board tools stay on the side rail. Search below if you cannot see a tool.");s.setTextSize(15);s.setPadding(0,6,0,10);homePanel.addView(s);
  HorizontalScrollView qScroll=new HorizontalScrollView(this);qScroll.setHorizontalScrollBarEnabled(false);
  LinearLayout quick=new LinearLayout(this);quick.setOrientation(LinearLayout.HORIZONTAL);qScroll.addView(quick);homePanel.addView(qScroll,new LinearLayout.LayoutParams(-1,dp(58)));
  String[][] quickItems={{"Write","close"},{"New","new"},{"Lessons","lessons"},{"Laptop + Meet","laptop"},{"PDF","pdf"},{"Find tool","find"}};
  for(String[] it:quickItems){Button b=new Button(this);b.setText(it[0]);b.setContentDescription("Quick action: "+it[0]);b.setTextSize(16);b.setAllCaps(false);b.setTypeface(Typeface.DEFAULT_BOLD);styleBtn(b,it[1].equals("close"));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(132),dp(52));lp.setMargins(dp(3),dp(3),dp(3),dp(3));quick.addView(b,lp);b.setOnClickListener(v->{if(it[1].equals("find"))findToolDialog();else runHomeAction(it[1]);});}
  EditText search=new EditText(this);search.setHint("Search tools — try Meet, PDF, timer, Deco…");search.setSingleLine(true);search.setTextSize(16);search.setMinHeight(dp(52));homePanel.addView(search,new LinearLayout.LayoutParams(-1,dp(54)));
  ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);homePanel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  java.util.ArrayList<View> rows=new java.util.ArrayList<>();String lastSection="";
  for(String[] it:StudioTools.navCatalog()){
   if(!it[2].equals(lastSection)){lastSection=it[2];TextView head=new TextView(this);head.setText(lastSection);head.setTextSize(17);head.setTypeface(Typeface.DEFAULT_BOLD);head.setPadding(dp(4),dp(14),dp(4),dp(6));head.setTag("section:"+lastSection);list.addView(head);rows.add(head);}
   Button b=new Button(this);b.setText(it[0]);b.setContentDescription(it[0]+", "+it[2]);b.setTextSize(16);b.setAllCaps(false);b.setMinHeight(dp(52));styleBtn(b,false);b.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);b.setPadding(dp(16),dp(4),dp(16),dp(4));b.setTag(it);list.addView(b);rows.add(b);
   b.setOnClickListener(v->runHomeAction(it[1]));
  }
  TextView limits=new TextView(this);limits.setText(StudioTools.androidLimitsShort());limits.setTextSize(13);limits.setPadding(dp(4),dp(16),dp(4),dp(8));list.addView(limits);
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence c,int a,int b,int d){}public void onTextChanged(CharSequence c,int a,int b,int d){String q=c.toString();java.util.HashSet<String> visibleSections=new java.util.HashSet<>();for(View v:rows)if(v instanceof Button){String[] it=(String[])v.getTag();boolean show=StudioTools.navMatches(it,q);v.setVisibility(show?View.VISIBLE:View.GONE);if(show)visibleSections.add(it[2]);}for(View v:rows)if(v instanceof TextView)v.setVisibility(visibleSections.contains(((String)v.getTag()).substring(8))?View.VISIBLE:View.GONE);}public void afterTextChanged(Editable e){}});
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-1);boardFrame.addView(homePanel,lp);
 }
 void runHomeAction(String action){
  showHome(false);
  switch(action){
   case "new":newLesson();break;case "lessons":lessonsDialog();break;case "pdf":pickFile(REQ_PDF,"application/pdf");break;
   case "slides":pickFile(REQ_SLIDES,"*/*");break;case "record":recordDialog();break;case "tools":toolsDialog();break;
   case "templates":templatesDialog();break;case "laptop":laptopModeDialog();break;case "student":setStudentView(true);break;
   case "live":liveDialog();break;case "diag":diagnosticsDialog();break;case "settings":settingsDialog();break;
   case "timer":timerDialog();break;case "split":splitDialog();break;case "formulas":formulaDialog();break;
   case "questions":questionDialog();break;case "voice":voiceDialog();break;case "details":lessonDetailsDialog();break;
   case "update":checkUpdates(true);break;case "deco":decoWizard();break;case "balancer":balancerDialog();break;
   case "chemcalc":chemCalcDialog();break;case "pdfstudio":pdfStudioDialog();break;case "pack":lessonPackDialog();break;
   case "report":homeworkReportDialog();break;case "quiz":quickQuizDialog();break;case "units":unitToolsDialog();break;
   case "focus":setFocusMode(true);break;case "class":classToolsDialog();break;case "export":exportDialog();break;
   case "worked":insertTeachingCard(StudioTools.workedExample(board.lesson.subject,board.lesson.title));break;
   case "trap":insertTeachingCard(StudioTools.misconceptionCard(board.lesson.subject,board.lesson.title));break;
   case "picker":studentPickerDialog();break;case "exit":insertTeachingCard(StudioTools.exitTicket(board.lesson.subject,board.lesson.title));break;
   case "cover":answerCover();break;case "summary":lessonSummaryDialog();break;
   case "checklist":insertTeachingCard(StudioTools.lessonChecklist(board.lesson.subject,board.lesson.title));break;
   case "feedback":insertTeachingCard(StudioTools.markSchemeFeedback(board.lesson.subject,board.lesson.title));break;
   case "support":insertTeachingCard(StudioTools.supportChallenge(board.lesson.subject,board.lesson.title));break;
   case "vocab":insertTeachingCard(StudioTools.vocabularyCard(board.lesson.subject,board.lesson.title));break;
   case "score":scoreDialog();break;case "help":helpDialog();break;case "close":setTool("pen");break;
   default:toast("Tool unavailable");break;
  }
 }
 void findToolDialog(){
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(8),dp(16),dp(8));
  EditText search=new EditText(this);search.setHint("Type: Meet, PDF, timer, Deco…");search.setSingleLine(true);search.setTextSize(17);box.addView(search,new LinearLayout.LayoutParams(-1,dp(54)));
  ListView results=new ListView(this);box.addView(results,new LinearLayout.LayoutParams(-1,dp(360)));
  java.util.ArrayList<String[]> shown=new java.util.ArrayList<>();
  Runnable refresh=()->{shown.clear();java.util.ArrayList<String> labels=new java.util.ArrayList<>();for(String[] it:StudioTools.navCatalog())if(StudioTools.navMatches(it,search.getText().toString())){shown.add(it);labels.add(it[0]+"  •  "+it[2]);}results.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,labels));};
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence c,int a,int b,int d){}public void onTextChanged(CharSequence c,int a,int b,int d){refresh.run();}public void afterTextChanged(Editable e){}});
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Find a tool").setView(box).setNegativeButton("Close",null).create();
  results.setOnItemClickListener((parent,view,pos,id)->{dlg.dismiss();runHomeAction(shown.get(pos)[1]);});
  dlg.show();refresh.run();
 }
 void quickColour(int c,String name){board.color=c;board.alpha=1;prefs().edit().putInt("color",c).apply();refreshToolButtons();setTool("pen");toast(name+" pen");}
 void quickSize(float s){board.strokeWidth=s;prefs().edit().putFloat("size",s).putFloat("penSize",s).apply();setTool("pen");toast("Pen size "+Math.round(s));}
 void applyChrome(){
  refreshFocusUi();
  if(cleanRec){if(topScroll!=null)topScroll.setVisibility(View.GONE);if(titleRow!=null)titleRow.setVisibility(View.GONE);if(statusView!=null)statusView.setVisibility(View.GONE);if(toolScroll!=null)toolScroll.setVisibility(View.GONE);if(primaryBar!=null)primaryBar.setVisibility(View.GONE);if(pageNav!=null)pageNav.setVisibility(View.GONE);if(liveNav!=null)liveNav.setVisibility(View.GONE);if(liveChip!=null)liveChip.setVisibility(View.GONE);if(focusExitBtn!=null)focusExitBtn.setVisibility(View.GONE);if(studentExitBtn!=null)studentExitBtn.setVisibility(View.GONE);if(studentPageChip!=null)studentPageChip.setVisibility(View.GONE);if(timerView!=null)timerView.setVisibility(View.GONE);if(scrollSlider!=null)scrollSlider.setVisibility(View.VISIBLE);if(cleanEdge!=null&&cleanBar.getVisibility()!=View.VISIBLE)cleanEdge.setVisibility(View.VISIBLE);return;}
  if(cleanEdge!=null)cleanEdge.setVisibility(View.GONE);if(cleanBar!=null)cleanBar.setVisibility(View.GONE);
  if(studentView){if(topScroll!=null)topScroll.setVisibility(View.GONE);if(titleRow!=null)titleRow.setVisibility(View.GONE);if(statusView!=null)statusView.setVisibility(View.GONE);if(toolScroll!=null)toolScroll.setVisibility(View.GONE);if(primaryBar!=null)primaryBar.setVisibility(View.GONE);if(pageNav!=null)pageNav.setVisibility(View.GONE);if(liveNav!=null)liveNav.setVisibility(View.GONE);if(liveChip!=null)liveChip.setVisibility(View.GONE);if(focusExitBtn!=null)focusExitBtn.setVisibility(View.GONE);if(scrollSlider!=null)scrollSlider.setVisibility(View.GONE);if(studentExitBtn!=null)studentExitBtn.setVisibility(View.VISIBLE);if(studentPageChip!=null)studentPageChip.setVisibility(View.VISIBLE);return;}
  if(studentExitBtn!=null)studentExitBtn.setVisibility(View.GONE);if(studentPageChip!=null)studentPageChip.setVisibility(View.GONE);if(scrollSlider!=null)scrollSlider.setVisibility(View.VISIBLE);
  if(primaryBar!=null)primaryBar.setVisibility(View.VISIBLE);
  int vis=moreTools?View.VISIBLE:View.GONE;
  if(topScroll!=null)topScroll.setVisibility(vis);
  if(titleRow!=null)titleRow.setVisibility(isLandscape()?View.GONE:vis);
  if(statusView!=null)statusView.setVisibility(isLandscape()?View.GONE:vis);
  if(toolScroll!=null)toolScroll.setVisibility(vis);
  if(moreBtn!=null)moreBtn.setText(moreTools?"Less":"Menu");
 }

 void onWriting(boolean active){
  if(overlayRestore!=null)handler.removeCallbacks(overlayRestore);
  if(active){
   if(moreTools){moreTools=false;applyChrome();} // writing collapses extra chrome: canvas maximises
   if(autoHideOverlays){/* slim slider stays while writing */if(pageNav!=null)pageNav.setVisibility(View.GONE);if(liveNav!=null&&live)liveNav.setVisibility(View.GONE);if(focusExitBtn!=null&&focusMode)focusExitBtn.setVisibility(View.GONE);}
  }else if(autoHideOverlays){
   overlayRestore=()->{if(studentView)return;if(scrollSlider!=null)scrollSlider.setVisibility(View.VISIBLE);if(pageNav!=null)pageNav.setVisibility(View.VISIBLE);if(liveNav!=null&&live)liveNav.setVisibility(View.VISIBLE);if(focusExitBtn!=null&&focusMode)focusExitBtn.setVisibility(View.VISIBLE);};
   handler.postDelayed(overlayRestore,900);
  }
 }
 void applyImmersive(){
  int flags=View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
  if(fullScreenWriting||teachFocusActive||cleanRec||live||studentView||focusMode)flags|=View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
  getWindow().getDecorView().setSystemUiVisibility(flags);
 }
 boolean isLandscape(){return getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;}
 void applyOrientationRequest(){setRequestedOrientation(landscapeOnly?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_SENSOR);}
 void applyOrientationLayout(){
  if(primaryBar==null||shell==null||column==null)return;
  boolean land=isLandscape();
  // detach primary bar from wherever it is
  if(primaryBar.getParent() instanceof ViewGroup)((ViewGroup)primaryBar.getParent()).removeView(primaryBar);
  if(land){
   primaryBar.setOrientation(LinearLayout.VERTICAL);primaryBar.setGravity(Gravity.CENTER);
   for(int i=0;i<primaryBar.getChildCount();i++){View v=primaryBar.getChildAt(i);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);lp.setMargins(dp(3),dp(2),dp(3),dp(2));v.setLayoutParams(lp);}
   LinearLayout.LayoutParams rail=new LinearLayout.LayoutParams(dp(StudioTools.primaryBarDp(true)),-1);
   if(leftHanded)shell.addView(primaryBar,0,rail);else shell.addView(primaryBar,rail);
  }else{
   primaryBar.setOrientation(LinearLayout.HORIZONTAL);primaryBar.setGravity(Gravity.CENTER_VERTICAL);
   for(int i=0;i<primaryBar.getChildCount();i++){View v=primaryBar.getChildAt(i);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(2),0,dp(2),0);v.setLayoutParams(lp);}
   column.addView(primaryBar,new LinearLayout.LayoutParams(-1,dp(StudioTools.primaryBarDp(false))));
  }
  if(board!=null)board.palmGuardPx=dp(land?56:72);
  if(topScroll!=null)topScroll.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(land?44:52)));
  if(toolScroll!=null)toolScroll.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(land?44:(compactBar?44:52))));
  applyChrome();
 }
 void showHome(boolean show){homePanel.setVisibility(show?View.VISIBLE:View.GONE);}
 void applyTheme(){
  int bg=highContrast?Color.BLACK:(dark?Color.rgb(13,27,48):Color.rgb(238,242,247));int fg=(dark||highContrast)?Color.WHITE:Color.rgb(13,27,48);
  root.setBackgroundColor(bg);topBar.setBackgroundColor(bg);toolBar.setBackgroundColor(bg);primaryBar.setBackgroundColor(bg);titleRow.setBackgroundColor(bg);statusView.setBackgroundColor(bg);
  homePanel.setBackgroundColor(dark?Color.argb(245,13,27,48):Color.argb(245,245,248,252));
  titleView.setTextColor(fg);pageView.setTextColor(fg);statusView.setTextColor(fg);
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  refreshToolButtons();
  for(LinearLayout bar:new LinearLayout[]{topBar,toolBar})for(int i=0;i<bar.getChildCount();i++){View v=bar.getChildAt(i);if(v instanceof Button&&!toolBtns.containsValue(v))styleBtn((Button)v,false);}
  for(int i=0;i<primaryBar.getChildCount();i++){View v=primaryBar.getChildAt(i);if(v instanceof Button&&v!=colourBtn&&!toolBtns.containsValue(v))styleBtn((Button)v,false);}
  for(int i=0;i<homePanel.getChildCount();i++){View v=homePanel.getChildAt(i);if(v instanceof TextView)((TextView)v).setTextColor(fg);}
 }
 void setTool(String t){
  board.tool=t.equals("fine")||t.equals("marker")||t.equals("highlighter")||t.equals("pencil")||t.equals("brush")?"pen":t;
  if(t.equals("fine")){board.strokeWidth=2.5f;board.alpha=1;}
  else if(t.equals("marker")){board.strokeWidth=10;board.alpha=0.9f;}
  else if(t.equals("highlighter")){board.strokeWidth=26;board.alpha=0.35f;}
  else if(t.equals("pencil")){board.strokeWidth=3;board.alpha=0.75f;}
  else if(t.equals("brush")){board.strokeWidth=14;board.alpha=0.85f;}
  else if(t.equals("pen")){board.strokeWidth=prefs().getFloat("penSize",5);board.alpha=1;}
  if(!t.equals("select")&&!t.equals("lasso")){board.selected=null;board.selection.clear();board.invalidate();}
  currentTool=t;refreshToolButtons();prefs().edit().putString("tool",t).putFloat("size",board.strokeWidth).apply();showHome(false);
 }
 void updateLabels(){titleView.setText(board.lesson.title+"  •  "+board.lesson.subject+(board.lesson.student==null||board.lesson.student.isEmpty()?"":"  •  "+board.lesson.student));pageView.setText("Page "+(board.lesson.current+1)+" / "+board.lesson.pages.size()+"  •  "+Math.round(board.scale*100)+"%");if(livePageLabel!=null)livePageLabel.setText((board.lesson.current+1)+"/"+board.lesson.pages.size());if(pageNavLabel!=null)pageNavLabel.setText((board.lesson.current+1)+" / "+board.lesson.pages.size());if(studentPageChip!=null)studentPageChip.setText(StudioTools.studentPageLabel(board.lesson.current+1,board.lesson.pages.size()));}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void insertWelcome(){board.insertText("Welcome, Praise\nConnect Deco 640 by USB-C OTG and write here.",44);board.undoStack.clear();}
 void scheduleSave(){if(autosave!=null)handler.removeCallbacks(autosave);autosave=this::saveLesson;handler.postDelayed(autosave,700);}
 File lessonDir(){File d=new File(getFilesDir(),"lessons");d.mkdirs();return d;}
 void saveLesson(){try{File f=new File(lessonDir(),board.lesson.id+".ts");File tmp=new File(lessonDir(),board.lesson.id+".tmp");String data=board.lesson.serialize();FileOutputStream o=new FileOutputStream(tmp);o.write(data.getBytes("UTF-8"));o.flush();o.getFD().sync();o.close();
  if(Lesson.parse(readFile(tmp))==null){tmp.delete();statusView.setText("Autosave check failed — previous lesson kept safe");return;}
  if(f.exists()){File bak=new File(lessonDir(),board.lesson.id+".bak");bak.delete();f.renameTo(bak);}tmp.renameTo(f);prefs().edit().putString("lastId",board.lesson.id).apply();statusView.setText("Autosaved "+new SimpleDateFormat("h:mm:ss a",Locale.US).format(new Date())+"  •  "+board.lesson.pages.size()+" page(s)");}catch(Exception e){statusView.setText("Autosave failed: "+e.getMessage());}}
 Lesson loadLesson(String id){if(id==null||id.isEmpty())return null;try{File f=new File(lessonDir(),id+".ts");if(f.exists()){Lesson l=Lesson.parse(readFile(f));if(l!=null)return l;}
  File bak=new File(lessonDir(),id+".bak");if(bak.exists())return Lesson.parse(readFile(bak));return null;}catch(Exception e){return null;}}
 String readFile(File f)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();FileInputStream i=new FileInputStream(f);byte[] buf=new byte[8192];int n;while((n=i.read(buf))>0)b.write(buf,0,n);i.close();return b.toString("UTF-8");}
 void newLesson(){
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(8),dp(4),dp(8),dp(4));
  EditText input=new EditText(this);input.setHint("Lesson title, e.g. Quadratic Equations");form.addView(input);
  EditText studentIn=new EditText(this);studentIn.setHint("Student name (optional)");form.addView(studentIn);
  String[] subjects={"Mathematics","Physics","Chemistry","General Science","Other"};final int[] sel={0};
  new AlertDialog.Builder(this).setTitle("New lesson").setView(form).setSingleChoiceItems(subjects,0,(d,w)->sel[0]=w)
   .setPositiveButton("Create",(d,w)->{saveLesson();Lesson l=new Lesson();String t=input.getText().toString().trim();l.title=t.isEmpty()?"Untitled lesson":t;l.subject=subjects[sel[0]];l.student=studentIn.getText().toString().trim();board.setLesson(l);saveLesson();updateLabels();showHome(false);})
   .setNegativeButton("Cancel",null).show();
 }
 void lessonsDialog(){
  File[] files=lessonDir().listFiles((d,n)->n.endsWith(".ts"));ArrayList<Lesson> list=new ArrayList<>();
  if(files!=null)for(File f:files){try{Lesson l=Lesson.parse(readFile(f));if(l!=null)list.add(l);}catch(Exception e){}}
  Collections.sort(list,(a,b)->Long.compare(b.updated,a.updated));
  if(list.isEmpty()){toast("No saved lessons yet");return;}
  SimpleDateFormat df=new SimpleDateFormat("d MMM, h:mm a",Locale.US);
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  EditText search=new EditText(this);search.setHint("Search title or subject — Maths, Chemistry, Physics…");search.setSingleLine(true);search.setMinHeight(dp(52));
  ListView lv=new ListView(this);box.addView(search);box.addView(lv,new LinearLayout.LayoutParams(-1,dp(420)));
  ArrayList<Lesson> shown=new ArrayList<>(list);
  Runnable refresh=()->{String q=search.getText().toString().trim().toLowerCase(Locale.US);shown.clear();
   for(Lesson l:list)if(q.isEmpty()||l.title.toLowerCase(Locale.US).contains(q)||l.subject.toLowerCase(Locale.US).contains(q))shown.add(l);
   String[] names=new String[shown.size()];
   for(int i=0;i<shown.size();i++)names[i]=shown.get(i).title+" — "+shown.get(i).subject+" ("+shown.get(i).pages.size()+" pages, "+df.format(new Date(shown.get(i).updated))+")";
   lv.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,names));};
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence c,int a,int b,int d){}public void onTextChanged(CharSequence c,int a,int b,int d){refresh.run();}public void afterTextChanged(Editable e){}});
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("My Lessons (offline, "+list.size()+")").setView(box).setNegativeButton("Close",null).create();
  lv.setOnItemClickListener((parent,view,pos,id)->{dlg.dismiss();lessonActions(shown.get(pos));});
  refresh.run();dlg.show();
 }
 void lessonActions(Lesson l){
  String[] acts={"Open","Rename","Duplicate","Delete"};
  new AlertDialog.Builder(this).setTitle(l.title).setItems(acts,(d,w)->{
   if(w==0){saveLesson();board.setLesson(l);updateLabels();showHome(false);}
   else if(w==1){EditText e=new EditText(this);e.setText(l.title);new AlertDialog.Builder(this).setTitle("Rename").setView(e).setPositiveButton("Save",(dd,ww)->{l.title=e.getText().toString();Lesson cur=board.lesson;board.lesson=l;saveLesson();board.lesson=cur;updateLabels();}).setNegativeButton("Cancel",null).show();}
   else if(w==2){Lesson c=Lesson.parse(l.serialize());c.id=String.valueOf(System.currentTimeMillis());c.title=l.title+" copy";Lesson cur=board.lesson;board.lesson=c;saveLesson();board.lesson=cur;toast("Duplicated");}
   else confirm("Delete lesson?","\""+l.title+"\" will be deleted from this phone.",()->{new File(lessonDir(),l.id+".ts").delete();new File(lessonDir(),l.id+".bak").delete();if(board.lesson.id.equals(l.id)){Lesson fresh=new Lesson();fresh.title="Untitled lesson";board.setLesson(fresh);saveLesson();updateLabels();}toast("Deleted");});
  }).show();
 }
 void confirm(String title,String msg,Runnable r){new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("Yes",(d,w)->r.run()).setNegativeButton("Cancel",null).show();}
 void colourDialog(){
  int[] cols={Color.BLACK,Color.WHITE,Color.RED,Color.BLUE,Color.rgb(0,150,0),Color.rgb(255,180,0),Color.rgb(255,110,0),Color.rgb(130,0,200),Color.rgb(255,80,160),Color.rgb(120,72,20),Color.GRAY,Color.rgb(0,170,200),Color.rgb(0,114,178),Color.rgb(213,94,0),Color.rgb(0,158,115),Color.rgb(204,121,167)};
  String[] names={"Black","White","Red","Blue","Green","Yellow","Orange","Purple","Pink","Brown","Grey","Cyan","Colour-blind safe: blue","Colour-blind safe: orange","Colour-blind safe: green","Colour-blind safe: pink","Custom HEX…"};
  new AlertDialog.Builder(this).setTitle("Colour").setItems(names,(d,w)->{if(w<cols.length){board.color=cols[w];prefs().edit().putInt("color",board.color).apply();refreshToolButtons();toast(names[w]);}else{EditText e=new EditText(this);e.setHint("#0B6BFF");new AlertDialog.Builder(this).setTitle("HEX colour").setView(e).setPositiveButton("Use",(dd,ww)->{try{board.color=Color.parseColor(e.getText().toString().trim());prefs().edit().putInt("color",board.color).apply();refreshToolButtons();}catch(Exception ex){toast("Invalid HEX");}}).setNegativeButton("Cancel",null).show();}}).show();
 }
 void sizeDialog(){
  SeekBar s=new SeekBar(this);s.setMax(60);s.setProgress((int)board.strokeWidth);
  new AlertDialog.Builder(this).setTitle("Pen size").setView(s).setPositiveButton("Done",(d,w)->{board.strokeWidth=Math.max(1,s.getProgress());prefs().edit().putFloat("size",board.strokeWidth).putFloat("penSize",board.strokeWidth).apply();toast("Pen size "+Math.round(board.strokeWidth));}).show();
 }
 void textDialog(String preset){
  EditText e=new EditText(this);e.setText(preset);e.setHint("Type text, equation or chemical formula");e.setMinLines(3);
  new AlertDialog.Builder(this).setTitle("Insert text").setView(e)
   .setPositiveButton("Insert",(d,w)->{String t=e.getText().toString();if(!t.trim().isEmpty())board.insertText(t,44);})
   .setNeutralButton("Chemistry subscripts",(d,w)->{String t=chemFormat(e.getText().toString());if(!t.trim().isEmpty())board.insertText(t,48);})
   .setNegativeButton("Cancel",null).show();
 }
 String chemFormat(String s){return Chem.formatFormula(s);}
 void pagesDialog(){
  Page cur=board.page();
  String[] acts={"Add page","Duplicate page","Delete page","Move page left","Move page right","Go to page…","Page thumbnails",
   (cur.bookmark?"Remove bookmark ★":"Bookmark this page ★"),"Rename page…","Rotate page 90°","Search text in lesson…","Export selected pages as PDF…","Long board (slim side slider): ON/OFF"};
  new AlertDialog.Builder(this).setTitle("Pages: "+(board.lesson.current+1)+" / "+board.lesson.pages.size()+(cur.name.isEmpty()?"":" — "+cur.name)).setItems(acts,(d,w)->{
   if(w==6){thumbnailsDialog();return;}
   if(w==10){searchLessonDialog();return;}
   if(w==11){exportSelectedDialog();return;}
   if(w==12){toggleContinuous();return;}
   if(w==8){EditText e=new EditText(this);e.setText(cur.name);e.setHint("Page name");
    new AlertDialog.Builder(this).setTitle("Rename page").setView(e).setPositiveButton("Save",(dd,ww)->{cur.name=e.getText().toString().trim();scheduleSave();updateLabels();}).setNegativeButton("Cancel",null).show();return;}
   board.pushUndo();
   if(w==0){board.lesson.pages.add(board.lesson.current+1,new Page());board.lesson.current++;}
   else if(w==1){board.lesson.pages.add(board.lesson.current+1,board.page().copy());board.lesson.current++;}
   else if(w==2){if(board.lesson.pages.size()>1){board.lesson.pages.remove(board.lesson.current);board.lesson.current=Math.max(0,board.lesson.current-1);}else toast("Keep at least one page");}
   else if(w==3&&board.lesson.current>0){Collections.swap(board.lesson.pages,board.lesson.current,board.lesson.current-1);board.lesson.current--;}
   else if(w==4&&board.lesson.current<board.lesson.pages.size()-1){Collections.swap(board.lesson.pages,board.lesson.current,board.lesson.current+1);board.lesson.current++;}
   else if(w==5){String[] p=new String[board.lesson.pages.size()];
    for(int i=0;i<p.length;i++){Page pg=board.lesson.pages.get(i);p[i]="Page "+(i+1)+(pg.bookmark?" ★":"")+(pg.name.isEmpty()?"":" — "+pg.name);}
    new AlertDialog.Builder(this).setTitle("Go to page").setItems(p,(dd,ww)->{board.lesson.current=ww;board.invalidate();updateLabels();scheduleSave();}).show();return;}
   else if(w==7){cur.bookmark=!cur.bookmark;toast(cur.bookmark?"Bookmarked":"Bookmark removed");}
   else if(w==9){cur.rotation=(cur.rotation+90)%360;toast("Page rotated "+cur.rotation+"°");}
   board.invalidate();updateLabels();scheduleSave();
  }).show();
 }
 void thumbnailsDialog(){
  GridView g=new GridView(this);g.setNumColumns(3);g.setPadding(dp(8),dp(8),dp(8),dp(8));
  ArrayList<Bitmap> thumbs=new ArrayList<>();
  for(int i=0;i<board.lesson.pages.size();i++)thumbs.add(board.renderPage(i,360,270));
  g.setAdapter(new BaseAdapter(){
   public int getCount(){return thumbs.size();}
   public Object getItem(int i){return thumbs.get(i);}
   public long getItemId(int i){return i;}
   public View getView(int i,View convert,ViewGroup parent){
    LinearLayout cell=new LinearLayout(MainActivity.this);cell.setOrientation(LinearLayout.VERTICAL);cell.setPadding(dp(4),dp(4),dp(4),dp(4));
    ImageView iv=new ImageView(MainActivity.this);iv.setImageBitmap(thumbs.get(i));iv.setAdjustViewBounds(true);
    iv.setContentDescription("Page "+(i+1)+" thumbnail");cell.addView(iv);
    TextView tv=new TextView(MainActivity.this);Page pg=board.lesson.pages.get(i);
    tv.setText("Page "+(i+1)+(pg.bookmark?" ★":"")+(pg.name.isEmpty()?"":" — "+pg.name));tv.setTextSize(12);cell.addView(tv);
    return cell;}
  });
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Pages — tap to open").setView(g).setNegativeButton("Close",null).create();
  g.setOnItemClickListener((parent,view,pos,id)->{board.lesson.current=pos;board.invalidate();updateLabels();scheduleSave();dlg.dismiss();showHome(false);});
  dlg.show();
 }
 void searchLessonDialog(){
  EditText e=new EditText(this);e.setHint("Word or phrase to find on board pages");
  new AlertDialog.Builder(this).setTitle("Search lesson text").setView(e)
   .setPositiveButton("Search",(d,w)->{
     String q=e.getText().toString().toLowerCase(Locale.US).trim();if(q.isEmpty())return;
     ArrayList<String> hits=new ArrayList<>();ArrayList<Integer> pages=new ArrayList<>();
     for(int i=0;i<board.lesson.pages.size();i++)for(Obj o:board.lesson.pages.get(i).objs)
      if(o.type==Obj.TEXT&&o.text.toLowerCase(Locale.US).contains(q)){hits.add("Page "+(i+1)+": "+o.text.replace("\n"," ").substring(0,Math.min(60,o.text.length())));pages.add(i);break;}
     // PDF text layer, if this lesson came from a PDF with extractable text
     if(board.lesson.extra!=null&&board.lesson.extra.startsWith("pdf:")){
      try{File f=new File(board.lesson.extra.substring(4));
       if(f.exists()){byte[] bytes=new byte[(int)Math.min(f.length(),20_000_000)];FileInputStream in=new FileInputStream(f);int n=in.read(bytes);in.close();
        List<String> texts=Analysis.pdfPageTexts(Arrays.copyOf(bytes,Math.max(0,n)));
        for(int i=0;i<texts.size();i++)if(texts.get(i).toLowerCase(Locale.US).contains(q)){
         int at=texts.get(i).toLowerCase(Locale.US).indexOf(q);
         hits.add("PDF text p."+(i+1)+": …"+texts.get(i).substring(Math.max(0,at-30),Math.min(texts.get(i).length(),at+50))+"…");pages.add(-1);}}
      }catch(Exception ex){}
     }
     if(hits.isEmpty()){toast("Not found. Note: scanned PDFs have no text layer to search.");return;}
     String[] arr=hits.toArray(new String[0]);
     new AlertDialog.Builder(this).setTitle(hits.size()+" result(s)").setItems(arr,(dd,ww)->{
       int pg=pages.get(ww);if(pg>=0){board.lesson.current=pg;board.invalidate();updateLabels();showHome(false);}}).show();
   }).setNegativeButton("Cancel",null).show();
 }
 void pdfStudioDialog(){
  String[] acts={"Import PDF pages","Page thumbnails","Search lesson / PDF text","Bookmarks","Rotate current page 90°",
   "Reorder: move page left","Reorder: move page right","Delete current page","Export all pages as PDF","Export selected pages as PDF…",
   "Share original imported PDF","Slides: import PDF / images / PPTX text"};
  new AlertDialog.Builder(this).setTitle("PDF & Presentation Studio").setItems(acts,(d,w)->{try{
   switch(w){
    case 0:pickFile(REQ_PDF,"application/pdf");break;
    case 1:thumbnailsDialog();break;
    case 2:searchLessonDialog();break;
    case 3:{ArrayList<String> names=new ArrayList<>();ArrayList<Integer> idx=new ArrayList<>();
      for(int i=0;i<board.lesson.pages.size();i++)if(board.lesson.pages.get(i).bookmark){names.add("★ Page "+(i+1)+" "+board.lesson.pages.get(i).name);idx.add(i);}
      if(names.isEmpty())toast("No bookmarks yet — Pages → Bookmark this page");
      else new AlertDialog.Builder(this).setTitle("Bookmarks").setItems(names.toArray(new String[0]),(dd,ww)->{board.lesson.current=idx.get(ww);board.invalidate();updateLabels();showHome(false);}).show();
      break;}
    case 4:board.pushUndo();board.page().rotation=(board.page().rotation+90)%360;board.invalidate();scheduleSave();break;
    case 5:if(board.lesson.current>0){board.pushUndo();Collections.swap(board.lesson.pages,board.lesson.current,board.lesson.current-1);board.lesson.current--;board.invalidate();updateLabels();scheduleSave();}break;
    case 6:if(board.lesson.current<board.lesson.pages.size()-1){board.pushUndo();Collections.swap(board.lesson.pages,board.lesson.current,board.lesson.current+1);board.lesson.current++;board.invalidate();updateLabels();scheduleSave();}break;
    case 7:confirm("Delete this page?","The page and its annotations will be removed (Undo can restore).",()->{if(board.lesson.pages.size()>1){board.pushUndo();board.lesson.pages.remove(board.lesson.current);board.lesson.current=Math.max(0,board.lesson.current-1);board.invalidate();updateLabels();scheduleSave();}});break;
    case 8:exportPdf();break;
    case 9:exportSelectedDialog();break;
    case 10:shareOriginalPdf();break;
    case 11:pickFile(REQ_SLIDES,"*/*");break;
   }}catch(Exception e){toast("PDF studio: "+e.getMessage());}}).show();
 }
 void exportSelectedDialog(){
  EditText e=new EditText(this);e.setHint("Pages e.g. 1,3,5-7");e.setText(String.valueOf(board.lesson.current+1));
  new AlertDialog.Builder(this).setTitle("Export selected pages as PDF").setView(e)
   .setPositiveButton("Export",(d,w)->{try{
     TreeSet<Integer> sel=new TreeSet<>();
     for(String part:e.getText().toString().split(",")){part=part.trim();if(part.isEmpty())continue;
      if(part.contains("-")){String[] r=part.split("-");int a=Integer.parseInt(r[0].trim()),b=Integer.parseInt(r[1].trim());
       for(int i=Math.min(a,b);i<=Math.max(a,b);i++)if(i>=1&&i<=board.lesson.pages.size())sel.add(i-1);}
      else{int i=Integer.parseInt(part.trim());if(i>=1&&i<=board.lesson.pages.size())sel.add(i-1);}}
     if(sel.isEmpty()){toast("No valid pages in that range");return;}
     exportPdfPages(new ArrayList<>(sel));
    }catch(Exception ex){toast("Use pages like 1,3,5-7");}})
   .setNegativeButton("Cancel",null).show();
 }
 Uri exportPdfPages(List<Integer> pages)throws Exception{
  PdfDocument doc=new PdfDocument();int num=1;
  for(int i:pages){PdfDocument.PageInfo info=new PdfDocument.PageInfo.Builder(1191,842,num++).create();PdfDocument.Page pg=doc.startPage(info);
   Bitmap bm=board.renderPage(i,1600,1131);pg.getCanvas().drawBitmap(bm,null,new RectF(0,0,1191,842),null);doc.finishPage(pg);}
  ContentValues cv=new ContentValues();cv.put(MediaStore.Files.FileColumns.DISPLAY_NAME,board.lesson.title.replaceAll("[^A-Za-z0-9 _-]","")+"-selected.pdf");
  cv.put(MediaStore.Files.FileColumns.MIME_TYPE,"application/pdf");cv.put(MediaStore.Files.FileColumns.RELATIVE_PATH,"Documents/TeachingStudio");
  Uri uri=getContentResolver().insert(MediaStore.Files.getContentUri("external"),cv);OutputStream out=getContentResolver().openOutputStream(uri);doc.writeTo(out);out.close();doc.close();
  toast(pages.size()+" page(s) exported to Documents/TeachingStudio");return uri;
 }
 void shareOriginalPdf()throws Exception{
  if(board.lesson.extra==null||!board.lesson.extra.startsWith("pdf:")){toast("This lesson has no imported original PDF");return;}
  File f=new File(board.lesson.extra.substring(4));if(!f.exists()){toast("Original PDF file no longer on phone");return;}
  ContentValues cv=new ContentValues();cv.put(MediaStore.Files.FileColumns.DISPLAY_NAME,board.lesson.title.replaceAll("[^A-Za-z0-9 _-]","")+"-original.pdf");
  cv.put(MediaStore.Files.FileColumns.MIME_TYPE,"application/pdf");cv.put(MediaStore.Files.FileColumns.RELATIVE_PATH,"Documents/TeachingStudio");
  Uri uri=getContentResolver().insert(MediaStore.Files.getContentUri("external"),cv);OutputStream out=getContentResolver().openOutputStream(uri);
  FileInputStream in=new FileInputStream(f);byte[] b=new byte[16384];int n;while((n=in.read(b))>0)out.write(b,0,n);in.close();out.close();
  Intent i=new Intent(Intent.ACTION_SEND);i.setType("application/pdf");i.putExtra(Intent.EXTRA_STREAM,uri);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  startActivity(Intent.createChooser(i,"Share original PDF"));
 }
 void applyBoard(Page p,String key){
  p.bg=key;
  if(key.equals("dark")||key.equals("black"))p.bgColor=Color.rgb(18,24,34);
  else if(key.equals("green"))p.bgColor=Color.rgb(0,77,58);
  else if(key.equals("whiteboard"))p.bgColor=Color.rgb(252,253,255);
  else if(key.equals("exam"))p.bgColor=Color.rgb(255,255,250);
  else if(key.equals("custom"))p.bgColor=board.color;
  else p.bgColor=Color.WHITE;
 }
 void backgroundDialog(){
  String[] names={"Ruled notebook","Unruled white","Dark board","Whiteboard","Graph paper","Dotted","Isometric","Music staff","Exam paper","Green board","Engineering grid","Coordinate axes with numbers","Polar grid","Log grid","Custom colour (current pen colour)","Apply current board to ALL pages","Align this page writing now"};
  String[] keys={"ruled","unruled","dark","whiteboard","graph","dots","isometric","music","exam","green","engineering","axes","polar","log","custom","__all","__align"};
  String cur=board.page().bg;
  for(int i=0;i<keys.length;i++)if(keys[i].equals(cur)||(keys[i].equals("unruled")&&cur.equals("white"))||(keys[i].equals("dark")&&cur.equals("black")))names[i]="✓ "+names[i];
  new AlertDialog.Builder(this).setTitle("Board type — tap to switch instantly").setItems(names,(d,w)->{
   board.pushUndo();
   if(keys[w].equals("__all")){String k=board.page().bg;for(Page p:board.lesson.pages)applyBoard(p,k);toast(StudioTools.boardLabel(k)+" on all pages");}
   else if(keys[w].equals("__align")){int n=board.alignPageNow();toast(n==0?"Writing already aligned":"Aligned "+n+" stroke(s) immediately");}
   else{applyBoard(board.page(),keys[w]);
    boolean darkBoard=board.pageIsDark(board.page());
    if(darkBoard&&board.color==Color.BLACK)board.color=Color.WHITE;
    if(!darkBoard&&board.color==Color.WHITE)board.color=Color.BLACK;
    refreshToolButtons();toast(StudioTools.boardLabel(keys[w])+" board — writing stays where you put it");}
   board.invalidate();scheduleSave();updateLabels();
  }).show();
 }
 void pickFile(int code,String type){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(type);if(code==REQ_SLIDES)i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/*","application/vnd.openxmlformats-officedocument.presentationml.presentation"});startActivityForResult(i,code);}
 protected void onActivityResult(int req,int res,Intent data){
  super.onActivityResult(req,res,data);if(res!=RESULT_OK||data==null)return;
  if(req==REQ_RECORD){startRecordingService(data);return;}
  Uri uri=data.getData();if(uri==null)return;
  try{if(req==REQ_IMAGE)importImage(uri);else if(req==REQ_PDF)importPdf(uri);else if(req==REQ_SLIDES)importSlides(uri);else if(req==REQ_IMPORT)importBackup(uri);else if(req==REQ_QUESTION_IMPORT)importQuestionFile(uri);}catch(Exception e){toast("Import failed: "+e.getMessage());}
 }
 File copyUri(Uri uri,String ext)throws Exception{
  File dir=new File(getFilesDir(),"imports");dir.mkdirs();File f=new File(dir,System.currentTimeMillis()+ext);
  InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(f);byte[] buf=new byte[16384];int n;while((n=in.read(buf))>0)out.write(buf,0,n);in.close();out.close();return f;
 }
 void importImage(Uri uri)throws Exception{
  File f=copyUri(uri,".img");BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getAbsolutePath(),o);
  Obj obj=new Obj(Obj.IMAGE);obj.path=f.getAbsolutePath();obj.x=board.wx(60);obj.y=board.wy(140);float maxW=760;obj.w=maxW;obj.h=o.outWidth>0?maxW*o.outHeight/o.outWidth:500;board.addObj(obj);toast("Image inserted — use Select to move/resize");
 }
 void importPdf(Uri uri)throws Exception{
  File f=copyUri(uri,".pdf");ParcelFileDescriptor pfd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
  PdfRenderer renderer=new PdfRenderer(pfd);int count=Math.min(renderer.getPageCount(),200);
  board.pushUndo();int start=board.lesson.pages.size();
  for(int i=0;i<count;i++){PdfRenderer.Page pg=renderer.openPage(i);int W=1100,H=Math.max(600,Math.round(1100f*pg.getHeight()/pg.getWidth()));
   Bitmap bm=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);bm.eraseColor(Color.WHITE);pg.render(bm,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);pg.close();
   File img=new File(getFilesDir(),"imports/pdf_"+System.currentTimeMillis()+"_"+i+".png");FileOutputStream out=new FileOutputStream(img);bm.compress(Bitmap.CompressFormat.PNG,100,out);out.close();bm.recycle();
   Page page=new Page();Obj o=new Obj(Obj.IMAGE);o.path=img.getAbsolutePath();o.x=0;o.y=0;o.w=1000;o.h=1000f*H/W;o.locked=true;page.objs.add(o);board.lesson.pages.add(page);}
  renderer.close();pfd.close();board.lesson.extra="pdf:"+f.getAbsolutePath();
  for(int i=start;i<board.lesson.pages.size();i++)board.lesson.pages.get(i).name="PDF page "+(i-start+1);
  board.lesson.current=start;board.resetView();updateLabels();scheduleSave();toast(count+" PDF pages added — write over them");
 }
 void importSlides(Uri uri)throws Exception{
  String type=getContentResolver().getType(uri);
  if(type!=null&&type.startsWith("image/")){importImage(uri);return;}
  if(type!=null&&type.equals("application/pdf")){importPdf(uri);return;}
  File f=copyUri(uri,".pptx");ZipFile zip=new ZipFile(f);ArrayList<String> slides=new ArrayList<>();
  Enumeration<? extends ZipEntry> en=zip.entries();while(en.hasMoreElements()){ZipEntry e=en.nextElement();if(e.getName().matches("ppt/slides/slide\\d+\\.xml"))slides.add(e.getName());}
  Collections.sort(slides,(a,b)->Integer.compare(slideNum(a),slideNum(b)));
  if(slides.isEmpty()){toast("No slides found in that file");zip.close();return;}
  board.pushUndo();int start=board.lesson.pages.size();
  for(String name:slides){InputStream in=zip.getInputStream(zip.getEntry(name));ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)b.write(buf,0,n);in.close();
   String xml=b.toString("UTF-8");StringBuilder text=new StringBuilder();java.util.regex.Matcher m=java.util.regex.Pattern.compile("<a:t>(.*?)</a:t>").matcher(xml);
   while(m.find())text.append(m.group(1).replace("&amp;","&").replace("&lt;","<").replace("&gt;",">")).append("\n");
   Page page=new Page();Obj o=new Obj(Obj.TEXT);o.text=text.toString().trim();o.x=40;o.y=40;o.w=900;o.h=600;o.textSize=40;page.objs.add(o);board.lesson.pages.add(page);}
  zip.close();board.lesson.current=start;board.resetView();updateLabels();scheduleSave();
  toast(slides.size()+" slides imported as editable text (PPTX layout/images not preserved — use PDF slides for exact layout)");
 }
 int slideNum(String s){try{return Integer.parseInt(s.replaceAll("\\D+",""));}catch(Exception e){return 0;}}
 void toolsDialog(){
  String[] acts={"Mathematics toolbox","Physics toolbox","Chemistry toolbox","Periodic table (118 elements)","Graphing calculator (multi-graph)","Scientific calculator","Formula library (searchable)","Question bank (search & filters)","Chemical equation balancer","Chemistry calculation assistant","Lesson Pack generator","Homework & parent report","Quick quiz timer","Unit converter & significant figures","Exam Focus Mode","Timer / countdown","Split screen","Voice notes","Symbols & Greek letters","Selected object / multi-select","Templates","PDF studio","Deco 640 setup wizard","Class tools — worked example, trap card, picker, exit ticket","Help & guides"};
  new AlertDialog.Builder(this).setTitle("Teaching Tools").setItems(acts,(d,w)->{
   switch(w){case 0:mathsDialog();break;case 1:physicsDialog();break;case 2:chemistryDialog();break;case 3:periodicDialog();break;
    case 4:graphDialog();break;case 5:calculatorDialog();break;case 6:formulaDialog();break;case 7:questionDialog();break;
    case 8:balancerDialog();break;case 9:chemCalcDialog();break;case 10:lessonPackDialog();break;case 11:homeworkReportDialog();break;case 12:quickQuizDialog();break;case 13:unitToolsDialog();break;case 14:setFocusMode(true);break;case 15:timerDialog();break;case 16:splitDialog();break;
    case 17:voiceDialog();break;case 18:symbolsDialog();break;case 19:selectedDialog();break;case 20:templatesDialog();break;
    case 21:pdfStudioDialog();break;case 22:decoWizard();break;case 23:classToolsDialog();break;default:helpDialog();}
  }).show();
 }

 EditText field(String hint,String value){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setSingleLine(false);e.setMinHeight(dp(48));return e;}
 LinearLayout form(EditText... fields){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(18),dp(6),dp(18),dp(6));for(EditText e:fields)l.addView(e);return l;}
 void lessonPackDialog(){
  EditText topic=field("Topic (e.g. Quadratic equations)",board.lesson.title.equals("Untitled lesson")?"":board.lesson.title);
  EditText subject=field("Subject",board.lesson.subject);EditText level=field("Class / exam (e.g. IGCSE, WAEC, JAMB, A-Level)","IGCSE / GCSE");EditText mins=field("Lesson minutes","60");mins.setInputType(InputType.TYPE_CLASS_NUMBER);
  new AlertDialog.Builder(this).setTitle("Lesson Pack generator").setMessage("Creates 5 ready pages: objectives, starter, teach, guided practice and exit check. Your current pages are kept.").setView(form(topic,subject,level,mins))
   .setPositiveButton("Create 5 pages",(d,w)->{int m=60;try{m=Integer.parseInt(mins.getText().toString().trim());}catch(Exception ignored){}
    String[] pages=StudioTools.lessonPackPages(subject.getText().toString(),topic.getText().toString(),level.getText().toString(),m);
    board.pushUndo();int start=board.lesson.pages.size();
    String[] names={"Objectives","Starter","Teach","Guided practice","Exit check"};
    for(int i=0;i<pages.length;i++){Page pg=new Page();pg.name=names[i];pg.bg=i==0?"white":(i==2?"graph":"ruled");board.lesson.pages.add(pg);board.lesson.current=start+i;Obj o=new Obj(Obj.TEXT);o.text=pages[i];o.color=Color.rgb(13,27,48);o.textSize=38;o.x=40;o.y=40;o.w=980;o.h=620;pg.objs.add(o);}
    board.lesson.title=StudioTools.clean(topic.getText().toString(),board.lesson.title);board.lesson.subject=StudioTools.clean(subject.getText().toString(),board.lesson.subject);board.lesson.current=start;board.resetView();updateLabels();scheduleSave();showHome(false);toast("Lesson Pack ready — 5 pages added");})
   .setNegativeButton("Cancel",null).show();
 }
 void homeworkReportDialog(){
  EditText student=field("Student name",board.lesson.student);EditText subject=field("Subject",board.lesson.subject);EditText topic=field("Topic taught",board.lesson.title);
  EditText strengths=field("What went well","");EditText improve=field("Next step / area to improve","");EditText homework=field("Homework","");EditText due=field("Due (e.g. Friday, before next lesson)","before our next lesson");
  new AlertDialog.Builder(this).setTitle("Homework & parent report").setView(form(student,subject,topic,strengths,improve,homework,due))
   .setPositiveButton("Create report",(d,w)->{String report=StudioTools.homeworkReport(student.getText().toString(),subject.getText().toString(),topic.getText().toString(),strengths.getText().toString(),improve.getText().toString(),homework.getText().toString(),due.getText().toString());
    new AlertDialog.Builder(this).setTitle("Ready to send").setMessage(report)
     .setPositiveButton("WhatsApp",(dd,ww)->shareText(report,"com.whatsapp"))
     .setNeutralButton("Copy",(dd,ww)->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("Parent report",report));toast("Report copied");})
     .setNegativeButton("Share",(dd,ww)->shareText(report,null)).show();})
   .setNegativeButton("Cancel",null).show();
 }
 void shareText(String text,String pkg){try{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,text);if(pkg!=null)i.setPackage(pkg);startActivity(Intent.createChooser(i,"Send report"));}catch(Exception e){try{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,text);startActivity(Intent.createChooser(i,"Send report"));}catch(Exception ex){toast("No app available to share");}}}
 void insertTeachingCard(String text){board.insertText(text,38);setTool("select");showHome(false);toast("Inserted — drag to position, write over it with Pen");}
 void answerCover(){Obj o=new Obj(Obj.SHAPE);o.shape="rect";o.color=Color.rgb(13,27,48);o.width=6;o.alpha=1;o.w=720;o.h=300;o.x=board.wx(board.getWidth()/2f)-360;o.y=board.wy(board.getHeight()/2f)-150;o.caption="Answer cover — select and drag away to reveal";board.addObj(o);board.insertText("ANSWER HIDDEN\nThink first. Reveal after trying.",42);setTool("select");showHome(false);toast("Answer cover added — drag it away to reveal");}
 void classToolsDialog(){
  String[] acts={"Worked example scaffold","Misconception / exam trap card","Random student picker — fair, no repeats","Exit ticket","Answer cover — hide then reveal","Lesson summary for parent / WhatsApp","Lesson checklist","Mark-scheme feedback card","Support + challenge card","Key words / vocabulary card","Score calculator & next step","Quick quiz timer","Exam Focus Mode","Step-by-step reveal — hide page, reveal one object at a time"};
  new AlertDialog.Builder(this).setTitle("Class tools").setItems(acts,(d,w)->{switch(w){
   case 0:insertTeachingCard(StudioTools.workedExample(board.lesson.subject,board.lesson.title));break;
   case 1:insertTeachingCard(StudioTools.misconceptionCard(board.lesson.subject,board.lesson.title));break;
   case 2:studentPickerDialog();break;
   case 3:insertTeachingCard(StudioTools.exitTicket(board.lesson.subject,board.lesson.title));break;
   case 4:answerCover();break;
   case 5:lessonSummaryDialog();break;
   case 6:insertTeachingCard(StudioTools.lessonChecklist(board.lesson.subject,board.lesson.title));break;
   case 7:insertTeachingCard(StudioTools.markSchemeFeedback(board.lesson.subject,board.lesson.title));break;
   case 8:insertTeachingCard(StudioTools.supportChallenge(board.lesson.subject,board.lesson.title));break;
   case 9:insertTeachingCard(StudioTools.vocabularyCard(board.lesson.subject,board.lesson.title));break;
   case 10:scoreDialog();break;
   case 11:quickQuizDialog();break;
   case 13:revealNext();showHome(false);break;
   default:setFocusMode(true);}}).show();
 }
 void scoreDialog(){
  EditText score=field("Score obtained (e.g. 17)","");score.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  EditText total=field("Total marks (e.g. 25)","");total.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  new AlertDialog.Builder(this).setTitle("Score calculator").setView(form(score,total))
   .setPositiveButton("Calculate & insert",(d,w)->{try{double sc=Double.parseDouble(score.getText().toString().trim()),to=Double.parseDouble(total.getText().toString().trim());insertTeachingCard(StudioTools.scoreFeedback(sc,to));}catch(Exception e){toast("Enter score and total, total above zero");}})
   .setNegativeButton("Cancel",null).show();
 }
 void studentPickerDialog(){
  EditText names=field("Student names, one per line or separated by commas",prefs().getString("pickerNames",""));names.setMinLines(5);
  new AlertDialog.Builder(this).setTitle("Random student picker").setMessage("Fair picker: nobody repeats until everyone has had a turn.").setView(form(names))
   .setPositiveButton("Pick student",(d,w)->{String raw=names.getText().toString();prefs().edit().putString("pickerNames",raw).apply();
    String[] list=StudioTools.parseNames(raw);if(list.length==0){toast("Add at least one student name");return;}
    java.util.HashSet<String> used=new java.util.HashSet<>(Arrays.asList(prefs().getString("pickerUsed","").split("\n")));
    if(used.size()>=list.length)used.clear();
    String picked=StudioTools.pickName(list,used,new Random());used.add(picked);
    prefs().edit().putString("pickerUsed",TextUtils.join("\n",used)).apply();
    board.insertText("Your turn:\n"+picked,64);setTool("select");showHome(false);toast("Picked: "+picked+" ("+used.size()+"/"+list.length+")");})
   .setNeutralButton("Reset turns",(d,w)->{prefs().edit().remove("pickerUsed").apply();toast("Picker reset");})
   .setNegativeButton("Cancel",null).show();
 }
 void lessonSummaryDialog(){
  EditText student=field("Student name",board.lesson.student);EditText subject=field("Subject",board.lesson.subject);EditText topic=field("Topic taught",board.lesson.title);
  EditText points=field("Key points learned","");EditText homework=field("Homework","");
  new AlertDialog.Builder(this).setTitle("Lesson summary").setView(form(student,subject,topic,points,homework))
   .setPositiveButton("Create summary",(d,w)->{String text=StudioTools.lessonSummary(student.getText().toString(),subject.getText().toString(),topic.getText().toString(),points.getText().toString(),homework.getText().toString());
    new AlertDialog.Builder(this).setTitle("Ready to send").setMessage(text)
     .setPositiveButton("WhatsApp",(dd,ww)->shareText(text,"com.whatsapp"))
     .setNeutralButton("Copy",(dd,ww)->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("Lesson summary",text));toast("Summary copied");})
     .setNegativeButton("Share",(dd,ww)->shareText(text,null)).show();})
   .setNegativeButton("Cancel",null).show();
 }
 void quickQuizDialog(){
  String[] acts={"5 questions • 1 minute each","10 questions • 1 minute each","10 questions • 2 minutes each","20 questions • 2 minutes each","Custom questions and seconds…"};
  new AlertDialog.Builder(this).setTitle("Quick quiz timer").setItems(acts,(d,w)->{
   if(w<4){int[] q={5,10,10,20};int[] sec={60,60,120,120};startCountdown(StudioTools.quizSeconds(q[w],sec[w])*1000L);timerName="Quick quiz • "+q[w]+" questions";toast(timerName+" — "+StudioTools.formatClock(StudioTools.quizSeconds(q[w],sec[w])));}
   else{EditText qs=field("Number of questions","10");qs.setInputType(InputType.TYPE_CLASS_NUMBER);EditText ss=field("Seconds per question","90");ss.setInputType(InputType.TYPE_CLASS_NUMBER);
    new AlertDialog.Builder(this).setTitle("Custom quick quiz").setView(form(qs,ss)).setPositiveButton("Start",(dd,ww)->{try{int q=Integer.parseInt(qs.getText().toString().trim()),sec=Integer.parseInt(ss.getText().toString().trim());startCountdown(StudioTools.quizSeconds(q,sec)*1000L);timerName="Quick quiz • "+q+" questions";}catch(Exception e){toast("Enter whole numbers");}}).setNegativeButton("Cancel",null).show();}
  }).show();
 }
 void unitToolsDialog(){
  EditText value=field("Value","36");value.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL|InputType.TYPE_NUMBER_FLAG_SIGNED);
  EditText from=field("From unit: mm cm m km | mg g kg t | ms s min h | ml l m3 | km/h m/s | c k","km/h");
  EditText to=field("To unit","m/s");EditText figs=field("Significant figures","3");figs.setInputType(InputType.TYPE_CLASS_NUMBER);
  new AlertDialog.Builder(this).setTitle("Unit converter & number tools").setView(form(value,from,to,figs))
   .setPositiveButton("Calculate",(d,w)->{try{double v=Double.parseDouble(value.getText().toString().trim());int f=Integer.parseInt(figs.getText().toString().trim());double out=StudioTools.convert(v,from.getText().toString(),to.getText().toString());
    String result=value.getText().toString().trim()+" "+from.getText().toString().trim()+" = "+StudioTools.significantFigures(out,6)+" "+to.getText().toString().trim()+"\n\n"+v+" to "+f+" s.f. = "+StudioTools.significantFigures(v,f)+"\nStandard form: "+StudioTools.standardForm(v);
    new AlertDialog.Builder(this).setTitle("Result").setMessage(result).setPositiveButton("Insert on board",(dd,ww)->{board.insertText(result,40);setTool("select");showHome(false);}).setNegativeButton("Close",null).show();
   }catch(Exception e){toast("Check value and units — use units from the same family");}})
   .setNegativeButton("Cancel",null).show();
 }
 
 // ---- Teaching Focus (Do Not Disturb) v4.3 ----
 // No Focus chip or button overlays the board or clean recording.
 // Permission lives only in Menu (top bar), Settings and Recording Studio.
 // While teaching/recording: DND total silence (or priority-only with
 // emergency bypass), immersive fullscreen, screen kept awake. Previous
 // DND mode is restored afterwards. One-time permission in Android
 // settings (Do Not Disturb access) is required by Android itself.
 NotificationManager notifMgr(){return (NotificationManager)getSystemService(NOTIFICATION_SERVICE);}
 boolean focusPermissionGranted(){try{NotificationManager nm=notifMgr();return nm!=null&&nm.isNotificationPolicyAccessGranted();}catch(Exception e){return false;}}
 void recoverStaleFocus(){
  // If the app was killed mid-lesson, DND may still be on from us.
  // Restore the previous mode on next launch (unless still recording).
  try{
   if(!prefs().getBoolean("teachFocusActive",false))return;
   if(RecordingService.recording||BoardRecorder.recording)return;
   int prev=prefs().getInt("teachFocusPrev",FocusModeLogic.FILTER_ALL);
   int applied=prefs().getInt("teachFocusApplied",FocusModeLogic.FILTER_UNKNOWN);
   NotificationManager nm=notifMgr();
   if(nm!=null&&focusPermissionGranted()&&FocusModeLogic.shouldRestore(nm.getCurrentInterruptionFilter(),applied))
    nm.setInterruptionFilter(prev==FocusModeLogic.FILTER_UNKNOWN?FocusModeLogic.FILTER_ALL:prev);
   prefs().edit().putBoolean("teachFocusActive",false).apply();
  }catch(Exception ignored){}
 }
 void startTeachingFocus(){
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  if(!teachFocusEnabled||teachFocusActive){refreshFocusUi();applyImmersive();return;}
  if(!focusPermissionGranted()){refreshFocusUi();applyImmersive();return;}
  try{
   NotificationManager nm=notifMgr();if(nm==null)return;
   focusPrevFilter=nm.getCurrentInterruptionFilter();
   focusAppliedFilter=FocusModeLogic.targetFilter(teachFocusEmergency);
   nm.setInterruptionFilter(focusAppliedFilter);
   teachFocusActive=true;
   prefs().edit().putBoolean("teachFocusActive",true).putInt("teachFocusPrev",focusPrevFilter).putInt("teachFocusApplied",focusAppliedFilter).apply();
  }catch(Exception e){teachFocusActive=false;}
  refreshFocusUi();applyImmersive();
 }
 void maybeStopTeachingFocus(){
  if(cleanRec||live||studentView||focusMode)return;
  stopTeachingFocus(false);
 }
 void stopTeachingFocus(boolean force){
  if(!teachFocusActive){refreshFocusUi();return;}
  try{
   NotificationManager nm=notifMgr();
   if(nm!=null&&focusPermissionGranted()&&FocusModeLogic.shouldRestore(nm.getCurrentInterruptionFilter(),focusAppliedFilter))
    nm.setInterruptionFilter(focusPrevFilter==FocusModeLogic.FILTER_UNKNOWN?FocusModeLogic.FILTER_ALL:focusPrevFilter);
  }catch(Exception ignored){}
  teachFocusActive=false;focusAppliedFilter=FocusModeLogic.FILTER_UNKNOWN;
  prefs().edit().putBoolean("teachFocusActive",false).apply();
  refreshFocusUi();applyImmersive();
 }
 void refreshFocusUi(){
  String st=FocusModeLogic.statusLabel(teachFocusEnabled,teachFocusActive,focusPermissionGranted(),teachFocusEmergency);
  if(focusBtn!=null)focusBtn.setText(teachFocusActive?"Focus DND: ACTIVE":teachFocusEnabled?(focusPermissionGranted()?"Focus DND: ON":"Focus DND: allow"):"Focus DND: OFF");
 }
 boolean openDndAccessSettings(){
  // Correct Android intent for the Do Not Disturb access list
  // (Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS). Verify a
  // handler exists before starting it; some phones hide the list, so
  // fall back to this app's system settings page with exact directions
  // instead of silently doing nothing when tapped.
  Intent i=new Intent(FocusModeLogic.DND_ACCESS_SETTINGS_ACTION);
  try{
   if(i.resolveActivity(getPackageManager())!=null){startActivity(i);return true;}
  }catch(Exception ignored){}
  try{
   Intent app=new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()));
   if(app.resolveActivity(getPackageManager())!=null){
    toast("In Settings open Notifications → Do Not Disturb access → turn ON Teaching Studio");
    startActivity(app);return true;
   }
  }catch(Exception ignored){}
  toast("Open Settings → Notifications → Do Not Disturb access → turn ON Teaching Studio");
  return false;
 }
 void teachFocusPermissionDialog(Runnable after){
  new AlertDialog.Builder(this).setTitle("Teaching Focus — one-time permission")
   .setMessage("So no call, notification or popup obstructs your board while you teach or record, Teaching Studio needs Android's Do Not Disturb access. This is granted once.\n\nTap Allow in Settings. Android will open the Do Not Disturb access list: turn ON Teaching Studio, then come back. After that, Focus turns on automatically when you record or teach, and your previous mode is restored when you finish. You will not set anything each time.\n\nThis permission is only in Menu, Settings and Recording Studio — nothing for Focus will overlay your board.")
   .setPositiveButton("Allow in Settings",(d,w)->openDndAccessSettings())
   .setNeutralButton(after!=null?"Continue without Focus":"Not now",(d,w)->{if(after!=null)after.run();})
   .setNegativeButton("Cancel",null).show();
 }
 boolean callScreeningRoleHeld(){
  try{
   if(Build.VERSION.SDK_INT<29)return false;
   android.app.role.RoleManager rm=(android.app.role.RoleManager)getSystemService(android.app.role.RoleManager.class);
   return rm!=null&&rm.isRoleHeld(android.app.role.RoleManager.ROLE_CALL_SCREENING);
  }catch(Exception e){return false;}
 }
 void teachFocusDialog(){
  boolean perm=focusPermissionGranted();
  String state=FocusModeLogic.statusLabel(teachFocusEnabled,teachFocusActive,perm,teachFocusEmergency);
  String msg=state+"\n\nWhen ON, starting Clean Recording, Live, Student view, Laptop mode or Exam Focus automatically turns on Do Not Disturb "
   +(teachFocusEmergency?"priority-only (your starred/repeat callers can still reach you)":"total silence (no calls, notifications or popups)")
   +", immersive fullscreen, and keeps the screen awake. When you finish, your previous Do Not Disturb mode is restored.\n\n"
   +(perm?"Permission: granted.":"Permission: NOT granted yet — tap Allow permission below (once).")
   +"\n\nHonest limit: Android controls calls. Total silence is the strongest DND setting; the optional extra call blocking below can also silently reject screened calls, but Android may not screen saved contacts or emergency calls, and no app can guarantee blocking every carrier call without being your phone app.";
  String[] acts={
   teachFocusEnabled?"Turn Teaching Focus OFF":"Turn Teaching Focus ON",
   perm?"Permission granted ✓":"Allow permission (once) — open settings",
   teachFocusEmergency?"Emergency bypass: ON — tap to turn OFF (total silence)":"Emergency bypass: OFF — tap to allow starred/repeat callers",
   callScreeningRoleHeld()?"Extra call blocking: ACTIVE ✓":"Extra call blocking (optional) — set as Caller ID & spam app",
   teachFocusActive?"End Focus now (restore previous mode)":"Start Focus now (test)"};
  new AlertDialog.Builder(this).setTitle("Teaching Focus (Do Not Disturb)").setMessage(msg).setItems(acts,(d,w)->{
   if(w==0){teachFocusEnabled=!teachFocusEnabled;prefs().edit().putBoolean("teachFocusEnabled",teachFocusEnabled).apply();
     if(!teachFocusEnabled)stopTeachingFocus(true);
     else if(cleanRec||live||studentView||focusMode)startTeachingFocus();
     refreshFocusUi();toast(teachFocusEnabled?"Teaching Focus ON":"Teaching Focus OFF");}
   else if(w==1){if(!perm)openDndAccessSettings();else toast("Permission already granted");}
   else if(w==2){teachFocusEmergency=!teachFocusEmergency;prefs().edit().putBoolean("teachFocusEmergency",teachFocusEmergency).apply();
     if(teachFocusActive){stopTeachingFocus(true);startTeachingFocus();}
     refreshFocusUi();toast(teachFocusEmergency?"Emergency bypass ON — starred/repeat callers can reach you":"Emergency bypass OFF — total silence while teaching");}
   else if(w==3){
     if(callScreeningRoleHeld())toast("Extra call blocking already active");
     else if(Build.VERSION.SDK_INT>=29){
       try{android.app.role.RoleManager rm=(android.app.role.RoleManager)getSystemService(android.app.role.RoleManager.class);
        if(rm!=null&&rm.isRoleAvailable(android.app.role.RoleManager.ROLE_CALL_SCREENING))
         startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_CALL_SCREENING),REQ_CALL_SCREENING);
        else toast("Call screening role not available on this phone");
       }catch(Exception e){toast("Open Settings → Apps → Default apps → Caller ID & spam app → Teaching Studio");}
     }else toast("Needs Android 10 or newer");
   }
   else{if(teachFocusActive){stopTeachingFocus(true);toast("Focus ended — previous mode restored");}
     else if(!teachFocusEnabled)toast("Turn Teaching Focus ON first");
     else if(!perm)openDndAccessSettings();
     else{startTeachingFocus();toast("Focus ACTIVE — total silence. End it from Focus DND");}}
  }).setNegativeButton("Close",null).show();
 }
 void setFocusMode(boolean on){
  if(on&&studentView)setStudentView(false);
  focusMode=on;showHome(false);
  if(on)startTeachingFocus();else maybeStopTeachingFocus();
  if(on){topScroll.setVisibility(View.GONE);titleRow.setVisibility(View.GONE);statusView.setVisibility(View.GONE);toolScroll.setVisibility(View.GONE);}else applyChrome();focusExitBtn.setVisibility(on?View.VISIBLE:View.GONE);
  if(on)toast("Exam Focus Mode — Pen, Eraser, Colour, Undo, Redo and More stay visible");
 }
 void insertSymbol(String s){board.insertText(s,52);setTool("select");}
 void diagramMenu(String title,String[][] items){
  String[] names=new String[items.length];for(int i=0;i<items.length;i++)names[i]=items[i][0];
  new AlertDialog.Builder(this).setTitle(title).setItems(names,(d,w)->{
   String kind=items[w][1];
   if(kind.startsWith("shape:")){String[] a=kind.split(":");insertShape(a[1],Float.parseFloat(a[2]),Float.parseFloat(a[3]));}
   else if(kind.startsWith("graph:"))board.insertGraph(kind.substring(6));
   else if(kind.startsWith("text:")){board.insertText(kind.substring(5),44);setTool("select");}
   else insertSymbol(kind);
   showHome(false);
  }).show();
 }
 void mathsDialog(){
  diagramMenu("Mathematics",new String[][]{
   {"Coordinate axes","shape:axes:640:480"},{"Number line","shape:numberline:760:180"},{"Venn diagram","shape:venn:560:380"},
   {"Triangle","shape:triangle:480:420"},{"Right-angled triangle","shape:righttriangle:480:420"},{"Circle","shape:circle:420:420"},
   {"Parallelogram","shape:parallelogram:520:340"},{"Pentagon","shape:pentagon:420:420"},{"Hexagon","shape:hexagon:420:420"},
   {"Cube (3D)","shape:cube:440:440"},{"Cylinder","shape:cylinder:360:480"},{"Cone","shape:cone:420:480"},{"Sphere","shape:sphere:420:420"},
   {"Angle","shape:angle:460:360"},{"Bearing diagram","shape:bearing:480:480"},{"Vector arrow","shape:arrow:460:160"},
   {"Histogram","shape:histogram:640:480"},{"Bar chart","shape:barchart:640:480"},{"Pie chart","shape:piechart:480:480"},
   {"Box plot","shape:boxplot:720:320"},{"Probability tree","shape:probtree:680:480"},{"Cumulative frequency curve","shape:cumfreq:640:480"},
   {"Frequency polygon","shape:freqpoly:640:480"},{"Transformation (translation)","shape:transformation:640:480"},
   {"Ruler","shape:ruler:760:160"},{"Protractor","shape:protractor:640:340"},
   {"Fraction template","text:  numerator\n─────────\n denominator"},
   {"Quadratic: ax² + bx + c = 0","text:ax² + bx + c = 0"},
   {"Matrix template","text:⎡ a  b ⎤\n⎣ c  d ⎦"},
   {"Vectors: a = xi + yj","text:a⃗ = xi⃗ + yj⃗"},
   {"Graph y = x²","graph:x^2"},{"Graph y = sin(x)","graph:sin(x)"}});
 }
 void physicsDialog(){
  diagramMenu("Physics",new String[][]{
   {"Force / vector arrow","shape:arrow:460:160"},{"Free-body diagram","text:      ↑ N\n← F   ■   → F\n      ↓ mg"},
   {"Inclined plane","shape:inclined:640:420"},{"Projectile motion","shape:projectile:720:440"},
   {"Cell","shape:cell:460:240"},{"Battery","shape:battery:460:240"},{"Resistor","shape:resistor:540:240"},
   {"Variable resistor","shape:varresistor:540:260"},{"Diode","shape:diode:460:260"},{"LED","shape:led:460:300"},
   {"Bulb","shape:bulb:320:400"},{"Switch","shape:switch:480:240"},{"Ammeter","shape:ammeter:320:320"},
   {"Voltmeter","shape:voltmeter:320:320"},{"Capacitor","shape:capacitor:480:280"},{"Fuse","shape:fuse:480:240"},
   {"Motor","shape:motor:340:340"},{"Generator","shape:generator:340:340"},{"Transformer","shape:transformer:520:420"},
   {"Ground symbol","shape:ground:320:320"},{"Convex lens","shape:lens:280:540"},{"Concave lens","shape:concavelens:280:540"},
   {"Plane mirror","shape:mirror:300:520"},{"Reflection diagram","shape:reflection:640:480"},{"Refraction diagram","shape:refraction:640:520"},
   {"Transverse wave","shape:wave:720:360"},{"Longitudinal wave","shape:longwave:720:360"},
   {"Spring","shape:spring:580:220"},{"Pulley","shape:pulley:380:480"},{"Thermometer","shape:thermometer:220:540"},
   {"Magnet N–S","shape:magnet:540:240"},{"Heating curve","shape:heating:640:480"},{"Energy levels","shape:energylevels:560:520"},
   {"Atom diagram","shape:atom:480:480"},
   {"Motion equations","text:v = u + at\ns = ut + ½at²\nv² = u² + 2as"},
   {"Ohm's law","text:V = IR"},{"Units","text:m/s, m/s², N, J, W, Pa, Ω"}});
 }
 void chemistryDialog(){
  diagramMenu("Chemistry",new String[][]{
   {"Benzene ring","shape:benzene:380:380"},{"Beaker","shape:beaker:400:460"},{"Conical flask","shape:flask:440:500"},
   {"Test tube","shape:testtube:240:540"},{"Burette","shape:burette:260:620"},{"Pipette","shape:pipette:260:620"},
   {"Measuring cylinder","shape:cylmeasure:320:560"},{"Volumetric flask","shape:volflask:420:560"},
   {"Funnel","shape:funnel:460:460"},{"Separating funnel","shape:sepfunnel:360:560"},{"Evaporating dish","shape:evapdish:520:360"},
   {"Crucible + lid","shape:crucible:400:460"},{"Condenser","shape:condenser:680:420"},{"Distillation setup","shape:distillation:760:520"},
   {"Filtration setup","shape:filtration:560:620"},{"Titration setup","shape:titrationsetup:520:640"},
   {"Gas collection","shape:gascollect:680:520"},{"Electrolysis cell","shape:electrolysis:640:520"},
   {"Chromatography","shape:chromatography:420:620"},{"Atom diagram","shape:atom:480:480"},
   {"Periodic table (118)","text:Open Tools → Periodic table"},
   {"Equation balancer","text:Open Tools → Chemical equation balancer"},
   {"pH scale","text:pH  0 ─────── 7 ─────── 14\n    acid   neutral   alkali"},
   {"Energy profile","text:Energy\n  │      ╱‾‾╲\n  │  ___╱    ╲___\n  └────────────── Reaction progress"},
   {"Electrochemical cell","text:Zn │ Zn²⁺ ║ Cu²⁺ │ Cu\n anode      cathode"},
   {"Electron configuration","text:1s² 2s² 2p⁶ 3s² 3p⁶"},
   {"Common ions","text:NH₄⁺   SO₄²⁻   CO₃²⁻   NO₃⁻   OH⁻   Fe²⁺   Fe³⁺"}});
 }
 void insertShape(String shape,float w,float h){Obj o=new Obj(Obj.SHAPE);o.shape=shape;o.color=board.color;o.width=Math.max(3,board.strokeWidth);o.x=board.wx(board.getWidth()/2f)-w/2;o.y=board.wy(board.getHeight()/2f)-h/2;o.w=w;o.h=h;board.addObj(o);setTool("select");}
 void periodicDialog(){
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(10),dp(6),dp(10),dp(6));
  EditText search=new EditText(this);search.setHint("Search name, symbol, number or category (e.g. iron, Fe, 26, halogen)");search.setContentDescription("Search elements");layout.addView(search);
  ListView list=new ListView(this);layout.addView(list,new LinearLayout.LayoutParams(-1,dp(420)));
  ArrayList<String[]> rows=new ArrayList<>();
  ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>());
  list.setAdapter(adapter);
  Runnable refresh=()->{rows.clear();adapter.clear();String q=search.getText().toString().toLowerCase(Locale.US).trim();
   for(String e:Data.ELEMENTS){String[] p=e.split("\\|");
    if(q.isEmpty()||e.toLowerCase(Locale.US).contains(q)){rows.add(p);
     adapter.add(p[0]+"  "+p[1]+" — "+p[2]+"   ("+p[7]+", Ar "+p[3]+")");}}
   adapter.notifyDataSetChanged();};
  refresh.run();
  search.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){refresh.run();}
   public void afterTextChanged(android.text.Editable s){}});
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Periodic table — all 118 elements").setView(layout).setNegativeButton("Close",null).create();
  list.setOnItemClickListener((parent,view,pos,id)->{String[] p=rows.get(pos);
   String info=p[1]+" — "+p[2]+"\nAtomic number: "+p[0]+"\nRelative atomic mass: "+p[3]+"\nGroup: "+p[4]+"   Period: "+p[5]+"   Block: "+p[6]
    +"\nCategory: "+p[7]+"\nElectron configuration: "+p[8]+"\nCommon oxidation states: "+p[9];
   new AlertDialog.Builder(this).setTitle(p[1]+" — "+p[2]).setMessage(info)
    .setPositiveButton("Insert on board",(d,w)->{board.insertText(info,40);setTool("select");showHome(false);dlg.dismiss();})
    .setNeutralButton("Insert symbol only",(d,w)->{board.insertText(p[1]+" ("+p[0]+")",56);setTool("select");showHome(false);dlg.dismiss();})
    .setNegativeButton("Back",null).show();});
  dlg.show();
 }
 void graphDialog(){
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(10),dp(6),dp(10),dp(6));
  EditText e=new EditText(this);e.setText("x^2");e.setHint("One or more, separated by ;  e.g. x^2; 2x+1; sin(x)");e.setContentDescription("Graph expressions");form.addView(e);
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
  EditText lo=new EditText(this);lo.setText("-6");lo.setHint("x from");lo.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  EditText hi=new EditText(this);hi.setText("6");hi.setHint("x to");hi.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  row.addView(lo,new LinearLayout.LayoutParams(0,-2,1));row.addView(hi,new LinearLayout.LayoutParams(0,-2,1));form.addView(row);
  TextView help=new TextView(this);help.setText("Functions: sin cos tan sqrt log ln abs exp, powers with ^. Roots are marked on the graph. Multiple graphs get different colours.");form.addView(help);
  new AlertDialog.Builder(this).setTitle("Graphing calculator (offline)").setView(form)
   .setPositiveButton("Plot on board",(d,w)->{String expr=e.getText().toString().trim();if(expr.isEmpty())return;
     board.insertGraph(expr);if(board.selected!=null)board.selected.extra=lo.getText().toString().trim()+","+hi.getText().toString().trim();board.invalidate();showHome(false);})
   .setNeutralButton("Analyse",(d,w)->graphAnalyse(e.getText().toString(),parseNum(lo,-6),parseNum(hi,6)))
   .setNegativeButton("Cancel",null).show();
 }
 double parseNum(EditText e,double def){try{return Double.parseDouble(e.getText().toString().trim());}catch(Exception ex){return def;}}
 void graphAnalyse(String exprText,double lo,double hi){
  String[] exprs=exprText.split(";");for(int i=0;i<exprs.length;i++)exprs[i]=exprs[i].trim();
  String report=Analysis.graphReport(exprs,lo,hi);
  new AlertDialog.Builder(this).setTitle("Graph analysis").setMessage(report)
   .setPositiveButton("Insert report",(d,w)->{board.insertText(report,34);setTool("select");showHome(false);})
   .setNeutralButton("Table of values",(d,w)->{StringBuilder t=new StringBuilder();
     for(String ex:exprs)t.append(Analysis.table(ex,Math.max(lo,-5),Math.min(hi,5),1)).append("\n\n");
     board.insertText(t.toString().trim(),34);setTool("select");showHome(false);})
   .setNegativeButton("Close",null).show();
 }
 void calculatorDialog(){
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(10),dp(6),dp(10),dp(6));
  EditText e=new EditText(this);e.setHint("e.g. sqrt(144)+3^2, sind(30), 5!, 17%5, 2^10");e.setContentDescription("Calculator expression");form.addView(e);
  TextView mode=new TextView(this);mode.setText("Angle mode: "+(Expr.degMode?"DEGREES (sin/cos/tan take degrees)":"RADIANS")+" — sind/cosd/tand always use degrees. Constants: pi, e, phi.");form.addView(mode);
  new AlertDialog.Builder(this).setTitle("Scientific calculator").setView(form)
   .setPositiveButton("Calculate",(d,w)->{String expr=e.getText().toString().trim();if(expr.isEmpty())return;
     double v=Expr.eval(expr,0);String r=Expr.fmt(v);toast("= "+r);
     board.insertText(expr+" = "+r,44);addCalcHistory(expr+" = "+r);showHome(false);})
   .setNeutralButton(Expr.degMode?"Use radians":"Use degrees",(d,w)->{Expr.degMode=!Expr.degMode;prefs().edit().putBoolean("degMode",Expr.degMode).apply();toast(Expr.degMode?"Degrees mode":"Radians mode");calculatorDialog();})
   .setNegativeButton("History",(d,w)->calcHistoryDialog()).show();
 }
 void addCalcHistory(String entry){
  String hist=prefs().getString("calcHistory","");String[] lines=hist.isEmpty()?new String[0]:hist.split("\n");
  StringBuilder b=new StringBuilder(entry);
  for(int i=0;i<Math.min(lines.length,29);i++)b.append("\n").append(lines[i]);
  prefs().edit().putString("calcHistory",b.toString()).apply();
 }
 void calcHistoryDialog(){
  String hist=prefs().getString("calcHistory","");
  if(hist.isEmpty()){toast("No calculations yet");return;}
  String[] items=hist.split("\n");
  new AlertDialog.Builder(this).setTitle("Calculator history — tap to insert").setItems(items,(d,w)->{board.insertText(items[w],44);setTool("select");showHome(false);})
   .setNegativeButton("Clear history",(d,w)->prefs().edit().remove("calcHistory").apply()).show();
 }
 void symbolsDialog(){
  String[] s={"α β γ δ θ λ μ π σ φ ω","Δ Σ ∫ √ ∞ ≈ ≠ ≤ ≥ ±","→ ⇌ ↑ ↓ ↔ ⇒ ∴ ∵","× ÷ · ⁻¹ ² ³ ½ ¼","°C  Ω  µ  Å"};
  new AlertDialog.Builder(this).setTitle("Symbols").setItems(s,(d,w)->insertSymbol(s[w])).show();
 }
 void selectedDialog(){
  if(board.selection.size()>1){multiSelectDialog();return;}
  if(board.selected==null){toast("Tap an object with Select, or draw a Lasso around objects");setTool("select");return;}
  Obj o=board.selected;
  ArrayList<String> acts=new ArrayList<>(Arrays.asList("Duplicate","Make bigger","Make smaller","Rotate 15°","Rotate −15°","Bring forward","Send backward","Bring to front","Send to back",o.locked?"Unlock":"Lock","Delete"));
  if(o.type==Obj.IMAGE){acts.add("Flip horizontally");acts.add("Flip vertically");acts.add(o.border?"Remove border":"Add border");acts.add("Caption…");acts.add("Crop…");}
  if(o.type==Obj.TEXT)acts.add("Edit text…");
  if(o.type==Obj.GRAPH){acts.add("Edit graph…");acts.add("Analyse graph (roots/intersections)");acts.add("Tangent at x = …");}
  if(o.type==Obj.SHAPE)acts.add("Label…");
  String[] arr=acts.toArray(new String[0]);
  new AlertDialog.Builder(this).setTitle("Selected object").setItems(arr,(d,w)->{
   String a=arr[w];
   if(a.equals("Caption…")||a.equals("Label…")){EditText e=new EditText(this);e.setText(o.caption);e.setHint("Caption under the image");
    new AlertDialog.Builder(this).setTitle("Caption").setView(e).setPositiveButton("Save",(dd,ww)->{board.pushUndo();o.caption=e.getText().toString();board.invalidate();scheduleSave();}).setNegativeButton("Cancel",null).show();return;}
   if(a.equals("Crop…")){cropDialog(o);return;}
   if(a.equals("Edit text…")){EditText e=new EditText(this);e.setText(o.text);e.setMinLines(3);
    new AlertDialog.Builder(this).setTitle("Edit text").setView(e).setPositiveButton("Save",(dd,ww)->{board.pushUndo();o.text=e.getText().toString();board.invalidate();scheduleSave();}).setNegativeButton("Cancel",null).show();return;}
   if(a.equals("Edit graph…")){EditText e=new EditText(this);e.setText(o.text);e.setHint("e.g. x^2; 2x+1");
    new AlertDialog.Builder(this).setTitle("Edit graph").setView(e).setPositiveButton("Save",(dd,ww)->{board.pushUndo();o.text=e.getText().toString().trim();board.invalidate();scheduleSave();}).setNegativeButton("Cancel",null).show();return;}
   if(a.startsWith("Analyse graph")){String[] ex=o.text.split(";");for(int i=0;i<ex.length;i++)ex[i]=ex[i].trim();graphAnalyse(o.text,-6,6);return;}
   if(a.startsWith("Tangent")){EditText e=new EditText(this);e.setHint("x value, e.g. 1");e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED|InputType.TYPE_NUMBER_FLAG_DECIMAL);
    new AlertDialog.Builder(this).setTitle("Tangent line").setView(e).setPositiveButton("Add tangent",(dd,ww)->{try{double x0=Double.parseDouble(e.getText().toString().trim());
      String first=o.text.split(";")[0].trim();board.pushUndo();o.text=o.text+"; "+Analysis.tangent(first,x0);board.invalidate();scheduleSave();toast("Tangent added");}catch(Exception ex){toast("Enter a number");}}).setNegativeButton("Cancel",null).show();return;}
   board.pushUndo();
   switch(a){
    case "Duplicate":{Obj c=o.copy();c.move(36,36);board.page().objs.add(c);board.selected=c;board.selection.clear();board.selection.add(c);break;}
    case "Make bigger":o.w*=1.2f;o.h*=1.2f;o.textSize*=1.2f;break;
    case "Make smaller":o.w*=0.83f;o.h*=0.83f;o.textSize*=0.83f;break;
    case "Rotate 15°":o.rot+=15;break;
    case "Rotate −15°":o.rot-=15;break;
    case "Bring forward":board.layerSelection(true);return;
    case "Send backward":board.layerSelection(false);return;
    case "Bring to front":board.page().objs.remove(o);board.page().objs.add(o);break;
    case "Send to back":board.page().objs.remove(o);board.page().objs.add(0,o);break;
    case "Lock":case "Unlock":o.locked=!o.locked;toast(o.locked?"Locked":"Unlocked");break;
    case "Delete":board.page().objs.remove(o);board.selected=null;board.selection.clear();break;
    case "Flip horizontally":o.flipX=!o.flipX;break;
    case "Flip vertically":o.flipY=!o.flipY;break;
    case "Add border":case "Remove border":o.border=!o.border;break;
   }
   board.invalidate();scheduleSave();}).show();
 }
 void cropDialog(Obj o){
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(12),dp(6),dp(12),dp(6));
  SeekBar[] bars=new SeekBar[4];String[] names={"Crop left %","Crop top %","Crop right %","Crop bottom %"};
  float[] vals={o.cropL,o.cropT,o.cropR,o.cropB};
  for(int i=0;i<4;i++){bars[i]=new SeekBar(this);bars[i].setMax(45);bars[i].setProgress(Math.round(vals[i]*100));bars[i].setContentDescription(names[i]);layout.addView(labelled(names[i],bars[i]));}
  new AlertDialog.Builder(this).setTitle("Crop image").setView(layout)
   .setPositiveButton("Apply crop",(d,w)->{board.pushUndo();o.cropL=bars[0].getProgress()/100f;o.cropT=bars[1].getProgress()/100f;o.cropR=bars[2].getProgress()/100f;o.cropB=bars[3].getProgress()/100f;board.invalidate();scheduleSave();})
   .setNeutralButton("Reset crop",(d,w)->{board.pushUndo();o.cropL=o.cropT=o.cropR=o.cropB=0;board.invalidate();scheduleSave();})
   .setNegativeButton("Cancel",null).show();
 }
 void multiSelectDialog(){
  String[] acts={"Duplicate selection","Delete selection","Group","Ungroup","Lock all","Unlock all","Bring forward","Send backward",
   "Align left","Align right","Align centre","Align top","Align bottom","Align middle","Distribute horizontally","Distribute vertically","Clear selection"};
  new AlertDialog.Builder(this).setTitle(board.selection.size()+" objects selected").setItems(acts,(d,w)->{
   switch(w){
    case 0:board.duplicateSelection();break;case 1:board.deleteSelection();break;
    case 2:board.groupSelection();toast("Grouped — tap any member to select all");break;
    case 3:board.ungroupSelection();toast("Ungrouped");break;
    case 4:board.lockSelection(true);break;case 5:board.lockSelection(false);break;
    case 6:board.layerSelection(true);break;case 7:board.layerSelection(false);break;
    case 8:board.alignSelection("left");break;case 9:board.alignSelection("right");break;case 10:board.alignSelection("centre");break;
    case 11:board.alignSelection("top");break;case 12:board.alignSelection("bottom");break;case 13:board.alignSelection("middle");break;
    case 14:board.distributeSelection(true);break;case 15:board.distributeSelection(false);break;
    case 16:board.selection.clear();board.selected=null;board.invalidate();break;
   }
   scheduleSave();}).show();
 }
 void shapeSuggestDialog(Obj stroke,String shape){
  new AlertDialog.Builder(this).setTitle("Shape recognised: "+shape)
   .setMessage("Replace your freehand stroke with a clean "+shape+"? Your original stroke stays if you reject.")
   .setPositiveButton("Accept",(d,w)->{RectF b=stroke.bounds();board.pushUndo();board.page().objs.remove(stroke);
     Obj o=new Obj(Obj.SHAPE);o.shape=shape;o.color=stroke.color;o.width=stroke.width;o.alpha=stroke.alpha;
     o.x=b.left;o.y=b.top;o.w=b.width();o.h=b.height();board.page().objs.add(o);board.selected=o;board.selection.clear();board.selection.add(o);
     board.invalidate();scheduleSave();})
   .setNegativeButton("Keep my stroke",null).show();
 }
 void eraserDialog(){
  String[] acts={"Mode: "+(board.eraserMode.equals("pixel")?"Pixel (removes touched part of stroke)":"Stroke (removes whole stroke)")+" — tap to switch",
   "Eraser size: "+Math.round(board.eraserSize)+" — tap to adjust",
   "Erase annotations only (keep text/images/shapes)",
   "Erase whole page"};
  new AlertDialog.Builder(this).setTitle("Eraser settings").setItems(acts,(d,w)->{
   if(w==0){board.eraserMode=board.eraserMode.equals("pixel")?"stroke":"pixel";prefs().edit().putString("eraserMode",board.eraserMode).apply();toast("Eraser: "+board.eraserMode);setTool("eraser");}
   else if(w==2){board.pushUndo();board.page().objs.removeIf(o->o.type==Obj.STROKE);board.selected=null;board.selection.clear();board.invalidate();scheduleSave();toast("Annotations erased");}
   else if(w==3){confirm("Erase whole page?","All objects on this page will be removed. Undo can restore them.",()->{board.pushUndo();board.page().objs.clear();board.selected=null;board.selection.clear();board.invalidate();scheduleSave();});}
   else{SeekBar s=new SeekBar(this);s.setMax(120);s.setProgress((int)board.eraserSize);s.setContentDescription("Eraser size");
    new AlertDialog.Builder(this).setTitle("Eraser size").setView(s).setPositiveButton("Done",(dd,ww)->{board.eraserSize=Math.max(8,s.getProgress());prefs().edit().putFloat("eraserSize",board.eraserSize).apply();}).show();}
  }).show();
 }
 void templatesDialog(){
  String[] t={"Mathematics lesson","Physics lesson","Chemistry lesson","Exam solution","Graph page","Lesson plan","Timed test","Homework","Revision checklist","Practical / experiment","Word problem (given–find–solve)","Mark-scheme review"};
  new AlertDialog.Builder(this).setTitle("Templates").setItems(t,(d,w)->{
   board.pushUndo();Page p=new Page();board.lesson.pages.add(board.lesson.current+1,p);board.lesson.current++;
   String[] texts={"Topic:\nObjective:\nExample:\nClasswork:\nHomework:","Topic:\nFormula:\nGiven:\nSolution:\nAnswer with unit:","Topic:\nEquation:\nObservation:\nExplanation:\nConclusion:","Question:\nGiven:\nMethod:\nWorking:\nFinal answer:","Graph\nx | y\n──┼──\n  |","Lesson plan\nTopic:\nObjectives:\nStarter:\nMain teaching:\nAssessment:\nHomework:","Timed test\nTime allowed:\nQ1.\nQ2.\nQ3.\nScore:    /","Homework\nDue:\n1.\n2.\n3.\nShow all working.","Revision checklist\n☐ Key definitions\n☐ Formulae\n☐ Past-paper questions\n☐ Mistakes to avoid","Practical\nAim:\nApparatus:\nMethod:\nResults table:\nConclusion:","Given:\nFind:\nFormula:\nSubstitute:\nAnswer with unit:","Mark-scheme review\nMarks gained:\nMarks lost:\nWhy:\nFix next time:"};
   String text=texts[w];
   Obj o=new Obj(Obj.TEXT);o.text=text;o.x=40;o.y=40;o.w=800;o.h=600;o.textSize=44;p.objs.add(o);
   if(w==4){Obj g=new Obj(Obj.GRAPH);g.text="x";g.x=80;g.y=300;g.w=640;g.h=480;p.objs.add(g);}
   board.invalidate();updateLabels();scheduleSave();showHome(false);
  }).show();
 }
 void exportDialog(){
  String[] acts={"Export page as PNG (Pictures/TeachingStudio)","Export page as JPEG","Export all pages as PDF (Documents/TeachingStudio)","Export selected pages as PDF…","Send PDF to WhatsApp","Send page image to WhatsApp","Share page image","Backup lesson file (share)","Import lesson backup","Share original imported PDF"};
  new AlertDialog.Builder(this).setTitle("Export").setItems(acts,(d,w)->{try{
   if(w==0)saveImage(Bitmap.CompressFormat.PNG,"png");
   else if(w==1)saveImage(Bitmap.CompressFormat.JPEG,"jpg");
   else if(w==2)exportPdf();
   else if(w==3)exportSelectedDialog();
   else if(w==4)sharePdfWhatsApp();
   else if(w==5)shareImageWhatsApp();
   else if(w==6)shareImage();
   else if(w==7)shareBackup();
   else if(w==8)pickFile(REQ_IMPORT,"*/*");
   else shareOriginalPdf();
  }catch(Exception e){toast("Export failed: "+e.getMessage());}}).show();
 }
 Uri saveImage(Bitmap.CompressFormat fmt,String ext)throws Exception{
  Bitmap bm=board.renderPage(board.lesson.current,1600,1200);
  ContentValues cv=new ContentValues();cv.put(MediaStore.Images.Media.DISPLAY_NAME,"TeachingStudio_"+System.currentTimeMillis()+"."+ext);
  cv.put(MediaStore.Images.Media.MIME_TYPE,ext.equals("png")?"image/png":"image/jpeg");cv.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/TeachingStudio");
  Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);
  OutputStream out=getContentResolver().openOutputStream(uri);bm.compress(fmt,95,out);out.close();toast("Saved to Pictures/TeachingStudio");return uri;
 }
 void shareImage()throws Exception{Uri uri=saveImage(Bitmap.CompressFormat.PNG,"png");Intent i=new Intent(Intent.ACTION_SEND);i.setType("image/png");i.putExtra(Intent.EXTRA_STREAM,uri);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Share board"));}
 Uri exportPdf()throws Exception{
  PdfDocument doc=new PdfDocument();
  for(int i=0;i<board.lesson.pages.size();i++){PdfDocument.PageInfo info=new PdfDocument.PageInfo.Builder(1191,842,i+1).create();PdfDocument.Page pg=doc.startPage(info);
   Bitmap bm=board.renderPage(i,1600,1131);pg.getCanvas().drawBitmap(bm,null,new RectF(0,0,1191,842),null);doc.finishPage(pg);}
  ContentValues cv=new ContentValues();cv.put(MediaStore.Files.FileColumns.DISPLAY_NAME,board.lesson.title.replaceAll("[^A-Za-z0-9 _-]","")+".pdf");
  cv.put(MediaStore.Files.FileColumns.MIME_TYPE,"application/pdf");cv.put(MediaStore.Files.FileColumns.RELATIVE_PATH,"Documents/TeachingStudio");
  Uri uri=getContentResolver().insert(MediaStore.Files.getContentUri("external"),cv);OutputStream out=getContentResolver().openOutputStream(uri);doc.writeTo(out);out.close();doc.close();toast("PDF saved to Documents/TeachingStudio");return uri;
 }
 void shareBackup()throws Exception{saveLesson();File f=new File(lessonDir(),board.lesson.id+".ts");
  ContentValues cv=new ContentValues();cv.put(MediaStore.Files.FileColumns.DISPLAY_NAME,board.lesson.title+".teachingstudio");cv.put(MediaStore.Files.FileColumns.MIME_TYPE,"application/octet-stream");cv.put(MediaStore.Files.FileColumns.RELATIVE_PATH,"Documents/TeachingStudio");
  Uri uri=getContentResolver().insert(MediaStore.Files.getContentUri("external"),cv);OutputStream out=getContentResolver().openOutputStream(uri);FileInputStream in=new FileInputStream(f);byte[] b=new byte[8192];int n;while((n=in.read(b))>0)out.write(b,0,n);in.close();out.close();
  Intent i=new Intent(Intent.ACTION_SEND);i.setType("application/octet-stream");i.putExtra(Intent.EXTRA_STREAM,uri);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Share lesson backup"));}
 void recordDialog(){
  boolean rec=RecordingService.recording||BoardRecorder.recording,cd=RecordingService.countingDown;
  long freeMb=getFilesDir().getFreeSpace()/1048576;
  android.util.DisplayMetrics dm=new android.util.DisplayMetrics();getWindowManager().getDefaultDisplay().getRealMetrics(dm);
  int[] sz=RecorderLogic.scaledSize(dm.widthPixels,dm.heightPixels,recordQuality);
  int effFps=RecorderLogic.effectiveFps(recCompression,recFps);
  int effAudio=recMic?RecorderLogic.effectiveAudioKbps(recCompression,recAudioKbps)*1000:0;
  int br=RecorderLogic.smartBitrate(sz[0],sz[1],effFps,recHevc,recCompression);
  String preset=RecorderLogic.presetLabel(recordQuality,effFps,recHevc,br,effAudio,recCompression);
  String state=cd?"Starting in a few seconds… tap Stop to cancel"
   :rec?(RecordingService.paused?"❚❚ Paused at ":"● Recording ")+RecorderLogic.fmtClock(RecordingService.elapsedMs())
     +"  •  ~"+RecorderLogic.fmtSize(RecordingService.estimatedBytes())
     +"  •  "+RecordingService.markers.size()+" marker(s)"
   :"Not recording — "+preset;
  ArrayList<String> acts=new ArrayList<>();ArrayList<String> keys=new ArrayList<>();
  if(!rec&&!cd){acts.add("Preparation Mode — prepare pages, preview clean board, check audio");keys.add("prep");acts.add("Format: "+RecorderLogic.aspectLabel(recAspect)+" — tap to change");keys.add("orient");acts.add("Recording type: "+(recBoardDirect?"BOARD-DIRECT clean (only board in video, controls never appear)":"SCREEN (whole screen, for Meet/other apps)")+" — tap to change");keys.add("rectype");acts.add("● Start CLEAN recording — controls hidden, tap top-right corner for Pause/Stop"+(recMic?" (board + microphone)":" (board only, no microphone)"));keys.add("start");}
  acts.add(FocusModeLogic.statusLabel(teachFocusEnabled,teachFocusActive,focusPermissionGranted(),teachFocusEmergency)+" — no calls/popups while teaching, tap to change");keys.add("teachfocus");
  boolean anyPaused=RecordingService.paused||BoardRecorder.paused;
  if(rec&&!anyPaused){acts.add("❚❚ Pause");keys.add("pause");}
  if(rec&&anyPaused){acts.add("▶ Resume");keys.add("resume");}
  if(rec){acts.add("⚑ Mark this moment (chapter marker)");keys.add("mark");}
  if(rec||cd){acts.add("■ Stop & save MP4");keys.add("stop");}
  if(!rec&&!cd){
   acts.add("Compression: "+RecorderLogic.compressionLabel(recCompression)+" — tap to change");keys.add("compression");
   acts.add("Quality: "+(recordQuality<=0?"Native":recordQuality+"p")+" — tap to change");keys.add("quality");
   acts.add("Frame rate: "+recFps+" fps — tap to change");keys.add("fps");
   acts.add("Microphone: "+(recMic?"ON ("+recAudioKbps+" kbps)":"OFF")+" — tap to change");keys.add("mic");
   acts.add("Voice Isolation: "+RecorderLogic.voiceModeLabel(recVoiceMode)+" — tap to change");keys.add("voice");
   acts.add("Codec: "+(recHevc?"HEVC (smaller file)":"H.264 (plays everywhere)")+" — tap to change");keys.add("codec");
   acts.add("Countdown before start: "+(recCountdown==0?"off":recCountdown+" seconds")+" — tap to change");keys.add("countdown");
   acts.add("Auto-stop: "+(recMaxMin==0?"never":recMaxMin+" minutes")+" — tap to change");keys.add("max");
   acts.add("Floating controls over other apps: "+(recFloating?"ON":"OFF")+" — tap to change");keys.add("floating");
  }
  if(!rec&&!cd){acts.add("Keep recording unstoppable — allow unrestricted battery");keys.add("battery");}
  acts.add("My recordings — play / share / delete");keys.add("library");
  acts.add("Storage: "+freeMb+" MB free (~"+String.format(Locale.US,"%.1f",RecorderLogic.mbPerMinute(br,effAudio))+" MB per minute)");keys.add("storage");
  acts.add("Recording guide & honest limits");keys.add("guide");
  new AlertDialog.Builder(this).setTitle("Recording Studio\n"+state)
   .setItems(acts.toArray(new String[0]),(d,w)->{
    switch(keys.get(w)){
     case "start":requestRecord();break;
     case "teachfocus":teachFocusDialog();break;
     case "prep":preparationDialog();break;
     case "orient":{String[] o={RecorderLogic.aspectLabel(0),RecorderLogic.aspectLabel(1),RecorderLogic.aspectLabel(2),RecorderLogic.aspectLabel(3)};
       new AlertDialog.Builder(this).setTitle("Recording format").setItems(o,(dd,ww)->{recAspect=ww;recPortrait=ww==1||ww==3;prefs().edit().putInt("recAspect",recAspect).putBoolean("recPortrait",recPortrait).apply();recordDialog();}).show();break;}
     case "rectype":{String[] o={"BOARD-DIRECT clean — only the board is recorded; controls can never appear in the video (recommended for lessons)","SCREEN — records whole screen incl. other apps (Meet/Zoom); revealed controls may appear"};
       new AlertDialog.Builder(this).setTitle("Recording type").setItems(o,(dd,ww)->{recBoardDirect=ww==0;prefs().edit().putBoolean("recBoardDirect",recBoardDirect).apply();recordDialog();}).show();break;}
     case "pause":if(BoardRecorder.recording)boardRec.pause();else serviceAction("PAUSE");handler.postDelayed(this::recordDialog,350);break;
     case "resume":if(BoardRecorder.recording)boardRec.resume();else serviceAction("RESUME");handler.postDelayed(this::recordDialog,350);break;
     case "mark":serviceAction("MARK");handler.postDelayed(this::recordDialog,350);break;
     case "stop":if(BoardRecorder.recording)boardRec.stop();else{serviceAction("STOP");stopRecTimer();handler.postDelayed(this::afterRecording,900);}break;
     case "compression":{String[] o={"Efficient — compress while recording: smallest file, clear board writing/voice, no compressor needed afterwards (recommended)","Balanced — a little larger, more headroom for fast panning and simulations","Maximum quality — largest file, old quality-first rate"};
       new AlertDialog.Builder(this).setTitle("Compression while recording").setMessage("The phone compresses every frame as you teach, so the saved MP4 is already small. Efficient suits board lessons; choose Balanced/Maximum for fast-moving simulations.").setItems(o,(dd,ww)->{recCompression=ww==1?RecorderLogic.COMP_BALANCED:ww==2?RecorderLogic.COMP_MAXIMUM:RecorderLogic.COMP_EFFICIENT;if(recCompression!=RecorderLogic.COMP_MAXIMUM)recHevc=true;prefs().edit().putInt("recCompression",recCompression).putBoolean("recHevc",recHevc).apply();recordDialog();}).show();break;}
     case "quality":{String[] o={"480p — small file","720p — clear, smaller file","1080p — very clear (recommended)","Native — full screen size, largest and clearest"};
       new AlertDialog.Builder(this).setTitle("Recording quality").setItems(o,(dd,ww)->{recordQuality=ww==0?480:ww==1?720:ww==2?1080:0;prefs().edit().putInt("quality",recordQuality).apply();recordDialog();}).show();break;}
     case "fps":{String[] o={"24 fps — smaller file, fine for board writing","30 fps — smooth (recommended)","60 fps — smoothest, largest file, hotter phone"};
       new AlertDialog.Builder(this).setTitle("Frame rate").setItems(o,(dd,ww)->{recFps=ww==0?24:ww==1?30:60;prefs().edit().putInt("recFps",recFps).apply();recordDialog();}).show();break;}
     case "mic":{String[] o={"Microphone ON — clear voice (128 kbps)","Microphone ON — studio voice (192 kbps)","Microphone OFF — silent screen video"};
       new AlertDialog.Builder(this).setTitle("Microphone").setItems(o,(dd,ww)->{recMic=ww<2;recAudioKbps=ww==1?192:128;prefs().edit().putBoolean("recMic",recMic).putInt("recAudioKbps",recAudioKbps).apply();recordDialog();}).show();break;}
     case "voice":{String[] o={"Auto — voice enhancement ON by default (device noise/echo processing, offline; recommended)","Off — basic microphone recording (music, demonstrations, several speakers)"};
       new AlertDialog.Builder(this).setTitle("Voice Isolation").setMessage("Reduces background noise to make speech clearer. Results depend on microphone placement and the environment; nearby voices may still be heard. Processing happens on this phone, with no upload.").setItems(o,(dd,ww)->{recVoiceMode=ww==1?RecorderLogic.VOICE_OFF:RecorderLogic.VOICE_AUTO;prefs().edit().putInt("recVoiceMode",recVoiceMode).apply();recordDialog();}).show();break;}
     case "codec":{String[] o={"H.264 — plays everywhere, larger file","HEVC — efficient codec: same clarity, about 35% smaller, no compressor needed (recommended; falls back to H.264 automatically)"};
       new AlertDialog.Builder(this).setTitle("Video codec").setItems(o,(dd,ww)->{recHevc=ww==1;prefs().edit().putBoolean("recHevc",recHevc).apply();recordDialog();}).show();break;}
     case "countdown":{String[] o={"No countdown — start immediately","3 seconds — get your board ready (recommended)","5 seconds","10 seconds"};
       new AlertDialog.Builder(this).setTitle("Countdown").setItems(o,(dd,ww)->{recCountdown=ww==0?0:ww==1?3:ww==2?5:10;prefs().edit().putInt("recCountdown",recCountdown).apply();recordDialog();}).show();break;}
     case "max":{String[] o={"Never auto-stop","15 minutes","30 minutes","45 minutes","60 minutes","90 minutes"};
       int[] v={0,15,30,45,60,90};
       new AlertDialog.Builder(this).setTitle("Auto-stop").setItems(o,(dd,ww)->{recMaxMin=v[ww];prefs().edit().putInt("recMaxMin",recMaxMin).apply();recordDialog();}).show();break;}
     case "floating":
       recFloating=!recFloating;prefs().edit().putBoolean("recFloating",recFloating).apply();
       if(recFloating&&!android.provider.Settings.canDrawOverlays(this)){
        toast("Allow 'display over other apps' so Pause/Mark/Stop can float while you teach");
        try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Open Settings → Apps → Teaching Studio → Display over other apps");}
       }else recordDialog();
       break;
     case "battery":{
       PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
       if(pm!=null&&pm.isIgnoringBatteryOptimizations(getPackageName()))toast("Already unrestricted — recording will not be stopped by battery saver");
       else{toast("Tap Allow so battery saver never stops a lesson recording");
        try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));}
        catch(Exception e){try{startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(Exception e2){toast("Open Settings → Apps → Teaching Studio → Battery → Unrestricted");}}}
       break;}
     case "library":recordingsLibrary();break;
     case "storage":toast(freeMb+" MB free. At this preset you can record about "+Math.max(0,(freeMb-200))/Math.max(1,Math.round(RecorderLogic.mbPerMinute(br,effAudio)))+" minutes.");recordDialog();break;
     default:new AlertDialog.Builder(this).setTitle("Recording Studio guide").setMessage("Recordings save as MP4 in Movies/TeachingStudio, named after your lesson. Android always shows its own screen-capture permission and recording indicator — that is Android protecting you.\n\nWhile recording you can Pause/Resume, drop chapter Markers at key moments, and Stop & save from here, from the notification, or from the floating pill (turn it on above). The timer excludes paused time. Recording auto-saves safely if storage runs low, and a failed or under-2-second recording never leaves a corrupt file in your gallery.\n\nHonest limit: Google Meet / Zoom internal audio from other apps is NOT captured — Android does not give this app that audio. Your microphone is recorded, so student voices come through only if your phone speaker plays them near the mic (echo risk). Use headphones and ask students to type questions, or record inside Meet itself.\n\nDefault is Efficient compression while recording: the phone's hardware encoder compresses every frame as you teach (HEVC, up to 24 fps, 96 kbps voice), so the saved MP4 is already small and no compressor is needed afterwards. Balanced and Maximum quality are one tap away in Record for fast simulations or the largest file. Recording never auto-stops by default, holds a wake lock, and safely rolls into a new Part file every 30 minutes without stopping your lesson, so even a phone crash cannot destroy a long recording. For unstoppable recording also allow unrestricted battery for Teaching Studio in Settings.").setPositiveButton("OK",null).show();
    }
   }).show();
 }
 void afterRecording(){
  if(!RecordingService.recording&&cleanRec)exitCleanRec();
  if(RecordingService.recording){handler.postDelayed(this::afterRecording,700);return;}
  if(RecordingService.lastPath==null||RecordingService.lastPath.isEmpty()){
   if(RecordingService.lastError!=null&&!RecordingService.lastError.isEmpty())toast(RecordingService.lastError);
   return;
  }
  StringBuilder m=new StringBuilder();
  m.append(RecordingService.lastName).append("\nDuration: ").append(RecorderLogic.fmtClock(RecordingService.lastDurationMs))
   .append("\nSize: ").append(RecorderLogic.fmtSize(RecordingService.lastSizeBytes))
   .append("\nSaved in Movies/TeachingStudio");
  if(RecordingService.partNames.size()>1){
   m.append("\n\nLong lesson saved in ").append(RecordingService.partNames.size()).append(" parts (recording never stopped):");
   for(String pn:RecordingService.partNames)m.append("\n• ").append(pn);
  }
  if(!RecordingService.markers.isEmpty()){
   m.append("\n\nChapter markers (paste into a YouTube description):");
   for(int i=0;i<RecordingService.markers.size();i++)
    m.append("\n").append(RecorderLogic.fmtClock(RecordingService.markers.get(i))).append(" Marker ").append(i+1);
  }
  Uri uri=Uri.parse(RecordingService.lastPath);
  new AlertDialog.Builder(this).setTitle("Recording saved").setMessage(m.toString())
   .setPositiveButton("Play",(d,w)->playRecording(uri))
   .setNeutralButton("Share",(d,w)->shareRecording(uri,RecordingService.lastName))
   .setNegativeButton("Done",null).show();
 }
 void playRecording(Uri uri){
  try{Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,"video/mp4");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}
  catch(Exception e){toast("No video player found — open it from Gallery");}
 }
 void shareRecording(Uri uri,String name){
  try{Intent i=new Intent(Intent.ACTION_SEND);i.setType("video/mp4");i.putExtra(Intent.EXTRA_STREAM,uri);i.putExtra(Intent.EXTRA_SUBJECT,name);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Share recording"));}
  catch(Exception e){toast("Share failed: "+e.getMessage());}
 }
 void recordingsLibrary(){
  ArrayList<Uri> uris=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
  try{
   String[] cols={MediaStore.Video.Media._ID,MediaStore.Video.Media.DISPLAY_NAME,MediaStore.Video.Media.SIZE,MediaStore.Video.Media.DURATION};
   android.database.Cursor c=getContentResolver().query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cols,
    MediaStore.Video.Media.RELATIVE_PATH+" LIKE ? AND "+MediaStore.Video.Media.IS_PENDING+"=0",
    new String[]{"Movies/TeachingStudio%"},MediaStore.Video.Media.DATE_ADDED+" DESC");
   if(c!=null){while(c.moveToNext()&&uris.size()<60){
     uris.add(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,c.getLong(0)));
     labels.add(c.getString(1)+"\n"+RecorderLogic.fmtClock(c.getLong(3))+"  •  "+RecorderLogic.fmtSize(c.getLong(2)));
    }c.close();}
  }catch(Exception e){toast("Could not read recordings: "+e.getMessage());}
  if(uris.isEmpty()){new AlertDialog.Builder(this).setTitle("My recordings").setMessage("No recordings yet. Tap Record → Start recording, teach, then Stop & save. Recordings appear here and in Movies/TeachingStudio.").setPositiveButton("OK",null).show();return;}
  new AlertDialog.Builder(this).setTitle("My recordings ("+uris.size()+")")
   .setItems(labels.toArray(new String[0]),(d,w)->{
    Uri uri=uris.get(w);String label=labels.get(w);
    new AlertDialog.Builder(this).setTitle(label).setItems(new String[]{"Play","Share (WhatsApp / YouTube / Drive)","Delete"},(dd,ww)->{
     if(ww==0)playRecording(uri);
     else if(ww==1)shareRecording(uri,label.split("\n")[0]);
     else confirm("Delete recording?","\""+label.split("\n")[0]+"\" will be deleted from this phone.",()->{
       try{getContentResolver().delete(uri,null,null);toast("Deleted");}catch(Exception e){toast("Delete failed: "+e.getMessage());}
       recordingsLibrary();});
    }).show();
   }).show();
 }
 void startRecTimer(){
  stopRecTimer();
  recTick=new Runnable(){public void run(){
   if(RecordingService.countingDown){statusView.setText("● Recording starting… get your board ready");handler.postDelayed(this,500);}
   else if(RecordingService.recording){statusView.setText((RecordingService.paused?"❚❚ Recording paused ":"● Recording ")+RecorderLogic.fmtClock(RecordingService.elapsedMs())+"  •  ~"+RecorderLogic.fmtSize(RecordingService.estimatedBytes())+"  •  Record → Mark / Stop");handler.postDelayed(this,1000);}
  }};
  handler.post(recTick);
 }
 void stopRecTimer(){if(recTick!=null)handler.removeCallbacks(recTick);recTick=null;}
 void serviceAction(String a){Intent i=new Intent(this,RecordingService.class);i.setAction(a);startService(i);}
 void requestRecord(){
  if(RecordingService.recording||RecordingService.countingDown){toast("Already recording");return;}
  if(teachFocusEnabled&&!focusPermissionGranted()&&!focusPromptBypassOnce){teachFocusPermissionDialog(()->{focusPromptBypassOnce=true;requestRecord();});return;}focusPromptBypassOnce=false;
  if(!RecorderLogic.canStart(getFilesDir().getFreeSpace())){
   new AlertDialog.Builder(this).setTitle("Storage almost full").setMessage("Only "+RecorderLogic.fmtSize(getFilesDir().getFreeSpace())+" free. Free some space first so your lesson recording is not cut short.").setPositiveButton("OK",null).show();return;}
  ArrayList<String> perms=new ArrayList<>();
  if(recMic&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)perms.add(Manifest.permission.RECORD_AUDIO);
  if(checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)perms.add(Manifest.permission.POST_NOTIFICATIONS);
  if(!perms.isEmpty()){requestPermissions(perms.toArray(new String[0]),REQ_PERM);toast("Allow permission, then tap Start recording again");return;}
  if(recBoardDirect){startBoardRecording();return;}
  MediaProjectionManager mpm=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
  startActivityForResult(mpm.createScreenCaptureIntent(),REQ_RECORD);
 }
 void startRecordingService(Intent data){
  Intent i=new Intent(this,RecordingService.class);
  i.putExtra("code",RESULT_OK);i.putExtra("data",data);
  i.putExtra("quality",recordQuality);i.putExtra("fps",recFps);
  i.putExtra("mic",recMic);i.putExtra("voiceMode",recVoiceMode);i.putExtra("audioBitrate",recAudioKbps*1000);i.putExtra("compression",recCompression);
  i.putExtra("hevc",recHevc);i.putExtra("floating",recFloating);
  i.putExtra("countdown",recCountdown);i.putExtra("maxMs",recMaxMin*60000L);
  i.putExtra("title",board.lesson.title);
  if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
  startRecTimer();
  enterCleanRec();
  toast(recCountdown>0?"Recording starts in "+recCountdown+" seconds — get your board ready":"● Recording — teach now. Record → Mark / Stop");
 }
 void startBoardRecording(){
  enterCleanRec();setTool("pen");
  Runnable begin=()->{
   try{
    boardRec=new BoardRecorder(this,board,(uri,name,dur,size,err)->handler.post(()->{
     exitCleanRec();
     if(err!=null){toast(err);return;}
     new AlertDialog.Builder(this).setTitle("Clean recording saved")
      .setMessage(name+"\nDuration: "+RecorderLogic.fmtClock(dur)+"\nSize: "+RecorderLogic.fmtSize(size)+"\nFormat: "+RecorderLogic.aspectLabel(recAspect)+"\nSaved in Movies/TeachingStudio\nOnly the board was recorded — no controls in the video.")
      .setPositiveButton("Play",(d,w)->playRecording(uri))
      .setNeutralButton("Share",(d,w)->shareRecording(uri,name))
      .setNegativeButton("Done",null).show();
    }));
    boardRec.start(board.lesson.title,recAspect,recordQuality<=0?1080:recordQuality,recFps,recMic,recVoiceMode,recAudioKbps,recHevc,recCompression);
    toast("● Board-direct recording — teach now. Tap top-right corner for Pause/Stop");
   }catch(Exception e){
    exitCleanRec();
    new AlertDialog.Builder(this).setTitle("Board-direct recording could not start")
     .setMessage(e.getMessage()+"\n\nUse Screen recording instead? It records the whole screen and keeps 30-minute Parts.")
     .setPositiveButton("Use Screen recording",(d,w)->{recBoardDirect=false;prefs().edit().putBoolean("recBoardDirect",false).apply();requestRecord();})
     .setNegativeButton("Cancel",null).show();
   }
  };
  if(recCountdown>0){toast("Recording starts in "+recCountdown+" seconds — get your board ready");handler.postDelayed(begin,recCountdown*1000L);}
  else begin.run();
 }
 void addBoardPage(){
  board.pushUndo();board.lesson.pages.add(board.lesson.current+1,new Page());board.lesson.current++;
  board.selected=null;board.selection.clear();board.revealCount=-1;board.resetView();setTool("pen");
  updateLabels();scheduleSave();toast("New board "+(board.lesson.current+1)+" / "+board.lesson.pages.size()+" — write");
 }
 void scrollBoard(int direction){
  board.scrollBoard(direction);
  prefs().edit().putBoolean("continuousScroll",true).apply();
  refreshScrollControls();
  toast(direction>0?"Moved down — keep writing below. Drag the slim side slider down to go further":"Moved up — previous steps");
 }
 void refreshScrollControls(){if(scrollSlider!=null)scrollSlider.invalidate();}
 void toggleContinuous(){
  board.continuousScroll=!board.continuousScroll;
  prefs().edit().putBoolean("continuousScroll",board.continuousScroll).apply();
  toast(board.continuousScroll?"Long board ON — drag the slim side slider down/up. Finger and pen still write":"Page mode — finger and pen write. Drag the slim side slider down for a long board, or + Board for a new page");
  refreshScrollControls();board.invalidate();
 }
 void revealNext(){
  int total=board.page().objs.size();
  if(board.revealCount<0){board.revealCount=0;toast("Step reveal: board hidden — tap Reveal ▶ for each step ("+total+" steps)");}
  else if(board.revealCount<total){board.revealCount++;toast("Step "+board.revealCount+" / "+total);}
  else{board.revealCount=-1;toast("Step reveal off — everything shown");}
  board.invalidate();
 }
 void setLive(boolean on){
  live=on;
  if(on)startTeachingFocus();else maybeStopTeachingFocus();
  if(studentView){applyChrome();}
  else if(live){topScroll.setVisibility(View.GONE);toolScroll.setVisibility(View.GONE);titleRow.setVisibility(View.GONE);statusView.setVisibility(View.GONE);liveChip.setVisibility(View.VISIBLE);liveNav.setVisibility(View.VISIBLE);}
  else{liveChip.setVisibility(View.GONE);liveNav.setVisibility(View.GONE);applyChrome();}
  if(live)liveChip.setText("● LIVE — board ready");
  showHome(false);updateLabels();
 }
 void enterCleanRec(){cleanRec=true;startTeachingFocus();moreTools=false;board.selected=null;board.selection.clear();setRequestedOrientation((recAspect==1||recAspect==3)?ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);applyChrome();applyImmersive();board.invalidate();}
 void exitCleanRec(){cleanRec=false;maybeStopTeachingFocus();applyOrientationRequest();applyOrientationLayout();applyChrome();applyImmersive();}
 void preparationDialog(){String[] a={"Preview exactly what students see (clean board)","Move down the board — continue below without a new page","Move up the board — back to previous steps","Pages — add / reorder / duplicate","Templates — title, worked example, practice, summary","Check microphone — record a short voice note","Start CLEAN recording"};new AlertDialog.Builder(this).setTitle("Preparation Mode").setMessage("Prepare every page first. Drag the slim round slider on the right edge down to keep writing below without a new page, and up to return to previous steps. Finger and pen always write. In Clean Recording, board-direct video never captures controls. Tap the top-right corner during recording for Pen/Eraser, pages, Pause/Resume and Stop.").setItems(a,(d,w)->{if(w==0)setStudentView(true);else if(w==1)scrollBoard(1);else if(w==2)scrollBoard(-1);else if(w==3)pagesDialog();else if(w==4)templatesDialog();else if(w==5)voiceDialog();else requestRecord();}).setNegativeButton("Close",null).show();}
 void setStudentView(boolean on){
  studentView=on;showHome(false);
  if(on)startTeachingFocus();else maybeStopTeachingFocus();
  if(on){moreTools=false;board.selected=null;board.selection.clear();board.invalidate();}
  applyChrome();applyImmersive();updateLabels();
  toast(on?"Student view — clean board. Tap Show controls (top right) to exit":"Controls shown");
 }
 void startLaptopMode(boolean joinMeet){
  laptopMode=true;landscapeOnly=true;fullScreenWriting=true;autoHideOverlays=true;board.palmGuard=true;board.palmReject=true;
  prefs().edit().putBoolean("landscapeOnly",true).putBoolean("fullScreenWriting",true).putBoolean("autoHideOverlays",true).putBoolean("palmGuard",true).putBoolean("palmReject",true).apply();
  applyOrientationRequest();applyOrientationLayout();
  String bg=board.page().bg;
  if(bg.equals("white")||bg.equals("unruled")){applyBoard(board.page(),"whiteboard");if(board.color==Color.WHITE)board.color=Color.BLACK;}
  int lw=Math.max(getResources().getConfiguration().screenWidthDp,getResources().getConfiguration().screenHeightDp);
  board.largeWritingView(StudioTools.largeWritingScale(lw));setTool("pen");live=true;startTeachingFocus();
  if(joinMeet){
   String saved=prefs().getString("meetLink","");
   setStudentView(true);
   if(saved!=null&&!saved.isEmpty())launchMeet(saved);
   else{setStudentView(false);liveDialog();}
  }else{
   setStudentView(true);
   toast("Laptop mode — share this clean board in Meet. Show controls exits.");
  }
  scheduleSave();updateLabels();
 }
 void laptopModeDialog(){
  String[] acts={"Start Laptop mode — clean student view","Start Laptop mode + Join Meet","Open PDF / slides first","Set lesson timer first","Record lesson","Pages — add / reorder","Board type — white, dark, ruled, graph","Student view only — hide controls","Laptop checklist & honest limits"};
  new AlertDialog.Builder(this).setTitle("Laptop mode — teach like a laptop").setItems(acts,(d,w)->{
   switch(w){
    case 0:startLaptopMode(false);break;
    case 1:startLaptopMode(true);break;
    case 2:pickFile(REQ_SLIDES,"*/*");break;
    case 3:timerDialog();break;
    case 4:recordDialog();break;
    case 5:pagesDialog();break;
    case 6:backgroundDialog();break;
    case 7:setStudentView(true);break;
    default:new AlertDialog.Builder(this).setTitle("Laptop checklist").setMessage(StudioTools.laptopChecklist()).setPositiveButton("Start Laptop mode",(dd,ww)->startLaptopMode(false)).setNegativeButton("Close",null).show();
   }
  }).show();
 }
 void launchMeet(String canonicalUrl){
  String url=StudioTools.normalizeMeetInput(canonicalUrl);
  if(url==null){toast("Enter a valid Meet link or code: abc-defg-hij");return;}
  prefs().edit().putString("meetLink",url).apply();
  setLive(true);meetLaunched=true;saveLesson();
  Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(url));i.setPackage("com.google.android.apps.meetings");
  try{startActivity(i);toast("Join in Meet, Share screen, then switch back to this board");}
  catch(ActivityNotFoundException e){
   try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));toast("Meet opened in browser — join, share screen, then return to board");}
   catch(Exception e2){meetLaunched=false;toast("Could not open Google Meet on this phone");}
  }
 }
 void meetGuideDialog(){
  new AlertDialog.Builder(this).setTitle("Google Meet teaching guide").setMessage(StudioTools.meetShareGuide())
   .setPositiveButton("OK",null).show();
 }
 void liveDialog(){
  int battery=batteryPercent();
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(16),dp(8),dp(16),dp(8));
  TextView info=new TextView(this);
  info.setText("Battery: "+battery+"%"+(battery>=0&&battery<25?" — plug in before a long lesson":"")
   +"\nPaste a Meet link or type the code. One tap saves it, cleans the board, and opens Meet. Then in Meet: Share screen → Start sharing → switch back here.");
  info.setTextSize(14);form.addView(info);
  EditText input=new EditText(this);input.setHint("meet.google.com/abc-defg-hij or abc-defg-hij");
  input.setInputType(InputType.TYPE_TEXT_VARIATION_URI);input.setSingleLine(true);
  String saved=prefs().getString("meetLink","");if(saved!=null&&!saved.isEmpty())input.setText(saved);
  form.addView(input);
  ScrollView scroll=new ScrollView(this);scroll.addView(form);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("One-tap Google Meet teaching").setView(scroll).create();
  String[] labels={"Join Meet + Teach (one tap)","Paste link from clipboard","Save link only","Share-screen steps",live?"Exit Live Mode":"Enter Live Mode only","Open Meet home","Clear saved link","Close"};
  for(String label:labels){
   Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setMinHeight(dp(50));styleBtn(b,label.startsWith("Join"));form.addView(b);
   b.setOnClickListener(v->{
    switch(label){
     case "Join Meet + Teach (one tap)":{
      String url=StudioTools.normalizeMeetInput(input.getText().toString());
      if(url==null){toast("Invalid Meet link/code — use abc-defg-hij");input.requestFocus();return;}
      dialog.dismiss();launchMeet(url);break;}
     case "Paste link from clipboard":{
      ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
      CharSequence clip=cm!=null&&cm.hasPrimaryClip()&&cm.getPrimaryClip().getItemCount()>0?cm.getPrimaryClip().getItemAt(0).coerceToText(this):null;
      String url=clip==null?null:StudioTools.normalizeMeetInput(clip.toString());
      if(url==null)toast("No Meet link found on clipboard");else{input.setText(url);toast("Meet link pasted: "+StudioTools.meetCode(url));}
      break;}
     case "Save link only":{
      String url=StudioTools.normalizeMeetInput(input.getText().toString());
      if(url==null){toast("Invalid Meet link/code — use abc-defg-hij");return;}
      prefs().edit().putString("meetLink",url).apply();input.setText(url);toast("Saved Meet code "+StudioTools.meetCode(url));break;}
     case "Share-screen steps":meetGuideDialog();break;
     case "Enter Live Mode only":dialog.dismiss();setLive(true);toast("Live mode: clean board");break;
     case "Exit Live Mode":dialog.dismiss();setLive(false);toast("Live mode off");break;
     case "Open Meet home":{
      setLive(true);meetLaunched=true;
      Intent i=getPackageManager().getLaunchIntentForPackage("com.google.android.apps.meetings");
      if(i==null)i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://meet.google.com/"));
      dialog.dismiss();try{startActivity(i);}catch(Exception e){meetLaunched=false;toast("Could not open Google Meet");}
      break;}
     case "Clear saved link":prefs().edit().remove("meetLink").apply();input.setText("");toast("Saved Meet link cleared");break;
     default:dialog.dismiss();
    }
   });
  }
  dialog.show();
 }
 int batteryPercent(){Intent i=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(i==null)return -1;int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);return scale>0?level*100/scale:-1;}
 String usbReport(){
  StringBuilder s=new StringBuilder();
  UsbManager usb=(UsbManager)getSystemService(USB_SERVICE);HashMap<String,UsbDevice> devs=usb.getDeviceList();
  if(devs.isEmpty())s.append("No USB device detected. Connect Deco 640 with USB-C OTG adapter, then reopen.\n");
  for(UsbDevice d:devs.values())s.append("• ").append(d.getProductName()).append(" (").append(d.getManufacturerName()).append(") VID=0x").append(Integer.toHexString(d.getVendorId())).append(" PID=0x").append(Integer.toHexString(d.getProductId())).append(" interfaces=").append(d.getInterfaceCount()).append("\n");
  return s.toString();
 }
 String inputReport(){
  StringBuilder s=new StringBuilder();
  InputManager im=(InputManager)getSystemService(INPUT_SERVICE);
  for(int id:im.getInputDeviceIds()){InputDevice d=im.getInputDevice(id);if(d==null)continue;
   s.append("• ").append(d.getName()).append(" sources=").append(d.getSources());
   try{int[] axes={MotionEvent.AXIS_X,MotionEvent.AXIS_Y,MotionEvent.AXIS_PRESSURE,MotionEvent.AXIS_TILT,MotionEvent.AXIS_ORIENTATION,MotionEvent.AXIS_SIZE};
    String[] names={"x","y","pressure","tilt","orientation","size"};
    for(int ai=0;ai<axes.length;ai++){InputDevice.MotionRange mr=d.getMotionRange(axes[ai]);
     if(mr!=null)s.append(" ").append(names[ai]).append("=").append(String.format(Locale.US,"%.2f..%.2f",mr.getMin(),mr.getMax()));}
    s.append(" vendor=").append(d.getVendorId()).append(" product=").append(d.getProductId());}catch(Exception e){}
   s.append("\n");}
  return s.toString();
 }
 void diagnosticsDialog(){
  StringBuilder s=new StringBuilder();
  s.append("Last input:\n").append(board.lastInput).append("\n\nUSB devices:\n").append(usbReport());
  s.append("\nInput quality (this session):\n").append(board.inputQualityReport());
  s.append("\n\nInput devices:\n").append(inputReport());
  s.append("\nApp: Teaching Studio v").append(VERSION_NAME).append(" (versionCode ").append(VERSION_CODE).append(")\nAutosave: on (atomic write, verified, backup copy)\nLessons on phone: ").append(lessonDir().list()==null?0:lessonDir().list().length).append(" file(s)\nFree storage: ").append(getFilesDir().getFreeSpace()/1048576).append(" MB\nTheme: ").append(dark?"dark":"light").append("  Pressure: ").append(board.pressureOn?board.pressureCurve:"off").append("  Eraser: ").append(board.eraserMode).append(" ").append(Math.round(board.eraserSize)).append("\nPalm rejection: ").append(board.palmReject?"on":"off").append("  Stylus only: ").append(board.stylusOnly?"on":"off").append("\nStylus buttons: 1=").append(board.btn1Action).append(", 2=").append(board.btn2Action).append(" (only if Android exposes them)\nBattery: ").append(batteryPercent()).append("%\n");
  s.append("\nDeco 640 profile: ").append(board.decoProfile).append("  Tilt ink: ").append(board.tiltOn?"on":"off").append("  Prediction: ").append(board.predictionOn?"on":"off").append("\n");
  s.append("\nDeco 640: Android 10+ supported by XPPen; 16,384 pressure levels and 60° tilt in hardware. This app uses whatever pressure/tilt/buttons/hover Android exposes — draw a test stroke, then reopen Diagnostics. If pressure stays 1.000, Android/driver is not exposing pressure and strokes use the selected curve at full width. Nothing here is faked.");
  new AlertDialog.Builder(this).setTitle("Input Diagnostics").setMessage(s.toString())
   .setPositiveButton("Deco 640 setup wizard",(d,w)->decoWizard())
   .setNeutralButton("Calibration",(d,w)->calibrationDialog()).setNegativeButton("Close",null).show();
 }
 void decoWizard(){
  String usb=usbReport();boolean connected=!usb.startsWith("No USB");
  String msg="STEP 1 — Connect: plug the Deco 640 cable into the tablet, then into the Galaxy A07 with the USB-to-USB-C OTG adapter.\n\n"
   +"STEP 2 — Detection: "+(connected?"USB device found:\n"+usb:"no USB device seen yet. Check the OTG adapter direction and cable, then tap Refresh.")
   +"\nSTEP 3 — Test movement: tap 'Test on board', hover/move the pen. A teal circle shows hover if Android reports it.\n\n"
   +"STEP 4 — Test writing: write your name. Then open Diagnostics: tool should say stylus and pressure should change as you press harder (only if the Samsung driver exposes it).\n\n"
   +"STEP 5 — Test erasing: tap Eraser (or the pen's eraser end / button if exposed) and rub out a stroke.\n\n"
   +"STEP 6 — Buttons: press each stylus button while watching Diagnostics buttons= value. Configure actions in Settings → Stylus buttons.\n\n"
   +"STEP 7 — Calibration: if ink is offset from the pen tip, run Calibration and save (stored per orientation).\n\n"
   +"STEP 8 — Best profile: Settings → Deco 640 profile → Best writing (natural pressure, light smoothing, tilt ink, palm rejection, low-latency prediction). Use Exam symbols for exact maths, or Stylus-only if your palm still marks.\n\n"
   +"USB OTG TROUBLESHOOTING:\n• Use the supplied USB-to-USB-C OTG adapter directly first; remove hubs.\n• Reseat both ends and try the adapter the other way if it fits.\n• Charge the Galaxy A07; the phone powers the Deco.\n• Restart phone with Deco connected, then reopen setup.\n• Test the adapter with a USB mouse/flash drive to prove OTG works.\n• A powered USB-C hub may help battery, but charging + OTG together is hub/phone dependent.\n• If Diagnostics says finger/mouse instead of stylus, Android is not exposing pen data; writing still works, but pressure/tilt/buttons cannot be invented by the app.\n\n"
   +"Honest limit: XPPen lists 16,384 pressure levels + 60° tilt for the hardware, but the Galaxy A07 Android input stack decides what this app receives. Diagnostics shows the real values; nothing is simulated.";
  new AlertDialog.Builder(this).setTitle("XP-Pen Deco 640 setup").setMessage(msg)
   .setPositiveButton("Test on board",(d,w)->{showHome(false);setTool("pen");toast("Write a test stroke, then open Diagnostics");})
   .setNeutralButton("Best profile",(d,w)->applyDecoProfile("best"))
   .setNegativeButton("Calibration",(d,w)->calibrationDialog()).show();
 }
 void applyDecoProfile(String profile){
  board.decoProfile=profile;board.pressureOn=true;board.palmReject=true;board.predictionOn=true;
  if(profile.equals("exam")){board.pressureCurve="firm";board.smoothing=1;board.tiltOn=false;board.stylusOnly=false;board.stabilization=1;board.guidesOn=false;board.baselineSnap=false;}
  else if(profile.equals("sketch")){board.pressureCurve="soft";board.smoothing=2;board.tiltOn=true;board.stylusOnly=false;board.stabilization=3;board.guidesOn=false;board.baselineSnap=false;}
  else if(profile.equals("stylus-only")){board.pressureCurve="natural";board.smoothing=1;board.tiltOn=true;board.stylusOnly=true;board.stabilization=1;board.guidesOn=false;board.baselineSnap=false;}
  else{board.decoProfile="best";board.pressureCurve="natural";board.smoothing=1;board.tiltOn=true;board.stylusOnly=false;board.stabilization=1;board.guidesOn=false;board.baselineSnap=false;}
  prefs().edit().putString("decoProfile",board.decoProfile).putBoolean("pressure",true).putString("pressureCurve",board.pressureCurve)
   .putInt("smoothing",board.smoothing).putBoolean("palmReject",true).putBoolean("stylusOnly",board.stylusOnly)
   .putBoolean("tiltOn",board.tiltOn).putBoolean("predictionOn",true).putInt("stabilization",board.stabilization).putBoolean("guidesOn",board.guidesOn).putBoolean("baselineSnap",board.baselineSnap).apply();
  board.invalidate();toast("Deco 640 profile: "+board.decoProfile);
 }
 void decoProfileDialog(){
  String[] opts={"Best writing — natural ink, no selection box, no auto-align, natural pressure, tilt",
   "Exam symbols — natural exact writing, firmer pressure, tilt off, no auto-align",
   "Sketch / shading — soft pressure, strong smoothing, tilt on",
   "Stylus-only — palm cannot draw; two fingers still pan/zoom"};
  String[] vals={"best","exam","sketch","stylus-only"};
  new AlertDialog.Builder(this).setTitle("Deco 640 profile (current: "+board.decoProfile+")")
   .setItems(opts,(d,w)->applyDecoProfile(vals[w])).setNegativeButton("Cancel",null).show();
 }
 void loadCalibration(){
  boolean land=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
  String k=land?"calibLand":"calibPort";
  board.calibX=prefs().getFloat(k+"X",1f);board.calibY=prefs().getFloat(k+"Y",1f);
  board.calibOffX=prefs().getFloat(k+"OffX",0f);board.calibOffY=prefs().getFloat(k+"OffY",0f);
 }
 void saveCalibration(){
  boolean land=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
  String k=land?"calibLand":"calibPort";
  prefs().edit().putFloat(k+"X",board.calibX).putFloat(k+"Y",board.calibY).putFloat(k+"OffX",board.calibOffX).putFloat(k+"OffY",board.calibOffY).apply();
 }
 void calibrationDialog(){
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
  TextView t=new TextView(this);t.setText("Adjust only if stylus position is offset from where ink appears. Defaults: scale 1.00, offset 0.");layout.addView(t);
  SeekBar sx=new SeekBar(this);sx.setMax(40);sx.setProgress((int)((board.calibX-0.8f)*100));layout.addView(labelled("Horizontal scale",sx));
  SeekBar sy=new SeekBar(this);sy.setMax(40);sy.setProgress((int)((board.calibY-0.8f)*100));layout.addView(labelled("Vertical scale",sy));
  SeekBar ox=new SeekBar(this);ox.setMax(200);ox.setProgress((int)board.calibOffX+100);layout.addView(labelled("Horizontal offset",ox));
  SeekBar oy=new SeekBar(this);oy.setMax(200);oy.setProgress((int)board.calibOffY+100);layout.addView(labelled("Vertical offset",oy));
  new AlertDialog.Builder(this).setTitle("Stylus calibration").setView(layout)
   .setPositiveButton("Apply & save",(d,w)->{board.calibX=0.8f+sx.getProgress()/100f;board.calibY=0.8f+sy.getProgress()/100f;board.calibOffX=ox.getProgress()-100;board.calibOffY=oy.getProgress()-100;saveCalibration();toast("Calibration saved for this orientation");})
   .setNeutralButton("Reset",(d,w)->{board.calibX=1;board.calibY=1;board.calibOffX=0;board.calibOffY=0;saveCalibration();})
   .setNegativeButton("Cancel",null).show();
 }
 View labelled(String label,View v){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);TextView t=new TextView(this);t.setText(label);l.addView(t);l.addView(v);return l;}
 void applyBarPrefs(){
  // compact: shrink secondary row; left-handed: reverse primary bar order
  if(toolScroll!=null)toolScroll.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(compactBar?44:52)));
  if(primaryBar!=null){ArrayList<View> kids=new ArrayList<>();
   for(int i=0;i<primaryBar.getChildCount();i++)kids.add(primaryBar.getChildAt(i));
   boolean reversed=kids.size()>0&&kids.get(0) instanceof Button&&((Button)kids.get(0)).getText().toString().equals("More");
   if(leftHanded!=reversed){primaryBar.removeAllViews();Collections.reverse(kids);for(View v:kids)primaryBar.addView(v);}}
 }
 void settingsDialog(){
  String[] acts={
   "Theme: "+(dark?"Dark":"Light")+" (tap to switch)",
   "High contrast: "+(highContrast?"On":"Off"),
   "Compact toolbar: "+(compactBar?"On":"Off"),
   "Left-handed primary bar: "+(leftHanded?"On (More on left)":"Off"),
   "Pressure curve: "+board.pressureCurve+(board.pressureOn?"":" (pressure off)"),
   "Ink smoothing: "+(board.smoothing==0?"Off":board.smoothing==1?"Light (recommended)":"Strong"),
   "Eraser: "+board.eraserMode+" mode, size "+Math.round(board.eraserSize),
   "Palm rejection (stylus priority): "+(board.palmReject?"On":"Off"),
   "Stylus-only writing (finger pans only): "+(board.stylusOnly?"On":"Off"),
   "Shape recognition suggestions (off while writing by default): "+(board.recognizeShapes?"On":"Off"),
   "Stylus buttons: 1="+board.btn1Action+", 2="+board.btn2Action,
   "Calculator angle mode: "+(Expr.degMode?"Degrees":"Radians"),
   "Grid spacing",
   "Deco 640 setup wizard",
   "Check for updates (GitHub)",
   "Keyboard & XP-Pen shortcuts",
   "Deco 640 profile: "+board.decoProfile,
   "Tilt ink (broader when pen tilts): "+(board.tiltOn?"On":"Off"),
   "Low-latency ink prediction: "+(board.predictionOn?"On":"Off"),
   "Writing stabilization: "+(board.stabilization==0?"Off":board.stabilization==1?"Light (recommended, natural)":board.stabilization==2?"Neat":"Extra steady"),
   "Handwriting guides (lines + margin): "+(board.guidesOn?"On":"Off"),
   "Auto-align writing when pen lifts (off = writing stays where you put it): "+(board.baselineSnap?"On":"Off"),
   "Guide line spacing: "+Math.round(board.guideSpacing),
   "Full-screen writing (hide phone bars): "+(fullScreenWriting?"On":"Off"),
   "Auto-hide page controls while writing: "+(autoHideOverlays?"On":"Off"),
   "Palm guard (bottom/edge finger rest ignored, Deco still writes): "+(board.palmGuard?"On":"Off"),
   "Landscape only — large writing board: "+(landscapeOnly?"On (recommended)":"Off — rotate freely"),
   "Laptop mode — clean student view, large board",
   "Student view — hide all controls: "+(studentView?"On":"Off"),
   "Help & guides (offline)",
   FocusModeLogic.statusLabel(teachFocusEnabled,teachFocusActive,focusPermissionGranted(),teachFocusEmergency)+" — allow Do Not Disturb access (once)",
   "About & limitations"};
  new AlertDialog.Builder(this).setTitle("Settings").setItems(acts,(d,w)->{
   switch(w){
    case 0:dark=!dark;prefs().edit().putBoolean("dark",dark).apply();applyTheme();toast(dark?"Dark theme":"Light theme");break;
    case 1:highContrast=!highContrast;board.highContrast=highContrast;prefs().edit().putBoolean("highContrast",highContrast).apply();applyTheme();break;
    case 2:compactBar=!compactBar;prefs().edit().putBoolean("compactBar",compactBar).apply();applyBarPrefs();break;
    case 3:leftHanded=!leftHanded;prefs().edit().putBoolean("leftHanded",leftHanded).apply();applyBarPrefs();applyOrientationLayout();break;
    case 4:pressureDialog();break;
    case 5:{String[] opts={"Off — raw points","Light — quadratic smoothing (recommended)","Strong — extra averaging"};
      new AlertDialog.Builder(this).setTitle("Ink smoothing").setItems(opts,(dd,ww)->{board.smoothing=ww;prefs().edit().putInt("smoothing",ww).apply();board.invalidate();toast(opts[ww]);}).show();break;}
    case 6:eraserDialog();break;
    case 7:board.palmReject=!board.palmReject;prefs().edit().putBoolean("palmReject",board.palmReject).apply();toast("Palm rejection "+(board.palmReject?"on — finger ignored while stylus writes":"off"));break;
    case 8:board.stylusOnly=!board.stylusOnly;prefs().edit().putBoolean("stylusOnly",board.stylusOnly).apply();toast(board.stylusOnly?"Stylus-only writing on":"Finger writing allowed");break;
    case 9:board.recognizeShapes=!board.recognizeShapes;prefs().edit().putBoolean("recognize",board.recognizeShapes).apply();toast("Shape recognition "+(board.recognizeShapes?"on — you accept or reject each suggestion":"off"));break;
    case 10:stylusButtonsDialog();break;
    case 11:Expr.degMode=!Expr.degMode;prefs().edit().putBoolean("degMode",Expr.degMode).apply();toast(Expr.degMode?"Degrees mode":"Radians mode");break;
    case 12:{SeekBar s=new SeekBar(this);s.setMax(120);s.setProgress((int)board.grid);new AlertDialog.Builder(this).setTitle("Grid spacing").setView(s).setPositiveButton("Done",(dd,ww)->{board.grid=Math.max(16,s.getProgress());prefs().edit().putFloat("grid",board.grid).apply();board.invalidate();}).show();break;}
    case 13:decoWizard();break;
    case 14:checkUpdates(true);break;
    case 15:new AlertDialog.Builder(this).setTitle("Shortcuts").setMessage("XP-Pen Deco 640 (where Android exposes buttons):\n• Button 1: "+board.btn1Action+"\n• Button 2: "+board.btn2Action+"\n• Eraser end (if exposed): erases\n\nKeyboard (Bluetooth/USB):\nCtrl+Z undo • Ctrl+Y redo\nP pen • E eraser • S select • L laser\nCtrl+S save now • Ctrl+T timer\n+ / − zoom • F fit page").setPositiveButton("OK",null).show();break;
    case 16:decoProfileDialog();break;
    case 17:board.tiltOn=!board.tiltOn;prefs().edit().putBoolean("tiltOn",board.tiltOn).apply();board.invalidate();toast("Tilt ink "+(board.tiltOn?"on":"off"));break;
    case 18:board.predictionOn=!board.predictionOn;prefs().edit().putBoolean("predictionOn",board.predictionOn).apply();board.invalidate();toast("Ink prediction "+(board.predictionOn?"on":"off"));break;
    case 19:{String[] opts={"Off — raw pen","Light — natural (recommended)","Neat — steadier, more lag","Extra steady — slow careful writing"};
      new AlertDialog.Builder(this).setTitle("Writing stabilization").setItems(opts,(dd,ww)->{board.stabilization=ww;prefs().edit().putInt("stabilization",ww).apply();board.invalidate();toast(opts[ww]);}).show();break;}
    case 20:board.guidesOn=!board.guidesOn;prefs().edit().putBoolean("guidesOn",board.guidesOn).apply();board.invalidate();toast("Handwriting guides "+(board.guidesOn?"on":"off"));break;
    case 21:board.baselineSnap=!board.baselineSnap;prefs().edit().putBoolean("baselineSnap",board.baselineSnap).apply();board.invalidate();toast("Auto-align "+(board.baselineSnap?"on — writing moves to lines when pen lifts":"off — writing stays where you put it"));break;
    case 22:{SeekBar s=new SeekBar(this);s.setMax(80);s.setProgress(Math.max(0,(int)board.guideSpacing-40));new AlertDialog.Builder(this).setTitle("Guide line spacing").setView(s).setPositiveButton("Done",(dd,ww)->{board.guideSpacing=40+s.getProgress();prefs().edit().putFloat("guideSpacing",board.guideSpacing).apply();board.invalidate();}).show();break;}
    case 23:fullScreenWriting=!fullScreenWriting;prefs().edit().putBoolean("fullScreenWriting",fullScreenWriting).apply();applyImmersive();toast(fullScreenWriting?"Full-screen writing on — swipe from edge for phone bars":"Full-screen writing off");break;
    case 24:autoHideOverlays=!autoHideOverlays;prefs().edit().putBoolean("autoHideOverlays",autoHideOverlays).apply();toast(autoHideOverlays?"Page controls hide while you write":"Page controls stay visible");break;
    case 25:board.palmGuard=!board.palmGuard;prefs().edit().putBoolean("palmGuard",board.palmGuard).apply();toast(board.palmGuard?"Palm guard on — rest your palm, Deco still writes":"Palm guard off");break;
    case 26:landscapeOnly=!landscapeOnly;prefs().edit().putBoolean("landscapeOnly",landscapeOnly).apply();applyOrientationRequest();toast(landscapeOnly?"Landscape only — large writing board":"Rotation free — turn phone sideways for large writing");break;
    case 27:laptopModeDialog();break;
    case 28:setStudentView(!studentView);break;
    case 29:helpDialog();break;
    case 30:teachFocusDialog();break;
    default:new AlertDialog.Builder(this).setTitle("About").setMessage("Teaching Studio v"+VERSION_NAME+" — offline, no account, no subscription.\n\nHonest limitations:\n• Deco 640 pressure/tilt/buttons/hover depend on Android driver exposure; check Diagnostics.\n• PDF text search works only when the PDF has an extractable text layer; scanned PDFs have none.\n• PPTX imports slide text only; export slides to PDF for exact layout/images.\n• Recording captures screen + microphone; Meet/Zoom internal audio is not captured.\n• Handwriting-to-text recognition is not included (needs a large model); shape recognition is optional and you accept/reject it.\n• Google Meet: this app opens your saved link/code and cleans the board, but Android/Meet control joining and Share screen confirmation. The live overlay is inside Teaching Studio, not over Meet; participants/chat and Meet internal audio are not accessible.\n\nPhone check by Praise is final proof on Galaxy A07 + Deco 640.").setPositiveButton("OK",null).show();
   }}).show();
 }
 void pressureDialog(){
  String[] opts={"Off — fixed width","Natural","Soft — light touch gives wider line","Firm — press harder for width","Custom exponent…"};
  new AlertDialog.Builder(this).setTitle("Pressure curve (applies only if Android reports real pressure)").setItems(opts,(d,w)->{
   if(w==0){board.pressureOn=false;board.pressureCurve="off";}
   else if(w==4){SeekBar s=new SeekBar(this);s.setMax(250);s.setProgress(Math.round(board.pressureExp*100));s.setContentDescription("Custom pressure exponent");
    new AlertDialog.Builder(this).setTitle("Custom exponent (0.3 soft … 2.5 firm)").setView(s)
     .setPositiveButton("Use",(dd,ww)->{board.pressureOn=true;board.pressureCurve="custom";board.pressureExp=Math.max(0.3f,s.getProgress()/100f);
       prefs().edit().putBoolean("pressure",true).putString("pressureCurve","custom").putFloat("pressureExp",board.pressureExp).apply();toast("Custom pressure curve");})
     .setNegativeButton("Cancel",null).show();return;}
   else{board.pressureOn=true;board.pressureCurve=w==1?"natural":w==2?"soft":"firm";}
   prefs().edit().putBoolean("pressure",board.pressureOn).putString("pressureCurve",board.pressureCurve).apply();
   toast("Pressure: "+board.pressureCurve);
  }).show();
 }
 void stylusButtonsDialog(){
  String[] actions={"toggle-eraser","undo","redo","laser","select","pen","next-page","prev-page","fit","none"};
  String[] labels={"Toggle Pen/Eraser","Undo","Redo","Laser pointer","Select tool","Pen","Next page","Previous page","Fit page","Do nothing"};
  new AlertDialog.Builder(this).setTitle("Stylus button 1 action").setItems(labels,(d,w)->{
   board.btn1Action=actions[w];prefs().edit().putString("btn1",actions[w]).apply();
   new AlertDialog.Builder(this).setTitle("Stylus button 2 action").setItems(labels,(dd,ww)->{
    board.btn2Action=actions[ww];prefs().edit().putString("btn2",actions[ww]).apply();
    toast("Buttons set (work only if Android exposes them — see Diagnostics)");}).show();
  }).show();
 }
 public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);loadCalibration();applyOrientationLayout();applyImmersive();if(!live&&!focusMode)applyChrome();board.invalidate();}
 protected void onResume(){super.onResume();applyOrientationRequest();applyImmersive();if((cleanRec||live||studentView||focusMode)&&teachFocusEnabled&&!teachFocusActive)startTeachingFocus();refreshFocusUi();
  if(live&&meetLaunched){meetLaunched=false;liveChip.setText("● LIVE — back on board");toast("Back on board — if Meet is sharing, students see this screen");}
 }
 protected void onPause(){super.onPause();saveLesson();}
 protected void onDestroy(){saveLesson();if(!RecordingService.recording&&!BoardRecorder.recording)stopTeachingFocus(true);if(voiceRecording)stopVoice();if(voicePlayer!=null)voicePlayer.release();if(timerTick!=null)handler.removeCallbacks(timerTick);super.onDestroy();}

 String fmtTime(long ms){long sec=Math.max(0,ms/1000);return String.format(Locale.US,"%d:%02d",sec/60,sec%60);}
 public boolean onKeyDown(int code,KeyEvent e){
  boolean ctrl=e.isCtrlPressed();
  if(ctrl&&code==KeyEvent.KEYCODE_Z){board.undo();return true;}
  if(ctrl&&code==KeyEvent.KEYCODE_Y){board.redo();return true;}
  if(ctrl&&code==KeyEvent.KEYCODE_S){saveLesson();toast("Saved");return true;}
  if(ctrl&&code==KeyEvent.KEYCODE_T){timerDialog();return true;}
  if(!ctrl){switch(code){
   case KeyEvent.KEYCODE_P:setTool("pen");return true;
   case KeyEvent.KEYCODE_E:setTool("eraser");return true;
   case KeyEvent.KEYCODE_S:setTool("select");return true;
   case KeyEvent.KEYCODE_L:setTool("laser");return true;
   case KeyEvent.KEYCODE_F:board.fit();updateLabels();return true;
   case KeyEvent.KEYCODE_EQUALS:case KeyEvent.KEYCODE_PLUS:board.scale=Math.min(8,board.scale*1.25f);board.invalidate();updateLabels();return true;
   case KeyEvent.KEYCODE_MINUS:board.scale=Math.max(0.15f,board.scale/1.25f);board.invalidate();updateLabels();return true;
  }}
  return super.onKeyDown(code,e);
 }
 void lessonDetailsDialog(){
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(8),dp(4),dp(8),dp(4));
  EditText titleIn=new EditText(this);titleIn.setHint("Lesson title");titleIn.setText(board.lesson.title);form.addView(titleIn);
  EditText studentIn=new EditText(this);studentIn.setHint("Student name");studentIn.setText(board.lesson.student);form.addView(studentIn);
  String[] subjects={"Mathematics","Physics","Chemistry","General Science","Other"};final int[] sel={0};
  for(int i=0;i<subjects.length;i++)if(subjects[i].equals(board.lesson.subject))sel[0]=i;
  new AlertDialog.Builder(this).setTitle("Lesson details").setView(form).setSingleChoiceItems(subjects,sel[0],(d,w)->sel[0]=w)
   .setPositiveButton("Save",(d,w)->{String t=titleIn.getText().toString().trim();if(!t.isEmpty())board.lesson.title=t;board.lesson.student=studentIn.getText().toString().trim();board.lesson.subject=subjects[sel[0]];updateLabels();saveLesson();toast("Lesson details saved");})
   .setNegativeButton("Cancel",null).show();
 }
 void timerDialog(){
  String[] acts={"Countdown 5 minutes","Countdown 10 minutes","Countdown 15 minutes","Countdown 20 minutes","Countdown 30 minutes","Countdown 45 minutes","Countdown 60 minutes","Countdown 1 minute","Countdown 2 minutes","Custom minutes…","Name this timer…","Stopwatch (count up)","Pause / resume","Reset / hide timer"};
  new AlertDialog.Builder(this).setTitle("Lesson timer"+(timerName.isEmpty()?"":" — "+timerName)).setItems(acts,(d,w)->{
   int[] mins={5,10,15,20,30,45,60,1,2};
   if(w<9)startCountdown(mins[w]*60L*1000);
   else if(w==9){EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_NUMBER);e.setHint("Minutes, e.g. 20");
    new AlertDialog.Builder(this).setTitle("Custom countdown").setView(e).setPositiveButton("Start",(dd,ww)->{try{startCountdown(Long.parseLong(e.getText().toString().trim())*60000);}catch(Exception ex){toast("Enter minutes as a number");}}).setNegativeButton("Cancel",null).show();}
   else if(w==10){EditText e=new EditText(this);e.setText(timerName);e.setHint("e.g. Classwork, Test, Break");
    new AlertDialog.Builder(this).setTitle("Timer name").setView(e).setPositiveButton("Save",(dd,ww)->{timerName=e.getText().toString().trim();toast(timerName.isEmpty()?"Timer name cleared":"Timer: "+timerName);}).setNegativeButton("Cancel",null).show();}
   else if(w==11){countUp=true;countElapsed=0;countStart=System.currentTimeMillis();timerRunning=true;timerView.setVisibility(View.VISIBLE);tickTimer();toast("Stopwatch running — tap timer to pause");}
   else if(w==12)pauseResumeTimer();
   else{timerRunning=false;timerView.setVisibility(View.GONE);if(timerTick!=null)handler.removeCallbacks(timerTick);}
  }).show();
 }
 String timerPrefix(){return timerName.isEmpty()?"":timerName+"  ";}
 void startCountdown(long ms){countUp=false;timerLeft=ms;timerEnd=System.currentTimeMillis()+ms;timerRunning=true;timerView.setVisibility(View.VISIBLE);tickTimer();toast("Countdown started");}
 void pauseResumeTimer(){
  if(timerRunning){timerRunning=false;if(countUp)countElapsed+=System.currentTimeMillis()-countStart;else timerLeft=Math.max(0,timerEnd-System.currentTimeMillis());if(timerTick!=null)handler.removeCallbacks(timerTick);timerView.setText(timerView.getText()+"  ❚❚");}
  else if(timerView.getVisibility()==View.VISIBLE){timerRunning=true;if(countUp)countStart=System.currentTimeMillis();else timerEnd=System.currentTimeMillis()+timerLeft;tickTimer();}
 }
 void tickTimer(){
  if(timerTick!=null)handler.removeCallbacks(timerTick);
  timerTick=()->{
   if(!timerRunning)return;
   if(countUp){timerView.setText(timerPrefix()+"⏱ "+fmtTime(countElapsed+System.currentTimeMillis()-countStart));handler.postDelayed(timerTick,500);return;}
   long left=timerEnd-System.currentTimeMillis();
   if(left<=0){timerRunning=false;timerView.setText(timerPrefix()+"⏰ Time up!");timerView.setBackground(chip(Color.rgb(198,40,40)));
    try{android.os.Vibrator vib=(android.os.Vibrator)getSystemService(VIBRATOR_SERVICE);if(vib!=null)vib.vibrate(android.os.VibrationEffect.createWaveform(new long[]{0,400,200,400},-1));}catch(Exception ignored){}
    try{ToneGenerator tg=new ToneGenerator(AudioManager.STREAM_ALARM,90);tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD,1200);}catch(Exception ignored){}
    toast("Time up!");return;}
   timerView.setBackground(chip(left<60000?Color.rgb(198,40,40):Color.argb(220,13,27,48)));
   timerView.setText(timerPrefix()+"⏳ "+fmtTime(left));handler.postDelayed(timerTick,250);
  };
  handler.post(timerTick);
 }
 void splitDialog(){
  if(board.lesson.pages.size()<2){toast("Add a second page first — Split shows it as reference");return;}
  ArrayList<String> acts=new ArrayList<>();
  acts.add(board.split?"Turn split screen OFF":"Turn split screen ON (reference page on right)");
  for(int i=0;i<board.lesson.pages.size();i++)acts.add("Reference: page "+(i+1)+(i==board.lesson.current?" (current page)":""));
  acts.add("Swap: teach on reference page");
  acts.add("Reference panel width… ("+Math.round((1-board.splitFrac)*100)+"% for reference)");
  acts.add("Reference zoom: "+Math.round(board.splitZoom*100)+"% — tap to change");
  String[] arr=acts.toArray(new String[0]);
  new AlertDialog.Builder(this).setTitle("Split screen").setItems(arr,(d,w)->{
   if(w==0){board.split=!board.split;if(board.split&&board.splitPage==board.lesson.current)board.splitPage=(board.lesson.current+1)%board.lesson.pages.size();}
   else if(w==arr.length-3){int ref=board.splitPage;board.splitPage=board.lesson.current;board.lesson.current=ref;board.split=true;updateLabels();scheduleSave();}
   else if(w==arr.length-2){SeekBar s=new SeekBar(this);s.setMax(40);s.setProgress(Math.round((board.splitFrac-0.35f)*100));s.setContentDescription("Teaching panel width");
    new AlertDialog.Builder(this).setTitle("Teaching panel width (35–75%)").setView(s)
     .setPositiveButton("Apply",(dd,ww)->{board.splitFrac=0.35f+s.getProgress()/100f;board.split=true;prefs().edit().putFloat("splitFrac",board.splitFrac).apply();board.invalidate();}).show();return;}
   else if(w==arr.length-1){board.splitZoom=board.splitZoom>=2f?0.75f:board.splitZoom+0.25f;board.split=true;prefs().edit().putFloat("splitZoom",board.splitZoom).apply();toast("Reference zoom "+Math.round(board.splitZoom*100)+"%");}
   else{board.splitPage=w-1;board.split=true;}
   board.invalidate();showHome(false);toast(board.split?"Split on — write on the left, reference on the right":"Split off");
  }).show();
 }
 void formulaDialog(){
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(10),dp(6),dp(10),dp(6));
  EditText search=new EditText(this);search.setHint("Search formulae (e.g. quadratic, ohm, moles, probability)");search.setContentDescription("Search formulae");layout.addView(search);
  ListView list=new ListView(this);layout.addView(list,new LinearLayout.LayoutParams(-1,dp(420)));
  ArrayList<String[]> rows=new ArrayList<>();
  ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>());
  list.setAdapter(adapter);
  Runnable refresh=()->{rows.clear();adapter.clear();
   for(String[] f:Data.searchFormulas(search.getText().toString())){rows.add(f);adapter.add(f[0]+" — "+f[1]+": "+f[2]);}
   adapter.notifyDataSetChanged();};
  refresh.run();
  search.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){refresh.run();}
   public void afterTextChanged(android.text.Editable s){}});
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Formula library — tap to insert").setView(layout).setNegativeButton("Close",null).create();
  list.setOnItemClickListener((parent,view,pos,id)->{String[] f=rows.get(pos);
   String text=f[1]+"\n"+f[2]+(f[3].isEmpty()?"":"\n"+f[3])+(f[4].isEmpty()?"":"\nExample: "+f[4]);
   board.insertText(text,40);setTool("select");showHome(false);dlg.dismiss();});
  dlg.show();
 }
 void loadCustomQuestions(){
  customQs.clear();
  try{File f=new File(getFilesDir(),"custom-questions.txt");if(!f.exists())return;
   for(String line:readFile(f).split("\n")){if(line.trim().isEmpty())continue;Analysis.Q q=Analysis.Q.deserialize(line);if(q!=null)customQs.add(q);}
  }catch(Exception e){}
 }
 void saveCustomQuestions(){
  try{StringBuilder b=new StringBuilder();for(Analysis.Q q:customQs)b.append(q.serialize()).append("\n");
   File tmp=new File(getFilesDir(),"custom-questions.tmp");FileOutputStream o=new FileOutputStream(tmp);o.write(b.toString().getBytes("UTF-8"));o.close();
   tmp.renameTo(new File(getFilesDir(),"custom-questions.txt"));}catch(Exception e){}
 }
 void importQuestionFile(Uri uri)throws Exception{
  File f=copyUri(uri,".txt");String name=f.getName();
  try{android.database.Cursor c=getContentResolver().query(uri,null,null,null,null);
   if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);if(i>=0)name=c.getString(i);c.close();}}catch(Exception e){}
  List<Analysis.Q> imported=Analysis.importQuestions(readFile(f),name);
  if(imported.isEmpty()){toast("No questions found. See Help → Question import format.");return;}
  customQs.addAll(imported);saveCustomQuestions();
  toast(imported.size()+" question(s) imported as your custom questions");
  questionDialog();
 }
 void questionDialog(){
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(10),dp(6),dp(10),dp(6));
  EditText search=new EditText(this);search.setHint("Search topic or question text");search.setContentDescription("Search questions");layout.addView(search);
  LinearLayout filters=new LinearLayout(this);filters.setOrientation(LinearLayout.HORIZONTAL);
  Spinner subject=new Spinner(this);subject.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
   new String[]{"All subjects","Mathematics","Further Mathematics","Physics","Chemistry"}));
  Spinner exam=new Spinner(this);exam.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
   new String[]{"All exams","WAEC","NECO","JAMB","IGCSE","GCSE","A-Level","Custom"}));
  Spinner diff=new Spinner(this);diff.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
   new String[]{"Any difficulty","Easy","Medium","Hard"}));
  filters.addView(subject,new LinearLayout.LayoutParams(0,-2,1));
  filters.addView(exam,new LinearLayout.LayoutParams(0,-2,1));
  filters.addView(diff,new LinearLayout.LayoutParams(0,-2,1));
  layout.addView(filters);
  CheckBox favOnly=new CheckBox(this);favOnly.setText("Favourites only");layout.addView(favOnly);
  ListView list=new ListView(this);layout.addView(list,new LinearLayout.LayoutParams(-1,dp(380)));
  ArrayList<Analysis.Q> all=new ArrayList<>(Analysis.builtinQuestions());all.addAll(customQs);
  String favs=prefs().getString("favQuestions","");
  for(Analysis.Q q:all)if(!q.custom&&favs.contains("|"+q.question.hashCode()+"|"))q.favourite=true;
  ArrayList<Analysis.Q> rows=new ArrayList<>();
  ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>());
  list.setAdapter(adapter);
  Runnable refresh=()->{rows.clear();adapter.clear();String q=search.getText().toString().toLowerCase(Locale.US).trim();
   String sub=subject.getSelectedItem().toString(),ex=exam.getSelectedItem().toString(),df=diff.getSelectedItem().toString();
   for(Analysis.Q item:all){
    if(!sub.startsWith("All")&&!item.subject.equals(sub))continue;
    if(!ex.startsWith("All")&&!item.exam.contains(ex))continue;
    if(!df.startsWith("Any")&&!item.difficulty.equals(df))continue;
    if(favOnly.isChecked()&&!item.favourite)continue;
    if(!q.isEmpty()&&!(item.question+" "+item.topic+" "+item.subject).toLowerCase(Locale.US).contains(q))continue;
    rows.add(item);
    adapter.add((item.favourite?"★ ":"")+item.subject+" • "+item.exam+" • "+item.topic+" • "+item.difficulty+" • "+item.marks+" mark(s)\n"+item.question);
   }
   if(rows.isEmpty())adapter.add("No questions match — clear filters or import your own.");
   adapter.notifyDataSetChanged();};
  refresh.run();
  search.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){refresh.run();}
   public void afterTextChanged(android.text.Editable s){}});
  AdapterView.OnItemSelectedListener sel=new AdapterView.OnItemSelectedListener(){
   public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){refresh.run();}
   public void onNothingSelected(AdapterView<?> parent){}};
  subject.setOnItemSelectedListener(sel);exam.setOnItemSelectedListener(sel);diff.setOnItemSelectedListener(sel);
  favOnly.setOnCheckedChangeListener((b,checked)->refresh.run());
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Question bank (original practice + your imports)").setView(layout)
   .setNeutralButton("Import my questions…",(d,w)->pickFile(REQ_QUESTION_IMPORT,"*/*"))
   .setNegativeButton("Close",null).create();
  list.setOnItemClickListener((parent,view,pos,id)->{if(pos>=rows.size())return;questionActions(rows.get(pos),dlg);});
  dlg.show();
 }
 void questionActions(Analysis.Q q,AlertDialog parent){
  ArrayList<String> acts=new ArrayList<>(Arrays.asList("Insert question (solution on next page)","Insert question only","Insert worked solution only",
   q.favourite?"Remove from favourites ★":"Save as favourite ★"));
  if(q.custom){acts.add("Edit custom question");acts.add("Delete custom question");}
  String[] arr=acts.toArray(new String[0]);
  new AlertDialog.Builder(this).setTitle(q.subject+" • "+q.topic).setMessage(q.question+"\n\n"+q.exam+" • "+q.difficulty+" • "+q.type+" • "+q.marks+" mark(s)"
    +(q.custom?"\n(Your imported question)":"\n(Original practice in this exam style — not an official past question)"))
   .setItems(arr,(d,w)->{
    if(w==0){board.insertText("Q. "+q.question,44);
     board.pushUndo();Page p=new Page();Obj o=new Obj(Obj.TEXT);o.text="Solution\n"+q.solution;o.x=40;o.y=40;o.w=900;o.h=400;o.textSize=44;p.objs.add(o);
     board.lesson.pages.add(board.lesson.current+1,p);updateLabels();scheduleSave();showHome(false);parent.dismiss();toast("Question on board, solution on next page");}
    else if(w==1){board.insertText("Q. "+q.question,44);showHome(false);parent.dismiss();}
    else if(w==2){board.insertText("Solution\n"+q.solution,44);showHome(false);parent.dismiss();}
    else if(w==3){q.favourite=!q.favourite;
     if(q.custom)saveCustomQuestions();
     else{String favs=prefs().getString("favQuestions","");String key="|"+q.question.hashCode()+"|";
      favs=q.favourite?favs+key:favs.replace(key,"");prefs().edit().putString("favQuestions",favs).apply();}
     toast(q.favourite?"Saved as favourite":"Removed from favourites");parent.dismiss();questionDialog();}
    else if(w==4){LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);
     EditText qe=new EditText(this);qe.setText(q.question);qe.setHint("Question");qe.setMinLines(2);form.addView(qe);
     EditText ae=new EditText(this);ae.setText(q.solution);ae.setHint("Worked solution");ae.setMinLines(2);form.addView(ae);
     EditText te=new EditText(this);te.setText(q.topic);te.setHint("Topic");form.addView(te);
     new AlertDialog.Builder(this).setTitle("Edit custom question").setView(form)
      .setPositiveButton("Save",(dd,ww)->{q.question=qe.getText().toString();q.solution=ae.getText().toString();q.topic=te.getText().toString();saveCustomQuestions();parent.dismiss();questionDialog();})
      .setNegativeButton("Cancel",null).show();}
    else if(w==5)confirm("Delete custom question?","This removes it from your question bank.",()->{customQs.remove(q);saveCustomQuestions();parent.dismiss();questionDialog();});
   }).show();
 }
 void voiceDialog(){
  String[] acts={voiceRecording?"Stop voice note":"Record voice note (microphone) — attaches to this lesson & page","My voice notes — play / rename / export","About voice notes"};
  new AlertDialog.Builder(this).setTitle("Voice notes").setItems(acts,(d,w)->{
   if(w==0){if(voiceRecording)stopVoice();else startVoice();}
   else if(w==1)voiceList();
   else new AlertDialog.Builder(this).setTitle("Voice notes").setMessage("Short audio explanations recorded with the phone microphone, saved offline in the app and attached to the current lesson and page. Rename them, change playback speed, seek, or export/share the M4A. For full lesson video use Record (screen + microphone). No cloud transcription.").setPositiveButton("OK",null).show();
  }).show();
 }
 File voiceDir(){File d=new File(getFilesDir(),"voicenotes");d.mkdirs();return d;}
 File voiceMeta(File f){return new File(voiceDir(),f.getName()+".meta");}
 String[] readVoiceMeta(File f){
  // name, lessonTitle, page
  try{File m=voiceMeta(f);if(m.exists()){String[] a=readFile(m).split("\n",-1);if(a.length>=3)return a;}}catch(Exception e){}
  return new String[]{"", "", ""};
 }
 void writeVoiceMeta(File f,String name,String lesson,int page){
  try{FileOutputStream o=new FileOutputStream(voiceMeta(f));o.write((name+"\n"+lesson+"\n"+page).getBytes("UTF-8"));o.close();}catch(Exception e){}
 }
 MediaRecorder makeVoiceRecorder(int source)throws Exception{
  MediaRecorder r=new MediaRecorder();r.setAudioSource(source);
  r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
  r.setAudioEncodingBitRate(96000);r.setAudioSamplingRate(44100);r.setOutputFile(voiceFile.getAbsolutePath());
  r.prepare();return r;
 }
 void startVoice(){
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},REQ_VOICE_PERM);toast("Allow microphone, then tap Record again");return;}
  try{voiceFile=new File(voiceDir(),"voice_"+System.currentTimeMillis()+".m4a");
   boolean voiceFallback=false;
   try{voiceRec=makeVoiceRecorder(RecorderLogic.audioSourceForVoiceMode(recVoiceMode));}
   catch(Exception e1){voiceFallback=recVoiceMode!=RecorderLogic.VOICE_OFF;voiceRec=makeVoiceRecorder(MediaRecorder.AudioSource.MIC);}
   voiceRec.start();voiceRecording=true;
   writeVoiceMeta(voiceFile,"",board.lesson.title,board.lesson.current+1);
   statusView.setText("● Recording voice note ("+(voiceFallback?"basic recording — enhancement unavailable":RecorderLogic.voiceModeLabel(recVoiceMode))+")… tap Voice notes to stop");toast(voiceFallback?"Voice enhancement unavailable — basic recording":"Recording voice note");
  }catch(Exception e){toast("Voice record failed: "+e.getMessage());}
 }
 void stopVoice(){
  try{voiceRec.stop();}catch(Exception e){}try{voiceRec.release();}catch(Exception e){}
  voiceRec=null;voiceRecording=false;statusView.setText("Voice note saved");toast("Voice note saved offline");
 }
 String voiceLabel(File f){
  String[] meta=readVoiceMeta(f);
  SimpleDateFormat df=new SimpleDateFormat("d MMM, h:mm a",Locale.US);
  String name=meta[0].isEmpty()?df.format(new Date(f.lastModified())):meta[0];
  String attach=meta[1].isEmpty()?"":"  •  "+meta[1]+" p."+meta[2];
  return name+attach+"  ("+(f.length()/1024)+" KB)";
 }
 void voiceList(){
  File[] files=voiceDir().listFiles((dir,n)->n.endsWith(".m4a"));
  if(files==null||files.length==0){toast("No voice notes yet");return;}
  Arrays.sort(files,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
  String[] names=new String[files.length];
  for(int i=0;i<files.length;i++)names[i]=voiceLabel(files[i]);
  new AlertDialog.Builder(this).setTitle("Voice notes").setItems(names,(d,w)->voiceActions(files[w])).show();
 }
 void voiceActions(File f){
  String[] acts={"Play / pause with seek & speed","Rename…","Attach to current lesson & page","Export / share M4A","Delete"};
  new AlertDialog.Builder(this).setTitle(voiceLabel(f)).setItems(acts,(d,w)->{
   if(w==0)voicePlayerDialog(f);
   else if(w==1){String[] meta=readVoiceMeta(f);EditText e=new EditText(this);e.setText(meta[0]);e.setHint("Voice note name");
    new AlertDialog.Builder(this).setTitle("Rename voice note").setView(e)
     .setPositiveButton("Save",(dd,ww)->{writeVoiceMeta(f,e.getText().toString().trim(),meta[1],meta[2].isEmpty()?0:Integer.parseInt(meta[2]));toast("Renamed");voiceList();})
     .setNegativeButton("Cancel",null).show();}
   else if(w==2){String[] meta=readVoiceMeta(f);writeVoiceMeta(f,meta[0],board.lesson.title,board.lesson.current+1);toast("Attached to "+board.lesson.title+" page "+(board.lesson.current+1));}
   else if(w==3){try{ContentValues cv=new ContentValues();cv.put(MediaStore.Audio.Media.DISPLAY_NAME,f.getName());
      cv.put(MediaStore.Audio.Media.MIME_TYPE,"audio/mp4");cv.put(MediaStore.Audio.Media.RELATIVE_PATH,"Music/TeachingStudio");
      Uri uri=getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,cv);
      OutputStream out=getContentResolver().openOutputStream(uri);FileInputStream in=new FileInputStream(f);byte[] b=new byte[16384];int n;
      while((n=in.read(b))>0)out.write(b,0,n);in.close();out.close();
      Intent i=new Intent(Intent.ACTION_SEND);i.setType("audio/mp4");i.putExtra(Intent.EXTRA_STREAM,uri);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      startActivity(Intent.createChooser(i,"Share voice note"));}catch(Exception e){toast("Export failed: "+e.getMessage());}}
   else confirm("Delete voice note?","This recording will be deleted from this phone.",()->{f.delete();voiceMeta(f).delete();toast("Deleted");});
  }).show();
 }
 void voicePlayerDialog(File f){
  try{
   if(voicePlayer!=null){voicePlayer.release();voicePlayer=null;}
   voicePlayer=new MediaPlayer();voicePlayer.setDataSource(f.getAbsolutePath());voicePlayer.prepare();
   int duration=voicePlayer.getDuration();
   LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(14),dp(8),dp(14),dp(8));
   TextView pos=new TextView(this);pos.setText("0:00 / "+fmtTime(duration));layout.addView(pos);
   SeekBar seek=new SeekBar(this);seek.setMax(Math.max(1,duration));seek.setContentDescription("Playback position");layout.addView(seek);
   TextView speedLabel=new TextView(this);speedLabel.setText("Speed: 1.0×");layout.addView(speedLabel);
   SeekBar speed=new SeekBar(this);speed.setMax(12);speed.setProgress(4);speed.setContentDescription("Playback speed");layout.addView(speed);
   final boolean[] seeking={false};
   seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onProgressChanged(SeekBar s,int p,boolean fromUser){if(fromUser&&voicePlayer!=null)voicePlayer.seekTo(p);}
    public void onStartTrackingTouch(SeekBar s){seeking[0]=true;}
    public void onStopTrackingTouch(SeekBar s){seeking[0]=false;}});
   speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onProgressChanged(SeekBar s,int p,boolean fromUser){
     float rate=0.5f+p*0.125f;speedLabel.setText("Speed: "+rate+"×");
     try{if(voicePlayer!=null)voicePlayer.setPlaybackParams(voicePlayer.getPlaybackParams().setSpeed(rate));}catch(Exception e){}}
    public void onStartTrackingTouch(SeekBar s){}
    public void onStopTrackingTouch(SeekBar s){}});
   Runnable[] tick=new Runnable[1];
   tick[0]=()->{if(voicePlayer!=null){try{int cur=voicePlayer.getCurrentPosition();
      if(!seeking[0])seek.setProgress(cur);
      pos.setText(fmtTime(cur)+" / "+fmtTime(duration));}catch(Exception e){}
     handler.postDelayed(tick[0],400);}};
   AlertDialog dlg=new AlertDialog.Builder(this).setTitle(voiceLabel(f)).setView(layout)
    .setPositiveButton("Play / Pause",(d,w)->{})
    .setNegativeButton("Close",(d,w)->{handler.removeCallbacks(tick[0]);if(voicePlayer!=null){try{voicePlayer.stop();}catch(Exception e){}voicePlayer.release();voicePlayer=null;}})
    .create();
   dlg.setOnShowListener(d->{
    dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
     if(voicePlayer==null)return;
     if(voicePlayer.isPlaying())voicePlayer.pause();else voicePlayer.start();});
   });
   dlg.show();handler.post(tick[0]);voicePlayer.start();
  }catch(Exception e){toast("Play failed: "+e.getMessage());}
 }
 void sharePdfWhatsApp()throws Exception{
  Uri uri=exportPdf();Intent i=new Intent(Intent.ACTION_SEND);i.setType("application/pdf");
  i.putExtra(Intent.EXTRA_STREAM,uri);i.putExtra(Intent.EXTRA_TEXT,board.lesson.title+" — "+board.lesson.subject+(board.lesson.student.isEmpty()?"":" for "+board.lesson.student));
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setPackage("com.whatsapp");
  try{startActivity(i);}catch(Exception e){i.setPackage(null);startActivity(Intent.createChooser(i,"Send PDF"));}
 }
 void shareImageWhatsApp()throws Exception{
  Uri uri=saveImage(Bitmap.CompressFormat.PNG,"png");Intent i=new Intent(Intent.ACTION_SEND);i.setType("image/png");
  i.putExtra(Intent.EXTRA_STREAM,uri);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setPackage("com.whatsapp");
  try{startActivity(i);}catch(Exception e){i.setPackage(null);startActivity(Intent.createChooser(i,"Send board image"));}
 }
 void importBackup(Uri uri)throws Exception{
  File f=copyUri(uri,".ts");Lesson l=Lesson.parse(readFile(f));
  if(l==null){toast("That file is not a Teaching Studio lesson backup");return;}
  saveLesson();board.setLesson(l);saveLesson();updateLabels();showHome(false);toast("Lesson imported: "+l.title);
 }
 void checkUpdates(boolean manual){
  new Thread(()->{
   try{
    HttpURLConnection con=(HttpURLConnection)new URL(UPDATE_URL).openConnection();
    con.setConnectTimeout(8000);con.setReadTimeout(8000);con.setRequestProperty("User-Agent","TeachingStudio/"+VERSION_NAME);
    BufferedReader br=new BufferedReader(new InputStreamReader(con.getInputStream(),"UTF-8"));
    StringBuilder sb=new StringBuilder();String line;while((line=br.readLine())!=null)sb.append(line);br.close();
    String json=sb.toString();
    int code=Analysis.jsonInt(json,"versionCode");String name=Analysis.jsonStr(json,"versionName");String apk=Analysis.jsonStr(json,"apkB64Url");String notes=Analysis.jsonStr(json,"notes");String sha=Analysis.jsonStr(json,"sha256");
    handler.post(()->{
     if(Analysis.isNewer(code,VERSION_CODE)&&apk!=null&&!apk.isEmpty()){
      new AlertDialog.Builder(this).setTitle("Update available: v"+name)
       .setMessage((notes==null?"":notes+"\n\n")+"Download and install now? Your lessons stay on the phone.")
       .setPositiveButton("Update now",(d,w)->downloadUpdate(apk,sha))
       .setNegativeButton("Later",null).show();
     }else if(manual)toast("Teaching Studio v"+VERSION_NAME+" is up to date");
    });
   }catch(Exception e){if(manual)handler.post(()->toast("Update check failed — check internet and try again"));}
  }).start();
 }
 int jsonInt(String j,String k){try{java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+k+"\"\\s*:\\s*(\\d+)").matcher(j);return m.find()?Integer.parseInt(m.group(1)):-1;}catch(Exception e){return -1;}}
 String jsonStr(String j,String k){try{java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+k+"\"\\s*:\\s*\"([^\"]*)\"").matcher(j);return m.find()?m.group(1):null;}catch(Exception e){return null;}}
 void downloadUpdate(String apkUrl,String expectedSha){
  toast("Downloading update…");
  new Thread(()->{
   try{
    HttpURLConnection con=(HttpURLConnection)new URL(apkUrl).openConnection();
    con.setConnectTimeout(15000);con.setReadTimeout(60000);con.setRequestProperty("User-Agent","TeachingStudio/"+VERSION_NAME);
    InputStream in=con.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;
    while((n=in.read(buf))>0)b.write(buf,0,n);in.close();
    byte[] apk=android.util.Base64.decode(b.toString("UTF-8").replaceAll("\\s",""),android.util.Base64.DEFAULT);
    if(expectedSha!=null&&!expectedSha.isEmpty()&&!Analysis.sha256Hex(apk).equalsIgnoreCase(expectedSha)){
     handler.post(()->toast("Update download failed its SHA-256 check — not installing. Try again on a stable connection."));return;}
    File f=new File(getCacheDir(),"teaching-studio-update.apk");FileOutputStream out=new FileOutputStream(f);out.write(apk);out.close();
    handler.post(()->{
     Uri uri=Uri.parse("content://com.praise.teachingstudio.update/update.apk");
     Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,"application/vnd.android.package-archive");
     i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
     try{startActivity(i);toast("Tap Install to finish updating");}
     catch(Exception e){toast("Allow 'install unknown apps' for Teaching Studio, then check updates again");
      try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}}
    });
   }catch(Exception e){handler.post(()->toast("Update download failed: "+e.getMessage()));}
  }).start();
 }
 public void onBackPressed(){if(cleanRec){cleanBar.setVisibility(View.VISIBLE);cleanEdge.setVisibility(View.GONE);}else if(studentView)setStudentView(false);else if(focusMode)setFocusMode(false);else if(homePanel.getVisibility()==View.VISIBLE)showHome(false);else if(live)setLive(false);else super.onBackPressed();}
 // ---------- v2.0 additions ----------
 void balancerDialog(){
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(10),dp(6),dp(10),dp(6));
  EditText e=new EditText(this);e.setHint("e.g. CH4 + O2 -> CO2 + H2O   or   Fe2O3 + CO -> Fe + CO2");
  e.setText("CH4 + O2 -> CO2 + H2O");e.setContentDescription("Chemical equation to balance");form.addView(e);
  TextView help=new TextView(this);help.setText("Use -> for the arrow, brackets like Ca(OH)2, charges like Fe^3+ or SO4^2-, state symbols (s)(l)(g)(aq) and hydrates CuSO4.5H2O. The result is verified by re-counting every atom before it is shown as balanced.");form.addView(help);
  new AlertDialog.Builder(this).setTitle("Chemical equation editor & balancer").setView(form)
   .setPositiveButton("Balance & verify",(d,w)->{
     Chem.Balance r=Chem.balance(e.getText().toString());
     if(!r.ok){new AlertDialog.Builder(this).setTitle("Not balanced").setMessage(r.message).setPositiveButton("OK",null).show();return;}
     new AlertDialog.Builder(this).setTitle("Balanced ✓").setMessage(r.equation+"\n\n"+r.message)
      .setPositiveButton("Insert on board",(dd,ww)->{board.insertText(r.equation,48);setTool("select");showHome(false);})
      .setNegativeButton("Close",null).show();})
   .setNeutralButton("Format & insert",(d,w)->{board.insertText(Chem.formatFormula(e.getText().toString()),48);setTool("select");showHome(false);})
   .setNegativeButton("Cancel",null).show();
 }
 void chemCalcDialog(){
  String[] acts={"Molar mass & % composition","Moles from mass","Concentration","Dilution (c₁V₁ = c₂V₂)","Empirical formula",
   "Percentage yield","Gas law PV = nRT","Titration","pH / pOH","Electrolysis (Faraday)","Limiting reactant (simple)","Equilibrium Kc (from concentrations)"};
  new AlertDialog.Builder(this).setTitle("Chemistry calculation assistant").setItems(acts,(d,w)->chemCalcForm(w)).show();
 }
 void chemCalcForm(int kind){
  String[][] specs={
   {"Molar mass & % composition","Formula e.g. CaCO3"},
   {"Moles from mass","Formula","Mass (g)"},
   {"Concentration","Moles (mol)","Volume (dm³)"},
   {"Dilution","c₁ (mol/dm³)","V₁ (cm³)","V₂ final (cm³)"},
   {"Empirical formula","Element:% pairs e.g. C:40, H:6.7, O:53.3"},
   {"Percentage yield","Actual yield (g)","Theoretical yield (g)"},
   {"Gas law PV=nRT","Pressure (kPa)","Volume (dm³)","Temperature (K)"},
   {"Titration","Known concentration (mol/dm³)","Known volume (cm³)","Unknown volume (cm³)","Mole ratio known:unknown e.g. 1:2"},
   {"pH / pOH","[H⁺] mol/dm³"},
   {"Electrolysis","Current (A)","Time (s)","Electrons per ion e.g. 2"},
   {"Limiting reactant","Moles of A","Moles of B","Ratio A:B e.g. 1:2"},
   {"Equilibrium Kc","Products [ ] e.g. 0.4^2","Reactants [ ] e.g. 0.2*0.1^3"}};
  String[] spec=specs[kind];
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(10),dp(6),dp(10),dp(6));
  EditText[] inputs=new EditText[spec.length-1];
  for(int i=1;i<spec.length;i++){inputs[i-1]=new EditText(this);inputs[i-1].setHint(spec[i]);inputs[i-1].setContentDescription(spec[i]);form.addView(inputs[i-1]);}
  new AlertDialog.Builder(this).setTitle(spec[0]).setView(form)
   .setPositiveButton("Calculate",(d,w)->{
     String[] v=new String[inputs.length];for(int i=0;i<inputs.length;i++)v[i]=inputs[i].getText().toString().trim();
     String result=chemCompute(kind,v);
     new AlertDialog.Builder(this).setTitle(spec[0]).setMessage(result)
      .setPositiveButton("Insert worked solution",(dd,ww)->{board.insertText(spec[0]+"\n"+result,38);setTool("select");showHome(false);})
      .setNegativeButton("Close",null).show();})
   .setNegativeButton("Cancel",null).show();
 }
 double num(String s){return Double.parseDouble(s.trim());}
 String chemCompute(int kind,String[] v){
  try{
   switch(kind){
    case 0:return Chem.composition(v[0]);
    case 1:{Chem.Formula f=Chem.parseFormula(v[0]);if(f.error!=null)return f.error;
      double mr=f.molarMass(),mass=num(v[1]);
      return Chem.formatFormula(v[0])+"  Mr = "+Expr.fmt(Chem.round(mr,3))+" g/mol\nn = mass / Mr = "+mass+" / "+Expr.fmt(Chem.round(mr,3))+"\n  = "+Expr.fmt(Chem.round(mass/mr,5))+" mol";}
    case 2:{double n=num(v[0]),vol=num(v[1]);if(vol==0)return "Volume cannot be zero.";
      return "c = n / V = "+n+" / "+vol+"\n  = "+Expr.fmt(Chem.round(n/vol,5))+" mol/dm³";}
    case 3:{double c1=num(v[0]),v1=num(v[1]),v2=num(v[2]);if(v2==0)return "Final volume cannot be zero.";
      return "c₁V₁ = c₂V₂\nc₂ = c₁V₁/V₂ = "+c1+" × "+v1+" / "+v2+"\n  = "+Expr.fmt(Chem.round(c1*v1/v2,5))+" mol/dm³";}
    case 4:return Chem.empirical(v[0],true);
    case 5:{double a=num(v[0]),t=num(v[1]);if(t==0)return "Theoretical yield cannot be zero.";
      return "% yield = actual / theoretical × 100\n= "+a+" / "+t+" × 100\n= "+Expr.fmt(Chem.round(a/t*100,2))+"%";}
    case 6:{double p=num(v[0]),vol=num(v[1]),temp=num(v[2]);double R=8.314;
      return "PV = nRT  (P in kPa, V in dm³, R = 8.314)\nn = PV / RT = "+p+" × "+vol+" / (8.314 × "+temp+")\n  = "+Expr.fmt(Chem.round(p*vol/(R*temp),5))+" mol";}
    case 7:{double c=num(v[0]),vKnown=num(v[1]),vUnknown=num(v[2]);
      String[] ratio=v[3].split(":");double rKnown=Double.parseDouble(ratio[0]),rUnknown=Double.parseDouble(ratio[1]);
      double molesKnown=c*vKnown/1000;double molesUnknown=molesKnown*rUnknown/rKnown;
      return "Moles known = cV = "+c+" × "+(vKnown/1000)+" = "+Expr.fmt(Chem.round(molesKnown,6))+" mol\n"
       +"Mole ratio known:unknown = "+v[3]+"\nMoles unknown = "+Expr.fmt(Chem.round(molesUnknown,6))+" mol\n"
       +"c unknown = n/V = "+Expr.fmt(Chem.round(molesUnknown,6))+" / "+(vUnknown/1000)+"\n  = "+Expr.fmt(Chem.round(molesUnknown/(vUnknown/1000),5))+" mol/dm³";}
    case 8:{double h=num(v[0]);if(h<=0)return "[H⁺] must be positive.";
      double ph=-Math.log10(h);
      return "pH = −log[H⁺] = −log("+h+") = "+Expr.fmt(Chem.round(ph,3))+"\npOH = 14 − pH = "+Expr.fmt(Chem.round(14-ph,3))+"  (at 25 °C)";}
    case 9:{double current=num(v[0]),time=num(v[1]),electrons=num(v[2]);
      double charge=current*time,molesE=charge/96500;
      return "Q = It = "+current+" × "+time+" = "+Expr.fmt(charge)+" C\n"
       +"Moles of electrons = Q / 96,500 = "+Expr.fmt(Chem.round(molesE,6))+" mol\n"
       +"Moles of substance (÷ "+electrons+" e⁻ per ion) = "+Expr.fmt(Chem.round(molesE/electrons,6))+" mol";}
    case 10:{double a=num(v[0]),b=num(v[1]);String[] ratio=v[2].split(":");
      double ra=Double.parseDouble(ratio[0]),rb=Double.parseDouble(ratio[1]);
      double aPer=a/ra,bPer=b/rb;
      return "Ratio A:B = "+v[2]+"\nA available per ratio unit: "+Expr.fmt(Chem.round(aPer,5))+"\nB available per ratio unit: "+Expr.fmt(Chem.round(bPer,5))
       +"\nLimiting reactant: "+(aPer<bPer?"A (runs out first)":bPer<aPer?"B (runs out first)":"neither — exactly stoichiometric");}
    case 11:{double products=Expr.eval(v[0],0),reactants=Expr.eval(v[1],0);
      if(reactants==0)return "Reactant concentration product cannot be zero.";
      return "Kc = [products] / [reactants] = "+Expr.fmt(products)+" / "+Expr.fmt(reactants)+"\n  = "+Expr.fmt(Chem.round(products/reactants,5))
       +"\n(Enter powers for coefficients, e.g. NH3: 0.4^2 over N2×H2³: 0.2*0.1^3)";}
   }
  }catch(Exception e){return "Check your numbers — every box needs a value ("+e.getMessage()+").";}
  return "";
 }
 void onboardingDialog(){
  String msg="Welcome to Teaching Studio v"+VERSION_NAME+", Praise.\n\n"
   +"1. Create a lesson: Home → New Whiteboard (title, student, subject). Everything autosaves offline.\n"
   +"2. Write on the board with finger or Deco 640. Pen, Eraser, Colour, Undo, Redo and More are always at the bottom.\n"
   +"3. More opens Fine/Marker/Highlight/Pencil/Brush, Lasso, Select, Pan, Laser, shapes, Size, pages and zoom. Two fingers pan and pinch-zoom.\n"
   +"4. Tools has Maths, Physics and Chemistry toolboxes, the full 118-element periodic table, graphing + scientific calculator, searchable formulae, question bank, equation balancer and chemistry calculations.\n"
   +"5. PDF imports textbook pages to write over; PDF studio has thumbnails, search, bookmarks and selected-page export.\n"
   +"6. Connect the Deco 640 by USB-C OTG, then run the Deco 640 setup wizard (top bar) and check Diagnostics for real pressure/tilt/buttons.\n"
   +"7. One-tap Meet: LIVE Meet → paste link/code → Join Meet + Teach → Share screen in Meet → switch back and teach.\n"
   +"8. Export PNG/JPEG/PDF, send to WhatsApp, or back up the lesson file from Export.\n\n"
   +"No account, no subscription, works offline. Full guides are in Help.";
  new AlertDialog.Builder(this).setTitle("Getting started").setMessage(msg)
   .setPositiveButton("Start teaching",(d,w)->{prefs().edit().putBoolean("onboarded",true).apply();showHome(false);})
   .setNeutralButton("Deco 640 setup",(d,w)->{prefs().edit().putBoolean("onboarded",true).apply();decoWizard();})
   .setNegativeButton("Skip",(d,w)->prefs().edit().putBoolean("onboarded",true).apply()).show();
 }
 void helpDialog(){
  String[] topics={"Getting started","Toolbar guide","Stylus (Deco 640) setup","Selection, lasso & grouping","PDF annotation guide",
   "Recording guide","Laptop mode & Student view","Google Meet teaching guide","Question import format","Keyboard shortcuts","Backup & recovery","Troubleshooting","Offline usage & version"};
  new AlertDialog.Builder(this).setTitle("Help & guides (offline)").setItems(topics,(d,w)->{
   String body;
   switch(w){
    case 0:body="Home → New Whiteboard creates a lesson. Lessons autosave on this phone (atomic write with a backup copy) and reopen from My Lessons. Add pages with More → Add page; duplicate, reorder, bookmark and rename pages from Pages.";break;
    case 1:body="Bottom bar (always visible): Pen, Eraser, Colour, Undo, Redo, More.\nMore row: Lasso, Fine, Marker, Highlight, Pencil, Brush, Select, Pan, Laser, shapes/diagrams, Size, Eraser settings, Selection menu, Text, page navigation, Background, Zoom, Fit, Clear.\nTop bar: Home, New, Lessons, PDF, Slides, Image, Record, LIVE Meet, Export, Tools, Timer, Split, Formulas, Questions, Voice notes, Lesson details, Diagnostics, Settings, Deco 640 setup, PDF studio, Help.\nTwo fingers pan/pinch-zoom anywhere on the board.";break;
    case 2:body="Plug Deco 640 into the Galaxy A07 with the USB-to-USB-C OTG adapter. Run Deco 640 setup (top bar), write a test stroke, then check Diagnostics for the real tool type, pressure, tilt, buttons and hover Android reports. Calibrate per orientation if ink is offset. Settings → Deco 640 profile: Best writing, Exam symbols, Sketch/shading or Stylus-only. Tilt ink, prediction, buttons and palm rejection are adjustable. If pressure stays 1.000, the driver is not exposing pressure — strokes still work at fixed width.";break;
    case 3:body="Select tool: tap an object to move it; drag the bottom-right handle to resize, top handle to rotate. Lasso tool: draw around objects to multi-select, then Selection menu for group/ungroup, align, distribute, duplicate, lock and layer order. Grouped objects select together.";break;
    case 4:body="PDF (top bar) imports pages as board pages you write over. PDF studio: thumbnails, text search (only if the PDF has a text layer — scanned PDFs do not), bookmarks, rotate, reorder, delete, export all or selected pages, share the original PDF. Slides: PDF/images import exactly; PPTX imports editable slide text only (layout/images not preserved — export to PDF for exact slides).";break;
    case 5:body="Record → set quality (480p/720p/1080p/Native), frame rate, microphone, codec, countdown, auto-stop and floating controls, then Start and allow Android's screen-capture prompt. Pause/Resume, chapter Markers and Stop & save from Record, the notification or the floating pill; the timer excludes paused time. MP4 saves to Movies/TeachingStudio named after your lesson; My recordings plays/shares/deletes them. Meet/Zoom internal audio is NOT captured — your microphone is. Voice notes are separate short M4A clips attached to lesson+page, with rename, speed, seek and export.";break;
    case 6:body=StudioTools.laptopChecklist();break;
    case 7:body=StudioTools.meetShareGuide();break;
    case 8:body="Question bank → Import my questions. Three formats:\n\nJSON: [{\"subject\":\"Mathematics\",\"exam\":\"WAEC-style\",\"topic\":\"Algebra\",\"difficulty\":\"Easy\",\"type\":\"Structured\",\"marks\":4,\"question\":\"...\",\"solution\":\"...\"}]\n\nCSV columns: subject,exam,topic,difficulty,type,marks,question,solution (quote fields containing commas; header row optional).\n\nText blocks separated by a blank line:\nSubject: Physics\nExam: JAMB-style\nTopic: Waves\nDifficulty: Easy\nMarks: 2\nQ: ...\nA: ...\n\nImported questions are yours to edit/delete and favourite. Built-in questions are original practice in exam style, not official past questions.";break;
    case 9:body="Ctrl+Z undo • Ctrl+Y redo • Ctrl+S save • Ctrl+T timer • P pen • E eraser • S select • L laser • F fit • +/− zoom. Stylus buttons are configurable in Settings (where Android exposes them).";break;
    case 10:body="Autosave writes a verified temporary file, keeps the previous save as a .bak backup, then replaces the lesson — an interrupted save cannot corrupt the last good copy, and loading falls back to the backup automatically. Export → Backup lesson file shares a portable .teachingstudio file; Import lesson backup restores it (TS1, TS2 and TS3 formats all open). Keep the app signing keystore safe: updates must use the same key to install over this app and keep lessons.";break;
    case 11:body="• Pen/eraser not visible: they are fixed in the side rail (landscape) or bottom bar; tap More for extra tools. The app opens in landscape for large writing — Settings can release rotation.\n• Deco not detected: reseat OTG adapter, try the other cable direction, reopen Deco 640 setup.\n• Ink offset: Diagnostics → Calibration (saved per orientation).\n• Palm marks: Settings → Palm rejection on, or Stylus-only writing.\n• PDF search finds nothing: that PDF is probably scanned images with no text layer.\n• Update will not install: allow 'install unknown apps' for Teaching Studio once; the download is SHA-256 verified before installing.";break;
    default:body="Teaching Studio v"+VERSION_NAME+" (versionCode "+VERSION_CODE+"), package com.praise.teachingstudio. Offline-first: writing, tools, formulae, questions, PDF annotation/export, timers, voice notes and recording work without internet. Internet is only for update checks and sharing. No account, no subscription, no tracking.";
   }
   new AlertDialog.Builder(this).setTitle(topics[w]).setMessage(body).setPositiveButton("OK",null).show();
  }).show();
 }

 // v4.1 slim board slider: very thin track + small round thumb at the
 // extreme right edge, like a radio volume slider. Drag down = further
 // down the board (unlimited, no new page); drag up = previous steps.
 // Tap track below/above thumb = one screen down/up. Long-press = top.
 // Touch strip is only 30dp wide; the rest of the board writes normally.
 class BoardScrollSlider extends View{
  Paint sp=new Paint(Paint.ANTI_ALIAS_FLAG);
  float lastY=0,dragThumbY=-1;boolean dragging=false,moved=false;long downAt=0;
  BoardScrollSlider(Context c){super(c);
   setContentDescription("Board slider. Drag the round thumb down to move down the board, up for previous steps. Long press for top.");
   setFocusable(true);}
  float thumbR(){return dp(11);}
  float trackTop(){return thumbR()+dp(4);}
  float trackBottom(){return Math.max(trackTop()+1,getHeight()-thumbR()-dp(4));}
  float thumbY(){
   if(dragging&&dragThumbY>=0)return Math.max(trackTop(),Math.min(trackBottom(),dragThumbY));
   float f=StudioTools.sliderThumbFraction(board.offY,Math.max(1,board.getHeight()));
   return trackTop()+f*(trackBottom()-trackTop());
  }
  protected void onDraw(Canvas c){
   super.onDraw(c);float cx=getWidth()/2f;
   // slim track
   sp.setStyle(Paint.Style.STROKE);sp.setStrokeCap(Paint.Cap.ROUND);
   sp.setColor(Color.argb(120,13,27,48));sp.setStrokeWidth(dp(5));
   c.drawLine(cx,trackTop(),cx,trackBottom(),sp);
   sp.setColor(Color.argb(200,201,162,39));sp.setStrokeWidth(dp(2));
   c.drawLine(cx,trackTop(),cx,thumbY(),sp);
   // small round thumb with grip lines
   float ty=thumbY(),r=thumbR();
   sp.setStyle(Paint.Style.FILL);sp.setColor(Color.argb(235,13,27,48));
   c.drawCircle(cx,ty,r,sp);
   sp.setStyle(Paint.Style.STROKE);sp.setColor(Color.rgb(201,162,39));sp.setStrokeWidth(dp(2));
   c.drawCircle(cx,ty,r,sp);
   sp.setColor(Color.WHITE);sp.setStrokeWidth(Math.max(1.5f,dp(1)));
   for(int i=-1;i<=1;i++)c.drawLine(cx-r*0.45f,ty+i*r*0.34f,cx+r*0.45f,ty+i*r*0.34f,sp);
  }
  public boolean onTouchEvent(MotionEvent e){
   int a=e.getActionMasked();
   if(a==MotionEvent.ACTION_DOWN){
    dragging=true;moved=false;lastY=e.getY();dragThumbY=e.getY();downAt=System.currentTimeMillis();
    getParent().requestDisallowInterceptTouchEvent(true);invalidate();return true;
   }
   if(a==MotionEvent.ACTION_MOVE&&dragging){
    float dy=e.getY()-lastY;lastY=e.getY();dragThumbY=e.getY();
    if(Math.abs(dy)>0.5f)moved=true;
    board.scrubBoard(dy);invalidate();return true;
   }
   if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
    boolean wasDrag=dragging;dragging=false;dragThumbY=-1;
    if(wasDrag&&a==MotionEvent.ACTION_UP){
     if(System.currentTimeMillis()-downAt>600&&!moved){board.scrollBoardTop();toast("Top of board");}
     else if(!moved){
      // tap on track: page down/up toward the tap
      float ty=thumbY();
      if(e.getY()>ty+thumbR())scrollBoard(1);
      else if(e.getY()<ty-thumbR())scrollBoard(-1);
     }else{
      prefs().edit().putBoolean("continuousScroll",true).apply();
     }
    }
    invalidate();return true;
   }
   return true;
  }
 }
}
