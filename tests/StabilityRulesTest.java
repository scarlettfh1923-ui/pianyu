package com.pianyu.notes;
import java.util.*;
public class StabilityRulesTest {
 static int checks;
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;System.out.println("PASS "+label);}
 public static void main(String[] args)throws Exception{
  check(StabilityRules.current("原文","原文",false),"AI result may attach to matching live body");
  check(!StabilityRules.current("原文","已修改",false),"late AI result rejected after edit");
  check(!StabilityRules.current("原文","原文",true),"late AI result rejected in trash");
  check(!StabilityRules.current(null,"原文",false),"missing expected snapshot rejected");
  check(!StabilityRules.meaningful(" \t\n\u00a0\u2007\u202f\u3000"),"Unicode whitespace is not meaningful note content");
  check(StabilityRules.meaningful("　字　"),"real text retained beside wide spaces");
  check(StabilityRules.meaningful("😀"),"emoji-only notes are valid");
  check(StabilityRules.durationFromWav(44)==0,"empty WAV duration");
  check(StabilityRules.durationFromWav(32044)==1000,"duration recovered from actual PCM size");
  check(StabilityRules.durationFromWav(44+600L*32000)==600000,"ten-minute WAV duration");
  String a=StabilityRules.excerpt("甲😀中间😀乙",2,2);
  check(a.equals("甲\n[中间略]\n乙"),"AI excerpt never slices surrogate pair");
  check(StabilityRules.excerpt("短文字",3,3).equals("短文字"),"short note stays unchanged");
  Map<String,String> cache=new HashMap<>();MemoryPlan.Cache c=new MemoryPlan.Cache(){public String get(String k){return cache.get(k);}public void put(String k,String v){cache.put(k,v);}};
  int[] callbacks={0};boolean stopped=false;
  try{MemoryPlan.analyze(List.of("一","二"),"mock","final",(prompt,input)->"摘要",c,(calls,hits)->{if(++callbacks[0]==2)throw new IllegalStateException("cancelled");},10);}catch(IllegalStateException e){stopped=e.getMessage().equals("cancelled");}
  check(stopped&&cache.isEmpty(),"cancel after model response prevents cache write and next request");
  check(MemoryPlan.chunks(List.of(new MemoryPlan.Entry(1,"x","　\u00a0"))).isEmpty(),"blank Unicode note skipped by insight pipeline");
  System.out.println("PASS stability rules: "+checks+" checks");
 }
}
