package com.pianyu.notes;
/** Device-independent reading geometry and font-file limits. */
final class ReadingRules {
    static final int MAX_FONT_BYTES=32*1024*1024;
    static int width(int available,int maximum){return Math.max(0,Math.min(available,maximum));}
    static boolean fontHeader(byte[] b,int n){return n>=4&&((b[0]==0&&b[1]==1&&b[2]==0&&b[3]==0)||(b[0]=='O'&&b[1]=='T'&&b[2]=='T'&&b[3]=='O'));}
    static boolean allowedFontSize(long n){return n>=12&&n<=MAX_FONT_BYTES;}
    static int visibleOffset(int x,int max){return Math.max(0,Math.min(x,Math.max(0,max)));}
    static boolean transitionBounds(int w,int h,int viewportWidth,int viewportHeight){return w>0&&h>0&&viewportWidth>0&&viewportHeight>0&&w<=viewportWidth&&h<=viewportHeight;}
    private ReadingRules(){}
}
