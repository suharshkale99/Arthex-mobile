package com.arthex.bridge;
import java.util.*;
public class ContextMathTest {
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 public static void main(String[] args){
  check(ContextMath.flag("Company profit rises 20%")==1,"positive");
  check(ContextMath.flag("Company profit falls 20%")==-1,"negative");
  check(ContextMath.flag("Profit may rise")==0,"uncertain");
  check(ContextMath.flag("Company denies fraud")==0,"denial");
  check(ContextMath.flag("Profit rises but revenue falls")==0,"conflict");
  check(ContextMath.sentiment(1,1).equals("MIXED"),"mixed");
  check(ContextMath.median(Arrays.asList(3.0,1.0,2.0))==2,"median");
  check(Double.isNaN(ContextMath.median(Arrays.asList(1.0,2.0))),"small sample");
  check(Routes.path("company_profile",Collections.singletonMap("instrument_key","NSE_EQ|INE002A01018")).equals("/v2/fundamentals/INE002A01018/profile"),"profile route");
  System.out.println("ContextMath tests passed");
 }
}
