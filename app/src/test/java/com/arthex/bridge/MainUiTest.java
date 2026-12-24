package com.arthex.bridge;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class MainUiTest {
 private boolean hasText(View v,String text){
  if(v instanceof TextView&&text.contentEquals(((TextView)v).getText()))return true;
  if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)if(hasText(group.getChildAt(i),text))return true;}
  return false;
 }
 @Test public void fourTabsSettingsAndTradeDecisionsRemainAccessible(){
  ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create();
  MainActivity app=controller.get();
  try{
   assertEquals(4,app.nav.getChildCount());assertEquals("Overview",app.page);
   assertEquals("Settings",app.settingsIcon.getContentDescription().toString());
   app.nav.getChildAt(1).performClick();assertEquals("Scanner",app.page);assertTrue(hasText(app.body,"Trade decisions"));
   app.openDecisions();assertEquals("Rejected",app.page);app.onBackPressed();assertEquals("Scanner",app.page);
   app.settingsIcon.performClick();assertEquals("Settings",app.page);assertEquals(View.GONE,app.nav.getVisibility());assertTrue(hasText(app.body,"AI research sync"));assertTrue(hasText(app.body,"Software update"));assertFalse(hasText(app.body,"Historical replay"));
   app.advancedOpen=true;app.render();assertTrue(hasText(app.body,"Historical replay"));
   app.onBackPressed();assertEquals("Scanner",app.page);
   app.nav.getChildAt(2).performClick();assertEquals("Paper",app.page);assertTrue(hasText(app.body,"Trade decisions"));
   app.nav.getChildAt(3).performClick();assertEquals("News",app.page);
  }finally{controller.destroy();}
 }
 @Test public void midnightGoldThemeAndSemanticColors(){
  ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).create();
  try {
   MainActivity app=c.get();
   android.util.TypedValue value=new android.util.TypedValue();
   assertTrue(app.getTheme().resolveAttribute(android.R.attr.colorAccent,value,true));
   assertEquals(MainActivity.GOLD,value.data);
   assertEquals(MainActivity.BG,app.getWindow().getStatusBarColor());
   assertEquals(MainActivity.INK,MainActivity.pnlColor(0));
   assertEquals(MainActivity.TEAL,MainActivity.pnlColor(1));
   assertEquals(MainActivity.RED,MainActivity.pnlColor(-1));
   assertEquals(13,MainActivity.compactSize(14));assertEquals(11,MainActivity.compactSize(10));
   assertTrue(contrast(MainActivity.GOLD,MainActivity.BG)>=4.5);
   assertTrue(contrast(MainActivity.MUTED,MainActivity.PANEL)>=4.5);
  }finally{c.destroy();}
 }
 private static double luminance(int color){
  double[] weights={.2126,.7152,.0722};double y=0;
  for(int i=0;i<3;i++){double v=((color>>(16-i*8))&255)/255.0;y+=weights[i]*(v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4));}return y;
 }
 private static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
 @Test public void validationWarningsNeverAppearAsEvidencePass()throws Exception{
  ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).create();
  try{MainActivity app=c.get();JSONObject r=new JSONObject().put("validation","PASS").put("technical_score",90).put("validation_reasons",new JSONArray().put("Stale quote"));assertEquals("Watch / reject",app.stockState(r));r.put("validation_reasons",new JSONArray());assertEquals("Evidence pass",app.stockState(r));}finally{c.destroy();}
 }
}
