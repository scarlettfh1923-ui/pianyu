package com.pianyu.notes;
/** Separable box passes approximate Gaussian blur, without sparse sampling or refraction. */
final class FrostRules {
    static int radius(int dpPixels,int viewWidth,int bitmapWidth){return Math.max(1,Math.min(32,Math.round(dpPixels*bitmapWidth/(float)Math.max(1,viewWidth)/2f)));}
    static void blur(int[] pixels,int[] scratch,int w,int h,int r){if(w<1||h<1||r<1||pixels.length<w*h||scratch.length<w*h)throw new IllegalArgumentException("invalid frost buffer");for(int pass=0;pass<3;pass++){axis(pixels,scratch,w,h,r,false);axis(scratch,pixels,w,h,r,true);}}
    private static void axis(int[] src,int[] dst,int w,int h,int r,boolean vertical){int lines=vertical?w:h,n=vertical?h:w,stride=vertical?w:1,span=2*r+1;for(int line=0;line<lines;line++){int base=vertical?line:line*w;int red=0,green=0,blue=0;for(int j=-r;j<=r;j++){int c=src[base+Math.max(0,Math.min(n-1,j))*stride];red+=(c>>16)&255;green+=(c>>8)&255;blue+=c&255;}for(int i=0;i<n;i++){dst[base+i*stride]=0xff000000|((red/span)<<16)|((green/span)<<8)|(blue/span);int a=src[base+Math.max(0,i-r)*stride],b=src[base+Math.min(n-1,i+r+1)*stride];red+=((b>>16)&255)-((a>>16)&255);green+=((b>>8)&255)-((a>>8)&255);blue+=(b&255)-(a&255);}}}
    private FrostRules(){}
}
