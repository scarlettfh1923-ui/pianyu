package com.pianyu.notes;
/** Testable geometry for the bounded local liquid lens, in dp. */
final class LiquidRules {
    static final float LENS_BAND=10f, LENS_SHIFT=7f, MAX_LIGHT=.10f;
    static final int SAMPLE_PAD=32, REFRESH_MS=48;
    static float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    static float radius(float w,float h,float r){return Math.max(0,Math.min(r,Math.min(w,h)*.5f));}
    static float distance(float x,float y,float w,float h,float r){r=radius(w,h,r);float qx=Math.abs(x)-w*.5f+r,qy=Math.abs(y)-h*.5f+r;return (float)Math.hypot(Math.max(qx,0),Math.max(qy,0))+Math.min(Math.max(qx,qy),0)-r;}
    static float edge(float distance){return 1-clamp(Math.abs(distance)/LENS_BAND,0,1);}
    static float shift(float distance){float e=edge(distance);return LENS_SHIFT*e*e;}
    private LiquidRules(){}
}
