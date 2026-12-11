package com.pianyu.notes;
import java.io.*;
import java.util.*;
/** Lossless, bounded PCM slicing. Original WAV is never changed. */
final class LongAudio {
    static final int RECORD_SECONDS=600, CHUNK_BYTES=Core.SAMPLE_RATE*Core.MAX_SECONDS*2;
    interface Segment {void read(File part,int index,int total)throws Exception;}
    static void split(File source,File cache,Segment action)throws Exception{
        if(!ArchiveInput.validWav(source)||source.length()<=44||source.length()>44L+RECORD_SECONDS*Core.SAMPLE_RATE*2)throw new IOException("录音格式或长度不支持");
        long remaining=source.length()-44;int total=(int)((remaining+CHUNK_BYTES-1)/CHUNK_BYTES);
        try(RandomAccessFile in=new RandomAccessFile(source,"r")){in.seek(44);byte[] buf=new byte[8192];for(int i=0;i<total;i++){int size=(int)Math.min(remaining,CHUNK_BYTES);File part=File.createTempFile("asr-",".wav",cache);try{try(RandomAccessFile out=new RandomAccessFile(part,"rw")){Core.wavHeader(out,size);int left=size;while(left>0){int n=Math.min(left,buf.length);in.readFully(buf,0,n);out.write(buf,0,n);left-=n;}}action.read(part,i,total);}finally{part.delete();}remaining-=size;}}
    }
}
