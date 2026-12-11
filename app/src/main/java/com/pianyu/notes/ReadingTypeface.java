package com.pianyu.notes;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.zip.*;

/** Multi-font private reading library supporting static TTF/OTF and automatic extraction from official font ZIP packages. */
final class ReadingTypeface {
    static final class Preset {
        final String id,name,tagline,url;
        Preset(String id,String name,String tagline,String url){this.id=id;this.name=name;this.tagline=tagline;this.url=url;}
    }
    static final Preset[] CATALOG={
        new Preset("misans","MiSans","极简干练 · 现代无衬线","https://hyperos.mi.com/font/download"),
        new Preset("harmony","HarmonyOS Sans","舒展温润 · 人文无衬线","https://developer.huawei.com/consumer/cn/design/resource/"),
        new Preset("opposans","OPPO Sans 4.0","柔和微弧 · 正文阅读","https://www.coloros.com/article/A00000074/"),
        new Preset("fzshusong","方正书宋","纸书清秀 · 经典正文","https://www.foundertype.com/index.php/FontInfo/index/id/151")
    };

    private final Context ctx;
    private final File legacyFile;
    private final File dir;
    private Typeface normal,medium;
    private boolean custom;

    ReadingTypeface(Context c){
        this.ctx=c.getApplicationContext();
        this.legacyFile=new File(ctx.getFilesDir(),"reading-font.otf");
        this.dir=new File(ctx.getFilesDir(),"fonts");
        migrateLegacy();
        reload();
    }

    private SharedPreferences prefs(){return ctx.getSharedPreferences("appearance",0);}

    private void migrateLegacy(){
        if(legacyFile.isFile()){
            dir.mkdirs();
            File dest=fileFor("custom");
            if(!dest.exists()){
                try{Files.move(legacyFile.toPath(),dest.toPath(),StandardCopyOption.REPLACE_EXISTING);}catch(IOException ignored){}
            }
            if(prefs().getString("active_font","").isEmpty()&&dest.isFile()){
                prefs().edit().putString("active_font","custom").apply();
            }
        }
    }

    private File fileFor(String id){
        String safe=(id==null||id.isEmpty())?"custom":id.replaceAll("[^a-zA-Z0-9_-]","");
        if(safe.isEmpty())safe="custom";
        return new File(dir,safe+".ttf");
    }

    boolean installed(String id){return fileFor(id).isFile();}
    String activeId(){return prefs().getString("active_font","");}

    String activeName(){
        String id=activeId();
        if(id.isEmpty()||!installed(id))return "系统默认";
        for(Preset p:CATALOG)if(p.id.equals(id))return p.name;
        return "自定义字体";
    }

    void select(String id){
        if(id==null||id.isEmpty()||!installed(id))prefs().edit().putString("active_font","").apply();
        else prefs().edit().putString("active_font",id).apply();
        reload();
    }

    void reload(){
        normal=Typeface.create("sans-serif",Typeface.NORMAL);
        medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
        custom=false;
        String id=activeId();
        File target=id.isEmpty()?null:fileFor(id);
        if(target!=null&&target.isFile()){
            try{
                Typeface candidate=Typeface.createFromFile(target);
                Typeface weight=Build.VERSION.SDK_INT>=28?Typeface.create(candidate,500,false):Typeface.create(candidate,Typeface.BOLD);
                normal=candidate;medium=weight;custom=true;
            }catch(RuntimeException ignored){}
        }
    }

    Typeface get(boolean heavier){return heavier?medium:normal;}
    boolean custom(){return custom;}

    void install(InputStream in)throws IOException{install("custom",in);}

