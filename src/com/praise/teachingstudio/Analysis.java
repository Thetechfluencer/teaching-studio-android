package com.praise.teachingstudio;
import java.util.*;
import java.io.*;
import java.util.zip.*;
// Pure-logic helpers (unit-tested on JVM): graph analysis, shape recognition,
// question-bank import, update comparison, basic PDF text extraction.
class Analysis{
 // ---------- Graph analysis ----------
 static List<Double> roots(String expr,double lo,double hi){
  List<Double> out=new ArrayList<>();int steps=2000;double px=lo,py=Expr.eval(expr,lo);
  for(int i=1;i<=steps;i++){double x=lo+(hi-lo)*i/steps,y=Expr.eval(expr,x);
   if(Double.isFinite(py)&&Double.isFinite(y)){
    if(py==0)addRoot(out,px);
    else if(py*y<0){
     double a=px,b=x,fa=py;
     for(int k=0;k<60;k++){double m=(a+b)/2,fm=Expr.eval(expr,m);
      if(!Double.isFinite(fm))break;
      if(fa*fm<=0)b=m;else{a=m;fa=fm;}}
     double root=(a+b)/2;
     if(Math.abs(Expr.eval(expr,root))<1e-4||Math.abs(b-a)<1e-7)addRoot(out,root); // reject asymptotes
    }}
   px=x;py=y;}
  return out;
 }
 static void addRoot(List<Double> out,double v){for(double e:out)if(Math.abs(e-v)<1e-4)return;out.add(v);}
 static List<double[]> intersections(String f,String g,double lo,double hi){
  List<double[]> out=new ArrayList<>();
  for(double x:roots("("+f+")-("+g+")",lo,hi))out.add(new double[]{x,Expr.eval(f,x)});
  return out;
 }
 static List<double[]> turningPoints(String expr,double lo,double hi){
  List<double[]> out=new ArrayList<>();int steps=2000;double h=1e-4;
  java.util.function.DoubleUnaryOperator d=x->(Expr.eval(expr,x+h)-Expr.eval(expr,x-h))/(2*h);
  double px=lo,py=d.applyAsDouble(lo);
  for(int i=1;i<=steps;i++){double x=lo+(hi-lo)*i/steps,y=d.applyAsDouble(x);
   if(Double.isFinite(py)&&Double.isFinite(y)&&py*y<0){
    double a=px,b=x,fa=py;
    for(int k=0;k<50;k++){double m=(a+b)/2,fm=d.applyAsDouble(m);if(fa*fm<=0)b=m;else{a=m;fa=fm;}}
    double tx=(a+b)/2;out.add(new double[]{tx,Expr.eval(expr,tx),py<0?1:-1}); // 1=min, -1=max
   }
   px=x;py=y;}
  return out;
 }
 static String table(String expr,double lo,double hi,double step){
  StringBuilder b=new StringBuilder("x : y = ").append(expr).append("\n");
  for(double x=lo;x<=hi+1e-9;x+=step)b.append(Expr.fmt(Chem.round(x,4))).append(" : ").append(Expr.fmt(Chem.round(Expr.eval(expr,x),4))).append("\n");
  return b.toString().trim();
 }
 static String tangent(String expr,double x0){
  double h=1e-5,m=(Expr.eval(expr,x0+h)-Expr.eval(expr,x0-h))/(2*h),y0=Expr.eval(expr,x0);
  double c=y0-m*x0;
  return Chem.round(m,6)+"x"+(c>=0?"+":"")+Chem.round(c,6);
 }
 static String graphReport(String[] exprs,double lo,double hi){
  StringBuilder b=new StringBuilder();
  for(String e:exprs){
   b.append("y = ").append(e).append("\n");
   List<Double> r=roots(e,lo,hi);
   b.append("  Roots (x-intercepts): ").append(r.isEmpty()?"none in range":joinNums(r)).append("\n");
   b.append("  y-intercept: ").append(Expr.fmt(Chem.round(Expr.eval(e,0),4))).append("\n");
   List<double[]> tp=turningPoints(e,lo,hi);
   if(tp.isEmpty())b.append("  Turning points: none in range\n");
   for(double[] t:tp)b.append("  Turning point: (").append(Expr.fmt(Chem.round(t[0],4))).append(", ").append(Expr.fmt(Chem.round(t[1],4))).append(") ").append(t[2]>0?"minimum":"maximum").append("\n");
  }
  for(int i=0;i<exprs.length;i++)for(int j=i+1;j<exprs.length;j++){
   List<double[]> pts=intersections(exprs[i],exprs[j],lo,hi);
   b.append("Intersections of y=").append(exprs[i]).append(" and y=").append(exprs[j]).append(": ");
   if(pts.isEmpty())b.append("none in range\n");
   else{for(double[] p:pts)b.append("(").append(Expr.fmt(Chem.round(p[0],4))).append(", ").append(Expr.fmt(Chem.round(p[1],4))).append(") ");b.append("\n");}
  }
  return b.toString().trim();
 }
 static String joinNums(List<Double> v){StringBuilder b=new StringBuilder();
  for(double d:v){if(b.length()>0)b.append(", ");b.append(Expr.fmt(Chem.round(d,4)));}return b.toString();}
 // ---------- Shape recognition ----------
 // Returns shape name ("line","arrow","circle","rect","triangle","parabola") or null.
 static String recognize(List<Pt> pts){
  if(pts==null||pts.size()<6)return null;
  float minX=1e9f,minY=1e9f,maxX=-1e9f,maxY=-1e9f;double len=0;
  for(int i=0;i<pts.size();i++){Pt p=pts.get(i);minX=Math.min(minX,p.x);maxX=Math.max(maxX,p.x);minY=Math.min(minY,p.y);maxY=Math.max(maxY,p.y);
   if(i>0)len+=Math.hypot(p.x-pts.get(i-1).x,p.y-pts.get(i-1).y);}
  float w=maxX-minX,h=maxY-minY;if(Math.max(w,h)<40)return null;
  Pt first=pts.get(0),last=pts.get(pts.size()-1);
  double endDist=Math.hypot(last.x-first.x,last.y-first.y);
  boolean closed=endDist<0.25*Math.max(w,h);
  if(!closed){
   // straight line / arrow: deviation from chord small relative to length
   double maxDev=0;double dx=last.x-first.x,dy=last.y-first.y;double chord=Math.hypot(dx,dy);
   if(chord>0){for(Pt p:pts){double dev=Math.abs((p.x-first.x)*dy-(p.y-first.y)*dx)/chord;maxDev=Math.max(maxDev,dev);}
    if(maxDev<0.06*chord&&len<1.15*chord)return "line";}
   // parabola: open U shape, ends near same height, middle lower (screen y down) or higher
   if(w>80&&h>40&&Math.abs(first.y-last.y)<0.35*h){
    Pt mid=pts.get(pts.size()/2);
    if(Math.abs(mid.x-(minX+maxX)/2)<0.3*w&&(mid.y>Math.max(first.y,last.y)+0.4*h||mid.y<Math.min(first.y,last.y)-0.4*h))return "parabola";
   }
   return null;
  }
  // closed: circle vs rect vs triangle by corner count + fill ratio
  double area=0;for(int i=0;i<pts.size();i++){Pt a=pts.get(i),bb=pts.get((i+1)%pts.size());area+=a.x*bb.y-bb.x*a.y;}
  area=Math.abs(area/2);double fill=area/((double)w*h);
  int corners=countCorners(pts);
  if(fill>0.8&&corners>=3)return "rect";
  if(corners>=2&&corners<=5&&fill>0.32&&fill<0.66)return "triangle";
  if(fill>0.6&&fill<0.92)return "circle";
  return null;
 }
 static int countCorners(List<Pt> pts){
  // simplify: sample every k-th point, count direction changes > 45 degrees
  int step=Math.max(1,pts.size()/40);List<Pt> s=new ArrayList<>();
  for(int i=0;i<pts.size();i+=step)s.add(pts.get(i));
  int corners=0;double prevAng=Double.NaN;
  for(int i=1;i<=s.size();i++){
   Pt a=s.get(i-1),bb=s.get(i%s.size());
   double ang=Math.atan2(bb.y-a.y,bb.x-a.x);
   if(!Double.isNaN(prevAng)){double diff=Math.abs(ang-prevAng);while(diff>Math.PI)diff=Math.abs(diff-2*Math.PI);
    if(diff>Math.toRadians(50))corners++;}
   prevAng=ang;
  }
  return corners;
 }
 // ---------- Question bank ----------
 static class Q{String subject="Mathematics",exam="Custom",topic="General",difficulty="Medium",type="Structured",question="",solution="";int marks=1;boolean custom=false,favourite=false;
  String[] toRow(){return new String[]{subject,exam,topic,difficulty,type,String.valueOf(marks),question,solution};}
  String serialize(){StringBuilder b=new StringBuilder();
   for(String f:new String[]{subject,exam,topic,difficulty,type,String.valueOf(marks),question,solution,favourite?"1":"0"})
    b.append(Lesson.enc(f)).append(" ");
   return b.toString().trim();}
  static Q deserialize(String line){try{String[] a=line.trim().split(" ");Q q=new Q();q.custom=true;
   q.subject=Lesson.dec(a[0]);q.exam=Lesson.dec(a[1]);q.topic=Lesson.dec(a[2]);q.difficulty=Lesson.dec(a[3]);q.type=Lesson.dec(a[4]);
   q.marks=Integer.parseInt(Lesson.dec(a[5]));q.question=Lesson.dec(a[6]);q.solution=Lesson.dec(a[7]);
   q.favourite=a.length>8&&Lesson.dec(a[8]).equals("1");return q;}catch(Exception e){return null;}}
 }
 static List<Q> builtinQuestions(){List<Q> out=new ArrayList<>();
  for(String row:Data.QUESTIONS){String[] a=row.split("\\|",-1);Q q=new Q();
   q.subject=a[0];q.exam=a[1];q.topic=a[2];q.difficulty=a[3];q.type=a[4];q.marks=Integer.parseInt(a[5]);q.question=a[6];q.solution=a[7];out.add(q);}
  return out;}
 // Import formats (documented in Help):
 // JSON: [{"subject":"Mathematics","exam":"WAEC-style","topic":"Algebra","difficulty":"Easy","type":"Structured","marks":4,"question":"...","solution":"..."}]
 // CSV:  subject,exam,topic,difficulty,type,marks,question,solution  (quote fields containing commas)
 // Text: blocks separated by blank line; lines "Q: ..." and "A: ..." plus optional "Subject:"/"Topic:"/"Exam:"/"Difficulty:"/"Marks:"
 static List<Q> importQuestions(String content,String filename){
  List<Q> out=new ArrayList<>();if(content==null)return out;String t=content.trim();
  String lower=filename==null?"":filename.toLowerCase(Locale.US);
  try{
   if(t.startsWith("[")||lower.endsWith(".json")){
    for(String obj:splitJsonObjects(t)){Q q=new Q();q.custom=true;
     q.subject=jsonField(obj,"subject",q.subject);q.exam=jsonField(obj,"exam",q.exam);q.topic=jsonField(obj,"topic",q.topic);
     q.difficulty=jsonField(obj,"difficulty",q.difficulty);q.type=jsonField(obj,"type",q.type);
     q.question=jsonField(obj,"question","");q.solution=jsonField(obj,"solution","");
     try{q.marks=Integer.parseInt(jsonField(obj,"marks","1").replaceAll("[^0-9]",""));}catch(Exception e){q.marks=1;}
     if(!q.question.isEmpty())out.add(q);}
   }else if(lower.endsWith(".csv")||t.split("\n")[0].contains(",")){
    String[] lines=t.split("\n");int start=lines[0].toLowerCase(Locale.US).contains("question")?1:0;
    for(int i=start;i<lines.length;i++){if(lines[i].trim().isEmpty())continue;
     List<String> f=parseCsvLine(lines[i]);if(f.size()<2)continue;Q q=new Q();q.custom=true;
     if(f.size()>=8){q.subject=f.get(0);q.exam=f.get(1);q.topic=f.get(2);q.difficulty=f.get(3);q.type=f.get(4);
      try{q.marks=Integer.parseInt(f.get(5).trim());}catch(Exception e){}q.question=f.get(6);q.solution=f.get(7);}
     else{q.question=f.get(0);q.solution=f.size()>1?f.get(1):"";}
     if(!q.question.trim().isEmpty())out.add(q);}
   }else{
    Q cur=null;
    for(String line:t.split("\n")){String l=line.trim();
     if(l.isEmpty()){if(cur!=null&&!cur.question.isEmpty())out.add(cur);cur=null;continue;}
     if(cur==null){cur=new Q();cur.custom=true;}
     if(l.startsWith("Q:"))cur.question=l.substring(2).trim();
     else if(l.startsWith("A:"))cur.solution=l.substring(2).trim();
     else if(l.startsWith("Subject:"))cur.subject=l.substring(8).trim();
     else if(l.startsWith("Exam:"))cur.exam=l.substring(5).trim();
     else if(l.startsWith("Topic:"))cur.topic=l.substring(6).trim();
     else if(l.startsWith("Difficulty:"))cur.difficulty=l.substring(11).trim();
     else if(l.startsWith("Marks:")){try{cur.marks=Integer.parseInt(l.substring(6).trim());}catch(Exception e){}}
     else if(cur.question.isEmpty())cur.question=l;else cur.solution+=(cur.solution.isEmpty()?"":" ")+l;
    }
    if(cur!=null&&!cur.question.isEmpty())out.add(cur);
   }
  }catch(Exception e){/* return what parsed */}
  return out;
 }
 static List<String> splitJsonObjects(String t){List<String> out=new ArrayList<>();int depth=0,start=-1;boolean inStr=false,esc=false;
  for(int i=0;i<t.length();i++){char c=t.charAt(i);
   if(esc){esc=false;continue;}if(c=='\\'&&inStr){esc=true;continue;}
   if(c=='"')inStr=!inStr;
   if(!inStr){if(c=='{'){if(depth==0)start=i;depth++;}else if(c=='}'){depth--;if(depth==0&&start>=0)out.add(t.substring(start,i+1));}}}
  return out;}
 static String jsonField(String obj,String key,String def){
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+key+"\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(obj);
  if(m.find())return m.group(1).replace("\\n","\n").replace("\\\"","\"").replace("\\\\","\\");
  m=java.util.regex.Pattern.compile("\""+key+"\"\\s*:\\s*([0-9]+)").matcher(obj);
  return m.find()?m.group(1):def;}
 static List<String> parseCsvLine(String line){List<String> out=new ArrayList<>();StringBuilder cur=new StringBuilder();boolean inQ=false;
  for(int i=0;i<line.length();i++){char c=line.charAt(i);
   if(c=='"'){if(inQ&&i+1<line.length()&&line.charAt(i+1)=='"'){cur.append('"');i++;}else inQ=!inQ;}
   else if(c==','&&!inQ){out.add(cur.toString().trim());cur.setLength(0);}
   else cur.append(c);}
  out.add(cur.toString().trim());return out;}
 // ---------- Update comparison ----------
 static boolean isNewer(int remoteCode,int localCode){return remoteCode>localCode;}
 static int jsonInt(String j,String k){try{java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+k+"\"\\s*:\\s*(\\d+)").matcher(j);return m.find()?Integer.parseInt(m.group(1)):-1;}catch(Exception e){return -1;}}
 static String jsonStr(String j,String k){try{java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+k+"\"\\s*:\\s*\"([^\"]*)\"").matcher(j);return m.find()?m.group(1):null;}catch(Exception e){return null;}}
 static String sha256Hex(byte[] data){try{java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-256");
  StringBuilder b=new StringBuilder();for(byte x:md.digest(data))b.append(String.format("%02x",x));return b.toString();}catch(Exception e){return "";}}
 // ---------- Basic PDF text extraction ----------
 // Extracts text-showing operators from (FlateDecode) content streams. Works for many
 // born-digital PDFs; scanned/image PDFs have no text layer and return empty per page.
 static List<String> pdfPageTexts(byte[] pdf){
  List<String> pages=new ArrayList<>();
  try{
   String raw=new String(pdf,"ISO-8859-1");
   int idx=0;
   while(true){
    int s=raw.indexOf("stream",idx);if(s<0)break;
    int dataStart=s+6;if(dataStart<raw.length()&&raw.charAt(dataStart)=='\r')dataStart++;
    if(dataStart<raw.length()&&raw.charAt(dataStart)=='\n')dataStart++;
    int e=raw.indexOf("endstream",dataStart);if(e<0)break;
    byte[] chunk=Arrays.copyOfRange(pdf,dataStart,e);
    String dict=raw.substring(Math.max(0,s-500),s);
    byte[] content=chunk;
    if(dict.contains("FlateDecode")){
     try{Inflater inf=new Inflater();inf.setInput(chunk);ByteArrayOutputStream bos=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
      while((n=inf.inflate(buf))>0)bos.write(buf,0,n);inf.end();content=bos.toByteArray();}
     catch(Exception ex){content=new byte[0];}
    }
    String text=extractShowText(new String(content,"ISO-8859-1"));
    if(!text.trim().isEmpty())pages.add(text);
    idx=e+9;
   }
  }catch(Exception e){/* return what we have */}
  return pages;
 }
 static String extractShowText(String content){
  StringBuilder out=new StringBuilder();
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\((?:\\\\.|[^\\\\()])*\\)\\s*(?:Tj|'|\")|\\[(?:[^\\]]*)\\]\\s*TJ").matcher(content);
  while(m.find()){
   String g=m.group();
   java.util.regex.Matcher sm=java.util.regex.Pattern.compile("\\((?:\\\\.|[^\\\\()])*\\)").matcher(g);
   while(sm.find()){String str=sm.group();out.append(unescapePdf(str.substring(1,str.length()-1)));}
   out.append(" ");
  }
  return out.toString().replaceAll("\\s+"," ").trim();
 }
 static String unescapePdf(String s){return s.replace("\\(","(").replace("\\)",")").replace("\\\\","\\").replace("\\n"," ").replace("\\r"," ");}
}
