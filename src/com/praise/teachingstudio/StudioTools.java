package com.praise.teachingstudio;
import java.util.Locale;
/** Pure, testable v2.1 teaching helpers: lesson packs, reports, quiz timing and unit tools. */
class StudioTools{
 static String clean(String s,String fallback){if(s==null)return fallback;s=s.trim().replaceAll("\\s+"," ");return s.isEmpty()?fallback:s;}
 static int clampMinutes(int m){return Math.max(10,Math.min(180,m<=0?60:m));}
 static String[] lessonPackPages(String subject,String topic,String level,int minutes){
  subject=clean(subject,"General Science");topic=clean(topic,"Today's topic");level=clean(level,"Exam class");minutes=clampMinutes(minutes);
  int starter=Math.max(3,Math.round(minutes*0.10f)),teach=Math.max(10,Math.round(minutes*0.40f)),practice=Math.max(8,Math.round(minutes*0.30f)),check=Math.max(5,minutes-starter-teach-practice);
  return new String[]{
   topic+"\n"+subject+" • "+level+" • "+minutes+" minutes\n\nBy the end, you will be able to:\n1. Explain the key idea in your own words.\n2. Apply it accurately to exam-style questions.\n3. Avoid the common trap and check your answer.",
   "STARTER  ("+starter+" min)\n\nQuick recall — no notes:\n1. What do you already know about "+topic+"?\n2. Which formula, definition or diagram belongs here?\n3. What part usually confuses you?\n\nTeacher: diagnose first, then teach the gap.",
   "TEACH  ("+teach+" min)\n\nKey idea:\n\nWorked example:\nGiven:\nFormula / method:\nSubstitute:\nAnswer with unit / conclusion:\n\nExam trap to avoid:",
   "GUIDED PRACTICE  ("+practice+" min)\n\nTry now — show every step:\n\nQ1.\n\nQ2.\n\nMark-scheme check:\n☐ Correct method   ☐ Correct substitution\n☐ Correct unit/sign   ☐ Final answer clear",
   "EXIT CHECK  ("+check+" min)\n\nAnswer independently:\n\n\nConfidence:  1  2  3  4  5\nOne thing I still need to practise:\n\nHomework set:  Yes / No"
  };
 }
 static String homeworkReport(String student,String subject,String topic,String strengths,String improve,String homework,String due){
  student=clean(student,"Student");subject=clean(subject,"Lesson");topic=clean(topic,"today's topic");
  strengths=clean(strengths,"Good effort and participation in class.");improve=clean(improve,"Keep practising timed questions and show every step.");
  homework=clean(homework,"Complete the practice questions from today's lesson.");due=clean(due,"before our next lesson");
  return "Hello, this is Praise from Next-Gen Scholars Academy.\n\n"+student+" studied "+topic+" in "+subject+" today.\n\nWhat went well: "+strengths+"\n\nNext step: "+improve+"\n\nHomework: "+homework+"\nPlease submit "+due+".\n\nThank you for your support.";
 }
 static int quizSeconds(int questions,int secondsEach){return Math.max(30,Math.min(7200,Math.max(1,questions)*Math.max(10,secondsEach)));}
 static String formatClock(long seconds){seconds=Math.max(0,seconds);long m=seconds/60,s=seconds%60;return String.format(Locale.US,"%d:%02d",m,s);}
 static double convert(double value,String from,String to){
  from=clean(from,"").toLowerCase(Locale.US);to=clean(to,"").toLowerCase(Locale.US);
  java.util.HashMap<String,Double> f=new java.util.HashMap<>();
  // length to metres
  f.put("mm",0.001);f.put("cm",0.01);f.put("m",1.0);f.put("km",1000.0);
  // mass to kilograms (separate family checked below)
  java.util.HashMap<String,Double> mass=new java.util.HashMap<>();mass.put("mg",0.000001);mass.put("g",0.001);mass.put("kg",1.0);mass.put("t",1000.0);
  java.util.HashMap<String,Double> time=new java.util.HashMap<>();time.put("ms",0.001);time.put("s",1.0);time.put("min",60.0);time.put("h",3600.0);
  java.util.HashMap<String,Double> vol=new java.util.HashMap<>();vol.put("ml",0.001);vol.put("l",1.0);vol.put("m3",1000.0);
  java.util.HashMap<String,Double>[] families=new java.util.HashMap[]{f,mass,time,vol};
  for(java.util.HashMap<String,Double> fam:families)if(fam.containsKey(from)&&fam.containsKey(to))return value*fam.get(from)/fam.get(to);
  if(from.equals("km/h")&&to.equals("m/s"))return value/3.6;
  if(from.equals("m/s")&&to.equals("km/h"))return value*3.6;
  if(from.equals("c")&&to.equals("k"))return value+273.15;
  if(from.equals("k")&&to.equals("c"))return value-273.15;
  throw new IllegalArgumentException("Choose units from the same family");
 }
 static String significantFigures(double value,int figures){
  figures=Math.max(1,Math.min(10,figures));if(value==0)return "0";
  int digits=(int)Math.floor(Math.log10(Math.abs(value)))+1;
  int decimals=Math.max(0,figures-digits);
  String out=String.format(Locale.US,"%."+decimals+"f",value);
  if(decimals==0&&digits>figures){double scale=Math.pow(10,digits-figures);out=String.format(Locale.US,"%.0f",Math.round(value/scale)*scale);}
  return out;
 }
 static String standardForm(double value){
  if(value==0)return "0";int exp=(int)Math.floor(Math.log10(Math.abs(value)));double mantissa=value/Math.pow(10,exp);
  return String.format(Locale.US,"%.3f × 10^%d",mantissa,exp);
 }
 static String workedExample(String subject,String topic){
  subject=clean(subject,"Lesson");topic=clean(topic,"Today's topic");
  String unit=subject.toLowerCase(Locale.US).contains("math")?"Check: sign, brackets and final value.":"Check: unit, sign/direction and whether the size makes sense.";
  return "WORKED EXAMPLE — "+topic+"\n"+subject+"\n\n1. Given / known:\n\n2. Formula or method:\n\n3. Substitute carefully:\n\n4. Calculate step by step:\n\n5. Answer:\n\n"+unit+"\nCommon trap:";
 }
 static String misconceptionCard(String subject,String topic){
  subject=clean(subject,"Lesson");topic=clean(topic,"Today's topic");
  return "WATCH OUT — "+topic+"\n"+subject+"\n\nMany students think:\n\nBut actually:\n\nWhy:\n\nQuick check question:\n\nAnswer / mark-scheme point:";
 }
 static String[] parseNames(String raw){
  java.util.ArrayList<String> out=new java.util.ArrayList<>();
  if(raw!=null)for(String n:raw.split("[,\n;]+")){String v=clean(n,"");if(!v.isEmpty()&&!out.contains(v))out.add(v);}
  return out.toArray(new String[0]);
 }
 static String pickName(String[] names,java.util.Set<String> used,java.util.Random random){
  if(names==null||names.length==0)return "";
  java.util.ArrayList<String> pool=new java.util.ArrayList<>();
  for(String n:names)if(used==null||!used.contains(n))pool.add(n);
  if(pool.isEmpty())pool.addAll(java.util.Arrays.asList(names));
  return pool.get((random==null?new java.util.Random():random).nextInt(pool.size()));
 }
 static String exitTicket(String subject,String topic){
  subject=clean(subject,"Lesson");topic=clean(topic,"Today's topic");
  return "EXIT TICKET — "+topic+"\n"+subject+"\n\n1. One key idea I learned:\n\n2. Answer this independently:\n\n3. Confidence:  1  2  3  4  5\n\n4. I still need help with:";
 }
 static String lessonSummary(String student,String subject,String topic,String keyPoints,String homework){
  student=clean(student,"Student");subject=clean(subject,"Lesson");topic=clean(topic,"today's topic");
  keyPoints=clean(keyPoints,"We practised the key method and checked common exam traps.");homework=clean(homework,"Complete the practice questions from today's lesson.");
  return "Hello, this is Praise from Next-Gen Scholars Academy.\n\n"+student+" studied "+topic+" in "+subject+" today.\n\nKey points: "+keyPoints+"\n\nHomework: "+homework+"\n\nPlease send a clear photo of the completed work before our next lesson.";
 }
 static String lessonChecklist(String subject,String topic){
  subject=clean(subject,"Lesson");topic=clean(topic,"Today's topic");
  return "LESSON CHECKLIST — "+topic+"\n"+subject+"\n\n☐ Starter / diagnostic done\n☐ Key idea explained in plain words\n☐ Worked example modelled step by step\n☐ Guided practice attempted\n☐ Mark-scheme points checked\n☐ Common trap named and corrected\n☐ Independent question attempted\n☐ Exit ticket / confidence checked\n☐ Homework set and due date clear";
 }
 static String markSchemeFeedback(String subject,String topic){
  subject=clean(subject,"Lesson");topic=clean(topic,"Today's topic");
  return "MARK-SCHEME FEEDBACK — "+topic+"\n"+subject+"\n\nMarks earned for:\n✓ Correct method / formula\n✓ Correct substitution / evidence\n✓ Correct working and units\n\nMarks lost because:\n\nExact correction:\n\nRewrite the final answer now:";
 }
 static String supportChallenge(String subject,String topic){
  subject=clean(subject,"Lesson");topic=clean(topic,"Today's topic");
  return "SUPPORT + CHALLENGE — "+topic+"\n"+subject+"\n\nSUPPORT (start here):\nUse the formula / sentence starter:\n\nCORE (everyone):\n\nCHALLENGE (stretch):\nExplain why, compare, or solve without the scaffold:\n\nCheck: units, sign, evidence and final conclusion.";
 }
 static String vocabularyCard(String subject,String topic){
  subject=clean(subject,"Lesson");topic=clean(topic,"Today's topic");
  return "KEY WORDS — "+topic+"\n"+subject+"\n\nWord:              Meaning in plain words:\n1.\n2.\n3.\n4.\n\nUse one key word in an exam sentence:\n\nTrap word to avoid confusing:";
 }
 static double percentageScore(double score,double total){
  if(total<=0)throw new IllegalArgumentException("Total must be above zero");
  return Math.max(0,Math.min(100,score/total*100));
 }
 static String scoreFeedback(double score,double total){
  double pct=percentageScore(score,total);
  String next=pct>=80?"Stretch: timed mixed questions and explain the method aloud.":pct>=60?"Secure the method: practise the missed mark-scheme points, then re-test.":pct>=40?"Re-teach the key idea with a worked example, then guided practice.":"Start again from the basics: diagnostic, plain-words explanation and one step at a time.";
  return String.format(Locale.US,"Score: %.0f / %.0f = %.1f%%\nNext step: %s",score,total,pct,next);
 }
 static double pressureShape(double pressure,String curve,double exponent){
  double v=Math.max(0,Math.min(1.4,pressure));
  if("soft".equals(curve))return Math.sqrt(v);
  if("firm".equals(curve))return v*v;
  if("custom".equals(curve))return Math.pow(v,Math.max(0.3,Math.min(2.5,exponent)));
  return v;
 }
 static double tiltFactor(double tiltRadians,boolean enabled){
  if(!enabled)return 1;
  double deg=Math.min(60,Math.abs(Math.toDegrees(tiltRadians)));
  return 1+0.55*(deg/60.0); // upright precise; tilted broader like pencil shading
 }
 static double[] predictedPoint(double x1,double y1,double x2,double y2,double maxStep){
  double dx=x2-x1,dy=y2-y1,len=Math.hypot(dx,dy);
  if(len<0.001||maxStep<=0)return new double[]{x2,y2};
  double step=Math.min(maxStep,len*0.55);
  return new double[]{x2+dx/len*step,y2+dy/len*step};
 }
 static String inputVerdict(boolean stylusSeen,boolean pressureVaries,boolean tiltSeen,boolean hoverSeen,boolean buttonSeen){
  if(!stylusSeen)return "No stylus event yet: connect Deco 640 by USB-C OTG and write a test stroke.";
  java.util.ArrayList<String> ok=new java.util.ArrayList<>(),missing=new java.util.ArrayList<>();
  ok.add("stylus");
  (pressureVaries?ok:missing).add("variable pressure");
  (tiltSeen?ok:missing).add("tilt");
  (hoverSeen?ok:missing).add("hover");
  (buttonSeen?ok:missing).add("stylus buttons");
  return "Android exposes: "+String.join(", ",ok)+(missing.isEmpty()?".":"; not seen yet: "+String.join(", ",missing)+".");
 }
 // v2.5 neat-writing ink math (pure/testable)
 static double stabilizationAlpha(double distance,int level){
  if(level<=0)return 1;
  double base=level==1?0.75:level==2?0.55:0.38;
  // Slow/small movements get most jitter removal; fast writing follows the pen closely.
  return Math.max(base,Math.min(0.92,base+distance/55.0));
 }
 static double[] stabilizedPoint(double prevX,double prevY,double rawX,double rawY,int level){
  double a=stabilizationAlpha(Math.hypot(rawX-prevX,rawY-prevY),level);
  return new double[]{prevX+(rawX-prevX)*a,prevY+(rawY-prevY)*a};
 }
 static double smoothedPressure(double prev,double raw,int level){
  if(level<=0)return raw;
  double a=level==1?0.75:level==2?0.55:0.38;
  return prev+(raw-prev)*a;
 }
 // v2.9 OpenBoard behaviour: stylus writes, finger selects/pans; lasso stays explicit
 static String effectiveGestureTool(boolean stylus,boolean eraserEnd,String tool){
  if(eraserEnd)return "eraser";
  if(stylus&&("select".equals(tool)||"pan".equals(tool)))return "pen";
  return tool==null?"pen":tool;
 }
 // v3.0 writing-first interface: pure layout/input decisions (unit tested)
 static boolean overlayVisibleWhileWriting(boolean writing,boolean autoHide){return !(writing&&autoHide);}
 static boolean palmGuardReject(boolean finger,boolean largeContact,boolean stylusSeen,float x,float y,float w,float h,float guardPx){
  if(!finger||guardPx<=0||w<=0||h<=0)return false;
  boolean bottom=y>=h-guardPx, edge=x<=guardPx*0.28f||x>=w-guardPx*0.28f;
  return (bottom||edge)&&(largeContact||stylusSeen);
 }
 static int primaryBarDp(boolean landscape){return landscape?68:56;}
 // v3.1 landscape large-writing: forced landscape by default, slim side rail, big default zoom
 static String requestedOrientationName(boolean landscapeOnly){return landscapeOnly?"sensorLandscape":"sensor";}
 static float largeWritingScale(int landscapeWidthDp){
  if(landscapeWidthDp>=900)return 1.45f;
  if(landscapeWidthDp>=700)return 1.35f;
  if(landscapeWidthDp>=560)return 1.25f;
  return 1.15f;
 }
 static int landscapeCanvasWidthDp(int screenWidthDp,int railDp){return Math.max(0,screenWidthDp-railDp);}
 static int primaryButtonDp(boolean landscape){return landscape?48:48;}
 static String railSide(boolean landscape,boolean leftHanded){return !landscape?"bottom":(leftHanded?"left":"right");}
 static int chromeDp(boolean moreTools,boolean landscape){return moreTools?(landscape?88:152):0;}
 // v2.7 board types + immediate alignment
 static double boardLineSpacing(String bg,double guideSpacing){
  if(bg==null)return guideSpacing;
  switch(bg){
   case "ruled":return 56;
   case "exam":return 56;
   case "music":return 18;
   case "graph":case "engineering":case "dots":case "isometric":case "axes":return 48;
   default:return guideSpacing;
  }
 }
 static boolean boardHasLines(String bg){
  return "ruled".equals(bg)||"exam".equals(bg)||"music".equals(bg)||"graph".equals(bg)||"engineering".equals(bg)||"dots".equals(bg)||"isometric".equals(bg)||"axes".equals(bg);
 }
 static String boardLabel(String bg){
  if(bg==null)return "Unruled white";
  switch(bg){
   case "ruled":return "Ruled notebook";
   case "unruled":case "white":return "Unruled white";
   case "dark":case "black":return "Dark board";
   case "whiteboard":return "Whiteboard";
   case "graph":return "Graph paper";
   case "dots":return "Dotted";
   case "isometric":return "Isometric";
   case "music":return "Music staff";
   case "exam":return "Exam paper";
   case "green":return "Green board";
   case "engineering":return "Engineering grid";
   case "axes":return "Coordinate axes";
   case "polar":return "Polar grid";
   case "log":return "Log grid";
   case "custom":return "Custom colour";
   default:return bg;
  }
 }
 static double immediateAlignShift(double value,double spacing){
  if(spacing<=0)return 0;
  return Math.round(value/spacing)*spacing-value;
 }
 static double snapShift(double value,double spacing,double threshold){
  if(spacing<=0||threshold<0)return 0;
  double target=Math.round(value/spacing)*spacing,shift=target-value;
  return Math.abs(shift)<=threshold?shift:0;
 }
 static java.util.ArrayList<Pt> simplifyStroke(java.util.List<Pt> pts,double epsilon){
  java.util.ArrayList<Pt> out=new java.util.ArrayList<>();
  if(pts==null||pts.isEmpty())return out;
  if(pts.size()<=2||epsilon<=0){for(Pt q:pts)out.add(q.copy());return out;}
  boolean[] keep=new boolean[pts.size()];keep[0]=keep[pts.size()-1]=true;
  simplifyRange(pts,0,pts.size()-1,epsilon,keep);
  for(int i=0;i<pts.size();i++)if(keep[i])out.add(pts.get(i).copy());
  return out;
 }
 static void simplifyRange(java.util.List<Pt> pts,int a,int b,double epsilon,boolean[] keep){
  if(b<=a+1)return;
  Pt p=pts.get(a),q=pts.get(b);double dx=q.x-p.x,dy=q.y-p.y,len=Math.hypot(dx,dy),best=-1;int bestI=-1;
  for(int i=a+1;i<b;i++){Pt r=pts.get(i);double d=len<0.001?Math.hypot(r.x-p.x,r.y-p.y):Math.abs(dy*r.x-dx*r.y+q.x*p.y-q.y*p.x)/len;
   if(d>best){best=d;bestI=i;}}
  if(best>epsilon&&bestI>0){keep[bestI]=true;simplifyRange(pts,a,bestI,epsilon,keep);simplifyRange(pts,bestI,b,epsilon,keep);}
 }

