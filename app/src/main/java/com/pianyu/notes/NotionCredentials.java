package com.pianyu.notes;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;

/** Notion token encrypted at rest with an Android Keystore key distinct from DeepSeek, plus sync mapping preferences. */
final class NotionCredentials {
    private static final String ALIAS="pianyu-notion-key-v1";
    static final int TITLE_HEADING_OR_DATE=0;
    static final int TITLE_DATE_ONLY=1;
    static final int TITLE_FIRST_LINE=2;
    static final String[] TITLE_MODE_NAMES={"有 # 标题用标题，无标题用时间","始终使用日期时间","截取正文首行"};
    static final String[] TITLE_MODE_SHORT={"标题优先","日期时间","正文首行"};

    static final int CONTENT_BOTH=0;
    static final int CONTENT_PROP_ONLY=1;
    static final int CONTENT_BODY_ONLY=2;
    static final String[] CONTENT_MODE_NAMES={
        "「内容」属性 + 页面正文（推荐）",
        "仅写入「内容」属性（图文/录音补写正文）",
        "仅写入页面正文（不写「内容」属性）"
    };
    static final String[] CONTENT_MODE_SHORT={"属性 + 正文","仅「内容」属性","仅页面正文"};

    static final int AUDIO_ALWAYS=0;
    static final int AUDIO_WIFI_ONLY=1;
    static final int AUDIO_NEVER=2;
    static final String[] AUDIO_MODE_NAMES={"总是同步原始录音","仅 Wi-Fi 同步录音","仅同步文字（不上传录音）"};
    static final String[] AUDIO_MODE_SHORT={"总是同步","仅 Wi-Fi","仅文字"};

