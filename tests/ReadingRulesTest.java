package com.pianyu.notes;
public final class ReadingRulesTest {
    private static void check(boolean result,String name){if(!result)throw new AssertionError(name);System.out.println("PASS "+name);}
    public static void main(String[] args){
        check(ReadingRules.width(360,560)==360,"Phone reading width unchanged");
        check(ReadingRules.width(900,560)==560,"Wide reading column capped");
        check(ReadingRules.width(0,560)==0&&ReadingRules.width(-1,560)==0,"Reading width invalid sizes clamped");
        check(ReadingRules.fontHeader(new byte[]{0,1,0,0},4),"TTF signature accepted");
        check(ReadingRules.fontHeader(new byte[]{'O','T','T','O'},4),"OTF signature accepted");
        check(!ReadingRules.fontHeader(new byte[]{'t','t','c','f'},4),"Font collections rejected");
        check(!ReadingRules.fontHeader(new byte[]{'P','K',3,4},4),"Archive rejected as font");
        check(!ReadingRules.fontHeader(new byte[]{0,1},2),"Truncated signature rejected");
        check(!ReadingRules.allowedFontSize(11)&&ReadingRules.allowedFontSize(12),"Font lower bound");
        check(ReadingRules.allowedFontSize(ReadingRules.MAX_FONT_BYTES)&&!ReadingRules.allowedFontSize((long)ReadingRules.MAX_FONT_BYTES+1),"Font upper bound");
        check(ReadingRules.visibleOffset(100,60)==60&&ReadingRules.visibleOffset(30,60)==30,"Reading focus offset clamped");
        check(ReadingRules.visibleOffset(-10,-5)==0,"Reading focus negative bounds clamped");
        check(ReadingRules.transitionBounds(300,200,360,640),"Valid card transition geometry");
        check(!ReadingRules.transitionBounds(361,200,360,640)&&!ReadingRules.transitionBounds(0,200,360,640),"Invalid transition geometry rejected");
    }
}
