package com.praise.teachingstudio;
import android.graphics.*;
import java.io.*;
import java.util.*;
class Pt{float x,y,p;Pt(float x,float y,float p){this.x=x;this.y=y;this.p=p;}Pt copy(){return new Pt(x,y,p);}}
class Obj{
 static final int STROKE=0,SHAPE=1,TEXT=2,IMAGE=3,GRAPH=4;
 int type;String shape="",text="",path="";int color=Color.BLACK;float width=5,alpha=1,x,y,w=300,h=160,rot=0,textSize=42;boolean locked=false;
 ArrayList<Pt> pts=new ArrayList<>();
 Obj(int t){type=t;}
 Obj copy(){Obj o=new Obj(type);o.shape=shape;o.text=text;o.path=path;o.color=color;o.width=width;o.alpha=alpha;o.x=x;o.y=y;o.w=w;o.h=h;o.rot=rot;o.textSize=textSize;o.locked=locked;for(Pt p:pts)o.pts.add(p.copy());return o;}
 RectF bounds(){if(type==STROKE&&!pts.isEmpty()){float a=1e9f,b=1e9f,c=-1e9f,d=-1e9f;for(Pt p:pts){a=Math.min(a,p.x);b=Math.min(b,p.y);c=Math.max(c,p.x);d=Math.max(d,p.y);}return new RectF(a-width,b-width,c+width,d+width);}return new RectF(x,y,x+w,y+h);}
 void move(float dx,float dy){x+=dx;y+=dy;for(Pt p:pts){p.x+=dx;p.y+=dy;}}
}
class Page{
 String bg="white";int bgColor=Color.WHITE;ArrayList<Obj> objs=new ArrayList<>();
 Page copy(){Page p=new Page();p.bg=bg;p.bgColor=bgColor;for(Obj o:objs)p.objs.add(o.copy());return p;}
}
class Lesson{
 String id=String.valueOf(System.currentTimeMillis()),title="Untitled lesson",subject="General",student="";long updated=System.currentTimeMillis();
 ArrayList<Page> pages=new ArrayList<>();int current=0;
 Lesson(){pages.add(new Page());}
 String serialize(){
  StringBuilder s=new StringBuilder();
  s.append("TS2\n").append(enc(id)).append("\n").append(enc(title)).append("\n").append(enc(subject)).append("\n").append(enc(student)).append("\n").append(updated).append("\n").append(current).append("\n").append(pages.size()).append("\n");
  for(Page p:pages){s.append("PAGE ").append(p.bg).append(" ").append(p.bgColor).append(" ").append(p.objs.size()).append("\n");
   for(Obj o:p.objs){s.append("OBJ ").append(o.type).append(" ").append(o.color).append(" ").append(o.width).append(" ").append(o.alpha).append(" ").append(o.x).append(" ").append(o.y).append(" ").append(o.w).append(" ").append(o.h).append(" ").append(o.rot).append(" ").append(o.textSize).append(" ").append(o.locked?1:0).append(" ").append(enc(o.shape)).append(" ").append(enc(o.text)).append(" ").append(enc(o.path)).append(" ").append(o.pts.size()).append("\n");
    for(Pt pt:o.pts)s.append(pt.x).append(",").append(pt.y).append(",").append(pt.p).append(";");
    s.append("\n");}}
  return s.toString();
 }
 static Lesson parse(String data){
  try{String[] lines=data.split("\n",-1);int i=0;String ver=lines[i++];if(!ver.equals("TS1")&&!ver.equals("TS2"))return null;Lesson l=new Lesson();l.pages.clear();
   l.id=dec(lines[i++]);l.title=dec(lines[i++]);l.subject=dec(lines[i++]);if(ver.equals("TS2"))l.student=dec(lines[i++]);l.updated=Long.parseLong(lines[i++]);l.current=Integer.parseInt(lines[i++]);int np=Integer.parseInt(lines[i++]);
   for(int pi=0;pi<np;pi++){String[] h=lines[i++].split(" ");Page p=new Page();p.bg=h[1];p.bgColor=Integer.parseInt(h[2]);int no=Integer.parseInt(h[3]);
    for(int oi=0;oi<no;oi++){String[] a=lines[i++].split(" ");Obj o=new Obj(Integer.parseInt(a[1]));o.color=Integer.parseInt(a[2]);o.width=Float.parseFloat(a[3]);o.alpha=Float.parseFloat(a[4]);o.x=Float.parseFloat(a[5]);o.y=Float.parseFloat(a[6]);o.w=Float.parseFloat(a[7]);o.h=Float.parseFloat(a[8]);o.rot=Float.parseFloat(a[9]);o.textSize=Float.parseFloat(a[10]);o.locked=a[11].equals("1");o.shape=dec(a[12]);o.text=dec(a[13]);o.path=dec(a[14]);int n=Integer.parseInt(a[15]);
     String pl=i<lines.length?lines[i++]:"";if(!pl.isEmpty())for(String q:pl.split(";")){if(q.isEmpty())continue;String[] v=q.split(",");o.pts.add(new Pt(Float.parseFloat(v[0]),Float.parseFloat(v[1]),Float.parseFloat(v[2])));}
     p.objs.add(o);}
    l.pages.add(p);}
   if(l.pages.isEmpty())l.pages.add(new Page());l.current=Math.max(0,Math.min(l.current,l.pages.size()-1));return l;
  }catch(Exception e){return null;}
 }
 static String enc(String s){try{return android.util.Base64.encodeToString((s==null?"":s).getBytes("UTF-8"),android.util.Base64.NO_WRAP);}catch(Exception e){return "";}}
 static String dec(String s){try{return new String(android.util.Base64.decode(s,android.util.Base64.NO_WRAP),"UTF-8");}catch(Exception e){return "";}}
}
class Expr{
 static double eval(String e,double x){
  e=e.toLowerCase(Locale.US).replace("π","pi").replace("−","-").trim();if(e.startsWith("y="))e=e.substring(2);
  Parser p=new Parser(e,x);double v=p.expr();return v;
 }
 static class Parser{String s;int i;double x;Parser(String s,double x){this.s=s;this.x=x;}
  void ws(){while(i<s.length()&&s.charAt(i)==' ')i++;}
  boolean eat(char c){ws();if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
  double expr(){double v=term();while(true){if(eat('+'))v+=term();else if(eat('-'))v-=term();else return v;}}
  double term(){double v=pow();while(true){if(eat('*'))v*=pow();else if(eat('/'))v/=pow();else if(eat('%'))v%=pow();else if(i<s.length()&&(Character.isLetter(s.charAt(i))||s.charAt(i)=='('))v*=pow();else return v;}}
  double pow(){double v=unary();if(eat('!')){double f=1;for(int k=2;k<=Math.round(v);k++)f*=k;v=f;}if(eat('^'))v=Math.pow(v,pow());return v;}
  double unary(){if(eat('-'))return -unary();if(eat('+'))return unary();return atom();}
  double atom(){ws();if(eat('(')){double v=expr();eat(')');return v;}
   if(i<s.length()&&Character.isLetter(s.charAt(i))){int st=i;while(i<s.length()&&Character.isLetter(s.charAt(i)))i++;String n=s.substring(st,i);
    if(n.equals("x"))return x;if(n.equals("pi"))return Math.PI;if(n.equals("e"))return Math.E;
    double a=atom();switch(n){case "sin":return Math.sin(a);case "cos":return Math.cos(a);case "tan":return Math.tan(a);case "sqrt":return Math.sqrt(a);case "log":return Math.log10(a);case "ln":return Math.log(a);case "abs":return Math.abs(a);case "asin":return Math.asin(a);case "acos":return Math.acos(a);case "atan":return Math.atan(a);case "exp":return Math.exp(a);case "sinh":return Math.sinh(a);case "cosh":return Math.cosh(a);case "tanh":return Math.tanh(a);case "sind":return Math.sin(Math.toRadians(a));case "cosd":return Math.cos(Math.toRadians(a));case "tand":return Math.tan(Math.toRadians(a));case "cbrt":return Math.cbrt(a);default:return Double.NaN;}}
   int st=i;while(i<s.length()&&(Character.isDigit(s.charAt(i))||s.charAt(i)=='.'))i++;if(st==i){i++;return Double.NaN;}return Double.parseDouble(s.substring(st,i));}
 }
}