    private final SharedPreferences prefs;
    NotionCredentials(Context c){prefs=c.getSharedPreferences("notion_sync",Context.MODE_PRIVATE);}
    private static synchronized javax.crypto.SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(ALIAS)){
            KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());g.generateKey();
        }return (javax.crypto.SecretKey)ks.getKey(ALIAS,null);
    }
    String revision(){return prefs.getString("sync_revision","");}
    private SharedPreferences.Editor change(){
        return prefs.edit().putString("sync_revision",UUID.randomUUID().toString());
    }
    private SharedPreferences.Editor newConnection(){
        return change().putBoolean("auto_sync",false).putInt("opt_audio_mode",AUDIO_NEVER)
                .putBoolean("opt_archive_trash",false).putBoolean("opt_include_origin",false);
    }
    void token(String value) throws Exception {
        if(value.trim().isEmpty()){newConnection().remove("token").remove("iv").apply();return;}
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
        newConnection().putString("token",Base64.encodeToString(c.doFinal(value.trim().getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP))
            .putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).apply();
    }
    String token() throws Exception {
        String encrypted=prefs.getString("token","");if(encrypted.isEmpty())return "";
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(prefs.getString("iv",""),Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(encrypted,Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
    boolean configured(){return prefs.contains("token")&&!prefs.getString("parent","").isEmpty();}
    String parent(){return prefs.getString("parent","");}
    void parent(String id){if(!id.trim().equals(parent()))newConnection().putString("parent",id.trim()).apply();}
    String parentTitle(){return prefs.getString("parent_title","");}
    void parentTitle(String title){prefs.edit().putString("parent_title",title==null?"":title.trim()).apply();}
    boolean autoSync(){return prefs.getBoolean("auto_sync",false);}
    void autoSync(boolean enabled){change().putBoolean("auto_sync",enabled).apply();}

    // Mapping & sync preference options
    int titleMode(){int m=prefs.getInt("opt_title_mode",TITLE_HEADING_OR_DATE);return (m<0||m>=TITLE_MODE_NAMES.length)?TITLE_HEADING_OR_DATE:m;}
    void titleMode(int mode){change().putInt("opt_title_mode",Math.max(0,Math.min(TITLE_MODE_NAMES.length-1,mode))).apply();}
    String titleModeLabel(){return TITLE_MODE_NAMES[titleMode()];}
    String titleModeShortLabel(){return TITLE_MODE_SHORT[titleMode()];}

    int contentMode(){int m=prefs.getInt("opt_content_mode",CONTENT_BOTH);return (m<0||m>=CONTENT_MODE_NAMES.length)?CONTENT_BOTH:m;}
    void contentMode(int mode){change().putInt("opt_content_mode",Math.max(0,Math.min(CONTENT_MODE_NAMES.length-1,mode))).apply();}
    String contentModeLabel(){return CONTENT_MODE_NAMES[contentMode()];}
    String contentModeShortLabel(){return CONTENT_MODE_SHORT[contentMode()];}

    boolean dedupTitleFromBody(){return prefs.getBoolean("opt_dedup_title",true);}
    void dedupTitleFromBody(boolean enabled){change().putBoolean("opt_dedup_title",enabled).apply();}

    boolean includeOriginToggle(){return prefs.getBoolean("opt_include_origin",false);}
    void includeOriginToggle(boolean enabled){change().putBoolean("opt_include_origin",enabled).apply();}

    int audioSyncMode(){int m=prefs.getInt("opt_audio_mode",AUDIO_NEVER);return (m<0||m>=AUDIO_MODE_NAMES.length)?AUDIO_NEVER:m;}
    void audioSyncMode(int mode){change().putInt("opt_audio_mode",Math.max(0,Math.min(AUDIO_MODE_NAMES.length-1,mode))).apply();}
    String audioSyncLabel(){return AUDIO_MODE_NAMES[audioSyncMode()];}
    String audioSyncShortLabel(){return AUDIO_MODE_SHORT[audioSyncMode()];}

    boolean autoSyncWifiOnly(){return prefs.getBoolean("opt_wifi_only",false);}
    void autoSyncWifiOnly(boolean enabled){change().putBoolean("opt_wifi_only",enabled).apply();}

    boolean archiveOnTrash(){return prefs.getBoolean("opt_archive_trash",false);}
    void archiveOnTrash(boolean enabled){change().putBoolean("opt_archive_trash",enabled).apply();}

    Set<Long> excludedBookIds(){
        Set<Long> out=new LinkedHashSet<>();
        String raw=prefs.getString("opt_excluded_books","");
        if(raw==null||raw.isEmpty())return out;
        for(String part:raw.split(",")){
            String s=part.trim();
            if(s.isEmpty())continue;
            try{long id=Long.parseLong(s);if(id>0)out.add(id);}catch(NumberFormatException ignored){}
        }
        return out;
    }
    void excludedBookIds(Set<Long> ids){
        StringBuilder sb=new StringBuilder();
        if(ids!=null){
            for(Long id:ids){
                if(id==null||id<=0)continue;
                if(sb.length()>0)sb.append(',');
                sb.append(id);
            }
        }
        change().putString("opt_excluded_books",sb.toString()).apply();
    }
    void selectBooks(Set<Long> selected){
        Set<String> ids=new LinkedHashSet<>();
        for(Long id:selected)ids.add(Long.toString(id));
        change().putStringSet("selected_books",ids).remove("opt_excluded_books").apply();
    }
    boolean isBookSynced(long bookId){
        if(!prefs.contains("selected_books"))return !excludedBookIds().contains(bookId);
        return prefs.getStringSet("selected_books",Collections.emptySet()).contains(Long.toString(bookId));
    }

    /** Signature salt reflecting active mapping options so option changes trigger updates cleanly. */
    String mappingConfigKey(){
        return "m4:"+titleMode()+":"+contentMode()+":"+(dedupTitleFromBody()?1:0)+":"+(includeOriginToggle()?1:0)+":"+audioSyncMode();
    }

    /** Clear cached note signatures while preserving remote page/database IDs so next sync updates in place. */
    int resetAllSignatures(){
        SharedPreferences.Editor ed=prefs.edit();
        int count=0;
        for(String key:prefs.getAll().keySet()){
            if(key.endsWith("_signature")){ed.remove(key);count++;}
        }
        ed.commit();
        return count;
    }

    long lastSyncAt(){return prefs.getLong("last_sync_at",0L);}
    boolean lastSyncOk(){return prefs.getBoolean("last_sync_ok",false);}
    int lastSyncCount(){return prefs.getInt("last_sync_count",0);}
    String lastSyncError(){return prefs.getString("last_sync_error","");}
    String lastSyncLog(){return prefs.getString("last_sync_log","");}
    void recordSuccess(int count){recordSuccess(count,"");}
    void recordSuccess(int count,String log){
        prefs.edit().putLong("last_sync_at",System.currentTimeMillis())
            .putBoolean("last_sync_ok",true)
            .putInt("last_sync_count",count)
            .putString("last_sync_log",log==null?"":log)
            .remove("last_sync_error").apply();
    }
    void recordFailure(String error){recordFailure(error,error);}
    void recordFailure(String error,String log){
        prefs.edit().putLong("last_sync_at",System.currentTimeMillis())
            .putBoolean("last_sync_ok",false)
            .putString("last_sync_error",error==null?"未知错误":error)
            .putString("last_sync_log",log==null?"":log).apply();
    }
    void clearConnection() throws Exception {
        token("");
        prefs.edit().remove("parent").remove("parent_title")
            .remove("last_sync_at").remove("last_sync_ok")
            .remove("last_sync_count").remove("last_sync_error")
            .remove("last_sync_log").apply();
    }
    SharedPreferences prefs(){return prefs;}
}
