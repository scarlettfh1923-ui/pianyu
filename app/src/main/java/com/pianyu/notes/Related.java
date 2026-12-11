package com.pianyu.notes;
import java.util.*;
/** Offline lexical links: Chinese bigrams and Latin words, not semantic inference. */
final class Related {
    static Set<String> terms(String text){Set<String> out=new HashSet<>();StringBuilder word=new StringBuilder();int prev=-1;for(int cp:text.toLowerCase(Locale.ROOT).codePoints().limit(24000).toArray()){if(Character.UnicodeScript.of(cp)==Character.UnicodeScript.HAN){if(word.length()>1)out.add(word.toString());word.setLength(0);if(prev>=0)out.add(new String(new int[]{prev,cp},0,2));prev=cp;}else{prev=-1;if(Character.isLetterOrDigit(cp)){if(word.length()<64)word.appendCodePoint(cp);}else{if(word.length()>1)out.add(word.toString());word.setLength(0);}}}if(word.length()>1)out.add(word.toString());out.removeAll(Arrays.asList("的是","一个","我们","可以","自己","这个","这样","什么","就是","因为","所以","不是","没有","已经"));return out;}
    static double score(Set<String> a,Set<String> b){if(a.isEmpty()||b.isEmpty())return 0;int common=0;for(String s:a)if(b.contains(s))common++;return common<2?0:common/Math.sqrt((double)a.size()*b.size());}
    static List<String> keywords(List<String> texts,int limit){Map<String,Integer> freq=new HashMap<>();for(String s:texts)for(String term:terms(s))freq.merge(term,1,Integer::sum);List<String> keys=new ArrayList<>(freq.keySet());keys.removeIf(k->freq.get(k)<2);keys.sort(Comparator.<String>comparingInt(k->freq.get(k)).reversed().thenComparing(Comparator.naturalOrder()));return new ArrayList<>(keys.subList(0,Math.min(limit,keys.size())));}
}
