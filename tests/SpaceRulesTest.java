package com.pianyu.notes;
public final class SpaceRulesTest {
    private static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+m);}
    public static void main(String[] args){
        check(!SpaceRules.wraps(0,80,8,60),"First item consumes its own line without empty preceding line");
        check(!SpaceRules.wraps(48,48,8,104),"Exact fit does not wrap");
        check(SpaceRules.wraps(48,48,8,103),"Wrap when gap and next item exceed width");
        check(SpaceRules.wraps(96,60,0,150),"Natural widths wrap on narrow layout");
        check(!SpaceRules.wraps(96,60,0,156),"Same labels stay in one row when width permits");
        check(SpaceRules.wraps(Integer.MAX_VALUE,10,8,Integer.MAX_VALUE),"Wrap math cannot overflow");
        check(SpaceRules.audioInline(280,48,96,8,72),"Standard phone playback fits inline");
        check(!SpaceRules.audioInline(210,48,96,8,72),"Compact width uses stacked playback");
        check(!SpaceRules.audioInline(280,48,180,8,72),"Larger measured timing text triggers stacked playback");
        check(SpaceRules.audioInline(232,48,96,8,72),"Exact minimum seek space stays inline");
        check(!SpaceRules.audioInline(231,48,96,8,72),"One unit below threshold stacks");
        check(SpaceRules.remaining(280,48,8,96,8)==120,"Remaining width allocated to seek");
        check(SpaceRules.remaining(40,48,8)==0,"Insufficient width clamps to zero");
        check(SpaceRules.remaining(-5,1)==0,"Negative width clamps to zero");
        check(SpaceRules.remaining(100,-10,20)==80,"Invalid reserved width ignored");
        check(SpaceRules.gapBeforeCard(true,12)==12,"Exactly one gap between adjacent cards");
        check(SpaceRules.gapBeforeCard(false,12)==0,"First card does not acquire redundant gap");
        check(SpaceRules.gapBeforeCard(true,-1)==0,"Negative spacing rejected");
    }
}
