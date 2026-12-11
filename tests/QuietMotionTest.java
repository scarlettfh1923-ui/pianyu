package com.pianyu.notes;
public final class QuietMotionTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+s);}
    public static void main(String[] args){check(QuietMotion.level(new short[]{0,0},2)==0,"Silent microphone yields zero level");check(QuietMotion.level(new short[]{32767,-32768},2)==1,"Loud signal bounded");check(QuietMotion.level(new short[]{1024,-1024},2)>.09f,"Quiet real signal visible");check(QuietMotion.level(new short[]{1000},2)==0,"Invalid sample count guarded");check(QuietMotion.level(null,0)==0,"Null input guarded");check(QuietMotion.smooth(0,1)>.4f&&QuietMotion.smooth(0,1)<.5f,"Envelope rises softly");check(QuietMotion.smooth(1,0)>.5f&&QuietMotion.smooth(1,0)<.6f,"Envelope decays softly");check(QuietMotion.smooth(1,10)==1,"Envelope clamped");}
}
