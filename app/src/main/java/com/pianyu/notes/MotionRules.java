package com.pianyu.notes;
/** Pure damped step response. Subtle tactile spring overshoot (4-6%), never rubbery. */
final class MotionRules {
    enum Spring { QUICK(.68,1.045), SOFT(.65,1.052), CAPTURE(.62,1.06); final double damping,cap; Spring(double d,double c){damping=d;cap=c;} }
    static float spring(float t,Spring s){
        if(t<=0)return 0;if(t>=1)return 1;
        double z=s.damping, w=10, wd=w*Math.sqrt(1-z*z), time=t;
        double response=1-Math.exp(-z*w*time)*(Math.cos(wd*time)+z*w/wd*Math.sin(wd*time));
        double end=1-Math.exp(-z*w)*(Math.cos(wd)+z*w/wd*Math.sin(wd));
        return (float)Math.max(0,Math.min(s.cap,response/end));
    }
    static float breath(long ms,int period,boolean enabled){return enabled?(float)(.5-.5*Math.cos(2*Math.PI*Math.floorMod(ms,period)/period)):0;}
    static float sourceScale(int from,int to){return to<=0?1:Math.max(.18f,Math.min(1f,(float)from/to));}
    static float shift(float from,float to,int max){return Math.max(-max,Math.min(max,from-to));}
    private MotionRules(){}
}
