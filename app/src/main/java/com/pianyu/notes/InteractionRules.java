package com.pianyu.notes;
/** Deterministic geometry shared by UI and host-side tests. */
final class InteractionRules {
    static int scrollForAnchor(int cardTop,int relativeOffset,int fallback,boolean found){
        if(!found)return Math.max(0,fallback);
        long position=(long)cardTop+relativeOffset;
        return (int)Math.max(0,Math.min(Integer.MAX_VALUE,position));
    }
    static float sheetOffset(float delta,float height){return Math.max(0,Math.min(Math.max(0,height),delta));}
    static boolean dismissSheet(float delta,float height,float minimum,float velocity,float fling,float slop){
        if(height<=0||delta<=slop)return false;
        return delta>=Math.min(height,Math.max(minimum,height*.30f))||velocity>=fling;
    }
    static int bottomInset(int system,int ime){return Math.max(0,Math.max(system,ime));}
    static boolean showPrimaryNavigation(boolean detail,boolean search,boolean trash){return !detail&&!search&&!trash;}
    private InteractionRules(){}
}
