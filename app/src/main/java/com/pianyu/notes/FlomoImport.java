package com.pianyu.notes;
import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;
import android.media.MediaMetadataRetriever;
import java.io.*;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.json.JSONArray;

final class FlomoImport {
    static String read(Store store,File dir,File cache,InputStream in)throws Exception {return read(store,dir,cache,in,1,"随记");}
    static String read(Store store,File dir,File cache,InputStream in,long targetBookId,String targetBookName)throws Exception {
        File stage=new File(cache,"flomo-"+UUID.randomUUID());if(!stage.mkdirs())throw new IOException("无法创建临时目录");List<File> copied=new ArrayList<>();boolean committed=false;int added=0,skipped=0;
        long bookId=targetBookId>0?targetBookId:1;
        try {
            Map<String,File> files=FlomoInput.read(in,stage);String html=null;for(String p:files.keySet())if(p.endsWith(".html")){if(html!=null)throw new IOException("多个 HTML 索引");html=p;}if(html==null)throw new IOException("缺少 HTML 索引");String prefix=html.substring(0,html.lastIndexOf('/')+1);List<FlomoInput.Memo> memos=FlomoInput.parse(new String(Files.readAllBytes(files.get(html).toPath()),StandardCharsets.UTF_8));File audioDir=new File(dir,"audio");if(!audioDir.isDirectory()&&!audioDir.mkdirs())throw new IOException("无法创建录音目录");
            synchronized(store){
                SQLiteDatabase db=store.getWritableDatabase();db.beginTransaction();
                try{
                    for(FlomoInput.Memo m:memos){
                        long created=LocalDateTime.parse(m.time,DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")).atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli();String audio="";long duration=0;File source=null;
                        if(!m.path.isEmpty()){source=files.get(prefix+m.path);if(source==null||!ArchiveInput.validAudio(source,"m4a"))throw new IOException("录音缺失或无效");audio="flomo_"+digest(source)+".m4a";MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(source.getAbsolutePath());String rawDur=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);duration=(rawDur!=null&&!rawDur.trim().isEmpty())?Long.parseLong(rawDur.trim()):1000L;}catch(Exception ignored){duration=1000L;}finally{try{r.release();}catch(Exception ignored){}}if(duration<=0)duration=1000L;}
                        try(android.database.Cursor c=db.rawQuery("SELECT 1 FROM notes WHERE created=? AND original=? AND transcript=? AND audio=? LIMIT 1",new String[]{""+created,m.body,m.transcript,audio})){if(c.moveToFirst()){skipped++;continue;}}
                        if(source!=null){File dest=new File(audioDir,audio);if(!dest.exists()){copied.add(dest);Files.copy(source.toPath(),dest.toPath());}else if(!digest(dest).equals(digest(source)))throw new IOException("录音文件冲突");}
                        ContentValues v=new ContentValues();v.put("created",created);v.put("updated",created);v.put("original",m.body);v.put("body",PlainNoteTypography.display(m.body));v.put("transcript",m.transcript);v.put("polished","");v.put("audio",audio);v.put("duration",duration);
                        long id=db.insertOrThrow("notes",null,v);
                        db.execSQL("INSERT OR REPLACE INTO book_notes(note,book) SELECT ?,id FROM books WHERE id=?",new Object[]{id,bookId});
                        JSONArray tags=new JSONArray(m.tags.replace("&quot;","\""));
                        for(int j=0;j<tags.length();j++){String tag=tags.getString(j);db.execSQL("INSERT OR IGNORE INTO tags(name,manual,locked,color) VALUES(?,1,1,0)",new Object[]{tag});db.execSQL("INSERT OR IGNORE INTO note_tags(note,tag,manual) SELECT ?,id,1 FROM tags WHERE name=?",new Object[]{id,tag});}
                        db.execSQL("INSERT INTO tag_state(note,summary,done) VALUES(?,'',1)",new Object[]{id});
                        added++;
                    }
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                committed=true;
                if(added>0)store.notifyNotionChange();
            }
            String dest=(targetBookName==null||targetBookName.isEmpty())?"":"至「"+targetBookName+"」";
            return "已导入 "+added+" 则"+dest+(skipped>0?"，跳过重复 "+skipped+" 则":"");
        }finally{if(!committed)for(File f:copied)f.delete();File[] fs=stage.listFiles();if(fs!=null)for(File f:fs)f.delete();stage.delete();}
    }
    static String digest(File f)throws Exception{java.security.MessageDigest d=java.security.MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}StringBuilder s=new StringBuilder();for(byte b:d.digest())s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
}