 // v2.6 one-tap Google Meet helpers (pure/testable)
 static String normalizeMeetInput(String raw){
  if(raw==null)return null;
  String v=raw.trim();
  if(v.isEmpty())return null;
  // Accept a pasted sentence containing a Meet link by extracting the URL.
  java.util.regex.Matcher url=java.util.regex.Pattern.compile("(?i)(?:https?://)?(?:www\\.)?meet\\.google\\.com/([a-z]{3}-[a-z]{4}-[a-z]{3})(?:[/?#\\s]|$)").matcher(v);
  String code=null;
  if(url.find())code=url.group(1).toLowerCase(Locale.US);
  else{
   String compact=v.toLowerCase(Locale.US).replaceAll("[\\s-]+","");
   if(compact.matches("[a-z]{10}"))code=compact.substring(0,3)+"-"+compact.substring(3,7)+"-"+compact.substring(7);
   else if(v.toLowerCase(Locale.US).matches("[a-z]{3}-[a-z]{4}-[a-z]{3}"))code=v.toLowerCase(Locale.US);
  }
  return code==null?null:"https://meet.google.com/"+code;
 }
 static String meetCode(String canonicalUrl){
  String u=normalizeMeetInput(canonicalUrl);
  return u==null?"":u.substring(u.lastIndexOf('/')+1);
 }
 static String meetShareGuide(){
  return "ONE-TAP GOOGLE MEET TEACHING\n\n"
   +"1. In Teaching Studio tap LIVE Meet, paste the Meet link or type the code (abc-defg-hij), then tap Join Meet + Teach. The board switches to clean Live Mode and Meet opens.\n"
   +"2. In Meet, join the meeting and check your microphone.\n"
   +"3. In Meet tap the three dots / More, then Share screen, then Start sharing. Android may ask you to confirm sharing your whole screen — that confirmation is controlled by Android and Meet, so Teaching Studio cannot tap it for you.\n"
   +"4. Switch back to Teaching Studio with the Recents button. Students now see this board. Write with the Deco 640.\n"
   +"5. On the board, the live overlay gives Pen, Eraser, Undo, Redo, previous/next page, Timer, Meet and Exit. The fixed bottom bar also stays visible.\n"
   +"6. Tap Meet in the overlay anytime to manage participants, chat or stop sharing, then switch back to the board.\n"
   +"7. To finish: in Meet tap Stop sharing, leave the call, return here and tap Exit in the overlay.\n\n"
   +"Honest Android limits: Teaching Studio cannot start Meet screen sharing, see participants/chat, mute anyone, or capture Meet internal audio. The overlay lives inside Teaching Studio; it does not float over the Meet app. While sharing, students see everything on your screen, including notifications — turn on Do Not Disturb before class.";
 }
 // v3.2 laptop-like teaching: clean student view decisions (unit tested)
 static boolean studentViewShowsChrome(boolean studentView){return !studentView;}
 static boolean studentViewShowsExitChip(boolean studentView){return studentView;}
 static boolean studentViewShowsTimer(boolean studentView,boolean timerRunning){return timerRunning;}
 static String studentPageLabel(int page,int total){int t=Math.max(1,total);int p=Math.max(1,Math.min(page,t));return p+" / "+t;}
 static String presentationHeader(String title,String subject,String student){
  StringBuilder s=new StringBuilder(clean(title,"Lesson"));
  if(subject!=null&&!subject.trim().isEmpty())s.append("  •  ").append(subject.trim());
  if(student!=null&&!student.trim().isEmpty())s.append("  •  ").append(student.trim());
  return s.toString();
 }
 static String laptopChecklist(){
  return "LAPTOP MODE — TEACH FROM YOUR PHONE LIKE A LAPTOP\n\n"
   +"1. Turn on Do Not Disturb. Plug in power for a long lesson. Connect the Deco 640 by USB-C OTG.\n"
   +"2. Open your PDF/slides first if you will teach from them (Laptop mode → Open PDF / slides), or start on the whiteboard. Set a timer if the class is timed.\n"
   +"3. Tap Laptop mode → Start Laptop mode + Join Meet. The phone stays landscape, writing is large, and Student view hides toolbars, menus and page controls — students see a clean board, like a laptop whiteboard. Only a tiny Show controls chip and page number remain so you can exit.\n"
   +"4. In Meet join, then Share screen → Start sharing (Android/Meet ask you to confirm; no app can tap that for you). Switch back to Teaching Studio.\n"
   +"5. Write with the Deco. Rest your palm — palm guard ignores it. Two fingers move/zoom. To change page, colour, timer or record, tap Show controls, make the change, then Student view again.\n"
   +"6. Recording: Laptop mode → Record lesson records screen + your microphone to Movies/TeachingStudio.\n"
   +"7. Finish: Stop sharing in Meet, leave, then Show controls → Export to send the lesson PDF to students/parents.\n\n"
   +"Honest limits: students see your whole phone screen while sharing, including any notification that appears — Do Not Disturb matters. Teaching Studio cannot see Meet chat/participants, mute anyone, start sharing for you, or capture Meet internal audio. A phone screen is smaller than a laptop, so write large and use pages instead of crowding one page.";
 }
 // v3.3 easy navigation catalog (pure/testable)
 static String[][] navCatalog(){
  return new String[][]{
   {"Start writing","close","Teach now","board pen write continue"},
   {"New whiteboard","new","Teach now","new lesson blank"},
   {"My lessons","lessons","Teach now","open saved lesson"},
   {"Laptop mode + Meet","laptop","Teach now","meet share student view laptop"},
   {"Google Meet","live","Teach now","join meeting link code"},
   {"Student view","student","Teach now","hide controls share clean"},
   {"PDF / slides","pdf","Files","import annotate document"},
   {"Slides / images","slides","Files","pptx image presentation"},
   {"PDF studio","pdfstudio","Files","thumbnails search bookmarks pages"},
   {"Templates","templates","Board","ruled graph dark exam board"},
   {"Teaching tools","tools","Subject tools","maths physics chemistry diagrams"},
   {"Formula library","formulas","Subject tools","formula search"},
   {"Question bank","questions","Subject tools","practice questions solutions"},
   {"Equation balancer","balancer","Subject tools","chemistry balance"},
   {"Chemistry calculations","chemcalc","Subject tools","mole ph titration"},
   {"Lesson Pack","pack","Class","objectives starter practice exit"},
   {"Class tools","class","Class","picker cover checklist feedback"},
   {"Timer / quiz","quiz","Class","countdown quiz timer"},
   {"Random student picker","picker","Class","choose student fair"},
   {"Homework & parent report","report","Class","whatsapp parent homework"},
   {"Record lesson","record","Share","screen microphone video"},
   {"Voice notes","voice","Share","audio note"},
   {"Export / share","export","Share","pdf image whatsapp send"},
   {"Deco 640 setup","deco","Settings & help","xp pen tablet otg"},
   {"Diagnostics","diag","Settings & help","pressure tilt buttons test"},
   {"Settings","settings","Settings & help","theme landscape palm writing"},
   {"Help","help","Settings & help","guide limits android"},
   {"Check for updates","update","Settings & help","github update version"}
  };
 }
 static boolean navMatches(String[] item,String query){
  if(query==null||query.trim().isEmpty())return true;
  String hay=(item[0]+" "+item[2]+" "+item[3]).toLowerCase(Locale.US);
  for(String w:query.toLowerCase(Locale.US).trim().split("\\s+"))if(!hay.contains(w))return false;
  return true;
 }
 static String androidLimitsShort(){return "Android limits: Meet asks you to confirm Share screen; students see notifications unless Do Not Disturb is on; Meet chat/internal audio stay in Meet; Deco pressure/tilt/buttons depend on Android exposing them.";}
 static String safeFileName(String title,String suffix){
  String base=clean(title,"Teaching-Studio").replaceAll("[^A-Za-z0-9]+","-").replaceAll("^-+|-+$","");
  if(base.isEmpty())base="Teaching-Studio";if(base.length()>60)base=base.substring(0,60).replaceAll("-+$","");
  return base+"-"+clean(suffix,"lesson").replaceAll("[^A-Za-z0-9]+","-");
 }

