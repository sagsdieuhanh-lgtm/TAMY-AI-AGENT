package vn.tamy.agent;
import android.content.Context;
import android.graphics.*;
import android.view.View;
final class Orb extends View {
 private final Paint p=new Paint(3);
 private String state="Sẵn sàng";
 private float level;
 Orb(Context c){super(c);setContentDescription("Tamy — bắt đầu hội thoại");setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
 void state(String s){state=s;invalidate();}
 void level(float v){level=Math.min(1,Math.max(0,v));invalidate();}
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);
  float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y)*.58f;
  float t=android.os.SystemClock.uptimeMillis()/1000f;
  float wave=(float)Math.sin(t*2.2f),pulse=r*(.04f*wave+.13f*level);
  p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(x,y,r*1.65f,new int[]{0x554abff9,0x222b77e8,0x000d1629},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,r*1.65f,p);
  p.setShader(null);p.setStyle(Paint.Style.STROKE);
  for(int i=0;i<3;i++){p.setStrokeWidth(1.5f);p.setColor((55-i*10)<<24|0x75d9ff);c.drawCircle(x,y,r*(1.15f+i*.16f)+pulse,p);}
  p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(x-r*.42f,y-r*.58f,r*1.8f,new int[]{0xffe0fbff,0xff76e5ec,0xff247dcc,0xff48378d,0xff152a5a},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,r+pulse,p);
  p.setShader(null);p.setColor(0xdfffffff);p.setStrokeWidth(3);p.setStrokeCap(Paint.Cap.ROUND);
  for(int i=-3;i<=3;i++){float h=r*(.16f+.28f*(float)Math.abs(Math.sin(t*2+i*.9)))*(1+level);c.drawLine(x+i*r*.16f,y-h,x+i*r*.16f,y+h,p);}
  if(isShown())postInvalidateDelayed(45);
 }
}
