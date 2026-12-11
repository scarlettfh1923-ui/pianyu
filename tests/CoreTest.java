import com.pianyu.notes.Core;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.time.*;

public class CoreTest {
  private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("PASS "+name);}
  public static void main(String[] args)throws Exception{
    check(Core.count("你好， AI 😀\n")==6,"Unicode count excludes whitespace");
    check(Core.count(null)==0,"Null text");
    Clock c=Clock.fixed(Instant.parse("2026-11-24T12:00:00Z"),ZoneId.of("Asia/Shanghai"));
    check(Instant.ofEpochMilli(Core.since(0,c)).equals(Instant.parse("2026-11-17T16:00:00Z")),"7 calendar days");
    check(Instant.ofEpochMilli(Core.since(1,c)).equals(Instant.parse("2026-10-25T16:00:00Z")),"30 calendar days");
    check(Instant.ofEpochMilli(Core.since(2,c)).equals(Instant.parse("2026-08-23T16:00:00Z")),"3 months");
    check(Core.since(5,c)==0,"All time");
    check(Core.duration(115000).equals("01:55"),"Duration");
    File file=File.createTempFile("pianyu",".wav");try(RandomAccessFile f=new RandomAccessFile(file,"rw")){Core.wavHeader(f,0);f.write(new byte[32000]);Core.wavHeader(f,32000);}byte[] b=Files.readAllBytes(file.toPath());ByteBuffer bb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);check(b.length==32044,"WAV length");check(new String(b,0,4).equals("RIFF")&&new String(b,8,4).equals("WAVE"),"WAV identifiers");check(bb.getInt(4)==32036&&bb.getInt(40)==32000,"WAV chunk lengths");check(bb.getShort(20)==1&&bb.getShort(22)==1&&bb.getInt(24)==16000&&bb.getShort(34)==16,"PCM mono 16 kHz / 16 bit");check(Core.MAX_SECONDS<120&&Core.MAX_SECONDS*Core.SAMPLE_RATE*2<8*1024*1024,"ASR limits");file.delete();
  }
}
