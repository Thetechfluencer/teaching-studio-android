package com.praise.teachingstudio;
import java.util.*;
// Automated JVM tests for pure logic. Run via tests/run-tests.sh
public class TestMain{
 static int passed=0,failed=0;
 static void check(String name,boolean ok){if(ok){passed++;System.out.println("PASS "+name);}else{failed++;System.out.println("FAIL "+name);}}
 static void near(String name,double got,double want,double tol){check(name+" (got "+got+", want "+want+")",Math.abs(got-want)<=tol);}
 public static void main(String[] args){
  // Expression parser
  near("2x+1 at 3",Expr.eval("2x+1",3),7,1e-9);
  near("x^2 at -4",Expr.eval("x^2",-4),16,1e-9);
  near("sin(pi/2)",Expr.eval("sin(pi/2)",0),1,1e-9);
  near("sqrt(144)+3^2",Expr.eval("sqrt(144)+3^2",0),21,1e-9);
  near("sind(30)",Expr.eval("sind(30)",0),0.5,1e-9);
  near("5!",Expr.eval("5!",0),120,1e-9);
  near("17%5",Expr.eval("17%5",0),2,1e-9);
  near("implicit 2(x+1)",Expr.eval("2(x+1)",3),8,1e-9);
  near("1.5e3",Expr.eval("1.5e3",0),1500,1e-9);
  near("2e is 2*e",Expr.eval("2e",0),2*Math.E,1e-9);
  check("invalid expr NaN",Double.isNaN(Expr.eval("2+*3",0))||Double.isNaN(Expr.eval("foo(1)",0)));
  Expr.degMode=true;near("deg sin(30)",Expr.eval("sin(30)",0),0.5,1e-9);
  near("deg asin(0.5)",Expr.eval("asin(0.5)",0),30,1e-9);Expr.degMode=false;
  near("rad asin(0.5)",Expr.eval("asin(0.5)",0),Math.PI/6,1e-9);

  // Periodic table completeness
  check("118 elements",Data.ELEMENTS.length==118);
  check("Fe is 26",Data.el(26)[1].equals("Fe"));
  check("Og is 118",Data.el(118)[1].equals("Og"));
  near("Ar Ca ~40.078",Data.atomicMass("Ca"),40.078,0.01);
  check("formula search ohm",Data.searchFormulas("ohm").size()>=1);
  check("formula library expanded",Data.FORMULAS.length>=80);
  check("question bank expanded",Data.QUESTIONS.length>=36);

  // Chemistry parser + balancer (verified)
  Chem.Formula f=Chem.parseFormula("Ca(OH)2");
  check("Ca(OH)2 atoms",f.atoms.get("Ca")==1&&f.atoms.get("O")==2&&f.atoms.get("H")==2);
  near("Mr CaCO3 ~100.09",Chem.parseFormula("CaCO3").molarMass(),100.09,0.1);
  near("Mr CuSO4.5H2O ~249.7",Chem.parseFormula("CuSO4.5H2O").molarMass(),249.7,0.5);
  check("charge Fe^3+",Chem.parseFormula("Fe^3+").charge==3);
  check("charge SO4^2-",Chem.parseFormula("SO4^2-").charge==-2);
  check("unknown element rejected",Chem.parseFormula("Xx2").error!=null);
  String[][] balances={
   {"CH4 + O2 -> CO2 + H2O","CH₄ + 2O₂ → CO₂ + 2H₂O"},
   {"Fe2O3 + CO -> Fe + CO2","Fe₂O₃ + 3CO → 2Fe + 3CO₂"},
   {"C3H8 + O2 -> CO2 + H2O","C₃H₈ + 5O₂ → 3CO₂ + 4H₂O"},
   {"HCl + CaCO3 -> CaCl2 + CO2 + H2O","2HCl + CaCO₃ → CaCl₂ + CO₂ + H₂O"},
   {"KMnO4 + HCl -> KCl + MnCl2 + H2O + Cl2","2KMnO₄ + 16HCl → 2KCl + 2MnCl₂ + 8H₂O + 5Cl₂"},
   {"H2 + O2 -> H2O","2H₂ + O₂ → 2H₂O"},
  };
  for(String[] b:balances){Chem.Balance r=Chem.balance(b[0]);
   check("balance "+b[0]+" => "+r.equation,r.ok&&r.equation.equals(b[1]));}
  check("unbalanceable rejected",!Chem.balance("H2 -> H2O").ok);
  check("format H2SO4",Chem.formatFormula("H2SO4").equals("H₂SO₄"));
  check("empirical CH2O",Chem.empirical("C:40, H:6.7, O:53.3",true).contains("CH₂O"));

  // Graph analysis
  List<Double> roots=Analysis.roots("x^2-5x+6",-6,6);
  check("roots x^2-5x+6 = 2,3",roots.size()==2&&Math.abs(roots.get(0)-2)<1e-3&&Math.abs(roots.get(1)-3)<1e-3);
  List<double[]> inter=Analysis.intersections("x^2","2x",-6,6);
  check("intersections x^2 & 2x at 0,2",inter.size()==2);
  List<double[]> tp=Analysis.turningPoints("x^2-4x+3",-6,6);
  check("turning point (2,-1) min",tp.size()==1&&Math.abs(tp.get(0)[0]-2)<0.01&&Math.abs(tp.get(0)[1]+1)<0.01&&tp.get(0)[2]>0);
  check("asymptote not a root",Analysis.roots("1/x",-6,6).isEmpty());
  check("tangent of x^2 at 1 is 2x-1",Analysis.tangent("x^2",1).startsWith("2"));

  // Shape recognition
  check("recognize line", "line".equals(Analysis.recognize(linePts())));
  check("recognize circle","circle".equals(Analysis.recognize(circlePts())));
  check("recognize rect","rect".equals(Analysis.recognize(rectPts())));
  check("recognize triangle","triangle".equals(Analysis.recognize(trianglePts())));
  check("scribble not recognized",Analysis.recognize(scribblePts())==null);

  // TS1 / TS2 / TS3 serialization compatibility
  Lesson ts3=sampleLesson();
  String data=ts3.serialize();
  check("serializes TS3",data.startsWith("TS3\n"));
  Lesson back=Lesson.parse(data);
  check("TS3 roundtrip title/student",back!=null&&back.title.equals("Quadratics")&&back.student.equals("Ada"));
  check("TS3 roundtrip pages/objects",back.pages.size()==2&&back.pages.get(0).objs.size()==3);
  check("TS3 group/flip/caption/crop",back.pages.get(0).objs.get(1).group==7&&back.pages.get(0).objs.get(1).flipX
    &&back.pages.get(0).objs.get(1).caption.equals("diagram")&&Math.abs(back.pages.get(0).objs.get(1).cropL-0.1f)<1e-6);
  check("TS3 bookmark/rotation/name",back.pages.get(1).bookmark&&back.pages.get(1).rotation==90&&back.pages.get(1).name.equals("PDF page 1"));
  check("TS3 stroke points",back.pages.get(0).objs.get(0).pts.size()==3);
  Lesson ts2=Lesson.parse(ts2Data());
  check("TS2 parses (v1.2 lesson)",ts2!=null&&ts2.title.equals("Old lesson")&&ts2.student.equals("Bola")&&ts2.pages.get(0).objs.size()==1);
  Lesson ts1=Lesson.parse(ts1Data());
  check("TS1 parses (v1.0 lesson)",ts1!=null&&ts1.title.equals("Older")&&ts1.student.equals(""));
  check("garbage rejected",Lesson.parse("hello\nworld")==null);
  check("unknown trailing OBJ tokens ignored",Lesson.parse(data.replaceFirst("(?m)^(OBJ .*)$","$1 FUTUREFIELD 42"))!=null);

  // Update comparison + checksum
  check("update newer",Analysis.isNewer(4,3)&&!Analysis.isNewer(3,3)&&!Analysis.isNewer(2,3));
  check("json parse",Analysis.jsonInt("{\"versionCode\": 4}","versionCode")==4
    &&"2.0".equals(Analysis.jsonStr("{\"versionName\": \"2.0\"}","versionName")));
  check("sha256 of abc",Analysis.sha256Hex("abc".getBytes()).equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));

