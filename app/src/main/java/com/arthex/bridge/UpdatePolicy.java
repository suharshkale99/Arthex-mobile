package com.arthex.bridge;
import java.util.regex.*;
final class UpdatePolicy {
 static int code(String name){Matcher m=Pattern.compile("^arthex-([1-9][0-9]{0,8})\\.apk$").matcher(name);return m.matches()?Integer.parseInt(m.group(1)):-1;}
 static boolean newer(String name,long installed){return code(name)>installed;}
 static boolean digest(String d){return d!=null&&d.matches("sha256:[a-fA-F0-9]{64}");}
 static boolean redirectHost(String h){return "release-assets.githubusercontent.com".equals(h)||"objects.githubusercontent.com".equals(h)||"github-releases.githubusercontent.com".equals(h);}
}
