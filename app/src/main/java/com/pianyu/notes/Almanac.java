package com.pianyu.notes;
import java.io.*;
import java.time.*;
import java.util.*;
/** Portable reading copy, independent from the app database and AI. */
final class Almanac {
    static List<Thought.Entry> select(List<Thought.Entry> input,int year,ZoneId zone){List<Thought.Entry> out=new ArrayList<>();for(Thought.Entry e:input)if(year==0||Instant.ofEpochMilli(e.created).atZone(zone).getYear()==year)out.add(e);out.sort(Comparator.comparingLong((Thought.Entry e)->e.created).thenComparingLong(e->e.id));return out;}
    static long chars(List<Thought.Entry> list){long n=0;for(Thought.Entry e:list)n+=Core.count(e.text);return n;}
    static void markdown(Writer w,List<Thought.Entry> entries,int year)throws IOException{w.write("# 片羽 · "+(year==0?"全部手记":year+" 思想年鉴")+"\n\n");w.write(entries.size()+" 则记录 · "+chars(entries)+" 字\n\n");for(Thought.Entry e:entries){w.write("## "+Core.date(e.created)+" · #"+e.id+"\n\n");w.write(e.text);w.write("\n\n---\n\n");}w.flush();}
}