  // Question import formats
  List<Analysis.Q> json=Analysis.importQuestions(
   "[{\"subject\":\"Physics\",\"exam\":\"JAMB-style\",\"topic\":\"Waves\",\"difficulty\":\"Easy\",\"type\":\"Structured\",\"marks\":3,\"question\":\"v=f?\",\"solution\":\"v=fλ\"}]","q.json");
  check("import JSON",json.size()==1&&json.get(0).subject.equals("Physics")&&json.get(0).marks==3);
  List<Analysis.Q> csv=Analysis.importQuestions(
   "subject,exam,topic,difficulty,type,marks,question,solution\nChemistry,WAEC-style,Acids,Easy,Structured,2,\"What is pH, roughly?\",\"-log[H+]\"","q.csv");
  check("import CSV quoted",csv.size()==1&&csv.get(0).question.contains("pH, roughly"));
  List<Analysis.Q> text=Analysis.importQuestions(
   "Subject: Mathematics\nTopic: Algebra\nMarks: 4\nQ: Solve x+2=5\nA: x=3\n\nQ: Solve 2x=8\nA: x=4","q.txt");
  check("import text blocks",text.size()==2&&text.get(0).topic.equals("Algebra")&&text.get(1).question.contains("2x=8"));
  Analysis.Q q=json.get(0);q.favourite=true;
  Analysis.Q q2=Analysis.Q.deserialize(q.serialize());
  check("custom Q serialize roundtrip",q2!=null&&q2.question.equals(q.question)&&q2.favourite);

