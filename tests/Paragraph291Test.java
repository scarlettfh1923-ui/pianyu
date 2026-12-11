package com.pianyu.notes;
import java.util.*;
public class Paragraph291Test {
 public static void main(String[] args)throws Exception{
  String raw=FlomoInput.text("<p>甲</p><p></p><p>乙</p>");
  if(!raw.equals("甲\n\n\n\n乙"))throw new AssertionError("legacy storage compatibility");
  List<MarkdownRules.Block> b=MarkdownRules.blocks(raw,false);
  if(b.stream().filter(MarkdownRules::blankParagraph).count()!=3)throw new AssertionError("blank recognition");
  if(b.stream().filter(x->!MarkdownRules.blankParagraph(x)).count()!=2)throw new AssertionError("text preservation");
  if(!MarkdownRules.blankParagraph(new MarkdownRules.Block(MarkdownRules.Kind.TEXT,"\u00a0")))throw new AssertionError("nbsp");
  if(MarkdownRules.blankParagraph(new MarkdownRules.Block(MarkdownRules.Kind.CODE,"")))throw new AssertionError("code preservation");
  System.out.println("PASS legacy paragraph storage, blank classification, text and code preservation");
 }
}