    void install(String id,InputStream in)throws IOException{
        if(in==null)throw new IOException("无法读取字体");
        dir.mkdirs();
        File rawTmp=File.createTempFile("font-raw-",".tmp",dir);
        File fontTmp=File.createTempFile("font-out-",".tmp",dir);
        try{
            long maxInput=ReadingRules.MAX_FONT_BYTES*6L; // allow official multi-weight ZIP bundles up to ~192MB
            try(FileOutputStream out=new FileOutputStream(rawTmp)){
                byte[] buf=new byte[8192];long total=0;int read;
                while((read=in.read(buf))!=-1){
                    if(read==0)continue;
                    total+=read;
                    if(total>maxInput)throw new IOException("文件过大，请单独选择 TTF 或 OTF 文件");
                    out.write(buf,0,read);
                }
                out.getFD().sync();
            }
            if(rawTmp.length()<4)throw new IOException("文件内容无效");
            byte[] header=new byte[4];
            try(DataInputStream check=new DataInputStream(new FileInputStream(rawTmp))){check.readFully(header);}
            boolean isZip=header[0]=='P'&&header[1]=='K'&&header[2]==3&&header[3]==4;
            File candidate;
            if(isZip){
                extractBestFontFromZip(rawTmp,fontTmp);
                candidate=fontTmp;
            }else{
                if(!ReadingRules.allowedFontSize(rawTmp.length())||!ReadingRules.fontHeader(header,header.length))
                    throw new IOException("请选择静态 TTF、OTF 或官方字体 ZIP 包");
                candidate=rawTmp;
            }
            try{Typeface.createFromFile(candidate);}catch(RuntimeException e){throw new IOException("Android 无法读取此字体",e);}
            File dest=fileFor(id);
            Files.move(candidate.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            prefs().edit().putString("active_font",(id==null||id.isEmpty())?"custom":id).apply();
            reload();
        }finally{
            if(rawTmp.exists())rawTmp.delete();
            if(fontTmp.exists())fontTmp.delete();
        }
    }

    private void extractBestFontFromZip(File zipFile,File outFile)throws IOException{
        String bestName=null;int bestScore=Integer.MIN_VALUE;
        try(ZipInputStream zin=new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile)))){
            ZipEntry e;
            while((e=zin.getNextEntry())!=null){
                if(e.isDirectory())continue;
                String name=e.getName();
                String low=name.toLowerCase(Locale.ROOT);
                if(low.contains("__macosx/")||!(low.endsWith(".ttf")||low.endsWith(".otf")))continue;
                int score=scoreFontEntry(low);
                if(score>bestScore){bestScore=score;bestName=name;}
            }
        }
        if(bestName==null)throw new IOException("压缩包中未找到 TTF / OTF 字体文件");
        try(ZipInputStream zin=new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile)))){
            ZipEntry e;
            while((e=zin.getNextEntry())!=null){
                if(!bestName.equals(e.getName()))continue;
                try(FileOutputStream out=new FileOutputStream(outFile)){
                    byte[] buf=new byte[8192];long total=0;int read;
                    while((read=zin.read(buf))!=-1){
                        total+=read;
                        if(total>ReadingRules.MAX_FONT_BYTES)throw new IOException("压缩包内字体超过 32 MB");
                        out.write(buf,0,read);
                    }
                    out.getFD().sync();
                }
                byte[] h=new byte[4];
                try(DataInputStream check=new DataInputStream(new FileInputStream(outFile))){check.readFully(h);}
                if(!ReadingRules.allowedFontSize(outFile.length())||!ReadingRules.fontHeader(h,h.length))
                    throw new IOException("压缩包内字体格式不受支持");
                return;
            }
        }
        throw new IOException("无法从压缩包提取字体");
    }

    private static int scoreFontEntry(String low){
        int s=0;
        if(low.contains("regular")||low.contains("normal")||low.contains("book"))s+=40;
        if(low.contains("_sc")||low.contains("-sc")||low.contains("sc.")||low.contains("cn")||low.contains("gb")||low.contains("简体")||low.contains("书宋"))s+=30;
        if(low.endsWith(".ttf"))s+=5;
        if(low.contains("medium"))s+=10;
        if(low.contains("bold")||low.contains("heavy")||low.contains("black")||low.contains("semibold"))s-=40;
        if(low.contains("light")||low.contains("thin")||low.contains("extralight")||low.contains("ultralight"))s-=35;
        if(low.contains("italic")||low.contains("oblique"))s-=50;
        if(low.contains("vf")||low.contains("variable"))s-=25;
        if(low.contains("tc")||low.contains("hk")||low.contains("jp")||low.contains("kr")||low.contains("latin")||low.contains("arabic")||low.contains("thai"))s-=45;
        return s;
    }

    void remove(String id){
        File f=fileFor(id);
        if(f.exists())f.delete();
        if(activeId().equals(id))prefs().edit().putString("active_font","").apply();
        reload();
    }

    void reset()throws IOException{
        if(legacyFile.exists())legacyFile.delete();
        prefs().edit().putString("active_font","").apply();
        reload();
    }
}