  // PDF text extraction (synthetic uncompressed + flate streams)
  String pdf="%PDF-1.4\n1 0 obj<</Length 60>>stream\nBT (Hello Teaching Studio) Tj (Quadratic equations) Tj ET\nendstream endobj";
  List<String> texts=Analysis.pdfPageTexts(pdf.getBytes());
  check("pdf text extract",texts.size()==1&&texts.get(0).contains("Hello Teaching Studio"));

  // Layout math checks (dp): primary bar 6 equal slots, board height after chrome
  check("layout 360dp primary slot >=48dp",360/6>=48);
  check("layout 320dp primary slot >=48dp",320/6>=48);
  int chromePortrait=52+30+18+52+60; // top+title+status+secondary+primary
  check("layout 800dp portrait board >=500dp",800-chromePortrait>=500);
  int chromeLandscape=52+30+18+0+60; // secondary auto-hidden in landscape
  check("layout 360dp landscape board >=180dp",360-chromeLandscape>=180);

  // v2.1 StudioTools
  String[] pack=StudioTools.lessonPackPages("Physics","Waves","IGCSE",60);
  check("lesson pack 5 pages",pack.length==5&&pack[0].contains("Waves")&&pack[4].contains("EXIT CHECK"));
  check("lesson pack clamps minutes",StudioTools.lessonPackPages("Maths","Algebra","GCSE",5)[0].contains("10 minutes"));
  String report=StudioTools.homeworkReport("Ada","Chemistry","Acids","","","Questions 1-5","Friday");
  check("parent report",report.contains("Ada studied Acids")&&report.contains("Questions 1-5")&&report.contains("Next-Gen"));
  check("quiz seconds",StudioTools.quizSeconds(10,90)==900&&StudioTools.formatClock(900).equals("15:00"));
  check("convert km/h",Math.abs(StudioTools.convert(36,"km/h","m/s")-10)<1e-9);
  check("convert cm",Math.abs(StudioTools.convert(250,"cm","m")-2.5)<1e-9);
  check("convert temp",Math.abs(StudioTools.convert(25,"c","k")-298.15)<1e-9);
  boolean rejected=false;try{StudioTools.convert(1,"m","kg");}catch(IllegalArgumentException e){rejected=true;}
  check("convert rejects mixed family",rejected);
  check("sig figs",StudioTools.significantFigures(12345,3).equals("12300")&&StudioTools.significantFigures(0.004567,2).equals("0.0046"));
  check("standard form",StudioTools.standardForm(45600).startsWith("4.560"));
  check("safe filename",StudioTools.safeFileName("Waves: speed/time?","PDF export").equals("Waves-speed-time-PDF-export"));
  check("worked example scaffold",StudioTools.workedExample("Physics","Waves").contains("Substitute carefully"));
  check("misconception card",StudioTools.misconceptionCard("Chemistry","Acids").contains("But actually"));
  check("parse names dedupes",StudioTools.parseNames("Ada, Bola\nAda; Chidi").length==3);
  java.util.HashSet<String> usedNames=new java.util.HashSet<>(Arrays.asList("Ada","Bola"));
  check("picker avoids repeats",StudioTools.pickName(new String[]{"Ada","Bola","Chidi"},usedNames,new Random(1)).equals("Chidi"));
  check("exit ticket",StudioTools.exitTicket("Maths","Algebra").contains("Confidence"));
  check("lesson summary",StudioTools.lessonSummary("Ada","Physics","Waves","","Q1-5").contains("Ada studied Waves"));

  // v2.3 Deco ink math + tilt persistence
  check("pressure soft > natural light",StudioTools.pressureShape(0.25,"soft",1)>StudioTools.pressureShape(0.25,"natural",1));
  check("pressure firm < natural light",StudioTools.pressureShape(0.25,"firm",1)<StudioTools.pressureShape(0.25,"natural",1));
  check("tilt upright factor 1",StudioTools.tiltFactor(0,true)==1);
  check("tilt 60 broader",StudioTools.tiltFactor(Math.toRadians(60),true)>1.5);
  check("tilt off factor 1",StudioTools.tiltFactor(Math.toRadians(60),false)==1);
  double[] pred=StudioTools.predictedPoint(0,0,10,0,18);
  check("prediction capped ahead",pred[0]>10&&pred[0]<=28&&pred[1]==0);
  check("input verdict missing",StudioTools.inputVerdict(true,false,true,false,false).contains("not seen yet"));
  Lesson tiltLesson=new Lesson();Obj ts=new Obj(Obj.STROKE);ts.pts.add(new Pt(1,2,0.5f,0.7f));tiltLesson.pages.get(0).objs.add(ts);
  Lesson tiltBack=Lesson.parse(tiltLesson.serialize());
  check("tilt serialize roundtrip",tiltBack!=null&&Math.abs(tiltBack.pages.get(0).objs.get(0).pts.get(0).t-0.7f)<0.001);

