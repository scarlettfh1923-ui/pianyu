package com.pianyu.notes;
/** Pure guards shared by async writes, archive validation and tests. */
final class StabilityRules {
    static boolean current(String expected,String actual,boolean deleted){return !deleted&&expected!=null&&expected.equals(actual);}
    static boolean meaningful(String s){return Core.count(s)>0;}
    static long durationFromWav(long bytes){return Math.max(0,bytes-44)*1000L/(Core.SAMPLE_RATE*2L);}
    static String excerpt(String s,int head,int tail){if(s.length()<=head+tail)return s;int a=head,b=s.length()-tail;if(a>0&&Character.isHighSurrogate(s.charAt(a-1)))a--;if(b<s.length()&&Character.isLowSurrogate(s.charAt(b)))b++;return s.substring(0,a)+"\n[中间略]\n"+s.substring(b);}
    private StabilityRules(){}
}
