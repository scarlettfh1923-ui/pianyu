package com.pianyu.notes;
import java.util.*;
final class SearchRanges {
    static List<int[]> matches(String text,String query){
        List<int[]> result=new ArrayList<>();
        if(text==null||query==null||query.isEmpty())return result;
        int len=query.length();
        for(int i=0;i<=text.length()-len;){
            if(text.regionMatches(true,i,query,0,len)){
                result.add(new int[]{i,i+len});i+=len;
            }else i+=Character.charCount(text.codePointAt(i));
        }
        return result;
    }
    // Keep SQL bind counts bounded even for an entire paragraph pasted into the search box.
    static List<String> terms(String query){
        if(query==null||query.isEmpty())return Collections.emptyList();
        Set<String> words=new LinkedHashSet<>();
        for(String part:query.split("[\\s\\p{Z}]+",32))if(!part.trim().isEmpty())words.add(part.trim());
        return new ArrayList<>(words);
    }
    static List<int[]> highlights(String text,String query){
        List<int[]> ranges=new ArrayList<>();
        for(String term:terms(query))ranges.addAll(matches(text,term));
        ranges.sort(Comparator.comparingInt(r->r[0]));
        List<int[]> result=new ArrayList<>();
        for(int[] range:ranges){
            if(result.isEmpty()||result.get(result.size()-1)[1]<=range[0])result.add(range);
            else result.get(result.size()-1)[1]=Math.max(result.get(result.size()-1)[1],range[1]);
            if(result.size()==150)break;
        }
        return result;
    }
    static int position(String text,String word){
        for(int i=0;i<=text.length()-word.length();i+=Character.charCount(text.codePointAt(i)))
            if(text.regionMatches(true,i,word,0,word.length()))return i;
        return -1;
    }
    static String excerpt(String text,int focus,int width){
        int start=Math.max(0,focus-width/4);
        if(start>0&&Character.isLowSurrogate(text.charAt(start)))start--;
        int end=Math.min(text.length(),start+width);
        if(end<text.length()&&Character.isLowSurrogate(text.charAt(end)))end--;
        return (start>0?"…":"")+text.substring(start,end).replace('\n',' ').replace('\r',' ').trim()+(end<text.length()?"…":"");
    }
    private SearchRanges(){}
}
