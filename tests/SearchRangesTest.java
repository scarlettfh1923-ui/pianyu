package com.pianyu.notes;
public class SearchRangesTest {
    static void check(boolean yes,String label){if(!yes)throw new AssertionError(label);System.out.println("PASS search: "+label);}
    public static void main(String[] args){
        var a=SearchRanges.matches("我觉得我\n是我","我");
        check(a.size()==3&&a.get(0)[0]==0&&a.get(1)[0]==3&&a.get(2)[0]==6,"Chinese offsets");
        check(SearchRanges.matches("甲\n乙","甲\n乙").size()==1,"cross-line");
        check(SearchRanges.matches("AaAA","aa").size()==2,"case insensitive non-overlap");
        check(SearchRanges.matches("😀我😀","😀").size()==2,"surrogate pairs");
        check(SearchRanges.matches("我","").isEmpty(),"empty query");
        check(SearchRanges.matches("我","你").isEmpty(),"no match");
    }
}
