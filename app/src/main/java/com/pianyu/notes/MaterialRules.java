package com.pianyu.notes;

/** Pure geometry and bounded-sampling policy, testable without Android. */
final class MaterialRules {
    static boolean expansionVisible(boolean expanded,int lines,boolean ellipsis){return expanded?lines>DesignTokens.PREVIEW_LINES:ellipsis;}
    static int sampleSize(int px){return Math.max(1,Math.min(DesignTokens.GLASS_SAMPLE_MAX,(int)Math.ceil(px/(double)DesignTokens.GLASS_SAMPLE_DIVISOR)));}
    static int bottomInset(boolean visible,int measured,int viewport){return visible?Math.max(0,Math.min(measured,viewport)):0;}
    private MaterialRules(){}
}
