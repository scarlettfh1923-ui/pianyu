package com.pianyu.notes;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;

/** Pure Java: deterministic rules, testable without Android. */
public final class Core {
    public static final int SAMPLE_RATE = 16000, MAX_SECONDS = 115;
    public static final String[] PERIODS = {"7天", "30天", "3个月", "半年", "1年", "全部"};
    static boolean blank(String s){
        if(s==null)return true;
        for(int i=0;i<s.length();i++)if(!Character.isWhitespace(s.charAt(i))&&!Character.isSpaceChar(s.charAt(i)))return false;
        return true;
    }
    public static int count(String s) {
        int count=0;
        if(s!=null)for(int i=0;i<s.length();){
            int cp=s.codePointAt(i);
            if(!Character.isWhitespace(cp)&&!Character.isSpaceChar(cp))count++;
            i+=Character.charCount(cp);
        }
        return count;
    }
    public static long since(int period, Clock clock) {
        LocalDate d = LocalDate.now(clock);
        switch(period) { case 0: d=d.minusDays(6); break; case 1: d=d.minusDays(29); break; case 2: d=d.minusMonths(3); break; case 3: d=d.minusMonths(6); break; case 4: d=d.minusYears(1); break; default: return 0; }
        return d.atStartOfDay(clock.getZone()).toInstant().toEpochMilli();
    }
    public static String date(long ms) { return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")); }
    public static String day(long ms) { return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toString(); }
    public static String duration(long ms) { long s=Math.max(0,ms/1000); return String.format(java.util.Locale.ROOT,"%02d:%02d",s/60,s%60); }
    public static void wavHeader(RandomAccessFile f,int bytes) throws IOException {
        if(bytes<0 || bytes%2!=0) throw new IllegalArgumentException("PCM16 bytes");
        f.seek(0); f.write("RIFF".getBytes(StandardCharsets.US_ASCII)); le(f,36+bytes,4); f.write("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)); le(f,16,4); le(f,1,2); le(f,1,2); le(f,SAMPLE_RATE,4); le(f,SAMPLE_RATE*2,4); le(f,2,2); le(f,16,2); f.write("data".getBytes(StandardCharsets.US_ASCII)); le(f,bytes,4);
    }
    private static void le(RandomAccessFile f,int v,int n) throws IOException { for(int i=0;i<n;i++)f.write((v >>> (8*i)) & 255); }
    private Core(){}
}
