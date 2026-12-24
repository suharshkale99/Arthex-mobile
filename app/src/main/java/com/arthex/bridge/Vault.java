package com.arthex.bridge;
import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
final class Vault {
    private final Context ctx; private static final String ALIAS="arthex_bridge_v1";
    Vault(Context c){ctx=c.getApplicationContext();}
    private SecretKey key()throws Exception{KeyStore k=KeyStore.getInstance("AndroidKeyStore"); k.load(null); if(!k.containsAlias(ALIAS)){KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());g.generateKey();}return (SecretKey)k.getKey(ALIAS,null);}
    synchronized void put(String n,String value)throws Exception{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key()); c.updateAAD(n.getBytes(java.nio.charset.StandardCharsets.UTF_8)); String s=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)),Base64.NO_WRAP); if(!ctx.getSharedPreferences("vault",0).edit().putString(n,s).commit())throw new IllegalStateException("Storage failed");}
    synchronized String get(String n)throws Exception{String s=ctx.getSharedPreferences("vault",0).getString(n,null);if(s==null)return null;String[] p=s.split(":",2);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)));c.updateAAD(n.getBytes(java.nio.charset.StandardCharsets.UTF_8));return new String(c.doFinal(Base64.decode(p[1],Base64.NO_WRAP)),java.nio.charset.StandardCharsets.UTF_8);}
    synchronized String bridgeKey()throws Exception{String s=get("bridge");if(s==null){byte[] b=new byte[32];new SecureRandom().nextBytes(b);s=Base64.encodeToString(b,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);put("bridge",s);}return s;}
    Context context(){return ctx;}
    synchronized void clear(){ctx.getSharedPreferences("vault",0).edit().clear().commit();}
}

