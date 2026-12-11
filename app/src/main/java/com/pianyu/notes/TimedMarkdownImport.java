package com.pianyu.notes;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Imports timestamp-delimited prose from long-form Markdown; structural headings, prefaces, dividers, and postscripts are skipped. */
final class TimedMarkdownImport {
    private static final Pattern DATE=Pattern.compile("^(?:(?:#{1,6}\\s+)|[*_>\\s]*)(19\\d{2}|20\\d{2})\\s*(?:年|[-/.])\\s*(\\d{1,2})\\s*(?:月|[-/.])\\s*(\\d{1,2})\\s*日?(?:\\s*[（(]?(?:周[一二三四五六日天]|星期[一二三四五六日天])[）)]?)?(?:\\s+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?(?:\\s*[（(]?(?:周[一二三四五六日天]|星期[一二三四五六日天])[）)]?)?(?:[*_\\s]*)$");
    private static final Pattern HEADING=Pattern.compile("^\\s{0,3}#{1,6}\\s+.*$");
    private static final Pattern TAIL_SECTION=Pattern.compile("^\\s{0,3}#{1,3}\\s+(?:编后记|后记|跋|附录|尾声|结语)\\s*$");

    static final class Entry {final long time;final String body;Entry(long t,String b){time=t;body=b;}}

    static List<Entry> parse(String markdown) throws IOException {
        if(markdown==null)throw new IOException("文件为空");
        ArrayList<Entry> result=new ArrayList<>();
        StringBuilder body=new StringBuilder();
        Long current=null;
        for(String raw:markdown.replace("\r\n","\n").replace('\r','\n').replace("\ufeff","").split("\n",-1)){
            String line=raw.trim();
            if(current!=null&&TAIL_SECTION.matcher(line).matches())break;
            Matcher m=DATE.matcher(line);
            if(m.matches()){
                if(current!=null)add(result,current,body);
                try{
                    int year=Integer.parseInt(m.group(1)),month=Integer.parseInt(m.group(2)),day=Integer.parseInt(m.group(3));
                    int hour=m.group(4)==null?0:Integer.parseInt(m.group(4));
                    int minute=m.group(5)==null?0:Integer.parseInt(m.group(5));
                    int second=m.group(6)==null?0:Integer.parseInt(m.group(6));
                    current=LocalDateTime.of(year,month,day,hour,minute,second).atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli();
                }catch(DateTimeException e){throw new IOException("日期格式不正确："+line,e);}
                body.setLength(0);
                continue;
            }
            if(current==null)continue;
            if(HEADING.matcher(line).matches()||line.matches("(?:-{3,}|\\*{3,}|_{3,})"))continue;
            if(body.length()>0)body.append('\n');
            body.append(raw.stripTrailing());
        }
        if(current!=null)add(result,current,body);
        if(result.isEmpty())throw new IOException("未发现可识别的日期时间及正文；请检查文件格式");
        return result;
    }

    private static void add(List<Entry> entries,long time,StringBuilder text){
        String s=PlainNoteTypography.display(text.toString());
        if(!s.isEmpty())entries.add(new Entry(time,s));
    }

    static String read(Store store,InputStream input) throws Exception {return read(store,input,1,"随记");}

    static String read(Store store,InputStream input,long targetBookId,String targetBookName) throws Exception {
        if(input==null)throw new IOException("无法读取文件");
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[8192];int n;
        while((n=input.read(buf))!=-1){
            if(out.size()+n>8*1024*1024)throw new IOException("Markdown 文件超过 8 MB");
            out.write(buf,0,n);
        }
        List<Entry> entries=parse(out.toString(StandardCharsets.UTF_8.name()));
        int added=0,skipped=0;
        long bookId=targetBookId>0?targetBookId:1;
        synchronized(store){
            SQLiteDatabase db=store.getWritableDatabase();
            db.beginTransaction();
            try{
                for(Entry e:entries){
                    try(Cursor c=db.rawQuery("SELECT 1 FROM notes WHERE created=? AND original=? LIMIT 1",new String[]{String.valueOf(e.time),e.body})){
                        if(c.moveToFirst()){skipped++;continue;}
                    }
                    ContentValues v=new ContentValues();
                    v.put("created",e.time);v.put("updated",e.time);
                    v.put("original",e.body);v.put("body",e.body);
                    v.put("transcript","");v.put("polished","");
                    v.put("audio","");v.put("duration",0);
                    long id=db.insertOrThrow("notes",null,v);
                    db.execSQL("INSERT OR REPLACE INTO book_notes(note,book) SELECT ?,id FROM books WHERE id=?",new Object[]{id,bookId});
                    added++;
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            if(added>0)store.notifyNotionChange();
        }
        String dest=(targetBookName==null||targetBookName.isEmpty())?"":"至「"+targetBookName+"」";
        return "已导入 "+added+" 则笔记"+dest+(skipped>0?"，跳过重复 "+skipped+" 则":"");
    }
}
