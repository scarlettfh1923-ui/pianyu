package com.pianyu.notes;
/** Device-independent space policies. Dimensions are in the caller's consistent units. */
final class SpaceRules {
    static boolean wraps(int used,int next,int gap,int width){return used>0&&(long)used+Math.max(0,gap)+Math.max(0,next)>Math.max(0,width);}
    static boolean audioInline(int available,int control,int label,int gap,int minSeek){return (long)available>= (long)control+label+2L*gap+minSeek;}
    static int remaining(int width,int... reserved){long result=Math.max(0,width);for(int value:reserved)result-=Math.max(0,value);return (int)Math.max(0,result);}
    static int gapBeforeCard(boolean previousCard,int gap){return previousCard?Math.max(0,gap):0;}
    private SpaceRules(){}
}
