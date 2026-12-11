package com.pianyu.notes;
final class V23Test {
 static void check(boolean b,String n){if(!b)throw new AssertionError(n);System.out.println("PASS "+n);}
 public static void main(String[] args){
  GlassGrade[] g=GlassGrade.values();
  check(g.length==4,"four coverage presets");
  for(int i=1;i<g.length;i++){check(g[i].blur>g[i-1].blur,"ordered blur "+g[i]);check(g[i].elevation>g[i-1].elevation,"ordered elevation "+g[i]);check(g[i].opacity()>g[i-1].opacity(),"ordered tint opacity "+g[i]);}
  for(GlassGrade grade:g)check((grade.solid>>>24)==255,"opaque fallback "+grade);
  for(MotionRules.Spring s:MotionRules.Spring.values()){
   float max=0,min=1;for(int i=0;i<=1000;i++){float v=MotionRules.spring(i/1000f,s);max=Math.max(max,v);min=Math.min(min,v);}
   check(min>=0&&max<=s.cap+1e-6&&max>1,"bounded spring "+s);
   check(MotionRules.spring(0,s)==0&&MotionRules.spring(1,s)==1,"exact spring endpoints "+s);
  }
  check(MotionRules.breath(0,3000,true)==0&&MotionRules.breath(1500,3000,true)==1&&MotionRules.breath(3000,3000,true)==0,"breath continuous periodic endpoints");
  check(MotionRules.breath(1500,3000,false)==0,"reduced motion breath static");
  check(MotionRules.sourceScale(60,300)==.2f,"composer height to capture scale");
  check(MotionRules.sourceScale(0,300)==.18f&&MotionRules.sourceScale(1000,300)==1&&MotionRules.sourceScale(100,0)==1,"source scale bounded with invalid geometry");
  check(MotionRules.shift(400,100,200)==200&&MotionRules.shift(100,400,200)==-200,"source shift bounded");
 }
}
