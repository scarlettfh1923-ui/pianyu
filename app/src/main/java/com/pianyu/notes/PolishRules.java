package com.pianyu.notes;
/** Pure layout policy: testable without Android. */
final class PolishRules {
    static boolean centerMessage(String text){return text!=null&&!text.contains("\n")&&text.codePointCount(0,text.length())<=60;}
    static int symmetricWidth(int total,int left,int right){return Math.max(0,total-2*Math.max(Math.max(0,left),Math.max(0,right)));}
    static int centeredOffset(int available,int child){return Math.max(0,(available-child)/2);}
    static int[] actionOrder(boolean negative,boolean positive,boolean neutral){
        int[] order=new int[(negative?1:0)+(positive?1:0)+(neutral?1:0)];int i=0;
        if(neutral)order[i++]=-3;if(negative)order[i++]=-2;if(positive)order[i]=-1;return order;
    }
    static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    private static double luminance(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    private static double channel(int c){double x=c/255d;return x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4);}
    private PolishRules(){}
}