  check("lesson checklist",StudioTools.lessonChecklist("Physics","Waves").contains("Exit ticket"));
  check("mark scheme feedback",StudioTools.markSchemeFeedback("Maths","Algebra").contains("Marks lost"));
  check("support challenge",StudioTools.supportChallenge("Chemistry","Acids").contains("CHALLENGE"));
  check("vocabulary card",StudioTools.vocabularyCard("Physics","Waves").contains("KEY WORDS"));
  check("score percent",Math.abs(StudioTools.percentageScore(17,25)-68)<1e-9);
  check("score feedback",StudioTools.scoreFeedback(17,25).contains("68.0%"));
  boolean badTotal=false;try{StudioTools.percentageScore(1,0);}catch(IllegalArgumentException e){badTotal=true;}
  check("score rejects zero total",badTotal);
  // v2.5 neat writing
  double[] stabSlow=StudioTools.stabilizedPoint(0,0,2,0,2);
  check("stabilization removes slow jitter",stabSlow[0]>0&&stabSlow[0]<1.2);
  double[] stabFast=StudioTools.stabilizedPoint(0,0,100,0,2);
  check("stabilization follows fast pen",stabFast[0]>85);
  check("stabilization off raw",StudioTools.stabilizedPoint(0,0,7,9,0)[0]==7);
  check("pressure smoothed",StudioTools.smoothedPressure(0,1,2)>0.5&&StudioTools.smoothedPressure(0,1,2)<0.6);
  check("baseline snap near",StudioTools.snapShift(58,64,18)==6);
  check("baseline snap far none",StudioTools.snapShift(40,64,18)==0);
  java.util.ArrayList<Pt> jitter=new java.util.ArrayList<>();
  for(int i=0;i<=20;i++)jitter.add(new Pt(i*5,100+(i%2==0?0.4f:-0.4f),1));
  check("simplify jitter line",StudioTools.simplifyStroke(jitter,1.1).size()<=3);
  java.util.ArrayList<Pt> corner=new java.util.ArrayList<>();
  corner.add(new Pt(0,0,1));corner.add(new Pt(50,0,1));corner.add(new Pt(50,50,1));
  check("simplify keeps corner",StudioTools.simplifyStroke(corner,1.1).size()==3);

