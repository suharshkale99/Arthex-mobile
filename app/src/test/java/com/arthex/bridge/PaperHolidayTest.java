package com.arthex.bridge;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import java.time.*;
public class PaperHolidayTest {
 @Test public void checksNfoOnly()throws Exception{
 LocalDate d=LocalDate.of(2026,12,14);
 JSONArray data=new JSONArray().put(new JSONObject().put("date",d.toString()).put("closed_exchanges",new JSONArray().put("MCX")));
 assertFalse(EvidenceGate.brokerHolidayClosed(data,d));
 data.put(new JSONObject().put("date",d.toString()).put("closed_exchanges",new JSONArray().put("NFO")));
 assertTrue(EvidenceGate.brokerHolidayClosed(data,d));
 assertFalse(EvidenceGate.brokerHolidayClosed(data,d.plusDays(1)));
 }
}
