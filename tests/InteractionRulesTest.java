package com.pianyu.notes;
public final class InteractionRulesTest {
    private static void check(boolean result,String name){if(!result)throw new AssertionError(name);System.out.println("PASS "+name);}
    public static void main(String[] args){
        check(InteractionRules.scrollForAnchor(500,24,100,true)==524,"Anchor retains offset after insertion above");
        check(InteractionRules.scrollForAnchor(500,-12,100,true)==488,"Anchor retains preceding gap");
        check(InteractionRules.scrollForAnchor(0,12,100,false)==100,"Missing anchor falls back to old offset");
        check(InteractionRules.scrollForAnchor(0,-20,-1,true)==0,"Anchor clamp at top");
        check(InteractionRules.scrollForAnchor(Integer.MAX_VALUE,100,0,true)==Integer.MAX_VALUE,"Anchor overflow guarded");
        check(InteractionRules.sheetOffset(-20,200)==0&&InteractionRules.sheetOffset(250,200)==200,"Sheet stays within gesture bounds");
        check(!InteractionRules.dismissSheet(10,300,72,1500,900,12),"Tap jitter never dismisses sheet");
        check(!InteractionRules.dismissSheet(50,300,72,200,900,12),"Short slow drag returns to resting position");
        check(InteractionRules.dismissSheet(95,300,72,0,900,12),"Long drag dismisses sheet");
        check(InteractionRules.dismissSheet(25,300,72,1200,900,12),"Downward fling dismisses sheet");
        check(!InteractionRules.dismissSheet(25,300,72,-1200,900,12),"Upward fling does not dismiss short drag");
        check(!InteractionRules.dismissSheet(100,0,72,1200,900,12),"Unmeasured sheet cannot commit swipe");
        check(InteractionRules.bottomInset(24,300)==300&&InteractionRules.bottomInset(24,0)==24,"Keyboard and navigation insets never stack");
        check(InteractionRules.bottomInset(-1,-2)==0,"Invalid negative insets guarded");
        for(int mask=0;mask<8;mask++)check(InteractionRules.showPrimaryNavigation((mask&1)!=0,(mask&2)!=0,(mask&4)!=0)==(mask==0),"Primary navigation visibility state "+mask);
        NavigationState nav=new NavigationState();nav.anchor(42,-8);nav.reset(1);check(nav.anchorId()==42&&nav.anchorRelative()==-8,"Other tabs preserve home reading anchor");nav.reset(0);check(nav.anchorId()==0&&nav.anchorRelative()==0,"Home filter reset clears reading anchor");nav.anchor(-1,30);check(nav.anchorId()==0&&nav.anchorRelative()==0,"Invalid anchor clears relative offset");
    }
}
