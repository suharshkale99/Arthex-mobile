package com.arthex.bridge;
import android.content.Context;
import android.content.SharedPreferences;
import java.time.*;
/** Persists user intent, not a claim that Android is actually running the service. */
final class PaperSessionStore {
 private final SharedPreferences prefs;
 PaperSessionStore(Context context){prefs=context.getApplicationContext().getSharedPreferences("paper_session_v1",Context.MODE_PRIVATE);}
 void arm(LocalDate day){prefs.edit().putString("armed_day",day.toString()).commit();}
 void disarm(){prefs.edit().remove("armed_day").commit();}
 boolean shouldResume(ZonedDateTime now){
  return now.toLocalDate().toString().equals(prefs.getString("armed_day",""))&&PaperService.closedReason(now).isEmpty();
 }
 void record(String state,long time){prefs.edit().putString("last_state",state).putLong("last_state_ms",time).apply();}
 String lastState(){return prefs.getString("last_state","");}
 long lastStateTime(){return prefs.getLong("last_state_ms",0);}
}
