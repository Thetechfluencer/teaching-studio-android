package com.praise.teachingstudio;
import android.content.Context;import android.graphics.*;import android.view.*;import java.util.*;
class BoardView extends View{
 interface Listener{void changed();void status(String s);}
 Listener listener;Lesson lesson=new Lesson();
 String tool="pen";int color=Color.BLACK;float strokeWidth=5,alpha=1;boolean pressureOn=true;float grid=48;
 float scale=1,offX=40,offY=40;Obj current=null,selected=null;float lastX,lastY,startWX,startWY;boolean navigating=false;
 ArrayList<Pt> laser=new ArrayList<>();long laserAt=0;
 HashMap<String,Bitmap> bmpCache=new HashMap<>();
 ArrayDeque<String> undoStack=new ArrayDeque<>(),redoStack=new ArrayDeque<>();
 String lastInput="No input yet";float calibX=1,calibY=1,calibOffX=0,calibOffY=0;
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
  if(selected!=null){paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.rgb(0,150,255));paint.setStrokeWidth(2/scale);paint.setAlpha(255);RectF b=selected.bounds();c.drawRect(b.left-8,b.top-8,b.right+8,b.bottom+8,paint);}
  if(!laser.isEmpty()&&System.currentTimeMillis()-laserAt<2500){paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.RED);paint.setStrokeWidth(6);paint.setAlpha(220);paint.setStrokeCap(Paint.Cap.ROUND);for(int i=1;i<laser.size();i++)c.drawLine(laser.get(i-1).x,laser.get(i-1).y,laser.get(i).x,laser.get(i).y,paint);if(!laser.isEmpty()){paint.setStyle(Paint.Style.FILL);Pt q=laser.get(laser.size()-1);c.drawCircle(q.x,q.y,10,paint);}postInvalidateDelayed(400);}
  c.restore();
 }
 void drawBg(Canvas c,Page p){
  if(p.bg.equals("white")||p.bg.equals("black")||p.bg.equals("custom"))return;
  float l=wx(0),t=wy(0),r=wx(getWidth()),b=wy(getHeight());paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1/scale);
  boolean dark=p.bgColor==Color.BLACK;paint.setColor(dark?Color.DKGRAY:Color.rgb(205,220,235));paint.setAlpha(255);
  if(p.bg.equals("ruled")){for(float y=(float)Math.floor(t/grid)*grid;y<b;y+=grid)c.drawLine(l,y,r,y,paint);return;}
  if(p.bg.equals("dots")){paint.setStyle(Paint.Style.FILL);for(float x=(float)Math.floor(l/grid)*grid;x<r;x+=grid)for(float y=(float)Math.floor(t/grid)*grid;y<b;y+=grid)c.drawCircle(x,y,2/scale,paint);return;}
  for(float x=(float)Math.floor(l/grid)*grid;x<r;x+=grid)c.drawLine(x,t,x,b,paint);
  for(float y=(float)Math.floor(t/grid)*grid;y<b;y+=grid)c.drawLine(l,y,r,y,paint);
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
  else if(o.type==Obj.IMAGE){Bitmap bm=bmpCache.get(o.path);if(bm==null){try{BitmapFactory.Options op=new BitmapFactory.Options();op.inSampleSize=2;bm=BitmapFactory.decodeFile(o.path,op);if(bm!=null)bmpCache.put(o.path,bm);}catch(Exception e){}}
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
  paint.setStyle(Paint.Style.FILL);paint.setTextSize(30);c.drawText("y = "+o.text,o.x+14,o.y+38,paint);
 }
 public boolean onTouchEvent(MotionEvent e){
  int action=e.getActionMasked();
  int toolType=e.getToolType(0);float pressure=e.getPressure(0);
  float tilt=0;try{tilt=e.getAxisValue(MotionEvent.AXIS_TILT);}catch(Exception ex){}
  InputDevice dev=e.getDevice();
  lastInput="tool="+(toolType==MotionEvent.TOOL_TYPE_STYLUS?"stylus":toolType==MotionEvent.TOOL_TYPE_ERASER?"eraser":toolType==MotionEvent.TOOL_TYPE_FINGER?"finger":"other")+" pressure="+String.format("%.3f",pressure)+" tilt="+String.format("%.3f",tilt)+" buttons="+e.getButtonState()+" source="+e.getSource()+" device="+(dev==null?"?":dev.getName());
  if(listener!=null&&(action==MotionEvent.ACTION_DOWN))listener.status(lastInput);
  float sx=e.getX(),sy=e.getY();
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
   else if(current!=null){for(int i=0;i<e.getHistorySize();i++)current.pts.add(new Pt(wx(e.getHistoricalX(i)),wy(e.getHistoricalY(i)),e.getHistoricalPressure(i)));current.pts.add(new Pt(x,y,pressure));invalidate();}
  }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
   if(current!=null){if(current.type==Obj.SHAPE&&(Math.abs(current.w)<8&&Math.abs(current.h)<8)){current.w=260;current.h=180;}page().objs.add(current);selected=current;current=null;fire();}
   if(tool.equals("select")&&selected!=null)fire();
   if(tool.equals("eraser"))fire();
   invalidate();
  }
  return true;
 }
 float lastDist=0;float dist(MotionEvent e){float dx=e.getX(0)-e.getX(1),dy=e.getY(0)-e.getY(1);return (float)Math.hypot(dx,dy);}
 boolean isShapeTool(){return Arrays.asList("line","arrow","darrow","rect","circle","triangle","axes","numberline","benzene","venn","lens","battery","resistor").contains(tool);}
 Obj pick(float x,float y){for(int i=page().objs.size()-1;i>=0;i--){Obj o=page().objs.get(i);RectF b=o.bounds();b.inset(-24,-24);if(b.contains(x,y))return o;}return null;}
 void eraseAt(float x,float y){boolean ch=false;Iterator<Obj> it=page().objs.iterator();while(it.hasNext()){Obj o=it.next();if(o.locked)continue;RectF b=o.bounds();b.inset(-18,-18);if(b.contains(x,y)){it.remove();ch=true;if(selected==o)selected=null;}}if(ch)invalidate();}
 Bitmap renderPage(int pi,int W,int H){
  Bitmap bm=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(bm);int old=lesson.current;float os=scale,ox=offX,oy=offY;
  lesson.current=pi;scale=Math.min(W/1100f,H/800f);offX=20;offY=20;
  // draw manually at export size
  Page p=page();c.drawColor(p.bgColor);c.save();c.translate(offX,offY);c.scale(scale,scale);
  // background grid simplified: reuse by temporarily setting size via clip (drawBg uses getWidth) - acceptable
  for(Obj o:p.objs)drawObj(c,o);c.restore();
  lesson.current=old;scale=os;offX=ox;offY=oy;return bm;
 }
}
