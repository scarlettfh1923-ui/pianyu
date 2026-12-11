package com.pianyu.notes;
import java.util.*;
public final class ThemeEvolutionTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Thought.Theme a=new Thought.Theme(1,"生活片段",2,4,10,40);
  check(a.olderPercent()==20&&a.newerPercent()==10&&a.category().equals("记录占比下降"));
  Thought.Theme b=new Thought.Theme(2,"人工智能",0,3,10,40);
  check(b.category().equals("新近出现"));
  Thought.Theme c=new Thought.Theme(3,"文学作品",1,0,10,40);
  check(c.category().equals("近期未记录"));
  check(Thought.compareThemes(Arrays.asList(a,b,c),2).size()==2);
  check(Thought.compareThemes(Arrays.asList(a,b,c),0).isEmpty());
  System.out.println("PASS theme evolution percentages and classification");
 }
}