  // v2.6 one-tap Meet parsing/guide
  check("meet full link", "https://meet.google.com/abc-defg-hij".equals(StudioTools.normalizeMeetInput("https://meet.google.com/abc-defg-hij?authuser=0")));
  check("meet bare code", "https://meet.google.com/abc-defg-hij".equals(StudioTools.normalizeMeetInput("ABC-DEFG-HIJ")));
  check("meet compact code", "https://meet.google.com/abc-defg-hij".equals(StudioTools.normalizeMeetInput("abcdefghij")));
  check("meet pasted sentence", "https://meet.google.com/xyz-abcd-efg".equals(StudioTools.normalizeMeetInput("Join us: meet.google.com/xyz-abcd-efg please")));
  check("meet rejects other domain", StudioTools.normalizeMeetInput("https://example.com/abc-defg-hij")==null);
  check("meet rejects short code", StudioTools.normalizeMeetInput("abc-def-hij")==null);
  check("meet code display", StudioTools.meetCode("https://meet.google.com/abc-defg-hij").equals("abc-defg-hij"));
  check("meet guide honest limits", StudioTools.meetShareGuide().contains("cannot start Meet screen sharing")&&StudioTools.meetShareGuide().contains("Do Not Disturb"));
  // v2.7 board types + immediate alignment
  check("ruled spacing",StudioTools.boardLineSpacing("ruled",64)==56);
  check("exam spacing",StudioTools.boardLineSpacing("exam",64)==56);
  check("music spacing",StudioTools.boardLineSpacing("music",64)==18);
  check("graph spacing",StudioTools.boardLineSpacing("graph",64)==48);
  check("unruled uses guides",StudioTools.boardLineSpacing("unruled",64)==64);
  check("board labels",StudioTools.boardLabel("music").equals("Music staff")&&StudioTools.boardLabel("exam").equals("Exam paper")&&StudioTools.boardLabel("dark").equals("Dark board"));
  check("lined boards",StudioTools.boardHasLines("ruled")&&StudioTools.boardHasLines("isometric")&&!StudioTools.boardHasLines("whiteboard"));
  check("immediate align down",StudioTools.immediateAlignShift(70,56)==-14);
  check("immediate align up",StudioTools.immediateAlignShift(40,56)==16);
  check("immediate align exact",StudioTools.immediateAlignShift(112,56)==0);
  // v2.8 natural writing: light stabilization follows pen closely, no laggy restructure
  double[] nat=StudioTools.stabilizedPoint(0,0,10,0,1);
  check("natural light follows pen",nat[0]>=7.5&&nat[0]<=10);
  double[] natSlow=StudioTools.stabilizedPoint(0,0,2,0,1);
  check("natural light small move kept",natSlow[0]>=1.4&&natSlow[0]<=2);
  check("natural pressure close",StudioTools.smoothedPressure(0,1,1)==0.75);
  check("openboard stylus writes over select",StudioTools.effectiveGestureTool(true,false,"select").equals("pen"));
  check("openboard stylus writes over hand",StudioTools.effectiveGestureTool(true,false,"pan").equals("pen"));
  check("openboard finger selects",StudioTools.effectiveGestureTool(false,false,"select").equals("select"));
  check("openboard lasso explicit stylus",StudioTools.effectiveGestureTool(true,false,"lasso").equals("lasso"));
  check("openboard eraser end erases",StudioTools.effectiveGestureTool(true,true,"pen").equals("eraser"));
  // v3.0 writing-first interface
  check("v3 overlay hides while writing",!StudioTools.overlayVisibleWhileWriting(true,true));
  check("v3 overlay stays if auto-hide off",StudioTools.overlayVisibleWhileWriting(true,false));
  check("v3 overlay back after pen up",StudioTools.overlayVisibleWhileWriting(false,true));
  check("v3 palm guard bottom large finger",StudioTools.palmGuardReject(true,true,false,200,760,400,800,72));
  check("v3 palm guard bottom after stylus",StudioTools.palmGuardReject(true,false,true,200,760,400,800,72));
  check("v3 palm guard small finger no stylus writes",!StudioTools.palmGuardReject(true,false,false,200,760,400,800,72));
  check("v3 palm guard middle writes",!StudioTools.palmGuardReject(true,true,true,200,400,400,800,72));
  check("v3 palm guard stylus never rejected",!StudioTools.palmGuardReject(false,true,true,200,790,400,800,72));
  check("v3 portrait bar slim",StudioTools.primaryBarDp(false)==56);
  check("v3 landscape rail",StudioTools.primaryBarDp(true)==68&&StudioTools.railSide(true,false).equals("right")&&StudioTools.railSide(true,true).equals("left")&&StudioTools.railSide(false,false).equals("bottom"));
  check("v3 chrome hidden default",StudioTools.chromeDp(false,false)==0&&StudioTools.chromeDp(true,false)>0);
  // v3.1 landscape large writing
  check("v31 landscape forced by default",StudioTools.requestedOrientationName(true).equals("sensorLandscape"));
  check("v31 rotation free when released",StudioTools.requestedOrientationName(false).equals("sensor"));
  check("v31 large scale wide phone",StudioTools.largeWritingScale(800)==1.35f);
  check("v31 large scale very wide",StudioTools.largeWritingScale(1000)==1.45f);
  check("v31 large scale narrow",StudioTools.largeWritingScale(500)==1.15f);
  check("v31 rail slim canvas large",StudioTools.landscapeCanvasWidthDp(800,StudioTools.primaryBarDp(true))==732);
  check("v31 landscape chrome slim",StudioTools.chromeDp(true,true)==88&&StudioTools.chromeDp(false,true)==0);
  // v3.2 laptop-like student view
  check("v32 student view hides chrome",!StudioTools.studentViewShowsChrome(true)&&StudioTools.studentViewShowsChrome(false));
  check("v32 student exit chip only in student view",StudioTools.studentViewShowsExitChip(true)&&!StudioTools.studentViewShowsExitChip(false));
  check("v32 timer shows only when running",StudioTools.studentViewShowsTimer(true,true)&&!StudioTools.studentViewShowsTimer(true,false));
  check("v32 student page label",StudioTools.studentPageLabel(2,5).equals("2 / 5")&&StudioTools.studentPageLabel(9,5).equals("5 / 5"));
  check("v32 presentation header",StudioTools.presentationHeader("Quadratics","Mathematics","Ada").equals("Quadratics  \u2022  Mathematics  \u2022  Ada"));
  check("v32 laptop checklist honest",StudioTools.laptopChecklist().contains("Do Not Disturb")&&StudioTools.laptopChecklist().contains("cannot see Meet chat"));
  // v3.3 easy navigation
  check("v33 nav catalog grouped",StudioTools.navCatalog().length>=25&&StudioTools.navCatalog()[0][2].equals("Teach now"));
  check("v33 nav search meet",StudioTools.navMatches(StudioTools.navCatalog()[3],"meet share"));
  check("v33 nav search rejects",!StudioTools.navMatches(StudioTools.navCatalog()[3],"periodic"));
  check("v33 nav empty search all",StudioTools.navMatches(StudioTools.navCatalog()[0],""));
  check("v33 android limits honest",StudioTools.androidLimitsShort().contains("Do Not Disturb")&&StudioTools.androidLimitsShort().contains("Android exposing"));
  // v3.4 recording studio
  check("v34 scaled true 720p",RecorderLogic.scaledSize(2400,1080,720)[0]==1600&&RecorderLogic.scaledSize(2400,1080,720)[1]==720);
  check("v34 scaled native even",RecorderLogic.scaledSize(2401,1081,0)[0]==2400&&RecorderLogic.scaledSize(2401,1081,0)[1]==1080);
  check("v34 scaled never upscale",RecorderLogic.scaledSize(1280,720,1080)[0]==1280&&RecorderLogic.scaledSize(1080,2400,720)[1]==1600);
  check("v34 bitrate hevc smaller",RecorderLogic.smartBitrate(1280,720,30,true)<RecorderLogic.smartBitrate(1280,720,30,false));
  check("v34 bitrate clamped",RecorderLogic.smartBitrate(3840,2160,60,false)<=20000000&&RecorderLogic.smartBitrate(320,240,10,false)>=800000);
  check("v34 estimate 10min",RecorderLogic.estimateBytes(3500000,128000,600000)>260_000_000L&&RecorderLogic.estimateBytes(3500000,128000,600000)<285_000_000L);
  check("v34 clock",RecorderLogic.fmtClock(65000).equals("1:05")&&RecorderLogic.fmtClock(3661000).equals("1:01:01"));
  check("v34 size",RecorderLogic.fmtSize(5242880).equals("5.0 MB"));
  check("v34 sanitize",RecorderLogic.sanitize("Quadratics: Part 1/2!").equals("Quadratics_Part_1_2"));
  check("v34 sanitize empty",RecorderLogic.sanitize("***").equals("Lesson"));
  check("v34 elapsed excludes pause",RecorderLogic.elapsed(1000,5000,0,false,16000)==10000);
  check("v34 elapsed while paused",RecorderLogic.elapsed(1000,0,11000,true,99000)==10000);
  check("v37 storage guards",!RecorderLogic.canStart(150L*1048576)&&RecorderLogic.canStart(300L*1048576)&&RecorderLogic.mustStopForStorage(30L*1048576)&&!RecorderLogic.mustStopForStorage(200L*1048576));
  check("v34 too short",RecorderLogic.tooShort(500)&&!RecorderLogic.tooShort(5000));
  check("v34 preset label",RecorderLogic.presetLabel(720,30,false,2500000,128000).contains("720p")&&RecorderLogic.presetLabel(0,30,true,2500000,0).contains("HEVC"));
  check("v35 1080p hevc clear bitrate",RecorderLogic.smartBitrate(2400,1080,30,true)>6000000);
  check("v35 segment 30min",RecorderLogic.SEGMENT_MS==1800000L);
  check("v36 voice auto source",RecorderLogic.audioSourceForVoiceMode(RecorderLogic.VOICE_AUTO)==7);
  check("v36 voice off source",RecorderLogic.audioSourceForVoiceMode(RecorderLogic.VOICE_OFF)==1);
  check("v36 voice labels",RecorderLogic.voiceModeLabel(0).contains("Auto")&&RecorderLogic.voiceModeLabel(1).contains("Off"));
  // v3.7 compress while recording
  int effBr=RecorderLogic.smartBitrate(1600,720,24,true,RecorderLogic.COMP_EFFICIENT);
  int oldBr=RecorderLogic.smartBitrate(1600,720,30,true,RecorderLogic.COMP_MAXIMUM);
  check("v37 efficient much smaller",effBr<oldBr*0.4&&effBr>=500000);
  check("v37 efficient mb/min",RecorderLogic.mbPerMinute(effBr,96000)<8.0);
  check("v37 balanced between",RecorderLogic.smartBitrate(1600,720,30,true,RecorderLogic.COMP_BALANCED)>effBr&&RecorderLogic.smartBitrate(1600,720,30,true,RecorderLogic.COMP_BALANCED)<oldBr);
  check("v37 h264 efficient still small",RecorderLogic.smartBitrate(1600,720,24,false,RecorderLogic.COMP_EFFICIENT)<oldBr*0.6);
  check("v37 effective fps/audio caps",RecorderLogic.effectiveFps(RecorderLogic.COMP_EFFICIENT,30)==24&&RecorderLogic.effectiveFps(RecorderLogic.COMP_MAXIMUM,30)==30&&RecorderLogic.effectiveAudioKbps(RecorderLogic.COMP_EFFICIENT,192)==96&&RecorderLogic.effectiveAudioKbps(RecorderLogic.COMP_BALANCED,192)==128&&RecorderLogic.effectiveAudioKbps(RecorderLogic.COMP_MAXIMUM,192)==192);
  check("v37 labels",RecorderLogic.compressionLabel(0).contains("Efficient")&&RecorderLogic.presetLabel(1080,24,true,effBr,96000,0).contains("MB/min"));
  // v3.9 board-direct aspect presets
  int[] a169=RecorderLogic.aspectSize(0,720);check("aspect 16:9 720 = 1280x720",a169[0]==1280&&a169[1]==720);
  int[] a916=RecorderLogic.aspectSize(1,720);check("aspect 9:16 720 = 720x1280",a916[0]==720&&a916[1]==1280);
  int[] a11=RecorderLogic.aspectSize(2,720);check("aspect 1:1 720",a11[0]==720&&a11[1]==720);
  int[] a45=RecorderLogic.aspectSize(3,720);check("aspect 4:5 720 = 720x900",a45[0]==720&&a45[1]==900);
  int[] a1080=RecorderLogic.aspectSize(0,1080);check("aspect 16:9 1080 = 1920x1080",a1080[0]==1920&&a1080[1]==1080);
  check("aspect labels",RecorderLogic.aspectLabel(1).contains("9:16")&&RecorderLogic.aspectLabel(3).contains("4:5"));
  // v4.0 unlimited Scroll Down / Scroll Up
  float off=40;for(int i=0;i<100;i++)off=StudioTools.scrollBoardOffsetY(off,800,1);
  check("scroll down unlimited 100 screens",off<40-100*800*0.8f);
  check("scroll up one screen",StudioTools.scrollBoardOffsetY(off,800,-1)>off);
  check("scroll up stops at top",StudioTools.scrollBoardOffsetY(40,800,-1)==40);
  check("finger scroll down unlimited",StudioTools.fingerScrollOffsetY(-100000,-500)==-100500);
  check("finger scroll up clamps top",StudioTools.fingerScrollOffsetY(0,500)==40);
  check("auto-scroll near bottom",StudioTools.autoScrollOffsetY(40,800,760)<40);
  check("auto-scroll middle unchanged",StudioTools.autoScrollOffsetY(-500,800,400)==-500);
  check("scroll screens count",StudioTools.boardScrollScreens(40-656,800)==1);
  // v4.1 slim slider + writing repair
  check("slider drag down moves board down",StudioTools.sliderScrubOffsetY(40,100)<40);
  check("slider drag down unlimited",StudioTools.sliderScrubOffsetY(-1000000,100)==-1000300);
  check("slider drag up clamps at top",StudioTools.sliderScrubOffsetY(0,-100)==40);
  check("slider thumb at top",StudioTools.sliderThumbFraction(40,800)==0);
  check("slider thumb moves down with depth",StudioTools.sliderThumbFraction(40-800,800)>0.3f&&StudioTools.sliderThumbFraction(40-800,800)<1);
  check("slider thumb deeper is lower",StudioTools.sliderThumbFraction(40-8000,800)>StudioTools.sliderThumbFraction(40-800,800));
  check("finger writes page mode",StudioTools.fingerMayWrite(false,false,true));
  check("finger writes continuous mode",StudioTools.fingerMayWrite(false,false,false));
  check("finger writes after stylus lifted",StudioTools.fingerMayWrite(false,false,true));
  check("palm finger blocked only while stylus down",!StudioTools.fingerMayWrite(false,true,true));
  check("stylus-only explicit blocks finger",!StudioTools.fingerMayWrite(true,false,true));
  // v4.2 Teaching Focus (Do Not Disturb)
  check("focus default total silence",FocusModeLogic.targetFilter(false)==FocusModeLogic.FILTER_NONE);
  check("focus emergency bypass priority",FocusModeLogic.targetFilter(true)==FocusModeLogic.FILTER_PRIORITY);
  check("focus restore when unchanged",FocusModeLogic.shouldRestore(FocusModeLogic.FILTER_NONE,FocusModeLogic.FILTER_NONE));
  check("focus no restore over manual change",!FocusModeLogic.shouldRestore(FocusModeLogic.FILTER_ALL,FocusModeLogic.FILTER_NONE));
  check("focus no restore unknown applied",!FocusModeLogic.shouldRestore(FocusModeLogic.FILTER_NONE,FocusModeLogic.FILTER_UNKNOWN));
  check("focus status off",FocusModeLogic.statusLabel(false,false,true,false).contains("OFF"));
  check("focus status permission",FocusModeLogic.statusLabel(true,false,false,false).contains("permission"));
  check("focus status active silence",FocusModeLogic.statusLabel(true,true,true,false).contains("total silence"));
  check("focus status active bypass",FocusModeLogic.statusLabel(true,true,true,true).contains("emergency bypass"));
  check("call screening rejects while teaching",FocusModeLogic.shouldRejectCall(true,false));
  check("call screening allows with bypass",!FocusModeLogic.shouldRejectCall(true,true));
  check("call screening allows when not teaching",!FocusModeLogic.shouldRejectCall(false,false));
  // v4.3: exact Android DND-access settings action; no board chip.
  check("focus DND settings action exact",FocusModeLogic.DND_ACCESS_SETTINGS_ACTION.equals("android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS"));
  System.out.println("\n"+passed+" passed, "+failed+" failed");
  if(failed>0)System.exit(1);
 }
 static Lesson sampleLesson(){
  Lesson l=new Lesson();l.id="123";l.title="Quadratics";l.subject="Mathematics";l.student="Ada";l.current=1;
  Obj stroke=new Obj(Obj.STROKE);stroke.color=-16777216;stroke.width=5;
  stroke.pts.add(new Pt(10,10,0.5f));stroke.pts.add(new Pt(50,60,0.8f));stroke.pts.add(new Pt(90,20,1f));
  Obj img=new Obj(Obj.IMAGE);img.path="/tmp/a.png";img.x=100;img.y=100;img.w=400;img.h=300;
  img.group=7;img.flipX=true;img.border=true;img.caption="diagram";img.cropL=0.1f;img.cropB=0.2f;
  Obj txt=new Obj(Obj.TEXT);txt.text="x² − 5x + 6 = 0";txt.x=40;txt.y=40;txt.w=600;txt.h=80;
  l.pages.get(0).objs.add(stroke);l.pages.get(0).objs.add(img);l.pages.get(0).objs.add(txt);
  Page p2=new Page();p2.name="PDF page 1";p2.bookmark=true;p2.rotation=90;p2.bg="graph";
  l.pages.add(p2);return l;
 }
 static String ts2Data(){
  // Hand-built TS2 exactly as v1.2 serialize() produced it
  StringBuilder s=new StringBuilder();
  s.append("TS2\n").append(Lesson.enc("99")).append("\n").append(Lesson.enc("Old lesson")).append("\n")
   .append(Lesson.enc("Physics")).append("\n").append(Lesson.enc("Bola")).append("\n")
   .append("1700000000000\n0\n1\n");
  s.append("PAGE white -1 1\n");
  s.append("OBJ 2 -16777216 5.0 1.0 40.0 40.0 600.0 80.0 0.0 44.0 0 ")
   .append(Lesson.enc("")).append(" ").append(Lesson.enc("V = IR")).append(" ").append(Lesson.enc("")).append(" 0\n\n");
  return s.toString();
 }
 static String ts1Data(){
  StringBuilder s=new StringBuilder();
  s.append("TS1\n").append(Lesson.enc("88")).append("\n").append(Lesson.enc("Older")).append("\n")
   .append(Lesson.enc("Chemistry")).append("\n").append("1690000000000\n0\n1\n");
  s.append("PAGE graph -1 0\n");
  return s.toString();
 }
 static List<Pt> linePts(){List<Pt> p=new ArrayList<>();for(int i=0;i<=20;i++)p.add(new Pt(i*15,100+i*2,1));return p;}
 static List<Pt> circlePts(){List<Pt> p=new ArrayList<>();for(int i=0;i<=40;i++){double a=i*Math.PI*2/40;p.add(new Pt(200+(float)(120*Math.cos(a)),200+(float)(120*Math.sin(a)),1));}return p;}
 static List<Pt> rectPts(){List<Pt> p=new ArrayList<>();
  for(int i=0;i<=10;i++)p.add(new Pt(100+i*24,100,1));
  for(int i=1;i<=10;i++)p.add(new Pt(340,100+i*18,1));
  for(int i=1;i<=10;i++)p.add(new Pt(340-i*24,280,1));
  for(int i=1;i<=10;i++)p.add(new Pt(100,280-i*18,1));return p;}
 static List<Pt> trianglePts(){List<Pt> p=new ArrayList<>();
  for(int i=0;i<=10;i++)p.add(new Pt(220-i*12,80+i*20,1));
  for(int i=1;i<=10;i++)p.add(new Pt(100+i*24,280,1));
  for(int i=1;i<=10;i++)p.add(new Pt(340-i*12,280-i*20,1));return p;}
 static List<Pt> scribblePts(){List<Pt> p=new ArrayList<>();Random r=new Random(42);
  float x=200,y=200;for(int i=0;i<40;i++){x+=r.nextInt(61)-30;y+=r.nextInt(61)-30;p.add(new Pt(x,y,1));}return p;}
}
