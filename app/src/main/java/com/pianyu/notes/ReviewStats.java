package com.pianyu.notes;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Local review uses one half-open time range for charts, totals and drill-downs. */
final class ReviewStats {
    enum Unit { DAY, WEEK, MONTH, YEAR }
    static final class Bucket {
        final LocalDate from,to; final ZoneId zone; long notes,chars;
        Bucket(LocalDate from,LocalDate to,ZoneId zone){this.from=from;this.to=to;this.zone=zone;}
        long start(){return from.atStartOfDay(zone).toInstant().toEpochMilli();}
        long end(){return to.atStartOfDay(zone).toInstant().toEpochMilli();}
        String range(){return from+" 至 "+to.minusDays(1);}
        String label(Unit unit){switch(unit){case YEAR:return ""+from.getYear();case MONTH:return from.getMonthValue()+"月";default:return from.getMonthValue()+"/"+from.getDayOfMonth();}}
    }
    final LocalDate from,to; final ZoneId zone; final Unit unit;
    final List<Bucket> chart,index; final TreeMap<LocalDate,Integer> daily=new TreeMap<>();
    long notes,chars; int days,streak; Bucket peak;
    ReviewStats(int period,Clock clock,long earliest){
        zone=clock.getZone();LocalDate today=LocalDate.now(clock);to=today.plusDays(1);
        LocalDate start=period==5?(earliest<0?today:Instant.ofEpochMilli(earliest).atZone(zone).toLocalDate()):Instant.ofEpochMilli(Core.since(period,clock)).atZone(zone).toLocalDate();
        from=start.isAfter(today)?today:start;
        unit=period<=1?Unit.DAY:period==2?Unit.WEEK:period<5?Unit.MONTH:ChronoUnit.MONTHS.between(from.withDayOfMonth(1),today.withDayOfMonth(1))<12?Unit.MONTH:Unit.YEAR;
        chart=buckets(from,to,unit,zone);index=unit==Unit.WEEK?buckets(from,to,Unit.MONTH,zone):chart;
    }
    static List<Bucket> buckets(LocalDate from,LocalDate to,Unit unit,ZoneId zone){
        List<Bucket> out=new ArrayList<>();for(LocalDate p=from;p.isBefore(to);){LocalDate next;
            switch(unit){case DAY:next=p.plusDays(1);break;case WEEK:next=p.plusDays(8-p.getDayOfWeek().getValue());break;case MONTH:next=p.withDayOfMonth(1).plusMonths(1);break;default:next=p.withDayOfYear(1).plusYears(1);}
            if(next.isAfter(to))next=to;out.add(new Bucket(p,next,zone));p=next;}
        return out;
    }
    long start(){return from.atStartOfDay(zone).toInstant().toEpochMilli();}
    long end(){return to.atStartOfDay(zone).toInstant().toEpochMilli();}
    void add(long timestamp,String body){LocalDate day=Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate();if(day.isBefore(from)||!day.isBefore(to))return;int n=Core.count(body);notes++;chars+=n;daily.merge(day,1,Integer::sum);addTo(chart,day,n);if(index!=chart)addTo(index,day,n);}
    private static void addTo(List<Bucket> list,LocalDate date,int chars){int lo=0,hi=list.size()-1;while(lo<=hi){int mid=(lo+hi)>>>1;Bucket b=list.get(mid);if(date.isBefore(b.from))hi=mid-1;else if(!date.isBefore(b.to))lo=mid+1;else{b.notes++;b.chars+=chars;return;}}}
    void finish(){streak=0;peak=null;days=daily.size();int run=0;LocalDate last=null;for(LocalDate day:daily.keySet()){run=last!=null&&last.plusDays(1).equals(day)?run+1:1;streak=Math.max(streak,run);last=day;}for(Bucket b:index)if(b.notes>0&&(peak==null||b.notes>peak.notes))peak=b;}
    long average(){return chars/Math.max(1,ChronoUnit.DAYS.between(from,to));}
    static int heat(int count){return Math.min(4,Math.max(0,count));}
    static String compact(long n){return n<10000?Long.toString(n):String.format(Locale.ROOT,"%.1f万",n/10000d);}
}