 // v4.0 continuous board scroll: down is unlimited, up stops at board top.
 static float scrollBoardOffsetY(float offY,float viewHeight,int direction){
  float h=Math.max(1f,viewHeight);float step=h*0.82f;
  if(direction>0)return offY-step; // Scroll Down: reveal fresh board below, no limit
  if(direction<0)return Math.min(40f,offY+step); // Scroll Up: back to previous steps/top
  return offY;
 }
 static float fingerScrollOffsetY(float offY,float dy){return Math.min(40f,offY+dy);}
 static float autoScrollOffsetY(float offY,float viewHeight,float touchY){
  float h=Math.max(1f,viewHeight);
  if(touchY>h*0.88f)return offY-h*0.35f;
  if(touchY<h*0.06f)return Math.min(40f,offY+h*0.25f);
  return offY;
 }
 static int boardScrollScreens(float offY,float viewHeight){
  float h=Math.max(1f,viewHeight);return Math.max(0,Math.round((40f-offY)/(h*0.82f)));
 }
 // v4.1 slim side slider (radio-volume style): drag the round thumb down to
 // move down the board without limit, drag up to return to previous steps.
 // Relative scrub: finger delta x gain moves the board; top clamps, bottom
 // never does. Thumb position is asymptotic so it always reflects depth.
 static float sliderScrubOffsetY(float offY,float fingerDy){
  return Math.min(40f,offY-fingerDy*3.0f);
 }
 static float sliderThumbFraction(float offY,float viewHeight){
  float h=Math.max(1f,viewHeight);float depth=Math.max(0f,40f-offY);
  return depth/(depth+h*1.5f);
 }
 // v4.1 writing repair: a finger (or a Deco pen Android reports as finger/
 // mouse) must ALWAYS write with the pen tool, in page AND continuous mode.
 // Only an actually-down stylus (palm resting beside it) or an explicit
 // stylus-only setting the user turned on may stop finger writing.
 static boolean fingerMayWrite(boolean stylusOnly,boolean stylusDown,boolean palmReject){
  if(stylusOnly)return false;
  if(palmReject&&stylusDown)return false;
  return true;
 }
}
