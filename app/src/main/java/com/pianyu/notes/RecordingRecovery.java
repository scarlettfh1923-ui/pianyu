package com.pianyu.notes;
import java.io.*;
import java.util.*;
/** Only recover files explicitly marked by this recorder, never arbitrary orphan audio. */
final class RecordingRecovery {
    private static final Set<String> active=new HashSet<>();
    private static File marker(File f){return new File(f.getPath()+".pending");}
    static synchronized void begin(File f){
        File parent=f.getParentFile();
        if(parent==null||(!parent.isDirectory()&&!parent.mkdirs()))throw new IllegalStateException("无法创建录音目录");
        File pending=marker(f);
        try{if(!pending.isFile()&&!pending.createNewFile())throw new IOException("无法创建录音恢复标记");}
        catch(IOException e){throw new IllegalStateException("无法建立录音恢复保护，已取消录音",e);}
        active.add(f.getAbsolutePath());
    }
    static synchronized void finish(File f,boolean complete){active.remove(f.getAbsolutePath());if(complete)marker(f).delete();}
    static synchronized int restore(File root,Store store){int count=0;File dir=new File(root,"audio");File[] markers=dir.listFiles((d,n)->n.matches("[0-9a-fA-F-]{36}\\.wav\\.pending"));if(markers==null)return 0;for(File m:markers){File f=new File(dir,m.getName().substring(0,m.getName().length()-8));if(active.contains(f.getAbsolutePath()))continue;try{if(store.hasAudio(f.getName())){m.delete();continue;}if(!f.exists()){m.delete();continue;}long ms=VoiceRepair.repair(f);if(ms<100)continue;Store.Note n=new Store.Note();n.audio=f.getName();n.duration=ms;store.save(n);m.delete();count++;}catch(Exception ignored){/* retain for retry */}}return count;}
}
