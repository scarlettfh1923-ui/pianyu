package com.pianyu.notes;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

/** Read an untrusted archive without ever using its paths as filesystem paths. */
public final class ArchiveInput {
    public static final long MAX_TOTAL=512L*1024*1024, MAX_JSON=32L*1024*1024, MAX_AUDIO=32L*1024*1024, MAX_IMAGE=20L*1024*1024;
    static final int MAX_ENTRIES=10001;
    static boolean imageName(String name){
        return name!=null && name.matches("[a-f0-9-]{36}\\.(jpg|png|webp|gif|img)");
    }
    static boolean validImage(File f,String name){
        return imageName(name)&&f.isFile()&&f.length()>0&&f.length()<=MAX_IMAGE;
    }
    static boolean withinEntryLimit(int audio,int images){
        return audio>=0 && images>=0 && 1L+audio+images<=MAX_ENTRIES;
    }
    public static boolean audioName(String s){return s!=null && s.matches("[A-Za-z0-9_-]{1,100}\\.(wav|m4a)");}
    public static final class Result {public final String json;public final Set<String> audio,images;Result(String j,Set<String>a,Set<String>i){json=j;audio=Collections.unmodifiableSet(a);images=Collections.unmodifiableSet(i);}}
    public static Result read(InputStream in,File stage)throws IOException{
        if(!stage.isDirectory()&&!stage.mkdirs())throw new IOException("无法创建临时目录");
        String json=null;Set<String> audio=new HashSet<>(),images=new HashSet<>();long total=0;int entries=0;byte[] buf=new byte[8192];
        try(ZipInputStream zip=new ZipInputStream(in)){
            ZipEntry e;while((e=zip.getNextEntry())!=null){if(++entries>MAX_ENTRIES)throw new IOException("档案条目过多");String path=e.getName();boolean isJson=path.equals("archive.json");boolean isImage=path.startsWith("images/");String name=isImage?path.substring(7):path.startsWith("audio/")?path.substring(6):"";
                if(e.isDirectory()||(!isJson&&!(isImage?imageName(name):audioName(name))))throw new IOException("未知或不安全的档案条目");
                if(isJson?json!=null:!(isImage?images:audio).add(name))throw new IOException("重复档案条目");
                long count=0,cap=isJson?MAX_JSON:isImage?MAX_IMAGE:MAX_AUDIO;ByteArrayOutputStream memory=isJson?new ByteArrayOutputStream():null;
                try(OutputStream out=isJson?memory:new FileOutputStream(new File(stage,isImage?"image-"+name:name))){int n;while((n=zip.read(buf))!=-1){count+=n;total+=n;if(count>cap||total>MAX_TOTAL)throw new IOException("档案超过恢复容量限制");out.write(buf,0,n);}}
                if(isJson)json=StandardCharsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(memory.toByteArray())).toString();else if(isImage){if(!validImage(new File(stage,"image-"+name),name))throw new IOException("图片文件无效");}else if(!validAudio(new File(stage,name),name))throw new IOException("录音文件不完整或格式无效");zip.closeEntry();
            }
        }
        if(json==null)throw new IOException("缺少 archive.json");return new Result(json,audio,images);
    }
    static boolean validAudio(File f,String name)throws IOException{if(!name.endsWith("m4a"))return validWav(f);if(f.length()<16)return false;try(RandomAccessFile r=new RandomAccessFile(f,"r")){r.readInt();return r.readInt()==0x66747970;}}
    static boolean validWav(File f)throws IOException{
        if(f.length()<44)return false;try(RandomAccessFile r=new RandomAccessFile(f,"r")){byte[] b=new byte[44];r.readFully(b);java.nio.ByteBuffer h=java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN);return new String(b,0,4,StandardCharsets.US_ASCII).equals("RIFF")&&new String(b,8,8,StandardCharsets.US_ASCII).equals("WAVEfmt ")&&new String(b,36,4,StandardCharsets.US_ASCII).equals("data")&&h.getInt(4)==f.length()-8&&h.getInt(16)==16&&h.getShort(20)==1&&h.getShort(22)==1&&h.getInt(24)==16000&&h.getInt(28)==32000&&h.getShort(32)==2&&h.getShort(34)==16&&h.getInt(40)==f.length()-44&&h.getInt(40)%2==0;}
    }
    private ArchiveInput(){}
}
