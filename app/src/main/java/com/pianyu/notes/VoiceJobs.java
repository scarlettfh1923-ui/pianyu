package com.pianyu.notes;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** One process-wide serial audio queue. Persistent status is not a durable job scheduler. */
final class VoiceJobs {
    interface Listener { void changed(long id, boolean added); }
    private static VoiceJobs instance;
    static synchronized VoiceJobs get(Context c){if(instance==null)instance=new VoiceJobs(c.getApplicationContext());return instance;}
    final Store store;
    private final Context context;
    private final KeyVault vault;
    private final SharedPreferences states;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService queue=Executors.newSingleThreadExecutor();
    private final Set<Long> active=new HashSet<>(), manualPolish=new HashSet<>();
    private Listener listener;
    private VoiceJobs(Context c){context=c;store=new Store(c);vault=new KeyVault(c);states=c.getSharedPreferences("voice_jobs",0);}
    void listen(Listener l){listener=l;}
    void unlisten(Listener l){if(listener==l)listener=null;}
    synchronized boolean working(){return !active.isEmpty()||!manualPolish.isEmpty();}
    synchronized boolean active(long id){return active.contains(id)||manualPolish.contains(id);}
    synchronized boolean beginManualPolish(long id){if(active(id))return false;return manualPolish.add(id);}
    synchronized void endManualPolish(long id){manualPolish.remove(id);}
    synchronized boolean retryPolish(long id){String phase=states.getString(Long.toString(id),"");return VoiceRules.POLISHING.equals(phase)||VoiceRules.POLISH_FAILED.equals(phase);}
    synchronized String state(long id){return VoiceRules.visibleState(states.getString(Long.toString(id),""),active.contains(id));}
    private void notifyChange(long id,boolean added){main.post(()->{if(listener!=null)listener.changed(id,added);});}
    void added(long id){notifyChange(id,true);}
    private synchronized void phase(long id,String phase){if(phase.isEmpty())states.edit().remove(Long.toString(id)).apply();else states.edit().putString(Long.toString(id),phase).apply();notifyChange(id,false);}
    synchronized boolean enqueue(long id, boolean automatic, boolean polish){
        if(active(id)||!vault.configured()||automatic&&!vault.autoAsr())return false;
        String credential=vault.credentialVersion(),asrConsent=vault.asrConsentVersion(),polishConsent=vault.polishConsentVersion();active.add(id);phase(id,VoiceRules.QUEUED);queue.execute(()->process(id,automatic,polish,credential,asrConsent,polishConsent));return true;
    }
    private boolean autoAuthorized(String credential,String asrConsent){return vault.autoAsr()&&credential.equals(vault.credentialVersion())&&asrConsent.equals(vault.asrConsentVersion());}
    private void process(long id,boolean automatic,boolean polish,String credential,String asrConsent,String polishConsent){String failure=VoiceRules.FAILED;String terminal="";try{
        if(!credential.equals(vault.credentialVersion())||automatic&&!autoAuthorized(credential,asrConsent))return;
        Store.Note note=store.get(id);if(note==null||note.audio.isEmpty()||store.isTrashed(id))return;
        DeepSeek api=new DeepSeek(vault.get(),vault.model());if(!credential.equals(vault.credentialVersion())||automatic&&!autoAuthorized(credential,asrConsent))return;String result=note.transcript;
        if(result.isEmpty()){
            phase(id,VoiceRules.TRANSCRIBING);StringBuilder out=new StringBuilder();
            LongAudio.split(new File(new File(context.getFilesDir(),"audio"),note.audio),context.getCacheDir(),(part,index,total)->{
                if(!credential.equals(vault.credentialVersion())||automatic&&!autoAuthorized(credential,asrConsent)||store.isTrashed(id))throw new IOException("任务已停止");
                String key="asr-v1-"+MemoryPlan.key("asr","audio","v1",Base64.getEncoder().encodeToString(Files.readAllBytes(part.toPath())));
                String piece=store.memory(key);if(piece==null){piece=api.asr(part);if(!credential.equals(vault.credentialVersion())||automatic&&!autoAuthorized(credential,asrConsent)||store.isTrashed(id))throw new IOException("任务已停止");store.memory(key,piece);}
                if(StabilityRules.meaningful(piece)){if(out.length()>0)out.append('\n');out.append(piece);}
            });result=PlainNoteTypography.display(out.toString());if(!StabilityRules.meaningful(result))throw new IOException("没有识别到文字");if(!credential.equals(vault.credentialVersion())||automatic&&!autoAuthorized(credential,asrConsent)||store.isTrashed(id))return;if(!store.setTranscriptIfCurrent(id,note.body,result))return;
        }
        if(polish&&(!automatic||autoAuthorized(credential,asrConsent)&&vault.auto()&&polishConsent.equals(vault.polishConsentVersion()))&&!store.isTrashed(id)){
            Store.Note snapshot=store.get(id);String normalizedTx=PlainNoteTypography.display(result);
            if(snapshot==null||!normalizedTx.equals(PlainNoteTypography.display(snapshot.transcript)))return;
            failure=VoiceRules.POLISH_FAILED;phase(id,VoiceRules.POLISHING);
            String glossary=context.getSharedPreferences("personal",0).getString("glossary","");
            boolean lightPolish=context.getSharedPreferences("personal",0).getInt("polish_style",0)==1;
            String p=api.polish(glossary,normalizedTx,lightPolish);if(!credential.equals(vault.credentialVersion())||automatic&&(!autoAuthorized(credential,asrConsent)||!vault.auto()||!polishConsent.equals(vault.polishConsentVersion()))||store.isTrashed(id))return;if(!store.setVoicePolishedIfCurrent(id,snapshot.transcript,snapshot.body,p))return;
        }
    }catch(Exception ex){terminal=failure;}finally{synchronized(this){active.remove(id);phase(id,terminal);DesktopWidgets.refresh(context);TagJobs.get(context,store).kick();}}}
}
