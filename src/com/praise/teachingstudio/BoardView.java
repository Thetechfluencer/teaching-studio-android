package com.praise.teachingstudio;
import android.content.Context;import android.graphics.*;import android.view.*;import java.util.*;
class BoardView extends View{
 interface Listener{void changed();void status(String s);}
 Listener listener;Lesson lesson=new Lesson();
 String tool="pen";int color=Color.BLACK;float strokeWidth=5,alpha=1;boolean pressureOn=true;float grid=48;
 float scale=1,offX=40,offY=40;int exportW=0,exportH=0;Obj current=null,selected=null;float lastX,lastY,startWX,startWY;boolean navigating=false;
 ArrayList<Pt> laser=new ArrayList<>();long laserAt=0;
 HashMap<String,Bitmap> bmpCache=new HashMap<>();
 ArrayDeque<String> undoStack=new ArrayDeque<>(),redoStack=new ArrayDeque<>();
 String lastInput="No input yet";boolean split=false;int splitPage=0;String shortcutNote="";int lastButtons=0;float calibX=1,calibY=1,calibOffX=0,calibOffY=0;
 Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 BoardView(Context c){super(c);setFocusable(true);setBackgroundColor(Color.WHITE);}
 Page page(){return lesson.pages.get(lesson.current);}
 void setLesson(Lesson l){lesson=l;selected=null;undoStack.clear();redoStack.clear();resetView();invalidate();}
 void resetView(){scale=1;offX=40;offY=40;invalidate();}
 void fit(){scale=Math.min(getWidth()/1100f,getHeight()/800f);if(scale<=0)scale=1;offX=20;offY=20;invalidate();}
 float wx(float sx){return (sx-offX)/scale;}float wy(float sy){return (sy-offY)/scale;}
 void pushUndo(){undoStack.push(lesson.serialize());if(undoStack.size()>60)undoStack.removeLast();redoStack.clear();}
 void undo(){if(undoStack.isEmpty())return;redoStack.push(lesson.serialize());Lesson l=Lesson.parse(undoStack.pop());if(l!=null){lesson=l;selected=null;invalidate();fire();}}
 void redo(){if(redoStack.isEmpty())return;undoStack.push(lesson.serialize());Lesson l=Lesson.parse(redoStack.pop());if(l!=null){lesson=l;selected=null;invalidate();fire();}}
 void fire(){lesson.updated=System.currentTimeMillis();if(listener!=null)listener.changed();}
 void addObj(Obj o){pushUndo();page().objs.add(o);selected=o;invalidate();fire();}
 void insertText(String t,float size){Obj o=new Obj(Obj.TEXT);o.text=t;o.color=color;o.textSize=size;o.x=wx(getWidth()/2f)-200;o.y=wy(getHeight()/2f)-60;o.w=Math.max(320,t.length()*size*0.62f);o.h=size*1.6f;addObj(o);}
 void insertGraph(String expr){Obj o=new Obj(Obj.GRAPH);o.text=expr;o.color=color;o.x=wx(getWidth()/2f)-320;o.y=wy(getHeight()/2f)-240;o.w=640;o.h=480;addObj(o);}
 protected void onDraw(Canvas c){
  super.onDraw(c);Page p=page();c.drawColor(p.bgColor);
  c.save();c.translate(offX,offY);c.scale(scale,scale);drawBg(c,p);
  for(Obj o:p.objs)drawObj(c,o);
  if(current!=null)drawObj(c,current);
  if(selected!=null){paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.rgb(0,150,255));paint.setStrokeWidth(2/scale);paint.setAlpha(255);RectF b=selected.bounds();c.drawRect(b.left-8,b.top-8,b.right+8,b.bottom+8,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);float hs=9/scale;float[][] hp={{b.left-8,b.top-8},{b.right+8,b.top-8},{b.left-8,b.bottom+8},{b.right+8,b.bottom+8},{b.centerX(),b.top-8},{b.centerX(),b.bottom+8}};for(float[] q:hp){c.drawCircle(q[0],q[1],hs,paint);}paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.rgb(0,150,255));for(float[] q:hp)c.drawCircle(q[0],q[1],hs,paint);}
  if(!laser.isEmpty()&&System.currentTimeMillis()-laserAt<2500){paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.RED);paint.setStrokeWidth(6);paint.setAlpha(220);paint.setStrokeCap(Paint.Cap.ROUND);for(int i=1;i<laser.size();i++)c.drawLine(laser.get(i-1).x,laser.get(i-1).y,laser.get(i).x,laser.get(i).y,paint);if(!laser.isEmpty()){paint.setStyle(Paint.Style.FILL);Pt q=laser.get(laser.size()-1);c.drawCircle(q.x,q.y,10,paint);}postInvalidateDelayed(400);}
  c.restore();
  if(split&&lesson.pages.size()>1)drawSplit(c);
 }
 void drawSplit(Canvas c){
  int W=getWidth(),H=getHeight();float x0=W*0.60f;
  paint.setStyle(Paint.Style.FILL);paint.setColor(Color.rgb(13,27,48));paint.setAlpha(255);c.drawRect(x0,0,W,H,paint);
  int pi=Math.max(0,Math.min(splitPage,lesson.pages.size()-1));if(pi==lesson.current)pi=(pi+1)%lesson.pages.size();
  Page rp=lesson.pages.get(pi);
  c.save();c.clipRect(x0+4,28,W-4,H-4);c.drawColor(rp.bgColor);
  float sc=Math.min((W-x0-16)/1100f,(H-40)/800f);c.translate(x0+8,32);c.scale(sc,sc);
  for(Obj o:rp.objs)drawObj(c,o);
  c.restore();
  paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);paint.setTextSize(26);paint.setTypeface(Typeface.DEFAULT_BOLD);
  c.drawText("Reference: page "+(pi+1),x0+12,24,paint);
  paint.setColor(Color.rgb(0,150,136));c.drawRect(x0-3,0,x0+3,H,paint);
 }
 void drawBg(Canvas c,Page p){
  if(p.bg.equals("white")||p.bg.equals("black")||p.bg.equals("custom"))return;
  float l=wx(0),t=wy(0),r=wx(exportW>0?exportW:getWidth()),b=wy(exportH>0?exportH:getHeight());paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1/scale);
  boolean dark=p.bgColor==Color.BLACK;paint.setColor(dark?Color.DKGRAY:Color.rgb(205,220,235));paint.setAlpha(255);
  if(p.bg.equals("ruled")){for(float y=(float)Math.floor(t/grid)*grid;y<b;y+=grid)c.drawLine(l,y,r,y,paint);return;}
  if(p.bg.equals("dots")){paint.setStyle(Paint.Style.FILL);for(float x=(float)Math.floor(l/grid)*grid;x<r;x+=grid)for(float y=(float)Math.floor(t/grid)*grid;y<b;y+=grid)c.drawCircle(x,y,2/scale,paint);return;}
  if(p.bg.equals("polar")){float cx=550,cy=400;for(float rr=grid;rr<1400;rr+=grid)c.drawCircle(cx,cy,rr,paint);for(int a=0;a<12;a++){double an=a*Math.PI/6;c.drawLine(cx,cy,cx+(float)(1400*Math.cos(an)),cy+(float)(1400*Math.sin(an)),paint);}return;}
  if(p.bg.equals("log")){for(float bx=(float)Math.floor(l/(grid*10))*(grid*10);bx<r;bx+=grid*10)for(int k=1;k<10;k++){float xx=bx+(float)(Math.log10(k)*grid*10);paint.setAlpha(k==1?255:110);c.drawLine(xx,t,xx,b,paint);}for(float by=(float)Math.floor(t/(grid*10))*(grid*10);by<b;by+=grid*10)for(int k=1;k<10;k++){float yy=by+(float)(Math.log10(k)*grid*10);paint.setAlpha(k==1?255:110);c.drawLine(l,yy,r,yy,paint);}paint.setAlpha(255);return;}
  for(float x=(float)Math.floor(l/grid)*grid;x<r;x+=grid)c.drawLine(x,t,x,b,paint);
  for(float y=(float)Math.floor(t/grid)*grid;y<b;y+=grid)c.drawLine(l,y,r,y,paint);
  if(p.bg.equals("axes")){paint.setColor(dark?Color.WHITE:Color.BLACK);paint.setStrokeWidth(3/scale);c.drawLine(l,400,r,400,paint);c.drawLine(550,t,550,b,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(26/scale+14);for(int i=-10;i<=10;i++){if(i==0)continue;c.drawText(String.valueOf(i),550+i*grid-8,400+30,paint);c.drawText(String.valueOf(-i),550+10,400+i*grid+8,paint);}paint.setStyle(Paint.Style.STROKE);}
  if(p.bg.equals("engineering")){paint.setStrokeWidth(2/scale);for(float x=(float)Math.floor(l/(grid*5))*(grid*5);x<r;x+=grid*5)c.drawLine(x,t,x,b,paint);for(float y=(float)Math.floor(t/(grid*5))*(grid*5);y<b;y+=grid*5)c.drawLine(l,y,r,y,paint);}
  if(p.bg.equals("isometric")){for(float k=-2000;k<3000;k+=grid){c.drawLine(l,k,r,k+(r-l)*0.577f,paint);c.drawLine(l,k,r,k-(r-l)*0.577f,paint);}}
 }
 void drawObj(Canvas c,Obj o){
  c.save();if(o.rot!=0){RectF b=o.bounds();c.rotate(o.rot,b.centerX(),b.centerY());}
  paint.setColor(o.color);paint.setAlpha((int)(o.alpha*255));paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
  if(o.type==Obj.STROKE){paint.setStyle(Paint.Style.STROKE);if(o.pts.size()==1){paint.setStyle(Paint.Style.FILL);c.drawCircle(o.pts.get(0).x,o.pts.get(0).y,o.width/2,paint);}
   for(int i=1;i<o.pts.size();i++){Pt a=o.pts.get(i-1),b=o.pts.get(i);float pr=pressureOn?(a.p+b.p)/2:1;paint.setStrokeWidth(Math.max(1,o.width*(0.35f+0.9f*Math.min(1.4f,pr))));c.drawLine(a.x,a.y,b.x,b.y,paint);}}
  else if(o.type==Obj.SHAPE)drawShape(c,o);
  else if(o.type==Obj.TEXT){paint.setStyle(Paint.Style.FILL);paint.setTextSize(o.textSize);paint.setTypeface(Typeface.DEFAULT);float y=o.y+o.textSize;for(String line:o.text.split("\n")){c.drawText(line,o.x,y,paint);y+=o.textSize*1.25f;}}
  else if(o.type==Obj.IMAGE){Bitmap bm=bmpCache.get(o.path);if(bm==null){try{BitmapFactory.Options op=new BitmapFactory.Options();op.inSampleSize=2;bm=BitmapFactory.decodeFile(o.path,op);if(bm!=null){if(bmpCache.size()>24)bmpCache.clear();bmpCache.put(o.path,bm);}}catch(Exception e){}}
   if(bm!=null){paint.setAlpha((int)(o.alpha*255));c.drawBitmap(bm,null,new RectF(o.x,o.y,o.x+o.w,o.y+o.h),paint);}else{paint.setStyle(Paint.Style.STROKE);c.drawRect(o.x,o.y,o.x+o.w,o.y+o.h,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(28);c.drawText("Image missing",o.x+10,o.y+40,paint);}}
  else if(o.type==Obj.GRAPH)drawGraph(c,o);
  c.restore();
 }
 void drawShape(Canvas c,Obj o){
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(o.width);float x=o.x,y=o.y,w=o.w,h=o.h;
  switch(o.shape){
   case "line":c.drawLine(x,y,x+w,y+h,paint);break;
   case "arrow":case "darrow":c.drawLine(x,y,x+w,y+h,paint);arrowHead(c,x+w,y+h,Math.atan2(h,w),o.width);if(o.shape.equals("darrow"))arrowHead(c,x,y,Math.atan2(-h,-w),o.width);break;
   case "rect":c.drawRect(Math.min(x,x+w),Math.min(y,y+h),Math.max(x,x+w),Math.max(y,y+h),paint);break;
   case "circle":c.drawOval(new RectF(Math.min(x,x+w),Math.min(y,y+h),Math.max(x,x+w),Math.max(y,y+h)),paint);break;
   case "triangle":{Path p=new Path();p.moveTo(x+w/2,y);p.lineTo(x,y+h);p.lineTo(x+w,y+h);p.close();c.drawPath(p,paint);break;}
   case "axes":c.drawLine(x,y+h/2,x+w,y+h/2,paint);c.drawLine(x+w/2,y,x+w/2,y+h,paint);arrowHead(c,x+w,y+h/2,0,o.width);arrowHead(c,x+w/2,y,-Math.PI/2,o.width);paint.setStyle(Paint.Style.FILL);paint.setTextSize(30);c.drawText("x",x+w-24,y+h/2-10,paint);c.drawText("y",x+w/2+10,y+30,paint);break;
   case "numberline":c.drawLine(x,y+h/2,x+w,y+h/2,paint);arrowHead(c,x+w,y+h/2,0,o.width);paint.setStyle(Paint.Style.FILL);paint.setTextSize(24);for(int i=-5;i<=5;i++){float px=x+w/2+i*w/12;c.drawLine(px,y+h/2-10,px,y+h/2+10,paint);c.drawText(String.valueOf(i),px-7,y+h/2+38,paint);}break;
   case "benzene":{Path p=new Path();float cx=x+w/2,cy=y+h/2,r=Math.min(Math.abs(w),Math.abs(h))/2;for(int i=0;i<6;i++){double a=Math.PI/6+i*Math.PI/3;float px=cx+(float)(r*Math.cos(a)),py=cy+(float)(r*Math.sin(a));if(i==0)p.moveTo(px,py);else p.lineTo(px,py);}p.close();c.drawPath(p,paint);c.drawCircle(cx,cy,r*0.62f,paint);break;}
   case "venn":c.drawCircle(x+w*0.38f,y+h/2,Math.min(w,h)*0.34f,paint);c.drawCircle(x+w*0.62f,y+h/2,Math.min(w,h)*0.34f,paint);break;
   case "lens":c.drawLine(x+w/2,y,x+w/2,y+h,paint);c.drawLine(x+w/2-22,y+28,x+w/2,y,paint);c.drawLine(x+w/2+22,y+28,x+w/2,y,paint);c.drawLine(x+w/2-22,y+h-28,x+w/2,y+h,paint);c.drawLine(x+w/2+22,y+h-28,x+w/2,y+h,paint);break;
   case "battery":c.drawLine(x,y+h/2,x+w*0.42f,y+h/2,paint);c.drawLine(x+w*0.58f,y+h/2,x+w,y+h/2,paint);c.drawLine(x+w*0.42f,y+h*0.2f,x+w*0.42f,y+h*0.8f,paint);paint.setStrokeWidth(o.width*2.2f);c.drawLine(x+w*0.58f,y+h*0.36f,x+w*0.58f,y+h*0.64f,paint);break;
   case "resistor":{float yy=y+h/2;c.drawLine(x,yy,x+w*0.15f,yy,paint);Path p=new Path();p.moveTo(x+w*0.15f,yy);for(int i=1;i<=6;i++)p.lineTo(x+w*(0.15f+0.7f*i/6),yy+(i%2==1?-h*0.22f:h*0.22f));p.lineTo(x+w*0.85f,yy);c.drawPath(p,paint);c.drawLine(x+w*0.85f,yy,x+w,yy,paint);break;}
   case "diamond":{Path p=new Path();p.moveTo(x+w/2,y);p.lineTo(x+w,y+h/2);p.lineTo(x+w/2,y+h);p.lineTo(x,y+h/2);p.close();c.drawPath(p,paint);break;}
   case "parallelogram":{Path p=new Path();p.moveTo(x+w*0.25f,y);p.lineTo(x+w,y);p.lineTo(x+w*0.75f,y+h);p.lineTo(x,y+h);p.close();c.drawPath(p,paint);break;}
   case "pentagon":case "hexagon":{int n=o.shape.equals("pentagon")?5:6;Path p=new Path();for(int i=0;i<n;i++){double a=-Math.PI/2+i*2*Math.PI/n;float px=x+w/2+(float)(w/2*Math.cos(a)),py=y+h/2+(float)(h/2*Math.sin(a));if(i==0)p.moveTo(px,py);else p.lineTo(px,py);}p.close();c.drawPath(p,paint);break;}
   case "star":{Path p=new Path();for(int i=0;i<10;i++){double a=-Math.PI/2+i*Math.PI/5;float rr=i%2==0?0.5f:0.21f;float px=x+w/2+(float)(w*rr*Math.cos(a)),py=y+h/2+(float)(h*rr*Math.sin(a));if(i==0)p.moveTo(px,py);else p.lineTo(px,py);}p.close();c.drawPath(p,paint);break;}
   case "righttriangle":{Path p=new Path();p.moveTo(x,y);p.lineTo(x,y+h);p.lineTo(x+w,y+h);p.close();c.drawPath(p,paint);c.drawRect(x,y+h-36,x+36,y+h,paint);break;}
   case "cube":c.drawRect(x,y+h*0.25f,x+w*0.75f,y+h,paint);c.drawRect(x+w*0.25f,y,x+w,y+h*0.75f,paint);c.drawLine(x,y+h*0.25f,x+w*0.25f,y,paint);c.drawLine(x+w*0.75f,y+h*0.25f,x+w,y,paint);c.drawLine(x+w*0.75f,y+h,x+w,y+h*0.75f,paint);c.drawLine(x,y+h,x+w*0.25f,y+h*0.75f,paint);break;
   case "cylinder":c.drawOval(new RectF(x,y,x+w,y+h*0.28f),paint);c.drawLine(x,y+h*0.14f,x,y+h*0.86f,paint);c.drawLine(x+w,y+h*0.14f,x+w,y+h*0.86f,paint);c.drawArc(new RectF(x,y+h*0.72f,x+w,y+h),0,180,false,paint);break;
   case "cone":c.drawLine(x+w/2,y,x,y+h*0.85f,paint);c.drawLine(x+w/2,y,x+w,y+h*0.85f,paint);c.drawOval(new RectF(x,y+h*0.7f,x+w,y+h),paint);break;
   case "sphere":c.drawCircle(x+w/2,y+h/2,Math.min(w,h)/2,paint);c.drawOval(new RectF(x+w*0.08f,y+h*0.36f,x+w*0.92f,y+h*0.64f),paint);c.drawOval(new RectF(x+w*0.36f,y+h*0.08f,x+w*0.64f,y+h*0.92f),paint);break;
   case "angle":c.drawLine(x,y+h,x+w,y+h,paint);c.drawLine(x,y+h,x+w*0.72f,y,paint);c.drawArc(new RectF(x-70,y+h-70,x+70,y+h+70),-55,55,false,paint);break;
   case "spring":{Path p=new Path();p.moveTo(x,y+h/2);int coils=8;for(int i=1;i<=coils*2;i++)p.lineTo(x+w*i/(coils*2),y+h/2+(i%2==1?-h*0.3f:h*0.3f));p.lineTo(x+w,y+h/2);c.drawPath(p,paint);break;}
   case "pulley":c.drawCircle(x+w/2,y+h*0.32f,Math.min(w,h)*0.28f,paint);c.drawCircle(x+w/2,y+h*0.32f,8,paint);c.drawLine(x+w*0.22f,y+h*0.32f,x+w*0.22f,y+h,paint);c.drawLine(x+w*0.78f,y+h*0.32f,x+w*0.78f,y+h*0.8f,paint);c.drawRect(x+w*0.62f,y+h*0.8f,x+w*0.94f,y+h,paint);break;
   case "thermometer":c.drawCircle(x+w/2,y+h*0.82f,w*0.3f,paint);c.drawRect(x+w*0.38f,y,x+w*0.62f,y+h*0.82f,paint);paint.setStyle(Paint.Style.FILL);c.drawCircle(x+w/2,y+h*0.82f,w*0.18f,paint);c.drawRect(x+w*0.46f,y+h*0.4f,x+w*0.54f,y+h*0.82f,paint);break;
   case "beaker":{Path p=new Path();p.moveTo(x,y);p.lineTo(x+w*0.12f,y+h);p.lineTo(x+w*0.88f,y+h);p.lineTo(x+w,y);c.drawPath(p,paint);c.drawLine(x+w*0.06f,y+h*0.55f,x+w*0.94f,y+h*0.55f,paint);break;}
   case "flask":{Path p=new Path();p.moveTo(x+w*0.4f,y);p.lineTo(x+w*0.4f,y+h*0.4f);p.lineTo(x+w*0.08f,y+h);p.lineTo(x+w*0.92f,y+h);p.lineTo(x+w*0.6f,y+h*0.4f);p.lineTo(x+w*0.6f,y);c.drawPath(p,paint);c.drawLine(x+w*0.24f,y+h*0.72f,x+w*0.76f,y+h*0.72f,paint);break;}
   case "testtube":{Path p=new Path();p.moveTo(x+w*0.3f,y);p.lineTo(x+w*0.3f,y+h*0.8f);p.quadTo(x+w*0.3f,y+h,x+w/2,y+h);p.quadTo(x+w*0.7f,y+h,x+w*0.7f,y+h*0.8f);p.lineTo(x+w*0.7f,y);c.drawPath(p,paint);c.drawLine(x+w*0.3f,y+h*0.55f,x+w*0.7f,y+h*0.55f,paint);break;}
   case "atom":c.drawCircle(x+w/2,y+h/2,Math.min(w,h)*0.12f,paint);for(int i=0;i<3;i++){c.save();c.rotate(i*60,x+w/2,y+h/2);c.drawOval(new RectF(x,y+h*0.32f,x+w,y+h*0.68f),paint);c.restore();}break;
   case "magnet":c.drawRect(x,y,x+w*0.5f,y+h,paint);c.drawRect(x+w*0.5f,y,x+w,y+h,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(Math.min(w,h)*0.42f);c.drawText("N",x+w*0.14f,y+h*0.66f,paint);c.drawText("S",x+w*0.64f,y+h*0.66f,paint);break;
   case "bulb":c.drawCircle(x+w/2,y+h*0.38f,Math.min(w,h)*0.34f,paint);c.drawLine(x+w*0.38f,y+h*0.68f,x+w*0.62f,y+h*0.68f,paint);c.drawLine(x+w*0.38f,y+h*0.8f,x+w*0.62f,y+h*0.8f,paint);c.drawLine(x+w*0.42f,y+h*0.8f,x+w*0.5f,y+h,paint);c.drawLine(x+w*0.58f,y+h*0.8f,x+w*0.5f,y+h,paint);break;
   case "switch":c.drawLine(x,y+h/2,x+w*0.3f,y+h/2,paint);c.drawLine(x+w*0.3f,y+h/2,x+w*0.72f,y+h*0.18f,paint);c.drawLine(x+w*0.72f,y+h/2,x+w,y+h/2,paint);paint.setStyle(Paint.Style.FILL);c.drawCircle(x+w*0.3f,y+h/2,9,paint);c.drawCircle(x+w*0.72f,y+h/2,9,paint);break;
   case "ammeter":case "voltmeter":c.drawCircle(x+w/2,y+h/2,Math.min(w,h)/2,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(Math.min(w,h)*0.5f);c.drawText(o.shape.equals("ammeter")?"A":"V",x+w/2-Math.min(w,h)*0.16f,y+h/2+Math.min(w,h)*0.18f,paint);break;
   case "capacitor":c.drawLine(x,y+h/2,x+w*0.44f,y+h/2,paint);c.drawLine(x+w*0.56f,y+h/2,x+w,y+h/2,paint);c.drawLine(x+w*0.44f,y+h*0.15f,x+w*0.44f,y+h*0.85f,paint);c.drawLine(x+w*0.56f,y+h*0.15f,x+w*0.56f,y+h*0.85f,paint);break;
   case "ground":c.drawLine(x+w/2,y,x+w/2,y+h*0.45f,paint);c.drawLine(x+w*0.15f,y+h*0.45f,x+w*0.85f,y+h*0.45f,paint);c.drawLine(x+w*0.28f,y+h*0.62f,x+w*0.72f,y+h*0.62f,paint);c.drawLine(x+w*0.4f,y+h*0.79f,x+w*0.6f,y+h*0.79f,paint);break;
   case "parabola":{Path p=new Path();for(int i=0;i<=40;i++){float t=i/40f;float px=x+w*t;float py=y+h-(float)(4*h*(t-0.5)*(t-0.5))*0.9f-h*0.05f;if(i==0)p.moveTo(px,py);else p.lineTo(px,py);}c.drawPath(p,paint);break;}
   case "ruler":c.drawRect(x,y+h*0.3f,x+w,y+h*0.7f,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(22);for(int i=0;i<=10;i++){float px=x+w*i/10;c.drawLine(px,y+h*0.3f,px,y+h*(i%5==0?0.52f:0.44f),paint);if(i<10)c.drawText(String.valueOf(i),px+4,y+h*0.66f,paint);}break;
   case "protractor":c.drawArc(new RectF(x,y,x+w,y+h*2),180,180,false,paint);c.drawLine(x,y+h,x+w,y+h,paint);for(int a=0;a<=180;a+=10){double an=Math.toRadians(a);float cx=x+w/2,cy=y+h;c.drawLine(cx+(float)(w*0.44*Math.cos(an)),cy-(float)(h*0.88*Math.sin(an)),cx+(float)(w*0.5*Math.cos(an)),cy-(float)(h*Math.sin(an)),paint);}break;
   default:c.drawRect(x,y,x+w,y+h,paint);
  }
 }
 void arrowHead(Canvas c,float x,float y,double a,float w){float s=16+w*2;c.drawLine(x,y,x-(float)(s*Math.cos(a-0.45)),y-(float)(s*Math.sin(a-0.45)),paint);c.drawLine(x,y,x-(float)(s*Math.cos(a+0.45)),y-(float)(s*Math.sin(a+0.45)),paint);}
 void drawGraph(Canvas c,Obj o){
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);paint.setColor(Color.GRAY);paint.setAlpha(255);c.drawRect(o.x,o.y,o.x+o.w,o.y+o.h,paint);
  float cx=o.x+o.w/2,cy=o.y+o.h/2,unit=o.w/12;
  paint.setColor(Color.LTGRAY);for(int i=-6;i<=6;i++){c.drawLine(cx+i*unit,o.y,cx+i*unit,o.y+o.h,paint);c.drawLine(o.x,cy+i*unit,o.x+o.w,cy+i*unit,paint);}
  paint.setColor(Color.BLACK);paint.setStrokeWidth(2.5f);c.drawLine(o.x,cy,o.x+o.w,cy,paint);c.drawLine(cx,o.y,cx,o.y+o.h,paint);
  paint.setColor(o.color);paint.setStrokeWidth(4);float px=Float.NaN,py=Float.NaN;
  for(float sx=o.x;sx<=o.x+o.w;sx+=3){double xv=(sx-cx)/unit;double yv=Expr.eval(o.text,xv);float sy=cy-(float)(yv*unit);
   if(Double.isNaN(yv)||Double.isInfinite(yv)||sy<o.y-200||sy>o.y+o.h+200){px=Float.NaN;continue;}
   sy=Math.max(o.y,Math.min(o.y+o.h,sy));if(!Float.isNaN(px))c.drawLine(px,py,sx,sy,paint);px=sx;py=sy;}
  paint.setStyle(Paint.Style.FILL);paint.setTextSize(22);paint.setColor(Color.DKGRAY);
  for(int i=-5;i<=5;i++){if(i==0)continue;c.drawText(String.valueOf(i),cx+i*unit-7,cy+26,paint);c.drawText(String.valueOf(i),cx+8,cy-i*unit+7,paint);}
  paint.setTextSize(28);c.drawText("x",o.x+o.w-26,cy-10,paint);c.drawText("y",cx+10,o.y+30,paint);
  paint.setColor(o.color);paint.setTextSize(30);c.drawText("y = "+o.text,o.x+14,o.y+38,paint);
 }
 public boolean onTouchEvent(MotionEvent e){
  int action=e.getActionMasked();
  int toolType=e.getToolType(0);float pressure=e.getPressure(0);
  float tilt=0;try{tilt=e.getAxisValue(MotionEvent.AXIS_TILT);}catch(Exception ex){}
  InputDevice dev=e.getDevice();
  lastInput="tool="+(toolType==MotionEvent.TOOL_TYPE_STYLUS?"stylus":toolType==MotionEvent.TOOL_TYPE_ERASER?"eraser":toolType==MotionEvent.TOOL_TYPE_FINGER?"finger":"other")+" pressure="+String.format("%.3f",pressure)+" tilt="+String.format("%.3f",tilt)+" buttons="+e.getButtonState()+" source="+e.getSource()+" device="+(dev==null?"?":dev.getName());
  if(listener!=null&&(action==MotionEvent.ACTION_DOWN))listener.status(lastInput);
  int buttons=e.getButtonState();
  if(buttons!=lastButtons){
   if((buttons&MotionEvent.BUTTON_STYLUS_PRIMARY)!=0&&(lastButtons&MotionEvent.BUTTON_STYLUS_PRIMARY)==0){tool=tool.equals("eraser")?"pen":"eraser";shortcutNote="XP-Pen button: "+tool;if(listener!=null)listener.status(shortcutNote);}
   if((buttons&MotionEvent.BUTTON_STYLUS_SECONDARY)!=0&&(lastButtons&MotionEvent.BUTTON_STYLUS_SECONDARY)==0){undo();shortcutNote="XP-Pen button 2: undo";if(listener!=null)listener.status(shortcutNote);}
   lastButtons=buttons;
  }
  float sx=e.getX(),sy=e.getY();
  if(split&&sx>getWidth()*0.60f&&e.getPointerCount()<2)return true;
  if(toolType==MotionEvent.TOOL_TYPE_STYLUS){sx=sx*calibX+calibOffX;sy=sy*calibY+calibOffY;}
  if(e.getPointerCount()>=2||tool.equals("pan")){
   if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){navigating=true;lastX=e.getX(0);lastY=e.getY(0);if(e.getPointerCount()>=2)lastDist=dist(e);}
   else if(action==MotionEvent.ACTION_MOVE){if(e.getPointerCount()>=2){float d=dist(e);if(lastDist>0){float ns=Math.max(0.15f,Math.min(8,scale*d/lastDist));float mx=(e.getX(0)+e.getX(1))/2,my=(e.getY(0)+e.getY(1))/2;offX=mx-(mx-offX)*ns/scale;offY=my-(my-offY)*ns/scale;scale=ns;}lastDist=d;}
    else{offX+=sx-lastX;offY+=sy-lastY;}lastX=e.getX(0);lastY=e.getY(0);invalidate();}
   else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)navigating=false;
   return true;
  }
  float x=wx(sx),y=wy(sy);
  if(action==MotionEvent.ACTION_DOWN){
   startWX=x;startWY=y;lastX=sx;lastY=sy;
   if(tool.equals("select")){selected=pick(x,y);if(selected!=null&&!selected.locked)pushUndo();invalidate();}
   else if(tool.equals("eraser")||toolType==MotionEvent.TOOL_TYPE_ERASER){pushUndo();eraseAt(x,y);}
   else if(tool.equals("laser")){laser.clear();laser.add(new Pt(x,y,pressure));laserAt=System.currentTimeMillis();invalidate();}
   else if(isShapeTool()){pushUndo();current=new Obj(Obj.SHAPE);current.shape=tool;current.color=color;current.width=strokeWidth;current.alpha=alpha;current.x=x;current.y=y;current.w=1;current.h=1;}
   else{pushUndo();current=new Obj(Obj.STROKE);current.color=color;current.width=strokeWidth;current.alpha=alpha;current.pts.add(new Pt(x,y,pressure));}
  }else if(action==MotionEvent.ACTION_MOVE){
   if(tool.equals("select")&&selected!=null&&!selected.locked){selected.move(x-startWX,y-startWY);startWX=x;startWY=y;invalidate();}
   else if(tool.equals("eraser")||toolType==MotionEvent.TOOL_TYPE_ERASER)eraseAt(x,y);
   else if(tool.equals("laser")){laser.add(new Pt(x,y,pressure));laserAt=System.currentTimeMillis();invalidate();}
   else if(current!=null&&current.type==Obj.SHAPE){current.w=x-current.x;current.h=y-current.y;invalidate();}
   else if(current!=null){float minD=1.6f/scale;for(int i=0;i<e.getHistorySize();i++){float hx=wx(e.getHistoricalX(i)),hy=wy(e.getHistoricalY(i));Pt lp=current.pts.get(current.pts.size()-1);if(Math.hypot(hx-lp.x,hy-lp.y)>=minD)current.pts.add(new Pt(hx,hy,e.getHistoricalPressure(i)));}
   Pt lp2=current.pts.get(current.pts.size()-1);if(Math.hypot(x-lp2.x,y-lp2.y)>=minD)current.pts.add(new Pt(x,y,pressure));invalidate();}
  }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
   if(current!=null){if(current.type==Obj.SHAPE&&(Math.abs(current.w)<8&&Math.abs(current.h)<8)){current.w=260;current.h=180;}page().objs.add(current);selected=current;current=null;fire();}
   if(tool.equals("select")&&selected!=null)fire();
   if(tool.equals("eraser"))fire();
   invalidate();
  }
  return true;
 }
 float lastDist=0;float dist(MotionEvent e){float dx=e.getX(0)-e.getX(1),dy=e.getY(0)-e.getY(1);return (float)Math.hypot(dx,dy);}
 boolean isShapeTool(){return Arrays.asList("line","arrow","darrow","rect","circle","triangle","axes","numberline","benzene","venn","lens","battery","resistor","diamond","parallelogram","pentagon","hexagon","star","righttriangle","cube","cylinder","cone","sphere","angle","spring","pulley","thermometer","beaker","flask","testtube","atom","magnet","bulb","switch","ammeter","voltmeter","capacitor","ground","parabola","ruler","protractor").contains(tool);}
 Obj pick(float x,float y){for(int i=page().objs.size()-1;i>=0;i--){Obj o=page().objs.get(i);RectF b=o.bounds();b.inset(-24,-24);if(b.contains(x,y))return o;}return null;}
 void eraseAt(float x,float y){boolean ch=false;Iterator<Obj> it=page().objs.iterator();while(it.hasNext()){Obj o=it.next();if(o.locked)continue;RectF b=o.bounds();b.inset(-18,-18);if(b.contains(x,y)){it.remove();ch=true;if(selected==o)selected=null;}}if(ch)invalidate();}
 Bitmap renderPage(int pi,int W,int H){
  Bitmap bm=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(bm);int old=lesson.current;float os=scale,ox=offX,oy=offY;
  lesson.current=pi;scale=Math.min(W/1100f,H/800f);offX=20;offY=20;
  // draw manually at export size
  Page p=page();c.drawColor(p.bgColor);c.save();c.translate(offX,offY);c.scale(scale,scale);
  exportW=W;exportH=H;drawBg(c,p);exportW=0;exportH=0;
  for(Obj o:p.objs)drawObj(c,o);c.restore();
  lesson.current=old;scale=os;offX=ox;offY=oy;return bm;
 }
}
