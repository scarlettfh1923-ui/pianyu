package com.pianyu.notes;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;

final class KeyVault {
    private static final String ALIAS="pianyu-api-key-v1"; private final android.content.SharedPreferences prefs;
    KeyVault(Context c){prefs=c.getSharedPreferences("settings",Context.MODE_PRIVATE);}
    private static synchronized javax.crypto.SecretKey key() throws Exception {KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(!ks.containsAlias(ALIAS)){KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());gen.generateKey();}return (javax.crypto.SecretKey)ks.getKey(ALIAS,null);}
    void set(String s) throws Exception {if(s.trim().isEmpty()){prefs.edit().remove("secret").remove("iv").putString("credential_version",java.util.UUID.randomUUID().toString()).apply();return;}Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());String enc=Base64.encodeToString(c.doFinal(s.trim().getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);prefs.edit().putString("secret",enc).putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).putString("credential_version",java.util.UUID.randomUUID().toString()).apply();}
    String get() throws Exception {java.util.Map<String,?> snapshot=prefs.getAll();String secret=(String)snapshot.get("secret");if(secret==null||secret.isEmpty())return "";Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode((String)snapshot.get("iv"),Base64.NO_WRAP)));return new String(c.doFinal(Base64.decode(secret,Base64.NO_WRAP)),StandardCharsets.UTF_8);}
    String credentialVersion(){return prefs.getString("credential_version","");}
    boolean configured(){return prefs.contains("secret");}
    String model(){return prefs.getString("model","deepseek-flash");}void model(String s){prefs.edit().putString("model",s).apply();}
    boolean autoAsr(){return prefs.getBoolean("auto_asr_consent_v21",false);}String asrConsentVersion(){return prefs.getString("asr_consent_version","");}void autoAsr(boolean b){if(autoAsr()!=b)prefs.edit().putBoolean("auto_asr_consent_v21",b).putString("asr_consent_version",java.util.UUID.randomUUID().toString()).apply();}
    boolean auto(){return prefs.getBoolean("auto",true);}String polishConsentVersion(){return prefs.getString("polish_consent_version","");}void auto(boolean b){if(auto()!=b)prefs.edit().putBoolean("auto",b).putString("polish_consent_version",java.util.UUID.randomUUID().toString()).apply();}
}
