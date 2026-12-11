package com.arthex.bridge;
public class UpdatePolicyTest{
 public static void main(String[] args){
  if(!UpdatePolicy.newer("arthex-4.apk",3)||UpdatePolicy.newer("arthex-3.apk",3)||UpdatePolicy.newer("arthex-2.apk",3)||UpdatePolicy.newer("evil.apk",3)||UpdatePolicy.newer("arthex-999999999999.apk",3))throw new AssertionError("version policy");
  if(!UpdatePolicy.digest("sha256:"+"a".repeat(64))||UpdatePolicy.digest("sha256:bad"))throw new AssertionError("digest policy");
  if(!UpdatePolicy.redirectHost("release-assets.githubusercontent.com")||UpdatePolicy.redirectHost("release-assets.githubusercontent.com.evil.example"))throw new AssertionError("host policy");
  System.out.println("Update policy tests passed");
 }
}