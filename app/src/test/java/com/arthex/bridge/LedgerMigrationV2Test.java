package com.arthex.bridge;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class LedgerMigrationV2Test {
 @Test public void preservesPriorRowsAndDoesNotInventQuoteEvidence() throws Exception {
  Context context=RuntimeEnvironment.getApplication();context.deleteDatabase("paper_positions.db");
  try{
   SQLiteDatabase old=context.openOrCreateDatabase("paper_positions.db",Context.MODE_PRIVATE,null);
   old.execSQL("CREATE TABLE positions(id TEXT PRIMARY KEY, day TEXT NOT NULL, instrument TEXT NOT NULL, name TEXT NOT NULL, entry_ms INTEGER NOT NULL, deadline_ms INTEGER NOT NULL, entry_ask REAL NOT NULL, lot INTEGER NOT NULL, stop REAL NOT NULL, target REAL NOT NULL, exit_ms INTEGER, exit_bid REAL, costs REAL, pnl REAL, exit_reason TEXT)");
   old.execSQL("INSERT INTO positions VALUES('old','2026-12-24','NSE_FO|A','test',1,2,100,50,65,120,3,120,200,800,'TARGET')");
   old.setVersion(1);old.close();
   try(PaperLedger ledger=new PaperLedger(context)){
    assertEquals(800,ledger.summary().getDouble("cumulative_realized_pnl"),.001);
    try(android.database.Cursor c=ledger.getReadableDatabase().rawQuery("SELECT entry_quote_ms,exit_quote_ms FROM positions WHERE id='old'",null)){
     assertTrue(c.moveToFirst());assertTrue(c.isNull(0));assertTrue(c.isNull(1));
    }
   }
  }finally{context.deleteDatabase("paper_positions.db");}
 }
}
