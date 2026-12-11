package com.pianyu.notes;
import java.util.*;
import java.time.*;
/** Pure offline ranking and date-based rediscovery; no inferred personality. */
final class Thought {
    static final class Entry {final long id,created;final String text;Entry(long id,long created,String text){this.id=id;this.created=created;this.text=text;}}
    static List<Entry> rank(String query,List<Entry> entries,int limit){return rankWithTags(query,entries,Collections.emptyMap(),limit);}
    /** Offline TF-IDF retrieval boosted by tag semantic matching for stronger conceptual recall at zero API cost. */
    static List<Entry> rankWithTags(String query,List<Entry> entries,Map<Long,List<String>> noteTags,int limit){
        Set<String> terms=Related.terms(query);
        String qNorm=query==null?"":query.trim().toLowerCase(Locale.ROOT);
        Map<String,Integer> df=new HashMap<>();
        List<Set<String>> sets=new ArrayList<>();
        for(Entry e:entries){
            Set<String> s=Related.terms(e.text);
            sets.add(s);
            for(String t:terms)if(s.contains(t))df.merge(t,1,Integer::sum);
        }
        Map<Long,Double> scores=new HashMap<>();
        for(int i=0;i<entries.size();i++){
            Entry e=entries.get(i);
            Set<String> s=sets.get(i);
            double v=0;
            for(String t:terms)if(s.contains(t))v+=Math.log(1d+(entries.size()+1d)/(1+df.get(t)));
            double score=v>0?v/Math.sqrt(Math.max(1,s.size())):0d;
            List<String> tags=noteTags==null?null:noteTags.get(e.id);
            if(tags!=null&&!tags.isEmpty()&&!qNorm.isEmpty()){
                double tagBoost=0d;
                for(String tag:tags){
                    String tl=tag==null?"":tag.trim().toLowerCase(Locale.ROOT);
                    if(tl.isEmpty())continue;
                    if(qNorm.contains(tl)||tl.contains(qNorm)){tagBoost+=1.6d;continue;}
                    Set<String> tagTerms=Related.terms(tl);
                    for(String tt:tagTerms)if(terms.contains(tt)){tagBoost+=0.8d;break;}
                }
                score+=tagBoost;
            }
            if(score>0)scores.put(e.id,score);
        }
        List<Entry> result=new ArrayList<>(entries);
        result.removeIf(e->!scores.containsKey(e.id));
        result.sort(Comparator.<Entry>comparingDouble(e->scores.get(e.id)).reversed().thenComparingLong(e->e.id));
        return new ArrayList<>(result.subList(0,Math.min(limit,result.size())));
    }
    static List<Entry> revisit(List<Entry> entries,LocalDate now,ZoneId zone,int limit){List<Entry> result=new ArrayList<>(entries);result.removeIf(e->{LocalDate d=Instant.ofEpochMilli(e.created).atZone(zone).toLocalDate();return !(d.equals(now.minusYears(1))||d.equals(now.minusMonths(1))||d.equals(now.minusWeeks(1)));});result.sort(Comparator.comparingLong(e->e.created));return new ArrayList<>(result.subList(0,Math.min(limit,result.size())));}
    static final class Topic {final String term;final int earlier,later;Topic(String t,int a,int b){term=t;earlier=a;later=b;}}
    static List<Topic> evolution(List<Entry> older,List<Entry> newer,int limit){Map<String,Integer> a=frequency(older),b=frequency(newer);Set<String> keys=new HashSet<>(a.keySet());keys.addAll(b.keySet());List<Topic> out=new ArrayList<>();for(String k:keys){int x=a.getOrDefault(k,0),y=b.getOrDefault(k,0);if(x+y>=2)out.add(new Topic(k,x,y));}out.sort(Comparator.<Topic>comparingInt(t->t.earlier+t.later).reversed().thenComparing(t->t.term));return new ArrayList<>(out.subList(0,Math.min(limit,out.size())));}
    private static Map<String,Integer> frequency(List<Entry> list){Map<String,Integer> result=new HashMap<>();for(Entry e:list)for(String term:Related.terms(e.text))result.merge(term,1,Integer::sum);return result;}
    static final class Theme {
        final long id;final String name;final int older,newer,olderTotal,newerTotal;
        Theme(long id,String name,int older,int newer,int olderTotal,int newerTotal){this.id=id;this.name=name;this.older=older;this.newer=newer;this.olderTotal=olderTotal;this.newerTotal=newerTotal;}
        int olderPercent(){return olderTotal==0?0:(int)Math.round(100d*older/olderTotal);}
        int newerPercent(){return newerTotal==0?0:(int)Math.round(100d*newer/newerTotal);}
        double change(){return (newerTotal==0?0:(double)newer/newerTotal)-(olderTotal==0?0:(double)older/olderTotal);}
        String category(){if(older==0)return "新近出现";if(newer==0)return "近期未记录";if(change()>0.05)return "记录占比上升";if(change() < -0.05)return "记录占比下降";return "持续记录";}
    }
    static List<Theme> compareThemes(List<Theme> themes,int limit){
        List<Theme> result=new ArrayList<>(themes);
        result.removeIf(t->t.older+t.newer==0);
        result.sort(Comparator.<Theme>comparingDouble(t->Math.abs(t.change())).reversed().thenComparing(Comparator.comparingInt((Theme t)->t.older+t.newer).reversed()).thenComparing(t->t.name));
        return new ArrayList<>(result.subList(0,Math.min(Math.max(0,limit),result.size())));
    }
    static String evidence(List<Entry> entries){StringBuilder b=new StringBuilder();for(Entry e:entries){String t=e.text;int n=Math.min(t.codePointCount(0,t.length()),1800);b.append("[笔记 ").append(e.id).append("] ").append(Core.date(e.created)).append('\n').append(t,0,t.offsetByCodePoints(0,n)).append(n<t.codePointCount(0,t.length())?"\n（节选）":"").append("\n\n");}return b.toString();}
}
