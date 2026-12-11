package com.pianyu.notes;
public final class LiquidRulesTest {
    static void check(boolean b,String n){if(!b)throw new AssertionError(n);System.out.println("PASS "+n);}
    public static void main(String[] args){
        check(LiquidRules.radius(100,40,30)==20,"lens radius bounded by height");
        check(LiquidRules.radius(0,40,30)==0,"empty lens guarded");
        check(LiquidRules.distance(0,0,200,60,24)==-30,"lens center inside");
        check(LiquidRules.distance(100,0,200,60,24)==0,"lens side boundary");
        check(LiquidRules.distance(0,30,200,60,24)==0,"lens upper boundary");
        check(LiquidRules.distance(100,30,200,60,24)>0,"corner outside rounded lens");
        check(LiquidRules.shift(0)==LiquidRules.LENS_SHIFT,"bounded edge displacement");
        check(LiquidRules.shift(-10)==0&&LiquidRules.shift(10)==0,"no displacement beyond edge band");
        check(LiquidRules.shift(-5)==LiquidRules.shift(5),"symmetric displacement envelope");
        check(LiquidRules.shift(4)<LiquidRules.shift(2),"displacement decays away from edge");
        check(LiquidRules.SAMPLE_PAD>LiquidRules.LENS_BAND+LiquidRules.LENS_SHIFT,"padded sampling covers displacement");
    }
}
