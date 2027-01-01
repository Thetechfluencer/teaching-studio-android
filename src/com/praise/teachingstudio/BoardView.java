package com.praise.teachingstudio;
import android.content.Context;import android.graphics.*;import android.view.*;import java.util.*;
class BoardView extends View{
 interface Listener{void changed();void status(String s);void shapeSuggested(Obj stroke,String shape);default void writing(boolean active){}}
 Listener listener;Lesson lesson=new Lesson();
 String tool="pen";int revealCount=-1;boolean continuousScroll=false;
 int color=Color.BLACK;float strokeWidth=5,alpha=1;boolean pressureOn=true;float grid=48;
 float scale=1,offX=40,offY=40;int exportW=0,exportH=0;Obj current=null,selected=null;float lastX,lastY,startWX,startWY;boolean navigating=false;
 ArrayList<Pt> laser=new ArrayList<>();long laserAt=0;
 HashMap<String,Bitmap> bmpCache=new HashMap<>();
 ArrayDeque<String> undoStack=new ArrayDeque<>(),redoStack=new ArrayDeque<>();
 String lastInput="No input yet";boolean split=false;int splitPage=0;String shortcutNote="";int lastButtons=0;float calibX=1,calibY=1,calibOffX=0,calibOffY=0;
 Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 // v2.0 ink / input settings
 String eraserMode="stroke";float eraserSize=36;String pressureCurve="natural";float pressureExp=1.0f;int smoothing=1;
 boolean palmReject=true,stylusOnly=false,recognizeShapes=false,highContrast=false;
 boolean palmGuard=true;float palmGuardPx=0;boolean writingActive=false;
 boolean tiltOn=true,predictionOn=true;String decoProfile="best";
 // v2.5 neat writing: adaptive stabilization + handwriting guides
 int stabilization=1;boolean guidesOn=false,baselineSnap=false;float guideSpacing=64,marginX=80;
 float inkX=0,inkY=0,inkP=1,inkT=0;boolean inkActive=false;
 // Live Deco/input quality evidence (real Android events only; never simulated)
 long inputSamples=0,historicalSamples=0,hoverSamples=0,buttonEvents=0,eraserEvents=0,fingerRejected=0;
 float pressureMin=99,pressureMax=0,tiltMax=0;boolean stylusSeen=false,hoverSeen=false,buttonSeen=false,eraserSeen=false;
 long firstSampleAt=0,lastSampleAt=0,latencyTotalMs=0,latencySamples=0,latencyMaxMs=0;String lastDevice="";
 float splitFrac=0.60f,splitZoom=1f;
 LinkedHashSet<Obj> selection=new LinkedHashSet<>();
 ArrayList<Pt> lasso=null;float hoverX=-1,hoverY=-1;long lastStylusAt=0;boolean stylusDown=false;
 String btn1Action="toggle-eraser",btn2Action="undo";String gestureTool=null; // OpenBoard behaviour: stylus writes, finger selects/pans
 int dragMode=0; // 0 move, 1 resize, 2 rotate
 static final int[] GRAPH_COLORS={Color.rgb(0,105,146),Color.rgb(213,94,0),Color.rgb(0,158,115),Color.rgb(204,121,167),Color.rgb(230,159,0),Color.rgb(86,180,233)};
 BoardView(Context c){super(c);setFocusable(true);setBackgroundColor(Color.WHITE);setContentDescription("Teaching board. Write with pen, stylus or finger. Two fingers pan and zoom.");}
 Page page(){return lesson.pages.get(lesson.current);}
 void setLesson(Lesson l){lesson=l;selected=null;selection.clear();undoStack.clear();redoStack.clear();resetView();invalidate();}
 void resetView(){scale=1;offX=40;offY=40;invalidate();}
 // v4.0 obvious unlimited continuous board: Scroll Down keeps going as far as
 // Praise wants (no new page needed); Scroll Up returns to previous steps.
 void scrollBoard(int direction){
  continuousScroll=true;
  offY=StudioTools.scrollBoardOffsetY(offY,getHeight(),direction);
  invalidate();
  if(listener!=null)listener.status(direction>0?"Scrolled DOWN — keep writing below (screen "+(StudioTools.boardScrollScreens(offY,getHeight())+1)+"). Scroll Up returns to previous steps.":"Scrolled UP — previous steps (screen "+(StudioTools.boardScrollScreens(offY,getHeight())+1)+")");
 }
 void scrollBoardTop(){continuousScroll=true;offY=40;invalidate();if(listener!=null)listener.status("Back to top of board");}
 void largeWritingView(float s){scale=Math.max(1.0f,Math.min(2.0f,s));offX=24;offY=24;invalidate();}
 void fit(){scale=Math.min(getWidth()/1100f,getHeight()/800f);if(scale<=0)scale=1;offX=20;offY=20;invalidate();}
 float wx(float sx){return (sx-offX)/scale;}float wy(float sy){return (sy-offY)/scale;}
 void pushUndo(){undoStack.push(lesson.serialize());if(undoStack.size()>60)undoStack.removeLast();redoStack.clear();}
 void undo(){if(undoStack.isEmpty())return;redoStack.push(lesson.serialize());Lesson l=Lesson.parse(undoStack.pop());if(l!=null){lesson=l;selected=null;selection.clear();invalidate();fire();}}
 void redo(){if(redoStack.isEmpty())return;undoStack.push(lesson.serialize());Lesson l=Lesson.parse(redoStack.pop());if(l!=null){lesson=l;selected=null;selection.clear();invalidate();fire();}}
 void fire(){lesson.updated=System.currentTimeMillis();if(listener!=null)listener.changed();}
 void addObj(Obj o){pushUndo();page().objs.add(o);selected=o;selection.clear();selection.add(o);invalidate();fire();}
 void insertText(String t,float size){Obj o=new Obj(Obj.TEXT);o.text=t;o.color=color;o.textSize=size;String[] lines=t.split("\n",-1);int longest=1;for(String line:lines)longest=Math.max(longest,line.length());o.w=Math.max(320,Math.min(980,longest*size*0.62f));o.h=Math.max(size*1.6f,lines.length*size*1.35f);o.x=wx(getWidth()/2f)-o.w/2;o.y=wy(getHeight()/2f)-o.h/2;addObj(o);}
 void insertGraph(String expr){Obj o=new Obj(Obj.GRAPH);o.text=expr;o.color=color;o.x=wx(getWidth()/2f)-320;o.y=wy(getHeight()/2f)-240;o.w=640;o.h=480;addObj(o);}
 float pressureWidth(float base,float p){return pressureWidth(base,p,0);}
 float pressureWidth(float base,float p,float tilt){
  double shaped=(!pressureOn||pressureCurve.equals("off"))?0.72:StudioTools.pressureShape(p,pressureCurve,pressureExp);
  return Math.max(1f,(float)(base*(0.35+0.9*Math.min(1.4,shaped))*StudioTools.tiltFactor(tilt,tiltOn)));
 }
 void recordInput(MotionEvent e,int toolType,float pressure,float tilt,boolean hover){
  long now=android.os.SystemClock.uptimeMillis();
  if(firstSampleAt==0)firstSampleAt=now;lastSampleAt=now;inputSamples++;
  if(hover){hoverSamples++;hoverSeen=true;}
  if(toolType==MotionEvent.TOOL_TYPE_STYLUS||toolType==MotionEvent.TOOL_TYPE_ERASER){
   stylusSeen=true;pressureMin=Math.min(pressureMin,pressure);pressureMax=Math.max(pressureMax,pressure);
   tiltMax=Math.max(tiltMax,Math.abs(tilt));
   if(toolType==MotionEvent.TOOL_TYPE_ERASER){eraserSeen=true;eraserEvents++;}
   long latency=Math.max(0,now-e.getEventTime());latencyTotalMs+=latency;latencySamples++;latencyMaxMs=Math.max(latencyMaxMs,latency);
  }
  if(e.getButtonState()!=0){buttonSeen=true;buttonEvents++;}
  InputDevice d=e.getDevice();if(d!=null)lastDevice=d.getName()+" vendor="+d.getVendorId()+" product="+d.getProductId();
 }
 String inputQualityReport(){
  double secs=firstSampleAt==0?0:Math.max(0.001,(lastSampleAt-firstSampleAt)/1000.0);
  double rate=secs>0?inputSamples/secs:0;
  boolean pressureVaries=stylusSeen&&pressureMax-pressureMin>0.03f;
  return "Deco profile: "+decoProfile+"  Stabilization: "+stabilization+"  Guides: "+(guidesOn?"on":"off")+"  Baseline snap: "+(baselineSnap?"on":"off")+"  Tilt ink: "+(tiltOn?"on":"off")+"  Low-latency prediction: "+(predictionOn?"on":"off")
   +"\n"+StudioTools.inputVerdict(stylusSeen,pressureVaries,tiltMax>0.02f,hoverSeen,buttonSeen)
   +"\nSamples: "+inputSamples+" ("+historicalSamples+" historical/coalesced)  Approx event rate: "+String.format(Locale.US,"%.0f",rate)+"/s"
   +"\nPressure seen: "+(stylusSeen?String.format(Locale.US,"%.3f .. %.3f",pressureMin,pressureMax):"none")
   +"  Max tilt: "+String.format(Locale.US,"%.1f°",Math.toDegrees(tiltMax))
   +"\nHover samples: "+hoverSamples+"  Button events: "+buttonEvents+"  Eraser-end events: "+eraserEvents+"  Palm/finger rejected: "+fingerRejected
   +"\nEvent delivery latency (Android event time to app): avg "+(latencySamples==0?"n/a":String.format(Locale.US,"%.1f ms",(double)latencyTotalMs/latencySamples))+", max "+latencyMaxMs+" ms. This is not total pen-to-pixel latency."
   +(lastDevice.isEmpty()?"":"\nLast device: "+lastDevice);
 }
 protected void onDraw(Canvas c){
  super.onDraw(c);Page p=page();c.drawColor(p.bgColor);
  c.save();c.translate(offX,offY);c.scale(scale,scale);
  if(p.rotation!=0)c.rotate(p.rotation,550,400);
  drawBg(c,p);drawGuides(c,p);
  float vl=wx(-60),vt=wy(-60),vr=wx(getWidth()+60),vb=wy(getHeight()+60);
  int revealIdx=0;for(Obj o:p.objs){if(revealCount>=0&&revealIdx++>=revealCount)break;RectF b=o.bounds();if(b.right<vl||b.left>vr||b.bottom<vt||b.top>vb)continue;drawObj(c,o);}
  if(current!=null){drawObj(c,current);
   if(predictionOn&&current.type==Obj.STROKE&&current.pts.size()>=2){Pt a=current.pts.get(current.pts.size()-2),b=current.pts.get(current.pts.size()-1);
    double[] q=StudioTools.predictedPoint(a.x,a.y,b.x,b.y,18/scale);
    paint.setStyle(Paint.Style.STROKE);paint.setColor(current.color);paint.setAlpha(110);paint.setStrokeCap(Paint.Cap.ROUND);
    paint.setStrokeWidth(pressureWidth(current.width,b.p,b.t));c.drawLine(b.x,b.y,(float)q[0],(float)q[1],paint);paint.setAlpha(255);}}
  // Selection box only while explicitly using Select/Lasso — never while writing.
  if(tool.equals("select")||tool.equals("lasso")){
   for(Obj o:selection)drawSelection(c,o,o==selected);
   if(selected!=null&&!selection.contains(selected))drawSelection(c,selected,true);
  }
  if(lasso!=null&&lasso.size()>1){paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.rgb(0,150,136));paint.setStrokeWidth(2/scale);paint.setAlpha(255);
   Path path=new Path();path.moveTo(lasso.get(0).x,lasso.get(0).y);for(Pt q:lasso)path.lineTo(q.x,q.y);path.close();c.drawPath(path,paint);}
  if(!laser.isEmpty()&&System.currentTimeMillis()-laserAt<2500){paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.RED);paint.setStrokeWidth(6);paint.setAlpha(220);paint.setStrokeCap(Paint.Cap.ROUND);for(int i=1;i<laser.size();i++)c.drawLine(laser.get(i-1).x,laser.get(i-1).y,laser.get(i).x,laser.get(i).y,paint);if(!laser.isEmpty()){paint.setStyle(Paint.Style.FILL);Pt q=laser.get(laser.size()-1);c.drawCircle(q.x,q.y,10,paint);}postInvalidateDelayed(400);}
  c.restore();
  if(hoverX>=0){paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.rgb(0,150,136));paint.setStrokeWidth(2);paint.setAlpha(210);
   c.drawCircle(hoverX,hoverY,15,paint);c.drawLine(hoverX-22,hoverY,hoverX-7,hoverY,paint);c.drawLine(hoverX+7,hoverY,hoverX+22,hoverY,paint);
   c.drawLine(hoverX,hoverY-22,hoverX,hoverY-7,paint);c.drawLine(hoverX,hoverY+7,hoverX,hoverY+22,paint);paint.setStyle(Paint.Style.FILL);c.drawCircle(hoverX,hoverY,2,paint);}
  if(split&&lesson.pages.size()>1)drawSplit(c);
 }
 void drawSelection(Canvas c,Obj o,boolean primary){
  paint.setStyle(Paint.Style.STROKE);paint.setColor(primary?Color.rgb(0,150,255):Color.rgb(0,180,160));paint.setStrokeWidth((primary?2.5f:1.8f)/scale);paint.setAlpha(255);
  RectF b=o.bounds();c.drawRect(b.left-8,b.top-8,b.right+8,b.bottom+8,paint);
  if(o.locked){paint.setStyle(Paint.Style.FILL);paint.setTextSize(24/scale+10);c.drawText("🔒",b.right-6,b.top-12,paint);}
  if(primary){paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);float hs=10/scale;
   float[][] hp={{b.left-8,b.top-8},{b.right+8,b.top-8},{b.left-8,b.bottom+8},{b.right+8,b.bottom+8},{b.centerX(),b.top-26}};
   for(float[] q:hp)c.drawCircle(q[0],q[1],hs,paint);
   paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.rgb(0,150,255));
   for(float[] q:hp)c.drawCircle(q[0],q[1],hs,paint);
   c.drawLine(b.centerX(),b.top-8,b.centerX(),b.top-26,paint);}
 }
 void drawSplit(Canvas c){
  int W=getWidth(),H=getHeight();float x0=W*splitFrac;
  paint.setStyle(Paint.Style.FILL);paint.setColor(Color.rgb(13,27,48));paint.setAlpha(255);c.drawRect(x0,0,W,H,paint);
  int pi=Math.max(0,Math.min(splitPage,lesson.pages.size()-1));if(pi==lesson.current)pi=(pi+1)%lesson.pages.size();
  Page rp=lesson.pages.get(pi);
  c.save();c.clipRect(x0+4,28,W-4,H-4);c.drawColor(rp.bgColor);
  float sc=Math.min((W-x0-16)/1100f,(H-40)/800f)*splitZoom;c.translate(x0+8,32);c.scale(sc,sc);
  if(rp.rotation!=0)c.rotate(rp.rotation,550,400);
  for(Obj o:rp.objs)drawObj(c,o);
  c.restore();
  paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);paint.setTextSize(26);paint.setTypeface(Typeface.DEFAULT_BOLD);
  c.drawText("Reference: page "+(pi+1)+(rp.bookmark?" ★":""),x0+12,24,paint);
  paint.setColor(Color.rgb(0,150,136));c.drawRect(x0-3,0,x0+3,H,paint);
 }
 void drawGuides(Canvas c,Page p){
  if(!guidesOn||StudioTools.boardHasLines(p.bg))return;
  float l=wx(0),t=wy(0),r=wx(exportW>0?exportW:getWidth()),b=wy(exportH>0?exportH:getHeight());
  boolean dark=pageIsDark(p);
  paint.setStyle(Paint.Style.STROKE);paint.setAlpha(255);
  // Baseline (stronger) + x-height midline (fainter) for each writing row.
  for(float y=(float)Math.floor(t/guideSpacing)*guideSpacing;y<b+guideSpacing;y+=guideSpacing){
   paint.setColor(dark?Color.rgb(70,110,140):Color.rgb(150,190,225));paint.setStrokeWidth(1.4f/scale);c.drawLine(l,y,r,y,paint);
   paint.setColor(dark?Color.rgb(45,70,95):Color.rgb(205,228,245));paint.setStrokeWidth(1f/scale);
   c.drawLine(l,y-guideSpacing*0.5f,r,y-guideSpacing*0.5f,paint);
  }
  // Left margin so lines start together instead of scattering.
  paint.setColor(Color.rgb(235,150,160));paint.setStrokeWidth(1.6f/scale);c.drawLine(marginX,t,marginX,b,paint);
 }
 void beginInk(float x,float y,float pressure,float tilt){
  inkX=x;inkY=y;inkP=pressure;inkT=tilt;inkActive=true;
  current.pts.add(new Pt(x,y,pressure,tilt));
 }
 void addInk(float rawX,float rawY,float rawP,float rawT,boolean force){
  if(current==null||current.pts.isEmpty())return;
  if(!inkActive){inkX=current.pts.get(current.pts.size()-1).x;inkY=current.pts.get(current.pts.size()-1).y;inkP=rawP;inkT=rawT;inkActive=true;}
  double[] s=StudioTools.stabilizedPoint(inkX,inkY,rawX,rawY,stabilization);
  float x=force?rawX:(float)s[0];
  float y=force?rawY:(float)s[1];
  inkX=x;inkY=y;
  inkP=(float)StudioTools.smoothedPressure(inkP,rawP,stabilization);
  inkT=(float)StudioTools.smoothedPressure(inkT,rawT,stabilization);
  Pt last=current.pts.get(current.pts.size()-1);
  double dist=Math.hypot(x-last.x,y-last.y);
  float minD=(stabilization==0?1.2f:2.4f)/scale;
  if(!force&&dist<minD)return;
  float maxStep=16f/scale;
  if(dist>maxStep){
   int steps=(int)Math.ceil(dist/maxStep);
   for(int i=1;i<steps;i++){float f=(float)i/steps;
    current.pts.add(new Pt(last.x+(x-last.x)*f,last.y+(y-last.y)*f,last.p+(inkP-last.p)*f,last.t+(inkT-last.t)*f));}
  }
  if(dist>=0.4f/scale||force)current.pts.add(new Pt(x,y,inkP,inkT));
 }
 void finishInk(Obj done){
  inkActive=false;
  if(done.type!=Obj.STROKE||done.pts.size()<2)return;
  // Remove near-collinear jitter points, keep real corners (exam symbols stay exact).
  done.pts=StudioTools.simplifyStroke(done.pts,stabilization>=3?0.8:0.35);
  if(baselineSnap&&done.pts.size()>=2)alignStroke(done,page().bg);
 }
 // Immediate alignment: as soon as the pen lifts, the whole stroke (shape
 // unchanged) sits on the nearest board line and, if it started near the
 // left margin, exactly on the margin. Works on every board type.
 void alignStroke(Obj done,String bg){
  if(done==null||done.type!=Obj.STROKE||done.pts.size()<2)return;
  float minX=1e9f,maxX=-1e9f,minY=1e9f,maxY=-1e9f;
  for(Pt q:done.pts){minX=Math.min(minX,q.x);maxX=Math.max(maxX,q.x);minY=Math.min(minY,q.y);maxY=Math.max(maxY,q.y);}
  double spacing=StudioTools.boardLineSpacing(bg,guideSpacing);
  // Tall diagrams keep their place; writing-sized strokes align immediately.
  float dy=(maxY-minY<=spacing*2.2)?(float)StudioTools.immediateAlignShift(maxY,spacing):0;
  float dx=Math.abs(minX-marginX)<=42?marginX-minX:0;
  if(dx!=0||dy!=0)for(Pt q:done.pts){q.x+=dx;q.y+=dy;}
 }
 int alignPageNow(){
  int moved=0;for(Obj o:page().objs){if(o.type!=Obj.STROKE||o.locked)continue;
   float beforeX=o.pts.isEmpty()?0:o.pts.get(0).x,beforeY=o.pts.isEmpty()?0:o.pts.get(0).y;
   alignStroke(o,page().bg);
   if(!o.pts.isEmpty()&&(o.pts.get(0).x!=beforeX||o.pts.get(0).y!=beforeY))moved++;}
  invalidate();return moved;
 }
 boolean pageIsDark(Page p){int c=p.bgColor;return (0.299*Color.red(c)+0.587*Color.green(c)+0.114*Color.blue(c))<110;}
 void drawBg(Canvas c,Page p){
  if(p.bg.equals("white")||p.bg.equals("unruled")||p.bg.equals("whiteboard")||p.bg.equals("dark")||p.bg.equals("black")||p.bg.equals("custom")||p.bg.equals("green"))return;
  float l=wx(0),t=wy(0),r=wx(exportW>0?exportW:getWidth()),b=wy(exportH>0?exportH:getHeight());paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1/scale);
  boolean dark=pageIsDark(p);paint.setColor(dark?Color.rgb(85,105,125):Color.rgb(180,205,230));paint.setAlpha(255);
  if(p.bg.equals("ruled")){float sp=56;for(float y=(float)Math.floor(t/sp)*sp;y<b+sp;y+=sp)c.drawLine(l,y,r,y,paint);
   paint.setColor(Color.rgb(235,150,160));paint.setStrokeWidth(1.8f/scale);c.drawLine(marginX,t,marginX,b,paint);return;}
  if(p.bg.equals("exam")){float sp=56;paint.setColor(Color.rgb(170,200,225));
   for(float y=(float)Math.floor(t/sp)*sp;y<b+sp;y+=sp)c.drawLine(l,y,r,y,paint);
   paint.setColor(Color.rgb(220,90,110));paint.setStrokeWidth(2.2f/scale);c.drawLine(marginX,t,marginX,b,paint);
   paint.setColor(Color.rgb(120,150,185));paint.setStrokeWidth(2.4f/scale);c.drawLine(l,84,r,84,paint);
   paint.setStyle(Paint.Style.FILL);paint.setTextSize(26);paint.setTypeface(Typeface.DEFAULT_BOLD);
   c.drawText("EXAM PAPER",marginX+18,58,paint);paint.setTextSize(21);paint.setTypeface(Typeface.DEFAULT);
   c.drawText("Name: ______________________    Subject: ______________________    Date: ____________",marginX+18,122,paint);return;}
  if(p.bg.equals("music")){paint.setColor(dark?Color.rgb(150,175,200):Color.rgb(90,110,140));paint.setStrokeWidth(1.5f/scale);
   for(float staff=(float)Math.floor(t/162)*162;staff<b+162;staff+=162)
    for(int i=0;i<5;i++){float y=staff+i*18;c.drawLine(l,y,r,y,paint);}
   paint.setColor(Color.rgb(235,150,160));paint.setStrokeWidth(1.8f/scale);c.drawLine(marginX,t,marginX,b,paint);return;}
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
  if(o.type==Obj.STROKE)drawStroke(c,o);
  else if(o.type==Obj.SHAPE)drawShape(c,o);
  else if(o.type==Obj.TEXT){paint.setStyle(Paint.Style.FILL);paint.setTextSize(o.textSize);paint.setTypeface(Typeface.DEFAULT);float y=o.y+o.textSize;for(String line:o.text.split("\n")){c.drawText(line,o.x,y,paint);y+=o.textSize*1.25f;}}
  else if(o.type==Obj.IMAGE)drawImage(c,o);
  else if(o.type==Obj.GRAPH)drawGraph(c,o);
  c.restore();
 }
 void drawStroke(Canvas c,Obj o){
  paint.setStyle(Paint.Style.STROKE);
  if(o.pts.size()==1){paint.setStyle(Paint.Style.FILL);c.drawCircle(o.pts.get(0).x,o.pts.get(0).y,pressureWidth(o.width,o.pts.get(0).p,o.pts.get(0).t)/2,paint);return;}
  if(smoothing==0||o.pts.size()<3){
   for(int i=1;i<o.pts.size();i++){Pt a=o.pts.get(i-1),b=o.pts.get(i);
    paint.setStrokeWidth(pressureWidth(o.width,(a.p+b.p)/2,(a.t+b.t)/2));c.drawLine(a.x,a.y,b.x,b.y,paint);}
   return;
  }
  // Quadratic midpoint smoothing: curve passes through midpoints, control points are raw samples.
  // Light smoothing keeps symbols accurate; strong applies an extra moving average first.
  ArrayList<Pt> pts=o.pts;
  if(smoothing>=2&&pts.size()>4){ArrayList<Pt> sm=new ArrayList<>();sm.add(pts.get(0));
   for(int i=1;i<pts.size()-1;i++){Pt a=pts.get(i-1),b=pts.get(i),d=pts.get(i+1);
    sm.add(new Pt((a.x+2*b.x+d.x)/4,(a.y+2*b.y+d.y)/4,(a.p+2*b.p+d.p)/4,(a.t+2*b.t+d.t)/4));}
   sm.add(pts.get(pts.size()-1));pts=sm;}
  for(int i=1;i<pts.size();i++){
   Pt prev=pts.get(i-1),cur=pts.get(i);
   float mx1=(prev.x+cur.x)/2,my1=(prev.y+cur.y)/2;
   paint.setStrokeWidth(pressureWidth(o.width,(prev.p+cur.p)/2,(prev.t+cur.t)/2));
   if(i==1){c.drawLine(prev.x,prev.y,mx1,my1,paint);}
   else{Pt pp=pts.get(i-2);float mx0=(pp.x+prev.x)/2,my0=(pp.y+prev.y)/2;
    Path path=new Path();path.moveTo(mx0,my0);path.quadTo(prev.x,prev.y,mx1,my1);c.drawPath(path,paint);}
   if(i==pts.size()-1)c.drawLine(mx1,my1,cur.x,cur.y,paint);
  }
 }
 void drawImage(Canvas c,Obj o){
  Bitmap bm=bmpCache.get(o.path);
  if(bm==null){try{BitmapFactory.Options op=new BitmapFactory.Options();
   op.inJustDecodeBounds=true;BitmapFactory.decodeFile(o.path,op);
   int sample=1;while(op.outWidth/sample>1600||op.outHeight/sample>1600)sample*=2;
   op.inJustDecodeBounds=false;op.inSampleSize=sample;bm=BitmapFactory.decodeFile(o.path,op);
   if(bm!=null){if(bmpCache.size()>24)bmpCache.clear();bmpCache.put(o.path,bm);}}catch(Exception e){}}
  RectF dst=new RectF(o.x,o.y,o.x+o.w,o.y+o.h);
  if(bm!=null){
   int bw=bm.getWidth(),bh=bm.getHeight();
   Rect src=new Rect((int)(bw*o.cropL),(int)(bh*o.cropT),(int)(bw*(1-o.cropR)),(int)(bh*(1-o.cropB)));
   if(src.width()<=0||src.height()<=0)src=new Rect(0,0,bw,bh);
   c.save();
   if(o.flipX||o.flipY)c.scale(o.flipX?-1:1,o.flipY?-1:1,dst.centerX(),dst.centerY());
   paint.setAlpha((int)(o.alpha*255));c.drawBitmap(bm,src,dst,paint);
   c.restore();
  }else{paint.setStyle(Paint.Style.STROKE);c.drawRect(dst,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(28);c.drawText("Image missing",o.x+10,o.y+40,paint);}
  if(o.border){paint.setStyle(Paint.Style.STROKE);paint.setColor(o.color);paint.setAlpha(255);paint.setStrokeWidth(4);c.drawRect(dst,paint);}
  if(o.caption!=null&&!o.caption.isEmpty()){paint.setStyle(Paint.Style.FILL);paint.setColor(o.color);paint.setAlpha(255);paint.setTextSize(30);paint.setTypeface(Typeface.DEFAULT);
   float tw=paint.measureText(o.caption);c.drawText(o.caption,o.x+Math.max(0,(o.w-tw)/2),o.y+o.h+38,paint);}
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
   case "diode":case "led":{c.drawLine(x,y+h/2,x+w*0.35f,y+h/2,paint);Path p=new Path();p.moveTo(x+w*0.35f,y+h*0.2f);p.lineTo(x+w*0.35f,y+h*0.8f);p.lineTo(x+w*0.65f,y+h/2);p.close();c.drawPath(p,paint);c.drawLine(x+w*0.65f,y+h*0.2f,x+w*0.65f,y+h*0.8f,paint);c.drawLine(x+w*0.65f,y+h/2,x+w,y+h/2,paint);if(o.shape.equals("led")){c.drawLine(x+w*0.45f,y+h*0.25f,x+w*0.6f,y+h*0.05f,paint);arrowHead(c,x+w*0.6f,y+h*0.05f,-Math.PI/4,o.width);c.drawLine(x+w*0.6f,y+h*0.3f,x+w*0.75f,y+h*0.1f,paint);arrowHead(c,x+w*0.75f,y+h*0.1f,-Math.PI/4,o.width);}label(c,o,o.shape.equals("led")?"LED":"diode");break;}
   case "motor":case "generator":c.drawCircle(x+w/2,y+h/2,Math.min(w,h)/2,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(Math.min(w,h)*0.5f);c.drawText(o.shape.equals("motor")?"M":"G",x+w/2-Math.min(w,h)*0.17f,y+h/2+Math.min(w,h)*0.18f,paint);break;
   case "transformer":{for(int i=0;i<4;i++){c.drawArc(new RectF(x+w*0.08f,y+h*(0.08f+i*0.22f),x+w*0.42f,y+h*(0.3f+i*0.22f)),-90,180,false,paint);c.drawArc(new RectF(x+w*0.58f,y+h*(0.08f+i*0.22f),x+w*0.92f,y+h*(0.3f+i*0.22f)),90,180,false,paint);}c.drawLine(x+w*0.47f,y,x+w*0.47f,y+h,paint);c.drawLine(x+w*0.53f,y,x+w*0.53f,y+h,paint);label(c,o,"transformer");break;}
   case "fuse":c.drawLine(x,y+h/2,x+w*0.25f,y+h/2,paint);c.drawRect(x+w*0.25f,y+h*0.32f,x+w*0.75f,y+h*0.68f,paint);c.drawLine(x+w*0.25f,y+h/2,x+w*0.75f,y+h/2,paint);c.drawLine(x+w*0.75f,y+h/2,x+w,y+h/2,paint);label(c,o,"fuse");break;
   case "varresistor":{float yy=y+h/2;c.drawRect(x+w*0.2f,yy-h*0.18f,x+w*0.8f,yy+h*0.18f,paint);c.drawLine(x,yy,x+w*0.2f,yy,paint);c.drawLine(x+w*0.8f,yy,x+w,yy,paint);c.drawLine(x+w*0.3f,yy+h*0.3f,x+w*0.7f,yy-h*0.3f,paint);arrowHead(c,x+w*0.7f,yy-h*0.3f,Math.atan2(-0.6*h,0.4*w),o.width);label(c,o,"variable resistor");break;}
   case "cell":c.drawLine(x,y+h/2,x+w*0.45f,y+h/2,paint);c.drawLine(x+w*0.55f,y+h/2,x+w,y+h/2,paint);c.drawLine(x+w*0.45f,y+h*0.15f,x+w*0.45f,y+h*0.85f,paint);paint.setStrokeWidth(o.width*2.4f);c.drawLine(x+w*0.55f,y+h*0.35f,x+w*0.55f,y+h*0.65f,paint);label(c,o,"cell");break;
   case "inclined":{Path p=new Path();p.moveTo(x,y+h);p.lineTo(x+w,y+h);p.lineTo(x+w,y);p.close();c.drawPath(p,paint);c.save();c.rotate(-(float)Math.toDegrees(Math.atan2(h,w)),x+w*0.55f,y+h*0.45f);c.drawRect(x+w*0.45f,y+h*0.28f,x+w*0.65f,y+h*0.45f,paint);c.restore();c.drawLine(x+w*0.55f,y+h*0.35f,x+w*0.55f,y+h*0.75f,paint);arrowHead(c,x+w*0.55f,y+h*0.75f,Math.PI/2,o.width);paint.setStyle(Paint.Style.FILL);paint.setTextSize(26);c.drawText("mg",x+w*0.58f,y+h*0.6f,paint);label(c,o,"inclined plane");break;}
   case "projectile":{c.drawLine(x,y+h,x+w,y+h,paint);Path p=new Path();for(int i=0;i<=40;i++){float t=i/40f;p.lineTo(x+w*t,y+h-4*h*0.85f*t*(1-t));}c.drawPath(p,paint);c.drawCircle(x+w*0.5f,y+h*0.15f,10,paint);c.drawLine(x,y+h,x+w*0.22f,y+h*0.62f,paint);arrowHead(c,x+w*0.22f,y+h*0.62f,Math.atan2(-0.38*h,0.22*w),o.width);paint.setStyle(Paint.Style.FILL);paint.setTextSize(26);c.drawText("u",x+w*0.1f,y+h*0.75f,paint);label(c,o,"projectile motion");break;}
   case "wave":{Path p=new Path();for(int i=0;i<=80;i++){float t=i/80f;float px=x+w*t,py=y+h/2-(float)(h*0.38*Math.sin(t*Math.PI*4));if(i==0)p.moveTo(px,py);else p.lineTo(px,py);}c.drawPath(p,paint);c.drawLine(x,y+h/2,x+w,y+h/2,paint);c.drawLine(x+w*0.25f,y+h*0.12f,x+w*0.75f,y+h*0.12f,paint);arrowHead(c,x+w*0.75f,y+h*0.12f,0,o.width);paint.setStyle(Paint.Style.FILL);paint.setTextSize(28);c.drawText("λ",x+w*0.47f,y+h*0.1f,paint);label(c,o,"transverse wave");break;}
   case "longwave":{for(int i=0;i<24;i++){float px=x+w*i/24;float gap=(float)(w*0.02*(1+Math.sin(i*Math.PI/6)));c.drawLine(px,y+h*0.25f,px,y+h*0.75f,paint);}paint.setStyle(Paint.Style.FILL);paint.setTextSize(26);c.drawText("C        R        C        R",x+w*0.05f,y+h*0.15f,paint);label(c,o,"longitudinal wave");break;}
   case "reflection":c.drawLine(x+w*0.15f,y+h*0.7f,x+w*0.85f,y+h*0.7f,paint);for(int i=0;i<8;i++)c.drawLine(x+w*(0.18f+i*0.09f),y+h*0.7f,x+w*(0.13f+i*0.09f),y+h*0.82f,paint);c.drawLine(x+w/2,y+h*0.7f,x+w/2,y+h*0.15f,paint);c.drawLine(x+w*0.2f,y+h*0.15f,x+w/2,y+h*0.7f,paint);arrowHead(c,x+w/2,y+h*0.7f,Math.atan2(0.55*h,0.3*w),o.width);c.drawLine(x+w/2,y+h*0.7f,x+w*0.8f,y+h*0.15f,paint);arrowHead(c,x+w*0.8f,y+h*0.15f,Math.atan2(-0.55*h,0.3*w),o.width);label(c,o,"reflection: i = r");break;
   case "refraction":c.drawRect(x,y+h*0.45f,x+w,y+h*0.95f,paint);c.drawLine(x+w/2,y,x+w/2,y+h,paint);c.drawLine(x+w*0.25f,y+h*0.05f,x+w/2,y+h*0.45f,paint);arrowHead(c,x+w/2,y+h*0.45f,Math.atan2(0.4*h,0.25*w),o.width);c.drawLine(x+w/2,y+h*0.45f,x+w*0.65f,y+h*0.95f,paint);arrowHead(c,x+w*0.65f,y+h*0.95f,Math.atan2(0.5*h,0.15*w),o.width);paint.setStyle(Paint.Style.FILL);paint.setTextSize(26);c.drawText("air",x+w*0.06f,y+h*0.2f,paint);c.drawText("glass",x+w*0.06f,y+h*0.7f,paint);label(c,o,"refraction");break;
   case "concavelens":c.drawLine(x+w/2,y,x+w/2,y+h,paint);c.drawLine(x+w/2-22,y,x+w/2,y+28,paint);c.drawLine(x+w/2+22,y,x+w/2,y+28,paint);c.drawLine(x+w/2-22,y+h,x+w/2,y+h-28,paint);c.drawLine(x+w/2+22,y+h,x+w/2,y+h-28,paint);label(c,o,"concave lens");break;
   case "mirror":c.drawLine(x+w/2,y,x+w/2,y+h,paint);for(int i=0;i<7;i++)c.drawLine(x+w/2,y+h*i/6,x+w/2+26,y+h*i/6+22,paint);label(c,o,"plane mirror");break;
   case "heating":{c.drawLine(x+w*0.12f,y+h*0.9f,x+w*0.95f,y+h*0.9f,paint);c.drawLine(x+w*0.12f,y+h*0.9f,x+w*0.12f,y+h*0.08f,paint);Path p=new Path();p.moveTo(x+w*0.14f,y+h*0.85f);p.lineTo(x+w*0.38f,y+h*0.5f);p.lineTo(x+w*0.58f,y+h*0.5f);p.lineTo(x+w*0.8f,y+h*0.18f);p.lineTo(x+w*0.93f,y+h*0.18f);c.drawPath(p,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(24);c.drawText("T",x+w*0.03f,y+h*0.15f,paint);c.drawText("time",x+w*0.8f,y+h*0.99f,paint);label(c,o,"heating curve");break;}
   case "energylevels":{for(int i=0;i<4;i++){float yy=y+h*(0.85f-i*0.22f);c.drawLine(x+w*0.2f,yy,x+w*0.8f,yy,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(24);c.drawText("n="+(i+1),x+w*0.83f,yy+8,paint);paint.setStyle(Paint.Style.STROKE);}c.drawLine(x+w*0.5f,y+h*0.63f,x+w*0.5f,y+h*0.19f,paint);arrowHead(c,x+w*0.5f,y+h*0.19f,-Math.PI/2,o.width);label(c,o,"energy levels");break;}
   case "burette":c.drawRect(x+w*0.42f,y,x+w*0.58f,y+h*0.7f,paint);for(int i=1;i<7;i++)c.drawLine(x+w*0.42f,y+h*i*0.1f,x+w*0.5f,y+h*i*0.1f,paint);c.drawLine(x+w*0.42f,y+h*0.7f,x+w*0.5f,y+h*0.92f,paint);c.drawLine(x+w*0.58f,y+h*0.7f,x+w*0.5f,y+h*0.92f,paint);c.drawCircle(x+w*0.5f,y+h*0.97f,6,paint);label(c,o,"burette");break;
   case "pipette":c.drawLine(x+w*0.46f,y,x+w*0.46f,y+h*0.3f,paint);c.drawLine(x+w*0.54f,y,x+w*0.54f,y+h*0.3f,paint);c.drawOval(new RectF(x+w*0.32f,y+h*0.3f,x+w*0.68f,y+h*0.62f),paint);c.drawLine(x+w*0.46f,y+h*0.62f,x+w*0.5f,y+h*0.95f,paint);c.drawLine(x+w*0.54f,y+h*0.62f,x+w*0.5f,y+h*0.95f,paint);label(c,o,"pipette");break;
   case "cylmeasure":c.drawRect(x+w*0.3f,y,x+w*0.7f,y+h*0.9f,paint);for(int i=1;i<8;i++)c.drawLine(x+w*0.3f,y+h*i*0.11f,x+w*(i%2==0?0.5f:0.42f),y+h*i*0.11f,paint);c.drawLine(x+w*0.2f,y+h*0.9f,x+w*0.8f,y+h*0.9f,paint);c.drawLine(x+w*0.3f,y+h*0.55f,x+w*0.7f,y+h*0.55f,paint);label(c,o,"measuring cylinder");break;
   case "volflask":c.drawLine(x+w*0.44f,y,x+w*0.44f,y+h*0.42f,paint);c.drawLine(x+w*0.56f,y,x+w*0.56f,y+h*0.42f,paint);c.drawOval(new RectF(x+w*0.14f,y+h*0.42f,x+w*0.86f,y+h*0.98f),paint);c.drawLine(x+w*0.44f,y+h*0.25f,x+w*0.56f,y+h*0.25f,paint);label(c,o,"volumetric flask");break;
   case "funnel":{Path p=new Path();p.moveTo(x+w*0.1f,y);p.lineTo(x+w*0.9f,y);p.lineTo(x+w*0.56f,y+h*0.55f);p.lineTo(x+w*0.56f,y+h*0.95f);p.lineTo(x+w*0.44f,y+h*0.95f);p.lineTo(x+w*0.44f,y+h*0.55f);p.close();c.drawPath(p,paint);label(c,o,"funnel");break;}
   case "sepfunnel":c.drawOval(new RectF(x+w*0.25f,y,x+w*0.75f,y+h*0.6f),paint);c.drawLine(x+w*0.42f,y,x+w*0.58f,y,paint);c.drawLine(x+w*0.5f,y+h*0.6f,x+w*0.5f,y+h*0.95f,paint);c.drawCircle(x+w*0.5f,y+h*0.72f,12,paint);c.drawLine(x+w*0.3f,y+h*0.38f,x+w*0.7f,y+h*0.38f,paint);label(c,o,"separating funnel");break;
   case "evapdish":c.drawArc(new RectF(x+w*0.1f,y+h*0.2f,x+w*0.9f,y+h*0.95f),0,180,false,paint);c.drawLine(x+w*0.1f,y+h*0.57f,x+w*0.9f,y+h*0.57f,paint);label(c,o,"evaporating dish");break;
   case "crucible":{Path p=new Path();p.moveTo(x+w*0.25f,y+h*0.25f);p.lineTo(x+w*0.35f,y+h*0.9f);p.lineTo(x+w*0.65f,y+h*0.9f);p.lineTo(x+w*0.75f,y+h*0.25f);c.drawPath(p,paint);c.drawLine(x+w*0.2f,y+h*0.18f,x+w*0.8f,y+h*0.18f,paint);label(c,o,"crucible + lid");break;}
   case "condenser":c.save();c.rotate(28,x+w/2,y+h/2);c.drawRect(x+w*0.08f,y+h*0.42f,x+w*0.92f,y+h*0.58f,paint);c.drawLine(x+w*0.08f,y+h*0.5f,x+w*0.92f,y+h*0.5f,paint);c.drawLine(x+w*0.2f,y+h*0.58f,x+w*0.2f,y+h*0.75f,paint);c.drawLine(x+w*0.8f,y+h*0.42f,x+w*0.8f,y+h*0.25f,paint);c.restore();label(c,o,"condenser");break;
   case "distillation":{Path p=new Path();p.moveTo(x+w*0.18f,y+h*0.35f);p.lineTo(x+w*0.18f,y+h*0.55f);p.lineTo(x+w*0.05f,y+h*0.95f);p.lineTo(x+w*0.38f,y+h*0.95f);p.lineTo(x+w*0.28f,y+h*0.55f);p.lineTo(x+w*0.28f,y+h*0.35f);c.drawPath(p,paint);c.drawLine(x+w*0.28f,y+h*0.42f,x+w*0.62f,y+h*0.62f,paint);c.drawRect(x+w*0.55f,y+h*0.5f,x+w*0.85f,y+h*0.68f,paint);Path q=new Path();q.moveTo(x+w*0.82f,y+h*0.72f);q.lineTo(x+w*0.82f,y+h*0.95f);q.lineTo(x+w*0.98f,y+h*0.95f);q.lineTo(x+w*0.98f,y+h*0.72f);c.drawPath(q,paint);label(c,o,"distillation");break;}
   case "filtration":{Path p=new Path();p.moveTo(x+w*0.2f,y);p.lineTo(x+w*0.8f,y);p.lineTo(x+w*0.55f,y+h*0.45f);p.lineTo(x+w*0.55f,y+h*0.7f);p.lineTo(x+w*0.45f,y+h*0.7f);p.lineTo(x+w*0.45f,y+h*0.45f);p.close();c.drawPath(p,paint);c.drawLine(x+w*0.3f,y+h*0.12f,x+w*0.7f,y+h*0.12f,paint);Path q=new Path();q.moveTo(x+w*0.3f,y+h*0.78f);q.lineTo(x+w*0.38f,y+h*0.98f);q.lineTo(x+w*0.62f,y+h*0.98f);q.lineTo(x+w*0.7f,y+h*0.78f);c.drawPath(q,paint);label(c,o,"filtration");break;}
   case "titrationsetup":c.drawRect(x+w*0.46f,y,x+w*0.56f,y+h*0.45f,paint);c.drawLine(x+w*0.46f,y+h*0.45f,x+w*0.51f,y+h*0.58f,paint);c.drawLine(x+w*0.56f,y+h*0.45f,x+w*0.51f,y+h*0.58f,paint);{Path p=new Path();p.moveTo(x+w*0.44f,y+h*0.66f);p.lineTo(x+w*0.44f,y+h*0.78f);p.lineTo(x+w*0.3f,y+h*0.98f);p.lineTo(x+w*0.72f,y+h*0.98f);p.lineTo(x+w*0.58f,y+h*0.78f);p.lineTo(x+w*0.58f,y+h*0.66f);c.drawPath(p,paint);}label(c,o,"titration");break;
   case "gascollect":c.drawRect(x+w*0.55f,y+h*0.15f,x+w*0.9f,y+h*0.85f,paint);c.drawLine(x+w*0.4f,y+h*0.9f,x+w*0.98f,y+h*0.9f,paint);c.drawLine(x+w*0.1f,y+h*0.6f,x+w*0.72f,y+h*0.6f,paint);c.drawLine(x+w*0.72f,y+h*0.6f,x+w*0.72f,y+h*0.3f,paint);c.drawCircle(x+w*0.66f,y+h*0.45f,7,paint);c.drawCircle(x+w*0.78f,y+h*0.35f,6,paint);label(c,o,"gas collection");break;
   case "electrolysis":c.drawRect(x+w*0.15f,y+h*0.35f,x+w*0.85f,y+h*0.95f,paint);c.drawRect(x+w*0.28f,y+h*0.2f,x+w*0.36f,y+h*0.8f,paint);c.drawRect(x+w*0.64f,y+h*0.2f,x+w*0.72f,y+h*0.8f,paint);c.drawLine(x+w*0.32f,y+h*0.2f,x+w*0.32f,y+h*0.08f,paint);c.drawLine(x+w*0.68f,y+h*0.2f,x+w*0.68f,y+h*0.08f,paint);c.drawLine(x+w*0.32f,y+h*0.08f,x+w*0.68f,y+h*0.08f,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(26);c.drawText("−",x+w*0.24f,y+h*0.16f,paint);c.drawText("+",x+w*0.72f,y+h*0.16f,paint);label(c,o,"electrolysis cell");break;
   case "chromatography":c.drawRect(x+w*0.35f,y,x+w*0.65f,y+h*0.95f,paint);c.drawLine(x+w*0.35f,y+h*0.8f,x+w*0.65f,y+h*0.8f,paint);c.drawCircle(x+w*0.5f,y+h*0.55f,9,paint);c.drawCircle(x+w*0.5f,y+h*0.32f,9,paint);c.drawLine(x+w*0.35f,y+h*0.15f,x+w*0.65f,y+h*0.15f,paint);label(c,o,"chromatography");break;
   case "histogram":case "barchart":{c.drawLine(x+w*0.12f,y+h*0.92f,x+w*0.95f,y+h*0.92f,paint);c.drawLine(x+w*0.12f,y+h*0.92f,x+w*0.12f,y+h*0.08f,paint);float[] hs={0.35f,0.62f,0.85f,0.5f,0.28f};for(int i=0;i<5;i++){float bx=x+w*(0.16f+i*0.16f);c.drawRect(bx,y+h*(0.92f-hs[i]*0.8f),bx+w*0.13f,y+h*0.92f,paint);}label(c,o,o.shape);break;}
   case "boxplot":c.drawLine(x+w*0.08f,y+h/2,x+w*0.92f,y+h/2,paint);c.drawRect(x+w*0.3f,y+h*0.28f,x+w*0.68f,y+h*0.72f,paint);c.drawLine(x+w*0.48f,y+h*0.28f,x+w*0.48f,y+h*0.72f,paint);c.drawLine(x+w*0.08f,y+h*0.38f,x+w*0.08f,y+h*0.62f,paint);c.drawLine(x+w*0.92f,y+h*0.38f,x+w*0.92f,y+h*0.62f,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(22);c.drawText("Q1  med  Q3",x+w*0.28f,y+h*0.9f,paint);label(c,o,"box plot");break;
   case "piechart":c.drawCircle(x+w/2,y+h/2,Math.min(w,h)*0.42f,paint);c.drawLine(x+w/2,y+h/2,x+w/2,y+h*0.08f,paint);c.drawLine(x+w/2,y+h/2,x+w*0.86f,y+h*0.68f,paint);c.drawLine(x+w/2,y+h/2,x+w*0.2f,y+h*0.78f,paint);label(c,o,"pie chart");break;
   case "probtree":c.drawCircle(x+w*0.1f,y+h/2,8,paint);c.drawLine(x+w*0.1f,y+h/2,x+w*0.42f,y+h*0.25f,paint);c.drawLine(x+w*0.1f,y+h/2,x+w*0.42f,y+h*0.75f,paint);c.drawLine(x+w*0.42f,y+h*0.25f,x+w*0.78f,y+h*0.12f,paint);c.drawLine(x+w*0.42f,y+h*0.25f,x+w*0.78f,y+h*0.38f,paint);c.drawLine(x+w*0.42f,y+h*0.75f,x+w*0.78f,y+h*0.62f,paint);c.drawLine(x+w*0.42f,y+h*0.75f,x+w*0.78f,y+h*0.88f,paint);paint.setStyle(Paint.Style.FILL);paint.setTextSize(24);c.drawText("H",x+w*0.82f,y+h*0.16f,paint);c.drawText("T",x+w*0.82f,y+h*0.42f,paint);c.drawText("H",x+w*0.82f,y+h*0.66f,paint);c.drawText("T",x+w*0.82f,y+h*0.92f,paint);label(c,o,"probability tree");break;
   case "bearing":c.drawLine(x+w*0.3f,y+h*0.9f,x+w*0.3f,y+h*0.1f,paint);arrowHead(c,x+w*0.3f,y+h*0.1f,-Math.PI/2,o.width);paint.setStyle(Paint.Style.FILL);paint.setTextSize(28);c.drawText("N",x+w*0.26f,y+h*0.08f,paint);paint.setStyle(Paint.Style.STROKE);c.drawLine(x+w*0.3f,y+h*0.9f,x+w*0.78f,y+h*0.35f,paint);arrowHead(c,x+w*0.78f,y+h*0.35f,Math.atan2(-0.55*h,0.48*w),o.width);c.drawArc(new RectF(x+w*0.3f-90,y+h*0.9f-90,x+w*0.3f+90,y+h*0.9f+90),-90,52,false,paint);label(c,o,"bearing (clockwise from N)");break;
   case "cumfreq":case "freqpoly":{c.drawLine(x+w*0.12f,y+h*0.92f,x+w*0.95f,y+h*0.92f,paint);c.drawLine(x+w*0.12f,y+h*0.92f,x+w*0.12f,y+h*0.08f,paint);Path p=new Path();float[][] pts2={{0.14f,0.9f},{0.32f,0.78f},{0.5f,0.52f},{0.68f,0.3f},{0.86f,0.16f}};for(int i=0;i<pts2.length;i++){float px=x+w*pts2[i][0],py=y+h*pts2[i][1];if(i==0)p.moveTo(px,py);else if(o.shape.equals("cumfreq"))p.quadTo(px-w*0.09f,py,px,py);else p.lineTo(px,py);}c.drawPath(p,paint);label(c,o,o.shape.equals("cumfreq")?"cumulative frequency":"frequency polygon");break;}
   case "transformation":c.drawRect(x+w*0.12f,y+h*0.55f,x+w*0.42f,y+h*0.9f,paint);c.drawRect(x+w*0.55f,y+h*0.12f,x+w*0.85f,y+h*0.47f,paint);c.drawLine(x+w*0.42f,y+h*0.55f,x+w*0.55f,y+h*0.47f,paint);arrowHead(c,x+w*0.55f,y+h*0.47f,Math.atan2(-0.08*h,0.13*w),o.width);paint.setStyle(Paint.Style.FILL);paint.setTextSize(26);c.drawText("A",x+w*0.24f,y+h*0.78f,paint);c.drawText("A′",x+w*0.67f,y+h*0.35f,paint);label(c,o,"translation");break;
   default:c.drawRect(x,y,x+w,y+h,paint);
  }
 }

 void arrowHead(Canvas c,float x,float y,double a,float w){float s=16+w*2;c.drawLine(x,y,x-(float)(s*Math.cos(a-0.45)),y-(float)(s*Math.sin(a-0.45)),paint);c.drawLine(x,y,x-(float)(s*Math.cos(a+0.45)),y-(float)(s*Math.sin(a+0.45)),paint);}
 void label(Canvas c,Obj o,String t){paint.setStyle(Paint.Style.FILL);paint.setTextSize(24);float tw=paint.measureText(t);c.drawText(t,o.x+(o.w-tw)/2,o.y+o.h+28,paint);paint.setStyle(Paint.Style.STROKE);}
 void drawGraph(Canvas c,Obj o){
  String[] exprs=o.text.split(";");
  double lo=-6,hi=6;
  if(o.extra!=null&&o.extra.contains(",")){try{String[] r=o.extra.split(",");lo=Double.parseDouble(r[0]);hi=Double.parseDouble(r[1]);}catch(Exception e){}}
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);paint.setColor(Color.GRAY);paint.setAlpha(255);c.drawRect(o.x,o.y,o.x+o.w,o.y+o.h,paint);
  float unitX=(float)(o.w/(hi-lo)),unitY=unitX;
  float cx=o.x+(float)(-lo*unitX),cy=o.y+o.h/2;
  paint.setColor(Color.LTGRAY);
  for(double gx=Math.ceil(lo);gx<=hi;gx+=1){float sx=o.x+(float)((gx-lo)*unitX);c.drawLine(sx,o.y,sx,o.y+o.h,paint);}
  for(float sy=cy;sy>=o.y;sy-=unitY)c.drawLine(o.x,sy,o.x+o.w,sy,paint);
  for(float sy=cy+unitY;sy<=o.y+o.h;sy+=unitY)c.drawLine(o.x,sy,o.x+o.w,sy,paint);
  paint.setColor(Color.BLACK);paint.setStrokeWidth(2.5f);
  if(cy>=o.y&&cy<=o.y+o.h)c.drawLine(o.x,cy,o.x+o.w,cy,paint);
  if(cx>=o.x&&cx<=o.x+o.w)c.drawLine(cx,o.y,cx,o.y+o.h,paint);
  for(int k=0;k<exprs.length;k++){
   String expr=exprs[k].trim();if(expr.isEmpty())continue;
   int col=exprs.length==1?o.color:GRAPH_COLORS[k%GRAPH_COLORS.length];
   paint.setColor(col);paint.setStrokeWidth(4);paint.setStyle(Paint.Style.STROKE);
   float px=Float.NaN,py=Float.NaN;
   for(float sx=o.x;sx<=o.x+o.w;sx+=3){double xv=lo+(sx-o.x)/unitX;double yv=Expr.eval(expr,xv);float sy=cy-(float)(yv*unitY);
    if(Double.isNaN(yv)||Double.isInfinite(yv)||sy<o.y-200||sy>o.y+o.h+200){px=Float.NaN;continue;}
    sy=Math.max(o.y,Math.min(o.y+o.h,sy));if(!Float.isNaN(px))c.drawLine(px,py,sx,sy,paint);px=sx;py=sy;}
   // roots marked
   paint.setStyle(Paint.Style.FILL);
   for(double root:Analysis.roots(expr,lo,hi)){float sx=o.x+(float)((root-lo)*unitX);if(sx>=o.x&&sx<=o.x+o.w&&cy>=o.y&&cy<=o.y+o.h)c.drawCircle(sx,cy,6,paint);}
   paint.setTextSize(28);c.drawText("y = "+expr,o.x+14,o.y+38+k*34,paint);
  }
  paint.setStyle(Paint.Style.FILL);paint.setTextSize(22);paint.setColor(Color.DKGRAY);
  for(double gx=Math.ceil(lo);gx<=hi;gx+=1){if(gx==0)continue;float sx=o.x+(float)((gx-lo)*unitX);c.drawText(Expr.fmt(gx),sx-7,Math.min(o.y+o.h-6,cy+26),paint);}
  paint.setTextSize(28);c.drawText("x",o.x+o.w-26,cy-10,paint);c.drawText("y",cx+10,o.y+30,paint);
 }
 public boolean onHoverEvent(MotionEvent e){
  if(e.getToolType(0)==MotionEvent.TOOL_TYPE_STYLUS||e.getToolType(0)==MotionEvent.TOOL_TYPE_ERASER){
   float ht=0;try{ht=e.getAxisValue(MotionEvent.AXIS_TILT);}catch(Exception ex){}
   recordInput(e,e.getToolType(0),e.getPressure(0),ht,true);
   if(e.getActionMasked()==MotionEvent.ACTION_HOVER_EXIT){hoverX=-1;}
   else{hoverX=e.getX()*calibX+calibOffX;hoverY=e.getY()*calibY+calibOffY;
    lastInput="hover stylus tilt="+String.format(Locale.US,"%.3f",ht)+" x="+Math.round(e.getX())+" y="+Math.round(e.getY())+" pressure="+String.format(Locale.US,"%.3f",e.getPressure(0));}
   invalidate();return true;
  }
  return super.onHoverEvent(e);
 }
 void runButtonAction(String action){
  switch(action){
   case "toggle-eraser":tool=tool.equals("eraser")?"pen":"eraser";shortcutNote="Stylus button: "+tool;break;
   case "undo":undo();shortcutNote="Stylus button: undo";break;
   case "redo":redo();shortcutNote="Stylus button: redo";break;
   case "laser":tool="laser";shortcutNote="Stylus button: laser";break;
   case "select":tool="select";shortcutNote="Stylus button: select";break;
   case "pen":tool="pen";shortcutNote="Stylus button: pen";break;
   case "next-page":if(lesson.current<lesson.pages.size()-1){lesson.current++;invalidate();fire();}shortcutNote="Stylus button: next page";break;
   case "prev-page":if(lesson.current>0){lesson.current--;invalidate();fire();}shortcutNote="Stylus button: previous page";break;
   case "fit":fit();shortcutNote="Stylus button: fit page";break;
   default:return;
  }
  if(listener!=null)listener.status(shortcutNote);
 }
 public boolean onTouchEvent(MotionEvent e){
  int action=e.getActionMasked();
  int toolType=e.getToolType(0);float pressure=e.getPressure(0);
  float tilt=0,orientation=0;try{tilt=e.getAxisValue(MotionEvent.AXIS_TILT);orientation=e.getAxisValue(MotionEvent.AXIS_ORIENTATION);}catch(Exception ex){}
  recordInput(e,toolType,pressure,tilt,false);
  if(toolType==MotionEvent.TOOL_TYPE_STYLUS||toolType==MotionEvent.TOOL_TYPE_ERASER){try{requestUnbufferedDispatch(e);}catch(Exception ex){}}
  InputDevice dev=e.getDevice();
  lastInput="tool="+(toolType==MotionEvent.TOOL_TYPE_STYLUS?"stylus":toolType==MotionEvent.TOOL_TYPE_ERASER?"eraser":toolType==MotionEvent.TOOL_TYPE_FINGER?"finger":"other")+" pressure="+String.format(Locale.US,"%.3f",pressure)+" tilt="+String.format(Locale.US,"%.3f",tilt)+" orientation="+String.format(Locale.US,"%.2f",orientation)+" buttons="+e.getButtonState()+" source="+e.getSource()+" device="+(dev==null?"?":dev.getName());
  if(listener!=null&&action==MotionEvent.ACTION_DOWN)listener.status(lastInput);
  int buttons=e.getButtonState();
  if(buttons!=lastButtons){
   if((buttons&MotionEvent.BUTTON_STYLUS_PRIMARY)!=0&&(lastButtons&MotionEvent.BUTTON_STYLUS_PRIMARY)==0)runButtonAction(btn1Action);
   if((buttons&MotionEvent.BUTTON_STYLUS_SECONDARY)!=0&&(lastButtons&MotionEvent.BUTTON_STYLUS_SECONDARY)==0)runButtonAction(btn2Action);
   lastButtons=buttons;
  }
  boolean stylus=toolType==MotionEvent.TOOL_TYPE_STYLUS||toolType==MotionEvent.TOOL_TYPE_ERASER;
  if(action==MotionEvent.ACTION_DOWN&&!writingActive){writingActive=true;if(listener!=null)listener.writing(true);}
  if((action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)&&writingActive){writingActive=false;if(listener!=null)listener.writing(false);}
  if(stylus){lastStylusAt=System.currentTimeMillis();if(action==MotionEvent.ACTION_DOWN)stylusDown=true;if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)stylusDown=false;}
  // Palm rejection: while stylus is down (or just lifted), ignore finger drawing.
  if(!stylus&&toolType==MotionEvent.TOOL_TYPE_FINGER){
   float touchSize=0,major=0;try{touchSize=e.getSize(0);major=e.getTouchMajor(0);}catch(Exception ex){}
   boolean largeContact=touchSize>0.22f||major>90;
   if(palmGuard&&action==MotionEvent.ACTION_DOWN&&e.getPointerCount()<2&&StudioTools.palmGuardReject(true,largeContact,stylusSeen,e.getX(),e.getY(),getWidth(),getHeight(),palmGuardPx)){fingerRejected++;return true;}
   if(stylusOnly&&e.getPointerCount()<2){fingerRejected++;return true;}
   if(palmReject&&e.getPointerCount()<2&&(stylusDown||hoverSeen&&System.currentTimeMillis()-lastStylusAt<2500||System.currentTimeMillis()-lastStylusAt<1200||largeContact&&stylusSeen)){fingerRejected++;return true;}
  }
  float sx=e.getX(),sy=e.getY();
  if(split&&sx>getWidth()*splitFrac&&e.getPointerCount()<2)return true;
  if(stylus){sx=sx*calibX+calibOffX;sy=sy*calibY+calibOffY;}
  // v3.9 continuous board: one finger scrolls up/down through long working;
  // the pen/stylus still writes. Page mode keeps finger writing.
  if(continuousScroll&&!stylus&&e.getPointerCount()<2){
   if(action==MotionEvent.ACTION_DOWN){navigating=true;lastX=sx;lastY=sy;}
   else if(action==MotionEvent.ACTION_MOVE&&navigating){offY=StudioTools.fingerScrollOffsetY(offY,sy-lastY);lastX=sx;lastY=sy;invalidate();}
   else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)navigating=false;
   return true;
  }
  if(e.getPointerCount()>=2||tool.equals("pan")){
   if(stylusDown&&e.getPointerCount()>=2)return true; // palm + stylus: keep writing
   if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){navigating=true;lastX=e.getX(0);lastY=e.getY(0);if(e.getPointerCount()>=2)lastDist=dist(e);}
   else if(action==MotionEvent.ACTION_MOVE){if(e.getPointerCount()>=2){float d=dist(e);if(lastDist>0){float ns=Math.max(0.15f,Math.min(8,scale*d/lastDist));float mx=(e.getX(0)+e.getX(1))/2,my=(e.getY(0)+e.getY(1))/2;offX=mx-(mx-offX)*ns/scale;offY=my-(my-offY)*ns/scale;scale=ns;}lastDist=d;}
    else{offX+=sx-lastX;offY+=sy-lastY;}lastX=e.getX(0);lastY=e.getY(0);invalidate();}
   else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)navigating=false;
   return true;
  }
  float x=wx(sx),y=wy(sy);
  if(action==MotionEvent.ACTION_DOWN){
   // OpenBoard-style: the Deco pen always writes (or erases with eraser end);
   // Select/Hand are finger tools, so pen never opens a selection box.
   gestureTool=StudioTools.effectiveGestureTool(stylus,toolType==MotionEvent.TOOL_TYPE_ERASER,tool);
  }
  String gt=gestureTool==null?tool:gestureTool;
  boolean erasing=gt.equals("eraser")||toolType==MotionEvent.TOOL_TYPE_ERASER;
  if(action==MotionEvent.ACTION_DOWN){
   startWX=x;startWY=y;lastX=sx;lastY=sy;dragMode=0;
   if(gt.equals("lasso")){lasso=new ArrayList<>();lasso.add(new Pt(x,y,pressure,tilt));}
   else if(gt.equals("select")){
    dragMode=handleAt(x,y);
    if(dragMode==0){
     Obj picked=pick(x,y);
     if(picked!=null&&picked.group!=0){selection.clear();for(Obj o:page().objs)if(o.group==picked.group)selection.add(o);selected=picked;}
     else if(picked!=null&&selection.contains(picked)){selected=picked;}
     else{selection.clear();selected=picked;if(picked!=null)selection.add(picked);}
    }
    if(selected!=null&&!selected.locked)pushUndo();
    invalidate();
   }
   else if(erasing){selected=null;selection.clear();pushUndo();eraseAt(x,y);}
   else if(gt.equals("laser")){selected=null;selection.clear();laser.clear();laser.add(new Pt(x,y,pressure,tilt));laserAt=System.currentTimeMillis();invalidate();}
   else if(isShapeTool(gt)){selected=null;selection.clear();pushUndo();current=new Obj(Obj.SHAPE);current.shape=gt;current.color=color;current.width=strokeWidth;current.alpha=alpha;current.x=x;current.y=y;current.w=1;current.h=1;}
   else{selected=null;selection.clear();pushUndo();current=new Obj(Obj.STROKE);current.color=color;current.width=strokeWidth;current.alpha=alpha;beginInk(x,y,pressure,tilt);}
  }else if(action==MotionEvent.ACTION_MOVE){
   if(gt.equals("lasso")&&lasso!=null){lasso.add(new Pt(x,y,pressure,tilt));invalidate();}
   else if(gt.equals("select")&&selected!=null&&!selected.locked){
    if(dragMode==1)resizeSelection(x,y);
    else if(dragMode==2){RectF b=selected.bounds();selected.rot=(float)Math.toDegrees(Math.atan2(y-b.centerY(),x-b.centerX()))+90;}
    else{float dx=x-startWX,dy=y-startWY;for(Obj o:selection)if(!o.locked)o.move(dx,dy);startWX=x;startWY=y;}
    invalidate();
   }
   else if(erasing)eraseAt(x,y);
   else if(gt.equals("laser")){laser.add(new Pt(x,y,pressure,tilt));laserAt=System.currentTimeMillis();invalidate();}
   else if(current!=null&&current.type==Obj.SHAPE){current.w=x-current.x;current.h=y-current.y;invalidate();}
   else if(current!=null){for(int i=0;i<e.getHistorySize();i++){historicalSamples++;
     float hsx=e.getHistoricalX(i),hsy=e.getHistoricalY(i);if(stylus){hsx=hsx*calibX+calibOffX;hsy=hsy*calibY+calibOffY;}
     float hx=wx(hsx),hy=wy(hsy),ht=tilt;try{ht=e.getHistoricalAxisValue(MotionEvent.AXIS_TILT,i);}catch(Exception ex){}
     addInk(hx,hy,e.getHistoricalPressure(i),ht,false);}
   addInk(x,y,pressure,tilt,false);
   if(continuousScroll)offY=StudioTools.autoScrollOffsetY(offY,getHeight(),sy);
   invalidate();}
  }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
   if(gt.equals("lasso")&&lasso!=null){
    selection.clear();selected=null;
    for(Obj o:page().objs){RectF b=o.bounds();if(pointInPolygon(b.centerX(),b.centerY(),lasso)){selection.add(o);selected=o;}}
    if(listener!=null)listener.status(selection.size()+" object(s) selected by lasso");
    lasso=null;invalidate();
   }
   if(current!=null){
    if(current.type==Obj.STROKE)addInk(x,y,pressure,tilt,true);
    Obj done=current;current=null;finishInk(done);
    if(done.type==Obj.SHAPE){if(done.w<0){done.x+=done.w;done.w=-done.w;}if(done.h<0){done.y+=done.h;done.h=-done.h;}if(done.w<8&&done.h<8){done.w=260;done.h=180;}}
    page().objs.add(done);selected=null;selection.clear();fire();
    if(recognizeShapes&&gt.equals("pen")&&done.type==Obj.STROKE&&listener!=null){
     String shape=Analysis.recognize(done.pts);
     if(shape!=null)listener.shapeSuggested(done,shape);
    }
   }
   if(gt.equals("select")&&selected!=null)fire();
   gestureTool=null;
   if(erasing)fire();
   invalidate();
  }
  return true;
 }
 int handleAt(float x,float y){
  if(selected==null)return 0;RectF b=selected.bounds();float tol=28/scale+14;
  if(Math.hypot(x-(b.right+8),y-(b.bottom+8))<tol)return 1;
  if(Math.hypot(x-b.centerX(),y-(b.top-26))<tol)return 2;
  return 0;
 }
 void resizeSelection(float x,float y){
  RectF b=selected.bounds();float newW=Math.max(30,x-b.left),newH=Math.max(20,y-b.top);
  float fx=newW/Math.max(1,b.width()),fy=newH/Math.max(1,b.height());
  for(Obj o:selection){if(o.locked)continue;
   if(o.type==Obj.STROKE){for(Pt p:o.pts){p.x=b.left+(p.x-b.left)*fx;p.y=b.top+(p.y-b.top)*fy;}}
   else{o.x=b.left+(o.x-b.left)*fx;o.y=b.top+(o.y-b.top)*fy;o.w*=fx;o.h*=fy;o.textSize*=Math.max(0.3f,Math.min(3,fy));}
  }
  startWX=x;startWY=y;
 }
 boolean pointInPolygon(float x,float y,List<Pt> poly){
  boolean inside=false;
  for(int i=0,j=poly.size()-1;i<poly.size();j=i++){
   Pt a=poly.get(i),bb=poly.get(j);
   if(((a.y>y)!=(bb.y>y))&&(x<(bb.x-a.x)*(y-a.y)/(bb.y-a.y)+a.x))inside=!inside;
  }
  return inside;
 }
 float lastDist=0;float dist(MotionEvent e){float dx=e.getX(0)-e.getX(1),dy=e.getY(0)-e.getY(1);return (float)Math.hypot(dx,dy);}
 boolean isShapeTool(String t){return Arrays.asList("line","arrow","darrow","rect","circle","triangle","axes","numberline","benzene","venn","lens","battery","resistor","diamond","parallelogram","pentagon","hexagon","star","righttriangle","cube","cylinder","cone","sphere","angle","spring","pulley","thermometer","beaker","flask","testtube","atom","magnet","bulb","switch","ammeter","voltmeter","capacitor","ground","parabola","ruler","protractor",
  "diode","led","motor","generator","transformer","fuse","varresistor","cell","inclined","projectile","wave","longwave","reflection","refraction","concavelens","mirror","heating","energylevels","burette","pipette","cylmeasure","volflask","funnel","sepfunnel","evapdish","crucible","condenser","distillation","filtration","titrationsetup","gascollect","electrolysis","chromatography","histogram","boxplot","piechart","barchart","probtree","bearing","cumfreq","freqpoly","transformation","parallelogram2").contains(t);}
 Obj pick(float x,float y){for(int i=page().objs.size()-1;i>=0;i--){Obj o=page().objs.get(i);RectF b=o.bounds();b.inset(-24,-24);if(b.contains(x,y))return o;}return null;}
 void eraseAt(float x,float y){
  boolean ch=false;float r=eraserSize/scale;
  ArrayList<Obj> add=new ArrayList<>();
  Iterator<Obj> it=page().objs.iterator();
  while(it.hasNext()){Obj o=it.next();if(o.locked)continue;
   if(o.type==Obj.STROKE){
    if(eraserMode.equals("pixel")){
     // remove touched points, splitting the stroke into surviving runs
     ArrayList<Pt> run=new ArrayList<>();boolean touched=false;
     for(Pt p:o.pts){
      if(Math.hypot(p.x-x,p.y-y)<=r+o.width/2){touched=true;
       if(run.size()>=2){Obj s=o.copy();s.pts=new ArrayList<>(run);add.add(s);}run.clear();}
      else run.add(p);
     }
     if(touched){it.remove();ch=true;if(selected==o)selected=null;selection.remove(o);
      if(run.size()>=2){Obj s=o.copy();s.pts=new ArrayList<>(run);add.add(s);}}
    }else{
     boolean hit=false;
     for(int i=1;i<o.pts.size()&&!hit;i++)if(segDist(x,y,o.pts.get(i-1),o.pts.get(i))<=r)hit=true;
     if(o.pts.size()==1&&Math.hypot(o.pts.get(0).x-x,o.pts.get(0).y-y)<=r)hit=true;
     if(hit){it.remove();ch=true;if(selected==o)selected=null;selection.remove(o);}
    }
   }else if(eraserMode.equals("stroke")){
    RectF b=o.bounds();b.inset(-Math.min(18,r),-Math.min(18,r));
    if(b.contains(x,y)){it.remove();ch=true;if(selected==o)selected=null;selection.remove(o);}
   }
  }
  page().objs.addAll(add);
  if(ch)invalidate();
 }
 double segDist(float x,float y,Pt a,Pt b){
  double dx=b.x-a.x,dy=b.y-a.y;double len2=dx*dx+dy*dy;
  double t=len2==0?0:Math.max(0,Math.min(1,((x-a.x)*dx+(y-a.y)*dy)/len2));
  return Math.hypot(x-(a.x+t*dx),y-(a.y+t*dy));
 }
 // ----- multi-selection operations (called from MainActivity menus) -----
 RectF selectionBounds(){RectF u=null;for(Obj o:selection){RectF b=o.bounds();if(u==null)u=new RectF(b);else u.union(b);}return u;}
 void alignSelection(String mode){
  if(selection.size()<2)return;pushUndo();RectF u=selectionBounds();
  for(Obj o:selection){if(o.locked)continue;RectF b=o.bounds();float dx=0,dy=0;
   switch(mode){
    case "left":dx=u.left-b.left;break;case "right":dx=u.right-b.right;break;case "centre":dx=u.centerX()-b.centerX();break;
    case "top":dy=u.top-b.top;break;case "bottom":dy=u.bottom-b.bottom;break;case "middle":dy=u.centerY()-b.centerY();break;
   }
   o.move(dx,dy);}
  invalidate();fire();
 }
 void distributeSelection(boolean horizontal){
  if(selection.size()<3)return;pushUndo();
  ArrayList<Obj> list=new ArrayList<>(selection);
  list.sort((a,b)->Float.compare(horizontal?a.bounds().centerX():a.bounds().centerY(),horizontal?b.bounds().centerX():b.bounds().centerY()));
  RectF first=list.get(0).bounds(),last=list.get(list.size()-1).bounds();
  float start=horizontal?first.centerX():first.centerY(),end=horizontal?last.centerX():last.centerY();
  for(int i=1;i<list.size()-1;i++){Obj o=list.get(i);if(o.locked)continue;RectF b=o.bounds();
   float target=start+(end-start)*i/(list.size()-1);
   if(horizontal)o.move(target-b.centerX(),0);else o.move(0,target-b.centerY());}
  invalidate();fire();
 }
 int nextGroupId(){int m=0;for(Page p:lesson.pages)for(Obj o:p.objs)m=Math.max(m,o.group);return m+1;}
 void groupSelection(){if(selection.size()<2)return;pushUndo();int g=nextGroupId();for(Obj o:selection)o.group=g;invalidate();fire();}
 void ungroupSelection(){if(selection.isEmpty())return;pushUndo();for(Obj o:selection)o.group=0;invalidate();fire();}
 void duplicateSelection(){if(selection.isEmpty())return;pushUndo();LinkedHashSet<Obj> copies=new LinkedHashSet<>();
  for(Obj o:selection){Obj c=o.copy();c.move(36,36);page().objs.add(c);copies.add(c);selected=c;}
  selection.clear();selection.addAll(copies);invalidate();fire();}
 void deleteSelection(){if(selection.isEmpty())return;pushUndo();page().objs.removeAll(selection);selection.clear();selected=null;invalidate();fire();}
 void lockSelection(boolean lock){if(selection.isEmpty())return;pushUndo();for(Obj o:selection)o.locked=lock;invalidate();fire();}
 void layerSelection(boolean forward){if(selection.isEmpty())return;pushUndo();
  ArrayList<Obj> objs=page().objs;
  if(forward){for(int i=objs.size()-2;i>=0;i--){if(selection.contains(objs.get(i))&&!selection.contains(objs.get(i+1)))Collections.swap(objs,i,i+1);}}
  else{for(int i=1;i<objs.size();i++){if(selection.contains(objs.get(i))&&!selection.contains(objs.get(i-1)))Collections.swap(objs,i,i-1);}}
  invalidate();fire();}
 Bitmap renderPage(int pi,int W,int H){
  Bitmap bm=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(bm);int old=lesson.current;float os=scale,ox=offX,oy=offY;
  lesson.current=pi;scale=Math.min(W/1100f,H/800f);offX=20;offY=20;
  Page p=page();c.drawColor(p.bgColor);c.save();c.translate(offX,offY);c.scale(scale,scale);
  if(p.rotation!=0)c.rotate(p.rotation,550,400);
  exportW=W;exportH=H;drawBg(c,p);exportW=0;exportH=0;
  for(Obj o:p.objs)drawObj(c,o);c.restore();
  lesson.current=old;scale=os;offX=ox;offY=oy;return bm;
 }
}
