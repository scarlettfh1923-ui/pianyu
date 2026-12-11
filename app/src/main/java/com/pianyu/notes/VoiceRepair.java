package com.pianyu.notes;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
/** Repair only the canonical PCM header written by Recorder, using actual complete samples. */
final class VoiceRepair {
    static long repair(File f)throws IOException{try(RandomAccessFile r=new RandomAccessFile(f,"rw")){long len=r.length();if(len<3244||len>44L+LongAudio.RECORD_SECONDS*Core.SAMPLE_RATE*2+1)return 0;byte[] h=new byte[44];r.readFully(h);ByteBuffer b=ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);if(!new String(h,0,4,StandardCharsets.US_ASCII).equals("RIFF")||!new String(h,8,8,StandardCharsets.US_ASCII).equals("WAVEfmt ")||!new String(h,36,4,StandardCharsets.US_ASCII).equals("data")||b.getInt(16)!=16||b.getShort(20)!=1||b.getShort(22)!=1||b.getInt(24)!=Core.SAMPLE_RATE||b.getInt(28)!=Core.SAMPLE_RATE*2||b.getShort(32)!=2||b.getShort(34)!=16)return 0;int bytes=(int)((len-44)&~1L);r.setLength(44L+bytes);Core.wavHeader(r,bytes);r.getFD().sync();return VoiceRules.millis(bytes,Core.SAMPLE_RATE);}}
}
