package com.pianyu.notes;
import java.time.*;
import java.util.*;
public final class ReviewStatsTest {
    static void check(boolean b,String text){if(!b)throw new AssertionError(text);System.out.println("PASS review: "+text);}
    static long at(LocalDate d,ZoneId z){return d.atStartOfDay(z).toInstant().toEpochMilli();}
    public static void main(String[] args){
        ZoneId z=ZoneId.of("America/Los_Angeles");LocalDate now=LocalDate.of(2026,11,25);Clock c=Clock.fixed(now.atTime(12,0).atZone(z).toInstant(),z);
        for(int i=0;i<6;i++){ReviewStats s=new ReviewStats(i,c,at(now.minusYears(3),z));check(s.chart.get(0).from.equals(s.from)&&s.chart.get(s.chart.size()-1).to.equals(s.to),"range covers period "+i);for(int j=1;j<s.chart.size();j++)if(!s.chart.get(j-1).to.equals(s.chart.get(j).from))throw new AssertionError("gap");s.add(s.start(),"甲 乙");s.add(s.end()-1,"丙");s.add(s.end(),"outside");s.add(s.start()-1,"outside");s.finish();check(s.notes==2&&s.chars==3&&s.chart.stream().mapToLong(b->b.notes).sum()==2&&s.index.stream().mapToLong(b->b.chars).sum()==3,"totals and drill-down boundaries "+i);}
        ReviewStats week=new ReviewStats(0,c,-1);check(week.chart.size()==7,"seven calendar days");week.add(at(now.minusDays(2),z),"a");week.add(at(now.minusDays(1),z),"b");week.add(at(now,z),"c");week.add(at(now,z),"d");week.finish();check(week.days==3&&week.streak==3&&week.notes==4,"duplicate-day and consecutive streak");
        check(new ReviewStats(1,c,-1).chart.size()==30,"rolling 30 days across DST");check(new ReviewStats(2,c,-1).unit==ReviewStats.Unit.WEEK,"quarter weekly buckets");check(new ReviewStats(3,c,-1).chart.size()==7,"half-year clipped natural months");check(new ReviewStats(4,c,-1).chart.size()==13,"year clipped natural months");check(new ReviewStats(5,c,-1).unit==ReviewStats.Unit.MONTH,"empty all-time uses months");check(new ReviewStats(5,c,at(now.minusYears(2),z)).unit==ReviewStats.Unit.YEAR,"long all-time uses years");check(ReviewStats.heat(999)==4&&ReviewStats.heat(0)==0,"heat scale");
        ReviewStats dst=new ReviewStats(1,c,-1);for(ReviewStats.Bucket b:dst.chart)if(b.from.equals(LocalDate.of(2026,11,1)))check(b.end()-b.start()==25*3600000L,"DST local day boundary");
        System.out.println("PASS review suite");
    }
}
