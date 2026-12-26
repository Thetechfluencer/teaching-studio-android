package android.graphics;
// JVM test stub (not shipped in APK)
public class RectF{
 public float left,top,right,bottom;
 public RectF(){}
 public RectF(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
 public RectF(RectF o){left=o.left;top=o.top;right=o.right;bottom=o.bottom;}
 public float width(){return right-left;}
 public float height(){return bottom-top;}
 public float centerX(){return (left+right)/2;}
 public float centerY(){return (top+bottom)/2;}
 public void inset(float dx,float dy){left+=dx;top+=dy;right-=dx;bottom-=dy;}
 public boolean contains(float x,float y){return x>=left&&x<=right&&y>=top&&y<=bottom;}
 public void union(RectF o){left=Math.min(left,o.left);top=Math.min(top,o.top);right=Math.max(right,o.right);bottom=Math.max(bottom,o.bottom);}
}
