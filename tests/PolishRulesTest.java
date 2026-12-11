package com.pianyu.notes;
import java.util.Arrays;
import static com.pianyu.notes.DesignTokens.*;
final class PolishRulesTest {
    static void check(boolean pass,String name){if(!pass)throw new AssertionError(name);System.out.println("PASS "+name);}
    public static void main(String[] args){
        check(Arrays.equals(PolishRules.actionOrder(true,true,false),new int[]{-2,-1}),"Confirm order cancel then positive");
        check(Arrays.equals(PolishRules.actionOrder(true,true,true),new int[]{-3,-2,-1}),"Third action distinct above main pair");
        check(Arrays.equals(PolishRules.actionOrder(false,true,false),new int[]{-1}),"One action retains callback order");
        check(PolishRules.actionOrder(false,false,false).length==0,"Progress dialog has no invented action");
        check(PolishRules.symmetricWidth(320,48,96)==128,"Title centered with asymmetric actions");
        check(PolishRules.symmetricWidth(320,48,0)==224,"Title centered with only back action");
        check(PolishRules.symmetricWidth(20,48,48)==0,"Constrained title never has negative width");
        check(PolishRules.centeredOffset(48,20)==14,"Mixed-height controls share center axis");
        check(PolishRules.centeredOffset(20,48)==0,"Constrained control offset is nonnegative");
        check(PolishRules.centerMessage("这则笔记可恢复。"),"Short dialog text centered");
        check(!PolishRules.centerMessage("一\n二")&&!PolishRules.centerMessage("字".repeat(61)),"Long and multiline explanations stay reading aligned");
        check(CONTROL>=48&&DIALOG_BUTTON_VISIBLE==42&&CONTROL-DIALOG_BUTTON_VISIBLE==6,"Compact visible button with full touch target");
        check(ICON==20&&NAV_ICON==20&&STROKE>=1.5f&&STROKE<=1.75f,"Icon scale and stroke in polish range");
        check(DIALOG_MAX_WIDTH==320&&DIALOG_RADIUS==22&&RADIUS==16&&SMALL_RADIUS==10,"Shared surface proportions");
        int[][] pairs={{SOFT_ACCENT_INK,TINT},{ERROR,ERROR_TINT},{AMBER_INK,AMBER_TINT},{AI_INK,AI_TINT},{SECOND,SOFT_NEUTRAL},{INK,CARD}};
        for(int i=0;i<pairs.length;i++)check(PolishRules.contrast(pairs[i][0],pairs[i][1])>=4.5,"Semantic text contrast >= 4.5:1 pair "+(i+1));
    }
}
