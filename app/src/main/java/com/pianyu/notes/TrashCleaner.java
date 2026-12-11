package com.pianyu.notes;

import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;

/** Called with the Store lock held. File and preference changes must follow a successful commit. */
final class TrashCleaner {
    private static final String[] CHILDREN={"revisions","note_tags","tag_state","book_notes",
            "tasks","tag_excluded","weread_sources"};
    private final Set<String> images=new HashSet<>(),audio=new HashSet<>();
    private final List<String> keys=new ArrayList<>();

    static List<Long> snapshot(SQLiteDatabase db){
        List<Long> ids=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT id FROM notes WHERE deleted=1",null)){
            while(c.moveToNext())ids.add(c.getLong(0));
        }
        return ids;
    }

    int purge(SQLiteDatabase db,SharedPreferences drafts,File dir,List<Long> ids){
        if(ids.isEmpty())return 0;
        if(db.inTransaction())throw new IllegalStateException("不能在其他写入中清理回收站");
        db.beginTransaction();
        try{
            for(int start=0;start<ids.size();start+=400){
                String[] args=new String[Math.min(400,ids.size()-start)];
                for(int i=0;i<args.length;i++)args[i]=Long.toString(ids.get(start+i));
                String where="deleted=1 AND id IN ("+String.join(",",Collections.nCopies(args.length,"?"))+")";
                String child="note IN (SELECT id FROM notes WHERE "+where+")";
                int before=keys.size();
                try(Cursor c=db.rawQuery("SELECT id,audio,body,original,polished,transcript FROM notes WHERE "+where,args)){
                    while(c.moveToNext()){
                        String key="draft_"+c.getLong(0);
                        keys.add(key);
                        images.addAll(NoteImages.referenced(drafts.getString(key,"")));
                        if(!c.getString(1).isEmpty())audio.add(c.getString(1));
                        for(int j=2;j<6;j++)images.addAll(NoteImages.referenced(c.getString(j)));
                    }
                }
                if(keys.size()==before)continue;
                try(Cursor c=db.rawQuery("SELECT body FROM revisions WHERE "+child,args)){
                    while(c.moveToNext())images.addAll(NoteImages.referenced(c.getString(0)));
                }
                for(String table:CHILDREN)db.delete(table,child,args);
                if(db.delete("notes",where,args)!=keys.size()-before)throw new IllegalStateException("回收站已更新");
            }
            if(dir!=null)protectRetainedFiles(db);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}

        if(keys.isEmpty())return 0;
        SharedPreferences.Editor edit=drafts.edit();
        for(String key:keys)edit.remove(key).remove(DraftState.PREFIX+key);
        edit.apply();
        if(dir!=null){
            if(!images.isEmpty())for(Object value:drafts.getAll().values()){
                if(value instanceof String)images.removeAll(NoteImages.referenced((String)value));
            }
            for(String name:images)if(NoteImages.safeName(name))new File(dir,"images/"+name).delete();
            for(String name:audio)if(ArchiveInput.audioName(name))new File(dir,"audio/"+name).delete();
        }
        return keys.size();
    }

    // Include other trashed notes. Return only rows containing media to the Java heap.
    private void protectRetainedFiles(SQLiteDatabase db){
        if(!audio.isEmpty())try(Cursor c=db.rawQuery("SELECT audio FROM notes WHERE audio<>''",null)){
            while(!audio.isEmpty()&&c.moveToNext())audio.remove(c.getString(0));
        }
        if(images.isEmpty())return;
        String marker="'pianyu-image://'";
        try(Cursor c=db.rawQuery("SELECT body,original,polished,transcript FROM notes WHERE "
                +"instr(body,"+marker+") OR instr(original,"+marker+") OR instr(polished,"+marker+")"
                +" OR instr(transcript,"+marker+")",null)){
            while(!images.isEmpty()&&c.moveToNext()){
                for(int i=0;i<4;i++)images.removeAll(NoteImages.referenced(c.getString(i)));
            }
        }
        if(images.isEmpty())return;
        try(Cursor c=db.rawQuery("SELECT body FROM revisions WHERE instr(body,"+marker+")",null)){
            while(!images.isEmpty()&&c.moveToNext())images.removeAll(NoteImages.referenced(c.getString(0)));
        }
    }
}
