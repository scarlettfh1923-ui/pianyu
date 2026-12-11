package com.pianyu.notes;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** WeRead official Agent Skill API Key (wrk-...) encrypted at rest via Android Keystore, plus sync preferences. */
final class WeReadCredentials {
    private static final String ALIAS="pianyu-weread-key-v1";
    private final SharedPreferences prefs;

    WeReadCredentials(Context c){
        prefs=c.getSharedPreferences("weread_sync",Context.MODE_PRIVATE);
    }

    private static synchronized SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(ALIAS)){
            KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            g.generateKey();
        }
        return (SecretKey)ks.getKey(ALIAS,null);
    }

    void apiKey(String value) throws Exception {
        String clean=value==null?"":value.trim();
        if(clean.isEmpty()){prefs.edit().remove("api_key").remove("iv").apply();return;}
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
        prefs.edit()
            .putString("api_key",Base64.encodeToString(c.doFinal(clean.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP))
            .putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP))
            .apply();
    }

    String apiKey() throws Exception {
        String enc=prefs.getString("api_key","");if(enc.isEmpty())return "";
        byte[] iv=Base64.decode(prefs.getString("iv",""),Base64.NO_WRAP);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,iv));
        return new String(c.doFinal(Base64.decode(enc,Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }

    boolean configured(){return !prefs.getString("api_key","").isEmpty();}
    static final int MODE_ALL=0, MODE_HIGHLIGHTS_ONLY=1, MODE_THOUGHTS_ONLY=2, MODE_HIGHLIGHTED_THOUGHTS=3;
    static final String[] MODE_LABELS={"全部（想法 + 划线）","仅同步划线","仅同步想法","仅同步划过线的想法"};
    int syncMode(){
        if(prefs.contains("sync_mode"))return Math.max(0,Math.min(3,prefs.getInt("sync_mode",MODE_ALL)));
        return prefs.getBoolean("thoughts_only",false)?MODE_THOUGHTS_ONLY:MODE_ALL;
    }
    void syncMode(int mode){prefs.edit().putInt("sync_mode",Math.max(0,Math.min(3,mode))).apply();}
    String syncModeLabel(){return MODE_LABELS[syncMode()];}
    boolean includeInReview(){return prefs.getBoolean("include_in_review",false);}
    void includeInReview(boolean v){prefs.edit().putBoolean("include_in_review",v).apply();}
    long targetBookId(){return prefs.getLong("target_book_id",0);}
    void targetBookId(long id){prefs.edit().putLong("target_book_id",id).apply();}
    long lastSyncTime(){return prefs.getLong("last_sync_time",0);}
    void lastSyncTime(long ts){prefs.edit().putLong("last_sync_time",ts).apply();}
    int syncedTotal(){return prefs.getStringSet("note_ids",java.util.Collections.emptySet()).size();}
    void clearKey(){prefs.edit().remove("api_key").remove("iv").apply();}
}
