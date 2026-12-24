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
 @Test public void validationWarningsNeverAppearAsEvidencePass()throws Exception{
  ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).create();
  try{MainActivity app=c.get();JSONObject r=new JSONObject().put("validation","PASS").put("technical_score",90).put("validation_reasons",new JSONArray().put("Stale quote"));assertEquals("Watch / reject",app.stockState(r));r.put("validation_reasons",new JSONArray());assertEquals("Evidence pass",app.stockState(r));}finally{c.destroy();}
 }
}
