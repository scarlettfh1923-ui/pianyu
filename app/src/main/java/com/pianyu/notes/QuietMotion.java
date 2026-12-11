package com.pianyu.notes;
/** Pure UI signal calculations. No audio samples are persisted here. */
final class QuietMotion {
    static float level(short[] samples,int count){if(samples==null||count<=0||count>samples.length)return 0;double sum=0;for(int i=0;i<count;i++){double v=samples[i]/32768.0;sum+=v*v;}return (float)Math.min(1,Math.sqrt(sum/count)*3);}
    static float smooth(float prior,float current){return Math.max(0,Math.min(1,prior*.55f+current*.45f));}
}
