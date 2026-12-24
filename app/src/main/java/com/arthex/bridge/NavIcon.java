package com.arthex.bridge;
import android.content.Context;
import android.graphics.*;
import android.view.View;
/** Resolution-independent navigation symbols, without external icon dependencies. */
final class NavIcon extends View {
 final int kind;final boolean selected;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 NavIcon(Context c,int kind,boolean selected){super(c);this.kind=kind;this.selected=selected;setSelected(selected);}
 void path(Canvas c,float... pts){Path p=new Path();p.moveTo(pts[0],pts[1]);for(int i=2;i<pts.length;i+=2)p.lineTo(pts[i],pts[i+1]);c.drawPath(p,paint);}
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);float d=getResources().getDisplayMetrics().density;float size=24*d;
  if(isSelected()){paint.setStyle(Paint.Style.FILL);paint.setColor(MainActivity.SOFT);c.drawRoundRect((getWidth()-40*d)/2,5*d,(getWidth()+40*d)/2,getHeight()-7*d,12*d,12*d,paint);}
  c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/24,size/24);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.8f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setColor((isSelected()||kind==5)?MainActivity.GOLD:MainActivity.MUTED);
  switch(kind){
   case 0: path(c,3,11,12,3,21,11);path(c,5,10,5,21,10,21,10,15,14,15,14,21,19,21,19,10);break;
   case 1: path(c,3,4,3,20,21,20);path(c,6,15,10,10,14,13,21,6);path(c,17,6,21,6,21,10);break;
   case 2: c.drawRoundRect(3,6,21,20,3,3,paint);path(c,8,6,8,3,16,3,16,6);path(c,3,12,21,12);c.drawRect(10,10,14,14,paint);break;
   case 3: c.drawCircle(12,12,9,paint);path(c,9,9,15,15);path(c,15,9,9,15);break;
   case 4: c.drawRoundRect(4,3,20,21,2,2,paint);c.drawRect(7,6,11,11,paint);path(c,14,7,17,7);path(c,14,10,17,10);path(c,7,14,17,14);path(c,7,17,17,17);break;
   default: {
    // Connected eight-tooth cog silhouette, not radial sun rays.
    Path gear=new Path();for(int i=0;i<8;i++){double center=-Math.PI/2+i*Math.PI/4;double[] angles={-.392699,-.23,-.16,.16,.23,.392699};float[] radii={7.6f,7.6f,10.4f,10.4f,7.6f,7.6f};for(int j=0;j<angles.length;j++){float x=12+(float)Math.cos(center+angles[j])*radii[j],y=12+(float)Math.sin(center+angles[j])*radii[j];if(i==0&&j==0)gear.moveTo(x,y);else gear.lineTo(x,y);}}gear.close();c.drawPath(gear,paint);c.drawCircle(12,12,3.2f,paint);break;
   }
  }
  c.restore();
 }
}

