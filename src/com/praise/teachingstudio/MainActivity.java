package com.praise.teachingstudio;
import android.Manifest;import android.app.*;import android.content.*;import android.content.pm.PackageManager;import android.graphics.*;import android.graphics.pdf.*;import android.hardware.input.InputManager;import android.hardware.usb.*;import android.media.projection.MediaProjectionManager;import android.net.Uri;import android.os.*;import android.provider.MediaStore;import android.text.InputType;import android.text.TextUtils;import android.graphics.drawable.GradientDrawable;import android.content.res.Configuration;import android.view.*;import android.widget.*;
import java.io.*;import java.text.SimpleDateFormat;import java.util.*;import java.util.zip.*;import java.net.*;import android.media.*;
public class MainActivity extends Activity{
 BoardView board;TextView titleView,statusView,pageView;LinearLayout topBar,toolBar,primaryBar,homePanel,titleRow;FrameLayout root,boardFrame;HorizontalScrollView topScroll,toolScroll;Button colourBtn,moreBtn;java.util.HashMap<String,Button> toolBtns=new java.util.HashMap<>();String currentTool="pen";boolean moreTools=true;
 boolean dark=true,live=false;Handler handler=new Handler(Looper.getMainLooper());Runnable autosave;
 TextView timerView;long timerEnd=0,timerLeft=0;boolean timerRunning=false,countUp=false;long countStart=0,countElapsed=0;Runnable timerTick;
 MediaRecorder voiceRec;MediaPlayer voicePlayer;File voiceFile;boolean voiceRecording=false;
 static final String UPDATE_URL="https://raw.githubusercontent.com/Thetechfluencer/teaching-studio-android/main/releases/version.json";
 static final int REQ_IMAGE=10,REQ_PDF=11,REQ_SLIDES=12,REQ_RECORD=13,REQ_PERM=14,REQ_IMPORT=15,REQ_VOICE_PERM=16;
 int recordQuality=720;
 protected void onCreate(Bundle b){
  super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  board=new BoardView(this);board.listener=new BoardView.Listener(){public void changed(){scheduleSave();updateLabels();}public void status(String s){statusView.setText(s);}};
  // Vertical layout: bars never overlay the board, status bar or nav bar.
  LinearLayout column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);
  root=new FrameLayout(this);root.addView(column,new FrameLayout.LayoutParams(-1,-1));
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
  toolScroll=wrapScroll(toolBar);column.addView(toolScroll,new LinearLayout.LayoutParams(-1,dp(52)));
  column.addView(primaryBar,new LinearLayout.LayoutParams(-1,dp(60)));
  // Safe insets: keep all chrome clear of status bar, nav bar/gesture bar and cutout.
  root.setOnApplyWindowInsetsListener((v,insets)->{int t=insets.getSystemWindowInsetTop(),bt=insets.getSystemWindowInsetBottom(),l=insets.getSystemWindowInsetLeft(),r=insets.getSystemWindowInsetRight();
   if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){t=Math.max(t,insets.getDisplayCutout().getSafeInsetTop());bt=Math.max(bt,insets.getDisplayCutout().getSafeInsetBottom());l=Math.max(l,insets.getDisplayCutout().getSafeInsetLeft());r=Math.max(r,insets.getDisplayCutout().getSafeInsetRight());}
   v.setPadding(l,t,r,bt);return insets;});
  dark=prefs().getBoolean("dark",true);board.color=prefs().getInt("color",Color.BLACK);board.strokeWidth=prefs().getFloat("size",5);board.grid=prefs().getFloat("grid",48);board.pressureOn=prefs().getBoolean("pressure",true);recordQuality=prefs().getInt("quality",720);
  timerView=new TextView(this);timerView.setTextSize(30);timerView.setTypeface(Typeface.DEFAULT_BOLD);timerView.setTextColor(Color.WHITE);timerView.setBackground(chip(Color.argb(220,13,27,48)));timerView.setPadding(dp(16),dp(6),dp(16),dp(6));timerView.setVisibility(View.GONE);
  FrameLayout.LayoutParams tlp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);tlp.setMargins(dp(8),dp(8),dp(8),dp(8));boardFrame.addView(timerView,tlp);
  timerView.setOnClickListener(v->timerDialog());
  buildBars();buildHome();setContentView(root);applyTheme();
  Lesson last=loadLesson(prefs().getString("lastId",""));
  if(last!=null)board.setLesson(last);else{board.lesson.title="My first lesson";insertWelcome();}
  updateLabels();showHome(true);setTool(prefs().getString("tool","pen"));showHome(true);checkUpdates(false);
 }
 SharedPreferences prefs(){return getSharedPreferences("studio",MODE_PRIVATE);}
 int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 LinearLayout bar(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);l.setPadding(dp(4),dp(4),dp(4),dp(4));return l;}
 GradientDrawable chip(int fill){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(10));g.setStroke(dp(1),Color.argb(90,255,255,255));return g;}
 void styleBtn(Button b,boolean selected){int fill=selected?Color.rgb(0,150,136):(dark?Color.rgb(30,52,84):Color.rgb(214,226,240));b.setBackground(chip(fill));b.setTextColor(selected||dark?Color.WHITE:Color.rgb(13,27,48));}
 void refreshToolButtons(){for(java.util.Map.Entry<String,Button> e:toolBtns.entrySet())styleBtn(e.getValue(),e.getKey().equals(currentTool));if(colourBtn!=null){int c=board.color;colourBtn.setBackground(chip(c));double lum=(0.299*Color.red(c)+0.587*Color.green(c)+0.114*Color.blue(c));colourBtn.setTextColor(lum>150?Color.BLACK:Color.WHITE);}}
 HorizontalScrollView wrapScroll(View v){HorizontalScrollView s=new HorizontalScrollView(this);s.setHorizontalScrollBarEnabled(false);s.addView(v);return s;}
 Button btn(LinearLayout parent,String label,View.OnClickListener click){Button b=new Button(this);b.setText(label);b.setTextSize(13);b.setAllCaps(false);b.setSingleLine(true);b.setMinHeight(dp(44));b.setMinWidth(0);b.setPadding(dp(12),0,dp(12),0);b.setOnClickListener(click);styleBtn(b,false);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(44));lp.setMargins(dp(3),0,dp(3),0);parent.addView(b,lp);return b;}
 Button primaryBtn(String label,View.OnClickListener click){Button b=new Button(this);b.setText(label);b.setTextSize(13);b.setAllCaps(false);b.setSingleLine(true);b.setTypeface(Typeface.DEFAULT_BOLD);b.setMinHeight(dp(52));b.setMinWidth(0);b.setPadding(dp(2),0,dp(2),0);b.setOnClickListener(click);styleBtn(b,false);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(52),1);lp.setMargins(dp(2),0,dp(2),0);primaryBar.addView(b,lp);return b;}
 void buildBars(){
  btn(topBar,"Home",v->showHome(homePanel.getVisibility()!=View.VISIBLE));
  btn(topBar,"New",v->newLesson());
  btn(topBar,"Lessons",v->lessonsDialog());
  btn(topBar,"PDF",v->pickFile(REQ_PDF,"application/pdf"));
  btn(topBar,"Slides",v->pickFile(REQ_SLIDES,"*/*"));
  btn(topBar,"Image",v->pickFile(REQ_IMAGE,"image/*"));
  btn(topBar,"Record",v->recordDialog());
  btn(topBar,"LIVE Meet",v->liveDialog());
  btn(topBar,"Export",v->exportDialog());
  btn(topBar,"Tools",v->toolsDialog());
  btn(topBar,"Timer",v->timerDialog());
  btn(topBar,"Split",v->splitDialog());
  btn(topBar,"Formulas",v->formulaDialog());
  btn(topBar,"Questions",v->questionDialog());
  btn(topBar,"Voice notes",v->voiceDialog());
  btn(topBar,"Lesson details",v->lessonDetailsDialog());
  btn(topBar,"Diagnostics",v->diagnosticsDialog());
  btn(topBar,"Settings",v->settingsDialog());
  // Primary bar: always fully visible, never scrolls. Pen/Eraser/Colour/Undo/Redo/More.
  toolBtns.put("pen",primaryBtn("Pen",v->setTool("pen")));
  toolBtns.put("eraser",primaryBtn("Eraser",v->setTool("eraser")));
  colourBtn=primaryBtn("Colour",v->colourDialog());
  primaryBtn("Undo",v->board.undo());
  primaryBtn("Redo",v->board.redo());
  moreBtn=primaryBtn("More",v->{moreTools=!moreTools;toolScroll.setVisibility(moreTools?View.VISIBLE:View.GONE);});
  // Secondary bar: scrolls sideways for the rest.
  String[][] tools={{"Fine","fine"},{"Marker","marker"},{"Highlight","highlighter"},{"Pencil","pencil"},{"Brush","brush"},{"Select","select"},{"Pan","pan"},{"Laser","laser"},{"Line","line"},{"Arrow","arrow"},{"Rect","rect"},{"Circle","circle"},{"Triangle","triangle"}};
  for(String[] t:tools)toolBtns.put(t[1],btn(toolBar,t[0],v->setTool(t[1])));
  String[][] shapes2={{"Diamond","diamond"},{"Hexagon","hexagon"},{"Cube","cube"},{"Cylinder","cylinder"},{"Sphere","sphere"},{"Angle","angle"},{"Ruler","ruler"},{"Protractor","protractor"},{"Beaker","beaker"},{"Flask","flask"},{"Atom","atom"},{"Magnet","magnet"},{"Bulb","bulb"},{"Spring","spring"}};
  for(String[] t:shapes2)toolBtns.put(t[1],btn(toolBar,t[0],v->setTool(t[1])));
  btn(toolBar,"Size",v->sizeDialog());
  btn(toolBar,"Text",v->textDialog(""));
  btn(toolBar,"Page -",v->{if(board.lesson.current>0){board.lesson.current--;board.invalidate();updateLabels();scheduleSave();}});
  btn(toolBar,"Page +",v->{if(board.lesson.current<board.lesson.pages.size()-1){board.lesson.current++;board.invalidate();updateLabels();scheduleSave();}});
  btn(toolBar,"Add page",v->{board.pushUndo();board.lesson.pages.add(board.lesson.current+1,new Page());board.lesson.current++;board.invalidate();updateLabels();scheduleSave();});
  btn(toolBar,"Pages",v->pagesDialog());
  btn(toolBar,"Background",v->backgroundDialog());
  btn(toolBar,"Zoom +",v->{board.scale=Math.min(8,board.scale*1.25f);board.invalidate();});
  btn(toolBar,"Zoom -",v->{board.scale=Math.max(0.15f,board.scale/1.25f);board.invalidate();});
  btn(toolBar,"Fit",v->board.fit());
  btn(toolBar,"Clear",v->confirm("Clear this page?","All objects on this page will be removed. Undo can restore them.",()->{board.pushUndo();board.page().objs.clear();board.selected=null;board.invalidate();scheduleSave();}));
 }
 void buildHome(){
  homePanel=new LinearLayout(this);homePanel.setOrientation(LinearLayout.VERTICAL);homePanel.setPadding(dp(18),dp(14),dp(18),dp(14));
  TextView h=new TextView(this);h.setText("Professional Teaching Studio\nGalaxy A07 + XP-Pen Deco 640 • Offline");h.setTextSize(24);h.setTypeface(Typeface.DEFAULT_BOLD);homePanel.addView(h);
  TextView s=new TextView(this);s.setText("Write with finger, stylus or Deco 640. Two fingers pan/zoom. Everything autosaves on this phone.");s.setTextSize(15);s.setPadding(0,10,0,16);homePanel.addView(s);
  String[][] items={{"New Whiteboard","new"},{"My Lessons","lessons"},{"PDF Studio — import & annotate","pdf"},{"Slide Studio — PDF / images / PPTX text","slides"},{"Recording Studio","record"},{"Teaching Tools — Maths, Physics, Chemistry","tools"},{"Templates","templates"},{"Live Teaching Mode (Google Meet)","live"},{"Input Diagnostics — Deco 640","diag"},{"Timer / countdown","timer"},{"Split screen — reference page","split"},{"Formula library","formulas"},{"Question bank","questions"},{"Voice notes","voice"},{"Lesson details — student, subject, title","details"},{"Check for updates (GitHub)","update"},{"Settings","settings"},{"Close home — start writing","close"}};
  ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);homePanel.addView(scroll);
  for(String[] it:items){Button b=new Button(this);b.setText(it[0]);b.setTextSize(16);b.setAllCaps(false);b.setMinHeight(dp(52));styleBtn(b,false);b.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);b.setPadding(dp(16),dp(4),dp(16),dp(4));list.addView(b);
   b.setOnClickListener(v->{showHome(false);switch(it[1]){case "new":newLesson();break;case "lessons":lessonsDialog();break;case "pdf":pickFile(REQ_PDF,"application/pdf");break;case "slides":pickFile(REQ_SLIDES,"*/*");break;case "record":recordDialog();break;case "tools":toolsDialog();break;case "templates":templatesDialog();break;case "live":liveDialog();break;case "diag":diagnosticsDialog();break;case "settings":settingsDialog();break;case "timer":timerDialog();break;case "split":splitDialog();break;case "formulas":formulaDialog();break;case "questions":questionDialog();break;case "voice":voiceDialog();break;case "details":lessonDetailsDialog();break;case "update":checkUpdates(true);break;}});}
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-1);lp.setMargins(dp(8),dp(8),dp(8),dp(8));boardFrame.addView(homePanel,lp);
 }
 void showHome(boolean show){homePanel.setVisibility(show?View.VISIBLE:View.GONE);}
 void applyTheme(){
  int bg=dark?Color.rgb(13,27,48):Color.rgb(238,242,247);int fg=dark?Color.WHITE:Color.rgb(13,27,48);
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
  else if(t.equals("pen")){board.strokeWidth=5;board.alpha=1;}
  currentTool=t;refreshToolButtons();prefs().edit().putString("tool",t).putFloat("size",board.strokeWidth).apply();showHome(false);
 }
 void updateLabels(){titleView.setText(board.lesson.title+"  •  "+board.lesson.subject+(board.lesson.student==null||board.lesson.student.isEmpty()?"":"  •  "+board.lesson.student));pageView.setText("Page "+(board.lesson.current+1)+" / "+board.lesson.pages.size()+"  •  "+Math.round(board.scale*100)+"%");}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void insertWelcome(){board.insertText("Welcome, Praise\nConnect Deco 640 by USB-C OTG and write here.",44);board.undoStack.clear();}
 void scheduleSave(){if(autosave!=null)handler.removeCallbacks(autosave);autosave=this::saveLesson;handler.postDelayed(autosave,700);}
 File lessonDir(){File d=new File(getFilesDir(),"lessons");d.mkdirs();return d;}
 void saveLesson(){try{File f=new File(lessonDir(),board.lesson.id+".ts");File tmp=new File(lessonDir(),board.lesson.id+".tmp");FileOutputStream o=new FileOutputStream(tmp);o.write(board.lesson.serialize().getBytes("UTF-8"));o.flush();o.getFD().sync();o.close();if(f.exists()){File bak=new File(lessonDir(),board.lesson.id+".bak");bak.delete();f.renameTo(bak);}tmp.renameTo(f);prefs().edit().putString("lastId",board.lesson.id).apply();statusView.setText("Autosaved "+new SimpleDateFormat("h:mm:ss a",Locale.US).format(new Date())+"  •  "+board.lesson.pages.size()+" page(s)");}catch(Exception e){statusView.setText("Autosave failed: "+e.getMessage());}}
 Lesson loadLesson(String id){if(id==null||id.isEmpty())return null;try{File f=new File(lessonDir(),id+".ts");if(!f.exists())return null;return Lesson.parse(readFile(f));}catch(Exception e){return null;}}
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
  String[] names=new String[list.size()];SimpleDateFormat df=new SimpleDateFormat("d MMM, h:mm a",Locale.US);
  for(int i=0;i<list.size();i++)names[i]=list.get(i).title+" — "+list.get(i).subject+" ("+list.get(i).pages.size()+" pages, "+df.format(new Date(list.get(i).updated))+")";
  new AlertDialog.Builder(this).setTitle("My Lessons (offline)").setItems(names,(d,w)->lessonActions(list.get(w))).show();
 }
 void lessonActions(Lesson l){
  String[] acts={"Open","Rename","Duplicate","Delete"};
  new AlertDialog.Builder(this).setTitle(l.title).setItems(acts,(d,w)->{
   if(w==0){saveLesson();board.setLesson(l);updateLabels();showHome(false);}
   else if(w==1){EditText e=new EditText(this);e.setText(l.title);new AlertDialog.Builder(this).setTitle("Rename").setView(e).setPositiveButton("Save",(dd,ww)->{l.title=e.getText().toString();Lesson cur=board.lesson;board.lesson=l;saveLesson();board.lesson=cur;updateLabels();}).setNegativeButton("Cancel",null).show();}
   else if(w==2){Lesson c=Lesson.parse(l.serialize());c.id=String.valueOf(System.currentTimeMillis());c.title=l.title+" copy";Lesson cur=board.lesson;board.lesson=c;saveLesson();board.lesson=cur;toast("Duplicated");}
   else confirm("Delete lesson?","\""+l.title+"\" will be deleted from this phone.",()->{new File(lessonDir(),l.id+".ts").delete();toast("Deleted");});
  }).show();
 }
 void confirm(String title,String msg,Runnable r){new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("Yes",(d,w)->r.run()).setNegativeButton("Cancel",null).show();}
 void colourDialog(){
  int[] cols={Color.BLACK,Color.WHITE,Color.RED,Color.BLUE,Color.rgb(0,150,0),Color.rgb(255,180,0),Color.rgb(255,110,0),Color.rgb(130,0,200),Color.rgb(255,80,160),Color.rgb(120,72,20),Color.GRAY,Color.rgb(0,170,200)};
  String[] names={"Black","White","Red","Blue","Green","Yellow","Orange","Purple","Pink","Brown","Grey","Cyan","Custom HEX…"};
  new AlertDialog.Builder(this).setTitle("Colour").setItems(names,(d,w)->{if(w<cols.length){board.color=cols[w];prefs().edit().putInt("color",board.color).apply();refreshToolButtons();toast(names[w]);}else{EditText e=new EditText(this);e.setHint("#0B6BFF");new AlertDialog.Builder(this).setTitle("HEX colour").setView(e).setPositiveButton("Use",(dd,ww)->{try{board.color=Color.parseColor(e.getText().toString().trim());prefs().edit().putInt("color",board.color).apply();refreshToolButtons();}catch(Exception ex){toast("Invalid HEX");}}).setNegativeButton("Cancel",null).show();}}).show();
 }
 void sizeDialog(){
  SeekBar s=new SeekBar(this);s.setMax(60);s.setProgress((int)board.strokeWidth);
  new AlertDialog.Builder(this).setTitle("Pen size").setView(s).setPositiveButton("Done",(d,w)->{board.strokeWidth=Math.max(1,s.getProgress());prefs().edit().putFloat("size",board.strokeWidth).apply();}).show();
 }
 void textDialog(String preset){
  EditText e=new EditText(this);e.setText(preset);e.setHint("Type text, equation or chemical formula");e.setMinLines(3);
  new AlertDialog.Builder(this).setTitle("Insert text").setView(e)
   .setPositiveButton("Insert",(d,w)->{String t=e.getText().toString();if(!t.trim().isEmpty())board.insertText(t,44);})
   .setNeutralButton("Chemistry subscripts",(d,w)->{String t=chemFormat(e.getText().toString());if(!t.trim().isEmpty())board.insertText(t,48);})
   .setNegativeButton("Cancel",null).show();
 }
 String chemFormat(String s){
  String sub="₀₁₂₃₄₅₆₇₈₉";StringBuilder out=new StringBuilder();boolean afterLetter=false;
  for(char c:s.toCharArray()){if(Character.isDigit(c)&&afterLetter)out.append(sub.charAt(c-'0'));else{out.append(c);if(Character.isLetter(c)||c==')')afterLetter=true;else if(c==' ')afterLetter=false;}}
  return out.toString().replace("->","→").replace("<=>","⇌").replace("+","⁺").replace("⁺⁺","²⁺");
 }
 void pagesDialog(){
  String[] acts={"Add page","Duplicate page","Delete page","Move page left","Move page right","Go to page…"};
  new AlertDialog.Builder(this).setTitle("Pages: "+(board.lesson.current+1)+" / "+board.lesson.pages.size()).setItems(acts,(d,w)->{
   board.pushUndo();
   if(w==0){board.lesson.pages.add(board.lesson.current+1,new Page());board.lesson.current++;}
   else if(w==1){board.lesson.pages.add(board.lesson.current+1,board.page().copy());board.lesson.current++;}
   else if(w==2){if(board.lesson.pages.size()>1){board.lesson.pages.remove(board.lesson.current);board.lesson.current=Math.max(0,board.lesson.current-1);}else toast("Keep at least one page");}
   else if(w==3&&board.lesson.current>0){Collections.swap(board.lesson.pages,board.lesson.current,board.lesson.current-1);board.lesson.current--;}
   else if(w==4&&board.lesson.current<board.lesson.pages.size()-1){Collections.swap(board.lesson.pages,board.lesson.current,board.lesson.current+1);board.lesson.current++;}
   else if(w==5){String[] p=new String[board.lesson.pages.size()];for(int i=0;i<p.length;i++)p[i]="Page "+(i+1);new AlertDialog.Builder(this).setTitle("Go to page").setItems(p,(dd,ww)->{board.lesson.current=ww;board.invalidate();updateLabels();}).show();return;}
   board.invalidate();updateLabels();scheduleSave();
  }).show();
 }
 void backgroundDialog(){
  String[] names={"White","Black","Graph paper","Engineering grid","Ruled notebook","Dotted","Isometric","Coordinate axes with numbers","Polar grid","Log grid","Custom colour (current pen colour)"};
  String[] keys={"white","black","graph","engineering","ruled","dots","isometric","axes","polar","log","custom"};
  new AlertDialog.Builder(this).setTitle("Background").setItems(names,(d,w)->{board.pushUndo();Page p=board.page();p.bg=keys[w];p.bgColor=keys[w].equals("black")?Color.BLACK:keys[w].equals("custom")?board.color:Color.WHITE;board.invalidate();scheduleSave();}).show();
 }
 void pickFile(int code,String type){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(type);if(code==REQ_SLIDES)i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/*","application/vnd.openxmlformats-officedocument.presentationml.presentation"});startActivityForResult(i,code);}
 protected void onActivityResult(int req,int res,Intent data){
  super.onActivityResult(req,res,data);if(res!=RESULT_OK||data==null)return;
  if(req==REQ_RECORD){startRecordingService(data);return;}
  Uri uri=data.getData();if(uri==null)return;
  try{if(req==REQ_IMAGE)importImage(uri);else if(req==REQ_PDF)importPdf(uri);else if(req==REQ_SLIDES)importSlides(uri);else if(req==REQ_IMPORT)importBackup(uri);}catch(Exception e){toast("Import failed: "+e.getMessage());}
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
  renderer.close();pfd.close();board.lesson.current=start;board.resetView();updateLabels();scheduleSave();toast(count+" PDF pages added — write over them");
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
  String[] acts={"Mathematics toolbox","Physics toolbox","Chemistry toolbox","Periodic table","Graphing calculator","Scientific calculator","Formula library","Question bank","Timer / countdown","Split screen","Voice notes","Symbols & Greek letters","Selected object: duplicate / resize / rotate / delete","Templates"};
  new AlertDialog.Builder(this).setTitle("Teaching Tools").setItems(acts,(d,w)->{
   if(w==0)mathsDialog();else if(w==1)physicsDialog();else if(w==2)chemistryDialog();else if(w==3)periodicDialog();
   else if(w==4)graphDialog();else if(w==5)calculatorDialog();else if(w==6)formulaDialog();else if(w==7)questionDialog();
   else if(w==8)timerDialog();else if(w==9)splitDialog();else if(w==10)voiceDialog();else if(w==11)symbolsDialog();else if(w==12)selectedDialog();else templatesDialog();
  }).show();
 }
 void insertSymbol(String s){board.insertText(s,52);setTool("select");}
 void mathsDialog(){
  String[] items={"Coordinate axes","Number line","Venn diagram","Fraction template","Equation: ax² + bx + c = 0","√  ∫  Σ  π  θ  Δ  ∞  ≤  ≥  ≠","Trig: sin cos tan","Vectors: a⃗ = xi⃗ + yj⃗","Matrix template","Graph y = x²"};
  new AlertDialog.Builder(this).setTitle("Mathematics").setItems(items,(d,w)->{
   if(w==0)insertShape("axes",640,480);else if(w==1)insertShape("numberline",760,180);else if(w==2)insertShape("venn",560,380);
   else if(w==3)board.insertText("  numerator\n─────────\n denominator",48);
   else if(w==9)board.insertGraph("x^2");else insertSymbol(items[w].contains(":")?items[w].substring(items[w].indexOf(':')+1).trim():items[w]);
  }).show();
 }
 void physicsDialog(){
  String[] items={"Force / vector arrow","Free-body diagram template","Circuit: battery","Circuit: resistor","Circuit: bulb","Circuit: switch","Ammeter","Voltmeter","Capacitor","Ground symbol","Lens / ray diagram","Spring","Pulley","Thermometer","Magnet N–S","Wave: y = sin(x) graph","Motion equations: v = u + at","Units: m/s, m/s², N, J, W, Pa","Ohm's law: V = IR"};
  new AlertDialog.Builder(this).setTitle("Physics").setItems(items,(d,w)->{
   if(w==0)insertShape("arrow",420,120);else if(w==1)board.insertText("      ↑ N\n← F   ■   → F\n      ↓ mg",48);
   else if(w==2)insertShape("battery",420,220);else if(w==3)insertShape("resistor",520,220);
   else if(w==4)insertShape("bulb",300,380);else if(w==5)insertShape("switch",460,220);else if(w==6)insertShape("ammeter",300,300);
   else if(w==7)insertShape("voltmeter",300,300);else if(w==8)insertShape("capacitor",460,260);else if(w==9)insertShape("ground",300,300);
   else if(w==10)insertShape("lens",260,520);else if(w==11)insertShape("spring",560,200);else if(w==12)insertShape("pulley",360,460);
   else if(w==13)insertShape("thermometer",200,520);else if(w==14)insertShape("magnet",520,220);
   else if(w==15)board.insertGraph("sin(x)");else insertSymbol(items[w].contains(":")?items[w].substring(items[w].indexOf(':')+1).trim():items[w]);
  }).show();
 }
 void chemistryDialog(){
  String[] items={"Benzene ring","Beaker","Conical flask","Test tube","Atom diagram","Reversible arrow ⇌","Reaction arrow →","H₂SO₄   CaCO₃   NH₄⁺   SO₄²⁻   Fe³⁺","pH scale 0 ─────── 7 ─────── 14","Energy profile template","Titration template","Electrochemical cell template","Electron configuration: 1s² 2s² 2p⁶","Type equation with subscripts…"};
  new AlertDialog.Builder(this).setTitle("Chemistry").setItems(items,(d,w)->{
   if(w==0)insertShape("benzene",360,360);else if(w==1)insertShape("beaker",380,440);else if(w==2)insertShape("flask",420,480);
   else if(w==3)insertShape("testtube",220,520);else if(w==4)insertShape("atom",460,460);
   else if(w==9)board.insertText("Energy\n  │      ╱‾‾╲\n  │  ___╱    ╲___\n  └────────────── Reaction progress",40);
   else if(w==10)board.insertText("Burette\n   │\n   ▼\n  ╱ ╲  Conical flask\n ╱___╲",44);
   else if(w==11)board.insertText("Zn │ Zn²⁺ ║ Cu²⁺ │ Cu\n anode      cathode",44);
   else if(w==13)textDialog("H2SO4 + 2NaOH -> Na2SO4 + 2H2O");
   else insertSymbol(items[w]);
  }).show();
 }
 void insertShape(String shape,float w,float h){Obj o=new Obj(Obj.SHAPE);o.shape=shape;o.color=board.color;o.width=Math.max(3,board.strokeWidth);o.x=board.wx(board.getWidth()/2f)-w/2;o.y=board.wy(board.getHeight()/2f)-h/2;o.w=w;o.h=h;board.addObj(o);setTool("select");}
 void periodicDialog(){
  String[] el={"1 H Hydrogen","2 He Helium","3 Li Lithium","4 Be Beryllium","5 B Boron","6 C Carbon","7 N Nitrogen","8 O Oxygen","9 F Fluorine","10 Ne Neon","11 Na Sodium","12 Mg Magnesium","13 Al Aluminium","14 Si Silicon","15 P Phosphorus","16 S Sulfur","17 Cl Chlorine","18 Ar Argon","19 K Potassium","20 Ca Calcium","21 Sc Scandium","22 Ti Titanium","23 V Vanadium","24 Cr Chromium","25 Mn Manganese","26 Fe Iron","27 Co Cobalt","28 Ni Nickel","29 Cu Copper","30 Zn Zinc","31 Ga Gallium","32 Ge Germanium","33 As Arsenic","34 Se Selenium","35 Br Bromine","36 Kr Krypton","47 Ag Silver","53 I Iodine","56 Ba Barium","79 Au Gold","80 Hg Mercury","82 Pb Lead","92 U Uranium"};
  String[] sym=new String[el.length];for(int i=0;i<el.length;i++)sym[i]=el[i].split(" ")[1]+"\n"+el[i].split(" ")[0];
  GridView g=new GridView(this);g.setNumColumns(6);g.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,sym));
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Periodic table — tap element to insert").setView(g).setNegativeButton("Close",null).create();
  g.setOnItemClickListener((p,v,pos,id)->{String[] parts=el[pos].split(" ");board.insertText(parts[1]+" — "+parts[2]+" ("+parts[0]+")",52);setTool("select");dlg.dismiss();});dlg.show();
 }
 void graphDialog(){
  EditText e=new EditText(this);e.setText("x^2");e.setHint("e.g. 2x+1, sin(x), sqrt(x), log(x)");
  new AlertDialog.Builder(this).setTitle("Graphing calculator (offline)").setMessage("Functions: sin cos tan sqrt log ln abs, powers with ^. Inserted graph can be moved with Select.").setView(e)
   .setPositiveButton("Plot on board",(d,w)->board.insertGraph(e.getText().toString().trim()))
   .setNeutralButton("Values table",(d,w)->{StringBuilder s=new StringBuilder("x : y\n");for(int x=-5;x<=5;x++)s.append(x).append(" : ").append(String.format("%.3f",Expr.eval(e.getText().toString(),x))).append("\n");board.insertText(s.toString(),36);})
   .setNegativeButton("Cancel",null).show();
 }
 void calculatorDialog(){
  EditText e=new EditText(this);e.setHint("e.g. sqrt(144)+3^2, sind(30), 5!, 17%5");
  new AlertDialog.Builder(this).setTitle("Scientific calculator").setView(e)
   .setPositiveButton("Calculate",(d,w)->{double v=Expr.eval(e.getText().toString(),0);String r=Double.isNaN(v)?"undefined":(v==Math.rint(v)&&Math.abs(v)<1e15?String.valueOf((long)v):String.format("%.10g",v));toast("= "+r);board.insertText(e.getText().toString()+" = "+r,44);})
   .setNegativeButton("Cancel",null).show();
 }
 void symbolsDialog(){
  String[] s={"α β γ δ θ λ μ π σ φ ω","Δ Σ ∫ √ ∞ ≈ ≠ ≤ ≥ ±","→ ⇌ ↑ ↓ ↔ ⇒ ∴ ∵","× ÷ · ⁻¹ ² ³ ½ ¼","°C  Ω  µ  Å"};
  new AlertDialog.Builder(this).setTitle("Symbols").setItems(s,(d,w)->insertSymbol(s[w])).show();
 }
 void selectedDialog(){
  if(board.selected==null){toast("Tap an object with Select tool first");setTool("select");return;}
  String[] acts={"Duplicate","Make bigger","Make smaller","Rotate 15°","Bring to front","Send to back","Lock / unlock","Delete"};
  new AlertDialog.Builder(this).setTitle("Selected object").setItems(acts,(d,w)->{board.pushUndo();Obj o=board.selected;
   if(w==0){Obj c=o.copy();c.move(36,36);board.page().objs.add(c);board.selected=c;}
   else if(w==1){o.w*=1.2f;o.h*=1.2f;o.textSize*=1.2f;}
   else if(w==2){o.w*=0.83f;o.h*=0.83f;o.textSize*=0.83f;}
   else if(w==3)o.rot+=15;
   else if(w==4){board.page().objs.remove(o);board.page().objs.add(o);}
   else if(w==5){board.page().objs.remove(o);board.page().objs.add(0,o);}
   else if(w==6){o.locked=!o.locked;toast(o.locked?"Locked":"Unlocked");}
   else{board.page().objs.remove(o);board.selected=null;}
   board.invalidate();scheduleSave();}).show();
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
  String[] acts={"Export page as PNG (Pictures/TeachingStudio)","Export page as JPEG","Export all pages as PDF (Documents/TeachingStudio)","Send PDF to WhatsApp","Send page image to WhatsApp","Share page image","Backup lesson file (share)","Import lesson backup"};
  new AlertDialog.Builder(this).setTitle("Export").setItems(acts,(d,w)->{try{
   if(w==0)saveImage(Bitmap.CompressFormat.PNG,"png");
   else if(w==1)saveImage(Bitmap.CompressFormat.JPEG,"jpg");
   else if(w==2)exportPdf();
   else if(w==3)sharePdfWhatsApp();
   else if(w==4)shareImageWhatsApp();
   else if(w==5)shareImage();
   else if(w==6)shareBackup();
   else pickFile(REQ_IMPORT,"*/*");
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
  String state=RecordingService.recording?(RecordingService.paused?"Paused":"Recording "+fmtTime(System.currentTimeMillis()-RecordingService.startedAt)+" — tap Stop when finished"):"Not recording";
  String[] acts={"Start recording (screen + microphone)","Pause","Resume","Stop & save MP4","Quality: "+recordQuality+"p (tap to change)","Open recordings folder info"};
  new AlertDialog.Builder(this).setTitle("Recording Studio\n"+state).setItems(acts,(d,w)->{
   if(w==0)requestRecord();
   else if(w==1)serviceAction("PAUSE");
   else if(w==2)serviceAction("RESUME");
   else if(w==3){serviceAction("STOP");toast("Recording saved to Movies/TeachingStudio");}
   else if(w==4){recordQuality=recordQuality==480?720:recordQuality==720?1080:480;prefs().edit().putInt("quality",recordQuality).apply();toast("Quality "+recordQuality+"p");}
   else new AlertDialog.Builder(this).setTitle("Recordings").setMessage("Recordings save as MP4 in Movies/TeachingStudio. Open Gallery or Files to play, rename, delete or share. Android shows its own recording permission and indicator; Meet internal audio from other apps cannot be captured unless Android permits it — your microphone is recorded.").setPositiveButton("OK",null).show();
  }).show();
 }
 void serviceAction(String a){Intent i=new Intent(this,RecordingService.class);i.setAction(a);startService(i);}
 void requestRecord(){
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.POST_NOTIFICATIONS},REQ_PERM);return;}
  MediaProjectionManager mpm=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
  startActivityForResult(mpm.createScreenCaptureIntent(),REQ_RECORD);
 }
 void startRecordingService(Intent data){
  // data here is the MediaProjection result intent; resultCode is RESULT_OK (-1) captured via onActivityResult res check
  Intent i=new Intent(this,RecordingService.class);i.putExtra("code",RESULT_OK);i.putExtra("data",data);i.putExtra("quality",recordQuality);
  if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
  toast("Recording started — return to board and teach");
 }
 void liveDialog(){
  int battery=batteryPercent();
  new AlertDialog.Builder(this).setTitle("Live Teaching Mode")
   .setMessage("Battery: "+battery+"%\n\n1. Tap Enter Live Mode (clean board, screen stays awake).\n2. Tap Open Google Meet, join your meeting.\n3. In Meet tap Share screen → Start sharing.\n4. Switch back to Teaching Studio and write with Deco 640. Students see this screen.\n5. Switch to Meet anytime to manage the meeting.\n\nThis app works alongside Meet; it does not control Meet.")
   .setPositiveButton(live?"Exit Live Mode":"Enter Live Mode",(d,w)->{live=!live;topScroll.setVisibility(live?View.GONE:View.VISIBLE);toolScroll.setVisibility(live||!moreTools?View.GONE:View.VISIBLE);titleRow.setVisibility(live?View.GONE:View.VISIBLE);statusView.setVisibility(live?View.GONE:View.VISIBLE);showHome(false);toast(live?"Live mode: clean board":"Live mode off");})
   .setNeutralButton("Open Google Meet",(d,w)->{Intent i=getPackageManager().getLaunchIntentForPackage("com.google.android.apps.meetings");if(i==null)i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://meet.google.com/"));startActivity(i);})
   .setNegativeButton("Close",null).show();
 }
 int batteryPercent(){Intent i=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(i==null)return -1;int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);return scale>0?level*100/scale:-1;}
 void diagnosticsDialog(){
  StringBuilder s=new StringBuilder();
  s.append("Last input:\n").append(board.lastInput).append("\n\nUSB devices:\n");
  UsbManager usb=(UsbManager)getSystemService(USB_SERVICE);HashMap<String,UsbDevice> devs=usb.getDeviceList();
  if(devs.isEmpty())s.append("None detected. Connect Deco 640 with USB-C OTG adapter, then reopen this screen.\n");
  for(UsbDevice d:devs.values())s.append("• ").append(d.getProductName()).append(" (").append(d.getManufacturerName()).append(") VID=").append(d.getVendorId()).append(" PID=").append(d.getProductId()).append("\n");
  s.append("\nInput devices:\n");
  InputManager im=(InputManager)getSystemService(INPUT_SERVICE);
  for(int id:im.getInputDeviceIds()){InputDevice d=im.getInputDevice(id);if(d!=null)s.append("• ").append(d.getName()).append(" sources=").append(d.getSources()).append("\n");}
  s.append("\nApp: Teaching Studio v1.2 (versionCode 3)\nAutosave: on (atomic write + backup copy)\nLessons on phone: ").append(lessonDir().list()==null?0:lessonDir().list().length).append(" file(s)\nFree storage: ").append(getFilesDir().getFreeSpace()/1048576).append(" MB\nTheme: ").append(dark?"dark":"light").append("  Pressure: ").append(board.pressureOn?"on":"off").append("\nShortcuts: stylus button 1 = pen/eraser, button 2 = undo; Ctrl+Z/Y, P/E/S/L keys.\n");
  s.append("\nDeco 640: Android 10+ supported by XPPen; 16,384 pressure levels and 60° tilt in hardware. This app uses whatever pressure/tilt/buttons Android exposes — draw a test stroke, then reopen Diagnostics to see actual values. If pressure stays 1.000, Android/driver is not exposing pressure and strokes use fixed width.\nBattery: ").append(batteryPercent()).append("%");
  new AlertDialog.Builder(this).setTitle("Input Diagnostics").setMessage(s.toString())
   .setPositiveButton("Calibration",(d,w)->calibrationDialog()).setNegativeButton("Close",null).show();
 }
 void calibrationDialog(){
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
  TextView t=new TextView(this);t.setText("Adjust only if stylus position is offset from where ink appears. Defaults: scale 1.00, offset 0.");layout.addView(t);
  SeekBar sx=new SeekBar(this);sx.setMax(40);sx.setProgress((int)((board.calibX-0.8f)*100));layout.addView(labelled("Horizontal scale",sx));
  SeekBar sy=new SeekBar(this);sy.setMax(40);sy.setProgress((int)((board.calibY-0.8f)*100));layout.addView(labelled("Vertical scale",sy));
  SeekBar ox=new SeekBar(this);ox.setMax(200);ox.setProgress((int)board.calibOffX+100);layout.addView(labelled("Horizontal offset",ox));
  SeekBar oy=new SeekBar(this);oy.setMax(200);oy.setProgress((int)board.calibOffY+100);layout.addView(labelled("Vertical offset",oy));
  new AlertDialog.Builder(this).setTitle("Stylus calibration").setView(layout)
   .setPositiveButton("Apply",(d,w)->{board.calibX=0.8f+sx.getProgress()/100f;board.calibY=0.8f+sy.getProgress()/100f;board.calibOffX=ox.getProgress()-100;board.calibOffY=oy.getProgress()-100;toast("Calibration applied");})
   .setNeutralButton("Reset",(d,w)->{board.calibX=1;board.calibY=1;board.calibOffX=0;board.calibOffY=0;})
   .setNegativeButton("Cancel",null).show();
 }
 View labelled(String label,View v){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);TextView t=new TextView(this);t.setText(label);l.addView(t);l.addView(v);return l;}
 void settingsDialog(){
  String[] acts={"Theme: "+(dark?"Dark":"Light")+" (tap to switch)","Pressure sensitivity: "+(board.pressureOn?"On":"Off"),"Grid spacing","Keep screen awake: On during lessons","Check for updates (GitHub)","Keyboard & XP-Pen shortcuts","About & limitations"};
  new AlertDialog.Builder(this).setTitle("Settings").setItems(acts,(d,w)->{
   if(w==0){dark=!dark;prefs().edit().putBoolean("dark",dark).apply();applyTheme();toast(dark?"Dark theme":"Light theme");}
   else if(w==1){board.pressureOn=!board.pressureOn;prefs().edit().putBoolean("pressure",board.pressureOn).apply();toast("Pressure "+(board.pressureOn?"on":"off"));}
   else if(w==2){SeekBar s=new SeekBar(this);s.setMax(120);s.setProgress((int)board.grid);new AlertDialog.Builder(this).setTitle("Grid spacing").setView(s).setPositiveButton("Done",(dd,ww)->{board.grid=Math.max(16,s.getProgress());prefs().edit().putFloat("grid",board.grid).apply();board.invalidate();}).show();}
   else if(w==3)toast("Screen stays awake while app is open");
   else if(w==4)checkUpdates(true);
   else if(w==5)new AlertDialog.Builder(this).setTitle("Shortcuts").setMessage("XP-Pen Deco 640:\n• Stylus button 1: toggle Pen / Eraser\n• Stylus button 2: Undo\n• Eraser end (if exposed by Android): erases\n\nKeyboard (Bluetooth/USB):\nCtrl+Z undo • Ctrl+Y redo\nP pen • E eraser • S select • L laser\nCtrl+S save now • Ctrl+T timer\n+ / − zoom • F fit page").setPositiveButton("OK",null).show();
   else new AlertDialog.Builder(this).setTitle("About").setMessage("Teaching Studio v1.2 — offline, no account, no subscription.\n\nHonest limitations:\n• Deco 640 pressure/tilt/buttons depend on Android driver exposure; check Diagnostics.\n• PDF pages are rendered for annotation; PDF text search is not available in this build.\n• PPTX imports slide text only; export slides to PDF for exact layout/images.\n• Recording captures screen + microphone via Android MediaProjection; other apps' protected audio is not captured.\n• Google Meet screen sharing uses Meet's own Share screen.\n\nPhone check by Praise is final proof on Galaxy A07 + Deco 640.").setPositiveButton("OK",null).show();
  }).show();
 }
 public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);if(!live){moreTools=c.orientation!=Configuration.ORIENTATION_LANDSCAPE;toolScroll.setVisibility(moreTools?View.VISIBLE:View.GONE);}board.invalidate();}
 protected void onPause(){super.onPause();saveLesson();}
 protected void onDestroy(){saveLesson();if(voiceRecording)stopVoice();if(voicePlayer!=null)voicePlayer.release();if(timerTick!=null)handler.removeCallbacks(timerTick);super.onDestroy();}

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
  String[] acts={"Countdown 1 minute","Countdown 2 minutes","Countdown 5 minutes","Countdown 10 minutes","Countdown 15 minutes","Countdown 30 minutes","Countdown 45 minutes","Countdown 60 minutes","Custom minutes…","Stopwatch (count up)","Pause / resume","Reset / hide timer"};
  new AlertDialog.Builder(this).setTitle("Lesson timer").setItems(acts,(d,w)->{
   int[] mins={1,2,5,10,15,30,45,60};
   if(w<8)startCountdown(mins[w]*60L*1000);
   else if(w==8){EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_NUMBER);e.setHint("Minutes, e.g. 20");
    new AlertDialog.Builder(this).setTitle("Custom countdown").setView(e).setPositiveButton("Start",(dd,ww)->{try{startCountdown(Long.parseLong(e.getText().toString().trim())*60000);}catch(Exception ex){toast("Enter minutes as a number");}}).setNegativeButton("Cancel",null).show();}
   else if(w==9){countUp=true;countElapsed=0;countStart=System.currentTimeMillis();timerRunning=true;timerView.setVisibility(View.VISIBLE);tickTimer();toast("Stopwatch running — tap timer to pause");}
   else if(w==10)pauseResumeTimer();
   else{timerRunning=false;timerView.setVisibility(View.GONE);if(timerTick!=null)handler.removeCallbacks(timerTick);}
  }).show();
 }
 void startCountdown(long ms){countUp=false;timerLeft=ms;timerEnd=System.currentTimeMillis()+ms;timerRunning=true;timerView.setVisibility(View.VISIBLE);tickTimer();toast("Countdown started");}
 void pauseResumeTimer(){
  if(timerRunning){timerRunning=false;if(countUp)countElapsed+=System.currentTimeMillis()-countStart;else timerLeft=Math.max(0,timerEnd-System.currentTimeMillis());if(timerTick!=null)handler.removeCallbacks(timerTick);timerView.setText(timerView.getText()+"  ❚❚");}
  else if(timerView.getVisibility()==View.VISIBLE){timerRunning=true;if(countUp)countStart=System.currentTimeMillis();else timerEnd=System.currentTimeMillis()+timerLeft;tickTimer();}
 }
 void tickTimer(){
  if(timerTick!=null)handler.removeCallbacks(timerTick);
  timerTick=()->{
   if(!timerRunning)return;
   if(countUp){timerView.setText("⏱ "+fmtTime(countElapsed+System.currentTimeMillis()-countStart));handler.postDelayed(timerTick,500);return;}
   long left=timerEnd-System.currentTimeMillis();
   if(left<=0){timerRunning=false;timerView.setText("⏰ Time up!");timerView.setBackground(chip(Color.rgb(198,40,40)));
    try{android.os.Vibrator vib=(android.os.Vibrator)getSystemService(VIBRATOR_SERVICE);if(vib!=null)vib.vibrate(android.os.VibrationEffect.createWaveform(new long[]{0,400,200,400},-1));}catch(Exception ignored){}
    try{ToneGenerator tg=new ToneGenerator(AudioManager.STREAM_ALARM,90);tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD,1200);}catch(Exception ignored){}
    toast("Time up!");return;}
   timerView.setBackground(chip(left<60000?Color.rgb(198,40,40):Color.argb(220,13,27,48)));
   timerView.setText("⏳ "+fmtTime(left));handler.postDelayed(timerTick,250);
  };
  handler.post(timerTick);
 }
 void splitDialog(){
  if(board.lesson.pages.size()<2){toast("Add a second page first — Split shows it as reference");return;}
  String[] acts=new String[board.lesson.pages.size()+2];
  acts[0]=board.split?"Turn split screen OFF":"Turn split screen ON (reference page on right)";
  for(int i=0;i<board.lesson.pages.size();i++)acts[i+1]="Reference: page "+(i+1)+(i==board.lesson.current?" (current page)":"");
  acts[acts.length-1]="Swap: teach on reference page";
  new AlertDialog.Builder(this).setTitle("Split screen").setItems(acts,(d,w)->{
   if(w==0){board.split=!board.split;if(board.split&&board.splitPage==board.lesson.current)board.splitPage=(board.lesson.current+1)%board.lesson.pages.size();}
   else if(w==acts.length-1){int ref=board.splitPage;board.splitPage=board.lesson.current;board.lesson.current=ref;board.split=true;updateLabels();scheduleSave();}
   else{board.splitPage=w-1;board.split=true;}
   board.invalidate();showHome(false);toast(board.split?"Split on — write on the left, reference on the right":"Split off");
  }).show();
 }
 void formulaDialog(){
  String[] cats={"Mathematics formulae","Physics formulae","Chemistry formulae","Constants & units"};
  new AlertDialog.Builder(this).setTitle("Formula library").setItems(cats,(d,w)->formulaList(w)).show();
 }
 void formulaList(int cat){
  String[][] all={
   {"Quadratic: x = (−b ± √(b²−4ac)) / 2a","Pythagoras: a² + b² = c²","Circle: A = πr²,  C = 2πr","Gradient: m = (y₂−y₁)/(x₂−x₁)","Straight line: y = mx + c","Sine rule: a/sinA = b/sinB = c/sinC","Cosine rule: c² = a² + b² − 2ab·cosC","Area of triangle: ½ab·sinC","Simple interest: I = PRT/100","Compound: A = P(1 + r/100)ⁿ","AP: Tₙ = a + (n−1)d,  Sₙ = n/2[2a+(n−1)d]","GP: Tₙ = arⁿ⁻¹","log: log(ab)=log a + log b","Indices: aᵐ × aⁿ = aᵐ⁺ⁿ","Probability: P = favourable / total","Mean: Σfx / Σf"},
   {"Speed: v = d/t","Acceleration: a = (v−u)/t","v = u + at","s = ut + ½at²","v² = u² + 2as","Force: F = ma","Weight: W = mg","Momentum: p = mv","Work: W = Fd","Power: P = W/t = VI","KE = ½mv²,  PE = mgh","Ohm: V = IR","Resistance series: R = R₁+R₂","Parallel: 1/R = 1/R₁+1/R₂","Wave: v = fλ","Pressure: P = F/A","Density: ρ = m/V","Lens: 1/f = 1/u + 1/v","Refractive index: n = sin i / sin r"},
   {"Moles: n = mass / molar mass","Concentration: c = n / V (mol/dm³)","pH = −log[H⁺]","PV = nRT","Rate = change / time","% yield = actual/theoretical × 100","Atom economy = Mr product / ΣMr reactants × 100","Titration: c₁V₁/n₁ = c₂V₂/n₂","Relative formula mass: sum of Ar","Electrolysis: Q = It","Faraday: 1 mol e⁻ = 96,500 C","Bond energy: ΔH = bonds broken − bonds formed"},
   {"g = 9.81 m/s² (use 10 if exam says so)","c = 3.0 × 10⁸ m/s","Avogadro: 6.02 × 10²³ /mol","1 kWh = 3.6 MJ","0 °C = 273 K","1 atm = 101,325 Pa","π ≈ 3.14159","e ≈ 2.71828"}};
  String[] items=all[cat];
  new AlertDialog.Builder(this).setTitle("Tap a formula to put it on the board").setItems(items,(d,w)->{board.insertText(items[w],42);setTool("select");showHome(false);}).show();
 }
 void questionDialog(){
  String[] cats={"Mathematics questions","Physics questions","Chemistry questions"};
  new AlertDialog.Builder(this).setTitle("Question bank (original practice)").setItems(cats,(d,w)->questionList(w)).show();
 }
 void questionList(int cat){
  String[][][] bank={
   {{"Solve x² − 5x + 6 = 0.","(x−2)(x−3)=0, so x=2 or x=3."},
    {"A line passes through (2,3) and (6,11). Find its equation.","Gradient m=(11−3)/(6−2)=2. y−3=2(x−2), so y=2x−1."},
    {"Simplify (3x²y)(4xy³).","12x³y⁴."},
    {"A circle has radius 7 cm. Find its area (π=22/7).","A=πr²=(22/7)×49=154 cm²."},
    {"If f(x)=2x+5, find f⁻¹(x).","y=2x+5 → x=(y−5)/2, so f⁻¹(x)=(x−5)/2."},
    {"The 3rd term of an AP is 11 and 7th term is 27. Find a and d.","a+2d=11, a+6d=27 → 4d=16, d=4, a=3."}},
   {{"A car accelerates from rest to 20 m/s in 5 s. Find acceleration and distance.","a=(20−0)/5=4 m/s². s=ut+½at²=0+½×4×25=50 m."},
    {"A 2 kg mass has velocity 6 m/s. Find momentum and KE.","p=mv=12 kg·m/s. KE=½mv²=½×2×36=36 J."},
    {"A 12 V battery drives 3 A through a resistor. Find resistance and power.","R=V/I=4 Ω. P=VI=36 W."},
    {"A wave has frequency 50 Hz and wavelength 6 m. Find speed.","v=fλ=50×6=300 m/s."},
    {"Find the weight of a 5 kg mass on Earth (g=10 m/s²).","W=mg=5×10=50 N."}},
   {{"How many moles are in 8 g of NaOH? (Mr=40)","n=m/Mr=8/40=0.20 mol."},
    {"Balance: CH₄ + O₂ → CO₂ + H₂O.","CH₄ + 2O₂ → CO₂ + 2H₂O."},
    {"25 cm³ of 0.1 mol/dm³ HCl neutralises NaOH 1:1. Moles of NaOH?","n=cV=0.1×0.025=0.0025 mol."},
    {"State the electron configuration of chlorine (17).","2, 8, 7 (1s²2s²2p⁶3s²3p⁵)."},
    {"Calculate Mr of CaCO₃ (Ca=40, C=12, O=16).","40+12+(3×16)=100."}}};
  String[][] items=bank[cat];String[] qs=new String[items.length];
  for(int i=0;i<items.length;i++)qs[i]="Q"+(i+1)+". "+items[i][0];
  new AlertDialog.Builder(this).setTitle("Tap a question — solution goes on the next page").setItems(qs,(d,w)->{
   board.insertText("Q. "+items[w][0],44);
   board.pushUndo();Page p=new Page();Obj o=new Obj(Obj.TEXT);o.text="Solution\n"+items[w][1];o.x=40;o.y=40;o.w=900;o.h=400;o.textSize=44;p.objs.add(o);
   board.lesson.pages.add(board.lesson.current+1,p);updateLabels();scheduleSave();showHome(false);
   toast("Question on board, solution on next page");
  }).show();
 }
 void voiceDialog(){
  String[] acts={voiceRecording?"Stop voice note":"Record voice note (microphone)","My voice notes — play / delete","About voice notes"};
  new AlertDialog.Builder(this).setTitle("Voice notes").setItems(acts,(d,w)->{
   if(w==0){if(voiceRecording)stopVoice();else startVoice();}
   else if(w==1)voiceList();
   else new AlertDialog.Builder(this).setTitle("Voice notes").setMessage("Short audio explanations recorded with the phone microphone, saved offline in the app. Use them for revision or play them during a lesson. For full lesson video use Record (screen + microphone).").setPositiveButton("OK",null).show();
  }).show();
 }
 File voiceDir(){File d=new File(getFilesDir(),"voicenotes");d.mkdirs();return d;}
 void startVoice(){
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},REQ_VOICE_PERM);toast("Allow microphone, then tap Record again");return;}
  try{voiceFile=new File(voiceDir(),"voice_"+System.currentTimeMillis()+".m4a");
   voiceRec=new MediaRecorder();voiceRec.setAudioSource(MediaRecorder.AudioSource.MIC);
   voiceRec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);voiceRec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
   voiceRec.setAudioEncodingBitRate(96000);voiceRec.setAudioSamplingRate(44100);voiceRec.setOutputFile(voiceFile.getAbsolutePath());
   voiceRec.prepare();voiceRec.start();voiceRecording=true;statusView.setText("Recording voice note… tap Voice notes to stop");toast("Recording voice note");
  }catch(Exception e){toast("Voice record failed: "+e.getMessage());}
 }
 void stopVoice(){
  try{voiceRec.stop();}catch(Exception e){}try{voiceRec.release();}catch(Exception e){}
  voiceRec=null;voiceRecording=false;statusView.setText("Voice note saved");toast("Voice note saved offline");
 }
 void voiceList(){
  File[] files=voiceDir().listFiles((dir,n)->n.endsWith(".m4a"));
  if(files==null||files.length==0){toast("No voice notes yet");return;}
  Arrays.sort(files,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
  SimpleDateFormat df=new SimpleDateFormat("d MMM, h:mm a",Locale.US);String[] names=new String[files.length];
  for(int i=0;i<files.length;i++)names[i]=df.format(new Date(files[i].lastModified()))+"  ("+(files[i].length()/1024)+" KB)";
  new AlertDialog.Builder(this).setTitle("Voice notes").setItems(names,(d,w)->{
   String[] acts={"Play","Stop playback","Delete"};
   new AlertDialog.Builder(this).setTitle(names[w]).setItems(acts,(dd,ww)->{
    if(ww==0){try{if(voicePlayer!=null){voicePlayer.release();}voicePlayer=new MediaPlayer();voicePlayer.setDataSource(files[w].getAbsolutePath());voicePlayer.prepare();voicePlayer.start();toast("Playing voice note");}catch(Exception e){toast("Play failed: "+e.getMessage());}}
    else if(ww==1){if(voicePlayer!=null){try{voicePlayer.stop();}catch(Exception ignored){}voicePlayer.release();voicePlayer=null;}}
    else confirm("Delete voice note?","This recording will be deleted from this phone.",()->{files[w].delete();toast("Deleted");});
   }).show();
  }).show();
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
    con.setConnectTimeout(8000);con.setReadTimeout(8000);con.setRequestProperty("User-Agent","TeachingStudio/1.2");
    BufferedReader br=new BufferedReader(new InputStreamReader(con.getInputStream(),"UTF-8"));
    StringBuilder sb=new StringBuilder();String line;while((line=br.readLine())!=null)sb.append(line);br.close();
    String json=sb.toString();
    int code=jsonInt(json,"versionCode");String name=jsonStr(json,"versionName");String apk=jsonStr(json,"apkB64Url");String notes=jsonStr(json,"notes");
    handler.post(()->{
     if(code>3&&apk!=null&&!apk.isEmpty()){
      new AlertDialog.Builder(this).setTitle("Update available: v"+name)
       .setMessage((notes==null?"":notes+"\n\n")+"Download and install now? Your lessons stay on the phone.")
       .setPositiveButton("Update now",(d,w)->downloadUpdate(apk))
       .setNegativeButton("Later",null).show();
     }else if(manual)toast("Teaching Studio v1.2 is up to date");
    });
   }catch(Exception e){if(manual)handler.post(()->toast("Update check failed — check internet and try again"));}
  }).start();
 }
 int jsonInt(String j,String k){try{java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+k+"\"\\s*:\\s*(\\d+)").matcher(j);return m.find()?Integer.parseInt(m.group(1)):-1;}catch(Exception e){return -1;}}
 String jsonStr(String j,String k){try{java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+k+"\"\\s*:\\s*\"([^\"]*)\"").matcher(j);return m.find()?m.group(1):null;}catch(Exception e){return null;}}
 void downloadUpdate(String apkUrl){
  toast("Downloading update…");
  new Thread(()->{
   try{
    HttpURLConnection con=(HttpURLConnection)new URL(apkUrl).openConnection();
    con.setConnectTimeout(15000);con.setReadTimeout(60000);con.setRequestProperty("User-Agent","TeachingStudio/1.2");
    InputStream in=con.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;
    while((n=in.read(buf))>0)b.write(buf,0,n);in.close();
    byte[] apk=android.util.Base64.decode(b.toString("UTF-8").replaceAll("\\s",""),android.util.Base64.DEFAULT);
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
 public void onBackPressed(){if(homePanel.getVisibility()==View.VISIBLE)showHome(false);else if(live){live=false;topScroll.setVisibility(View.VISIBLE);toolScroll.setVisibility(moreTools?View.VISIBLE:View.GONE);titleRow.setVisibility(View.VISIBLE);statusView.setVisibility(View.VISIBLE);}else super.onBackPressed();}
}
