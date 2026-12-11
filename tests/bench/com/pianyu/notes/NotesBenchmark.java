package com.pianyu.notes;

import android.database.sqlite.SQLiteDatabase;
import android.content.Context;
import java.io.*;
import java.util.*;
import java.lang.reflect.Method;
import org.junit.*;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

/** Offline, opt-in workload. Same file also runs against the 5.10.0 home fix. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class NotesBenchmark {
    interface Step { void run() throws Exception; }
    private static double median(Step step,int repeats)throws Exception{
        step.run();step.run();
        long[] ns=new long[repeats];
        for(int i=0;i<repeats;i++){
            long start=System.nanoTime();step.run();ns[i]=System.nanoTime()-start;
        }
        Arrays.sort(ns);return ns[repeats/2]/1e6;
    }
    @Test public void synthetic()throws Exception{
        Context ctx=RuntimeEnvironment.getApplication();
        Method batch;
        try{batch=Knowledge.class.getDeclaredMethod("loadPage",List.class);}
        catch(NoSuchMethodException old){batch=null;}
        final Method load=batch;
        for(int size:new int[]{1000,5000,10000}){
            try(Store store=new Store(ctx,"measure-"+size+".db")){
                Knowledge k=new Knowledge(store);
                File files=new File(ctx.getFilesDir(),"size-"+size);
                SQLiteDatabase db=store.getWritableDatabase();
                db.beginTransaction();
                try{
                    db.execSQL("INSERT INTO tags(name,manual) VALUES ('短途',1),('随笔',0)");
                    db.execSQL("WITH RECURSIVE seq(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM seq WHERE i<?) "+
                        "INSERT INTO notes(id,created,updated,original,body,transcript,polished,audio,duration) "+
                        "SELECT i,i,i,'原文'||i,CASE WHEN i=1 THEN '西湖雨天' ELSE '记录日常的片段及第'||i||'则笔记' END,'','','',0 FROM seq",
                        new Object[]{size});
                    db.execSQL("INSERT INTO book_notes SELECT id,1 FROM notes WHERE id%3=0");
                    db.execSQL("INSERT INTO note_tags SELECT id,1,1 FROM notes");
                    db.execSQL("INSERT INTO note_tags SELECT id,2,0 FROM notes WHERE id%2=0");
                    db.execSQL("INSERT INTO revisions(note,created,body) SELECT id,created,'初稿' FROM notes WHERE id%4=0");
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                assertEquals(size,store.noteCount());
                double home=median(()->{
                    List<Store.Note> page=store.notes(0,"",false,false,50);
                    if(load!=null)assertEquals(50,((Map<?,?>)load.invoke(k,page)).size());
                    else for(Store.Note n:page){assertEquals(1,k.book(n.id).id);assertFalse(k.tags(n.id).isEmpty());}
                },9);
                double search=median(()->{
                    List<Store.Note> results=store.notes(0,"西湖 短途",false,false,50);
                    assertEquals(1,results.size());assertEquals(1,results.get(0).id);
                },9);
                double zip=median(()->{
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    try(java.util.zip.ZipOutputStream out=new java.util.zip.ZipOutputStream(bytes)){
                        Archive.write(store,files,Collections.emptyMap(),out);
                    }
                    assertTrue(bytes.size()>0);
                },3);
                long[] purges=new long[3];
                for(int round=0;round<3;round++){
                    for(int i=0;i<5;i++){
                        String name=UUID.randomUUID()+".png";
                        File f=new File(files,"images/"+name);f.getParentFile().mkdirs();
                        try(FileOutputStream out=new FileOutputStream(f)){out.write(1);}
                        db.execSQL("INSERT INTO notes(created,updated,original,body,transcript,polished,audio,duration,deleted) VALUES(0,0,'',?,'','','',0,1)",
                                new Object[]{"![图](pianyu-image://"+name+")"});
                    }
                    long start=System.nanoTime();assertEquals(5,store.purgeTrash(files));
                    purges[round]=System.nanoTime()-start;
                    assertEquals(size,store.noteCount());assertEquals(0,new File(files,"images").list().length);
                }
                Arrays.sort(purges);
                System.out.printf(Locale.ROOT,"PYBENCH %d %s home=%.3f search=%.3f archive=%.3f purge=%.3f ms%n",
                    size,load==null?"original":"batch",home,search,zip,purges[1]/1e6);
            }
        }
    }
}
