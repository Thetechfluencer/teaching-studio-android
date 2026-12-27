package com.praise.teachingstudio;
import android.graphics.*;
import java.util.*;
// TS3 lesson format (v2.0). Backward compatible: parses TS1 (v1.0/1.1) and TS2 (v1.2).
// TS3 header lines: TS3,id,title,subject,student,created,updated,current,pageCount,extra(b64)
// PAGE line: PAGE bg bgColor objCount name(b64) bookmark(0/1) rotationDegrees
// OBJ line:  OBJ type color width alpha x y w h rot textSize locked shape(b64) text(b64) path(b64) ptCount
//            groupId flipX flipY border caption(b64) cropL cropT cropR cropB extra(b64)
// Unknown trailing tokens are ignored, so future optional fields stay safe.
class Pt{float x,y,p,t;Pt(float x,float y,float p){this(x,y,p,0);}Pt(float x,float y,float p,float t){this.x=x;this.y=y;this.p=p;this.t=t;}Pt copy(){return new Pt(x,y,p,t);}}
class Obj{
 static final int STROKE=0,SHAPE=1,TEXT=2,IMAGE=3,GRAPH=4;
 int type;String shape="",text="",path="",caption="",extra="";int color=Color.BLACK;float width=5,alpha=1,x,y,w=300,h=160,rot=0,textSize=42;boolean locked=false;
 int group=0;boolean flipX=false,flipY=false,border=false;float cropL=0,cropT=0,cropR=0,cropB=0;
 ArrayList<Pt> pts=new ArrayList<>();
 Obj(int t){type=t;}
 Obj copy(){Obj o=new Obj(type);o.shape=shape;o.text=text;o.path=path;o.caption=caption;o.extra=extra;o.color=color;o.width=width;o.alpha=alpha;o.x=x;o.y=y;o.w=w;o.h=h;o.rot=rot;o.textSize=textSize;o.locked=locked;o.group=group;o.flipX=flipX;o.flipY=flipY;o.border=border;o.cropL=cropL;o.cropT=cropT;o.cropR=cropR;o.cropB=cropB;for(Pt p:pts)o.pts.add(p.copy());return o;}
 RectF bounds(){if(type==STROKE&&!pts.isEmpty()){float a=1e9f,b=1e9f,c=-1e9f,d=-1e9f;for(Pt p:pts){a=Math.min(a,p.x);b=Math.min(b,p.y);c=Math.max(c,p.x);d=Math.max(d,p.y);}return new RectF(a-width,b-width,c+width,d+width);}
  float x0=Math.min(x,x+w),y0=Math.min(y,y+h);return new RectF(x0,y0,x0+Math.abs(w),y0+Math.abs(h));}
 void move(float dx,float dy){x+=dx;y+=dy;for(Pt p:pts){p.x+=dx;p.y+=dy;}}
}
class Page{
 String bg="white",name="";int bgColor=Color.WHITE;boolean bookmark=false;int rotation=0;ArrayList<Obj> objs=new ArrayList<>();
 Page copy(){Page p=new Page();p.bg=bg;p.name=name;p.bgColor=bgColor;p.bookmark=bookmark;p.rotation=rotation;for(Obj o:objs)p.objs.add(o.copy());return p;}
}
class Lesson{
 String id=String.valueOf(System.currentTimeMillis()),title="Untitled lesson",subject="General",student="",extra="";long created=System.currentTimeMillis(),updated=System.currentTimeMillis();
 ArrayList<Page> pages=new ArrayList<>();int current=0;
 Lesson(){pages.add(new Page());}
 String serialize(){
  StringBuilder s=new StringBuilder();
  s.append("TS3\n").append(enc(id)).append("\n").append(enc(title)).append("\n").append(enc(subject)).append("\n").append(enc(student)).append("\n").append(created).append("\n").append(updated).append("\n").append(current).append("\n").append(pages.size()).append("\n").append(enc(extra)).append("\n");
  for(Page p:pages){s.append("PAGE ").append(p.bg).append(" ").append(p.bgColor).append(" ").append(p.objs.size()).append(" ").append(enc(p.name)).append(" ").append(p.bookmark?1:0).append(" ").append(p.rotation).append("\n");
   for(Obj o:p.objs){s.append("OBJ ").append(o.type).append(" ").append(o.color).append(" ").append(o.width).append(" ").append(o.alpha).append(" ").append(o.x).append(" ").append(o.y).append(" ").append(o.w).append(" ").append(o.h).append(" ").append(o.rot).append(" ").append(o.textSize).append(" ").append(o.locked?1:0).append(" ").append(enc(o.shape)).append(" ").append(enc(o.text)).append(" ").append(enc(o.path)).append(" ").append(o.pts.size())
    .append(" ").append(o.group).append(" ").append(o.flipX?1:0).append(" ").append(o.flipY?1:0).append(" ").append(o.border?1:0).append(" ").append(enc(o.caption)).append(" ").append(o.cropL).append(" ").append(o.cropT).append(" ").append(o.cropR).append(" ").append(o.cropB).append(" ").append(enc(o.extra)).append("\n");
    for(Pt pt:o.pts)s.append(pt.x).append(",").append(pt.y).append(",").append(pt.p).append(",").append(pt.t).append(";");
    s.append("\n");}}
  return s.toString();
 }
 static Lesson parse(String data){
  try{if(data==null)return null;String[] lines=data.split("\n",-1);int i=0;String ver=lines[i++].trim();
   if(!ver.equals("TS1")&&!ver.equals("TS2")&&!ver.equals("TS3"))return null;
   Lesson l=new Lesson();l.pages.clear();
   l.id=dec(lines[i++]);l.title=dec(lines[i++]);l.subject=dec(lines[i++]);
   if(ver.equals("TS2")||ver.equals("TS3"))l.student=dec(lines[i++]);
   if(ver.equals("TS3"))l.created=Long.parseLong(lines[i++].trim());
   l.updated=Long.parseLong(lines[i++].trim());if(ver.equals("TS1")||ver.equals("TS2"))l.created=l.updated;
   l.current=Integer.parseInt(lines[i++].trim());int np=Integer.parseInt(lines[i++].trim());
   if(np<0||np>5000)return null;
   if(ver.equals("TS3"))l.extra=dec(lines[i++]);
   for(int pi=0;pi<np;pi++){String[] h=lines[i++].split(" ");Page p=new Page();p.bg=h[1];p.bgColor=Integer.parseInt(h[2]);int no=Integer.parseInt(h[3]);
    if(no<0||no>200000)return null;
    if(h.length>4)p.name=dec(h[4]);if(h.length>5)p.bookmark=h[5].equals("1");if(h.length>6)p.rotation=Integer.parseInt(h[6]);
    for(int oi=0;oi<no;oi++){String[] a=lines[i++].split(" ");Obj o=new Obj(Integer.parseInt(a[1]));o.color=Integer.parseInt(a[2]);o.width=Float.parseFloat(a[3]);o.alpha=Float.parseFloat(a[4]);o.x=Float.parseFloat(a[5]);o.y=Float.parseFloat(a[6]);o.w=Float.parseFloat(a[7]);o.h=Float.parseFloat(a[8]);o.rot=Float.parseFloat(a[9]);o.textSize=Float.parseFloat(a[10]);o.locked=a[11].equals("1");o.shape=dec(a[12]);o.text=dec(a[13]);o.path=dec(a[14]);int n=Integer.parseInt(a[15]);
     if(a.length>16)o.group=Integer.parseInt(a[16]);if(a.length>17)o.flipX=a[17].equals("1");if(a.length>18)o.flipY=a[18].equals("1");if(a.length>19)o.border=a[19].equals("1");if(a.length>20)o.caption=dec(a[20]);
     if(a.length>24){o.cropL=Float.parseFloat(a[21]);o.cropT=Float.parseFloat(a[22]);o.cropR=Float.parseFloat(a[23]);o.cropB=Float.parseFloat(a[24]);}
     if(a.length>25)o.extra=dec(a[25]);
     String pl=i<lines.length?lines[i++]:"";if(!pl.isEmpty())for(String q:pl.split(";")){if(q.isEmpty())continue;String[] v=q.split(",");o.pts.add(new Pt(Float.parseFloat(v[0]),Float.parseFloat(v[1]),v.length>2?Float.parseFloat(v[2]):1,v.length>3?Float.parseFloat(v[3]):0));}
     p.objs.add(o);}
    l.pages.add(p);}
   if(l.pages.isEmpty())l.pages.add(new Page());l.current=Math.max(0,Math.min(l.current,l.pages.size()-1));return l;
  }catch(Exception e){return null;}
 }
 static String enc(String s){try{return Base64.getEncoder().encodeToString((s==null?"":s).getBytes("UTF-8"));}catch(Exception e){return "";}}
 static String dec(String s){try{if(s==null||s.isEmpty())return "";return new String(Base64.getDecoder().decode(s),"UTF-8");}catch(Exception e){return "";}}
}
class Expr{
 static boolean degMode=false; // calculator DEG/RAD; sind/cosd/tand always degrees
 static double eval(String e,double x){
  if(e==null)return Double.NaN;
  e=e.toLowerCase(Locale.US).replace("π","pi").replace("−","-").replace("×","*").replace("÷","/").trim();if(e.startsWith("y="))e=e.substring(2);
  Parser p=new Parser(e,x);double v=p.expr();p.ws();if(p.i<p.s.length())return Double.NaN;return v;
 }
 static boolean valid(String e){return !Double.isNaN(eval(e,0.37))||!Double.isNaN(eval(e,1.3))||!Double.isNaN(eval(e,-0.7));}
 static String fmt(double v){
  if(Double.isNaN(v))return "undefined";if(Double.isInfinite(v))return v>0?"∞":"−∞";
  if(v==Math.rint(v)&&Math.abs(v)<1e15)return String.valueOf((long)v);
  return String.format(Locale.US,"%.10g",v);
 }
 static class Parser{String s;int i;double x;Parser(String s,double x){this.s=s;this.x=x;}
  void ws(){while(i<s.length()&&s.charAt(i)==' ')i++;}
  boolean eat(char c){ws();if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
  double expr(){double v=term();while(true){if(eat('+'))v+=term();else if(eat('-'))v-=term();else return v;}}
  double term(){double v=pow();while(true){if(eat('*'))v*=pow();else if(eat('/'))v/=pow();else if(eat('%'))v%=pow();else if(i<s.length()&&(Character.isLetter(s.charAt(i))||s.charAt(i)=='('))v*=pow();else return v;}}
  double pow(){double v=unary();if(eat('!')){if(v<0||v>170||v!=Math.rint(v))v=Double.NaN;else{double f=1;for(int k=2;k<=Math.round(v);k++)f*=k;v=f;}}if(eat('^'))v=Math.pow(v,pow());return v;}
  double unary(){if(eat('-'))return -unary();if(eat('+'))return unary();return atom();}
  double trig(double a){return degMode?Math.toRadians(a):a;}
  double invTrig(double a){return degMode?Math.toDegrees(a):a;}
  double atom(){ws();if(eat('(')){double v=expr();eat(')');return v;}
   if(i<s.length()&&Character.isLetter(s.charAt(i))){int st=i;while(i<s.length()&&Character.isLetter(s.charAt(i)))i++;String n=s.substring(st,i);
    if(n.equals("x"))return x;if(n.equals("pi"))return Math.PI;if(n.equals("e"))return Math.E;if(n.equals("phi"))return 1.618033988749895;
    double a=atom();switch(n){
     case "sin":return Math.sin(trig(a));case "cos":return Math.cos(trig(a));case "tan":return Math.tan(trig(a));
     case "sec":return 1/Math.cos(trig(a));case "csc":return 1/Math.sin(trig(a));case "cot":return 1/Math.tan(trig(a));
     case "sind":return Math.sin(Math.toRadians(a));case "cosd":return Math.cos(Math.toRadians(a));case "tand":return Math.tan(Math.toRadians(a));
     case "asin":return invTrig(Math.asin(a));case "acos":return invTrig(Math.acos(a));case "atan":return invTrig(Math.atan(a));
     case "asind":return Math.toDegrees(Math.asin(a));case "acosd":return Math.toDegrees(Math.acos(a));case "atand":return Math.toDegrees(Math.atan(a));
     case "sqrt":return Math.sqrt(a);case "cbrt":return Math.cbrt(a);case "log":return Math.log10(a);case "ln":return Math.log(a);
     case "abs":return Math.abs(a);case "exp":return Math.exp(a);case "sinh":return Math.sinh(a);case "cosh":return Math.cosh(a);case "tanh":return Math.tanh(a);
     default:return Double.NaN;}}
   int st=i;boolean dot=false;while(i<s.length()&&(Character.isDigit(s.charAt(i))||s.charAt(i)=='.')){if(s.charAt(i)=='.'){if(dot)break;dot=true;}i++;}
   if(st==i){i++;return Double.NaN;}
   if(i<s.length()&&s.charAt(i)=='e'&&i+1<s.length()&&(Character.isDigit(s.charAt(i+1))||((s.charAt(i+1)=='-'||s.charAt(i+1)=='+')&&i+2<s.length()&&Character.isDigit(s.charAt(i+2))))){
    int j=i+1;if(s.charAt(j)=='-'||s.charAt(j)=='+')j++;while(j<s.length()&&Character.isDigit(s.charAt(j)))j++;i=j;}
   try{return Double.parseDouble(s.substring(st,i));}catch(Exception ex){return Double.NaN;}}
 }
}
