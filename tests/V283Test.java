package com.pianyu.notes;
import java.util.*;
final class V283Test {
 static void check(boolean b,String n){if(!b)throw new AssertionError(n);System.out.println("PASS v2.8.3: "+n);}
 public static void main(String[] args){
  String text="## 思想概览\n一句概括\n\n这是摘要。\n\n## 思想线索\n- 自由｜社会条件 [笔记 2] [笔记 999]\n- 技术｜新问题 [笔记 3]\n- 无来源｜不能展示\n\n# 完整文章\n正文。\n## 小标题\n> 引用 [笔记 2]";
  String cleaned=InsightPresentation.verified(text,Set.of(2L,3L));var p=InsightPresentation.parse("洞察范围 · 2026-10-25 至 2026-11-24\n2 则笔记\n\n"+cleaned);
  check(p.title().equals("一句概括")&&p.summary().equals("这是摘要。"),"structured overview");check(p.threads().size()==2&&p.threads().get(0).ids().equals(List.of(2L)),"invalid and missing references excluded");check(!p.article().contains("思想线索")&&p.article().contains("# 完整文章"),"article separated from index");check(p.count()==2&&!p.automatic()&&p.range().startsWith("2026"),"manual metadata");
  var counted=InsightPresentation.parse("洞察范围 · 2026-11-01 至 2026-11-25\n2 则笔记 · 123 字\n\n"+cleaned);check(counted.count()==2&&counted.article().contains("123 字")&&counted.threads().size()==2,"manual word count metadata preserved");
  var legacy=InsightPresentation.parse("# 老标题\n\n老正文\n## 小标题");check(legacy.title().equals("老标题")&&legacy.threads().isEmpty()&&legacy.article().contains("老正文"),"legacy no fabricated threads");
  var auto=InsightPresentation.parse("周期回顾 · 2026-10-01 至 2026-10-31\n23 则笔记 · 999 字\n\n```markdown\n"+text+"\n```");check(auto.automatic()&&auto.count()==23&&auto.threads().size()==2,"automatic metadata and wrapped result");
  var layered=InsightPresentation.parse("洞察范围 · 全部截至 2026-11-24\n2 则笔记\n\n分层洞察 · 2 个分段（摘要可能遗漏细节）\n\n"+cleaned);check(layered.article().contains("摘要可能遗漏细节")&&layered.threads().size()==2,"layered warning retained");
  var malformed=InsightPresentation.parse("## 思想概览\n没有明确的分隔\n## 思想线索\n- 错误\n# 标题\n内容");check(malformed.article().contains("没有明确的分隔")&&malformed.threads().isEmpty(),"malformed envelope preserves readable content");
  check(InsightPresentation.ids("[笔记 2] [笔记 2] [笔记 999999999999999999999999] [笔记 3]").equals(List.of(2L,3L)),"reference dedup and overflow");
  check(InsightPresentation.shorten("甲😀乙",2).equals("甲😀…"),"unicode truncation");
  int[] flat=new int[15];Arrays.fill(flat,0xffabcdef);FrostRules.blur(flat,new int[15],5,3,4);check(Arrays.stream(flat).allMatch(x->x==0xffabcdef),"flat tone unchanged");
  int[] stripe=new int[81*21];for(int y=0;y<21;y++)for(int x=0;x<81;x++)stripe[y*81+x]=x%2==0?0xff000000:0xffffffff;FrostRules.blur(stripe,new int[stripe.length],81,21,5);int lo=255,hi=0;for(int x=20;x<61;x++){int v=stripe[10*81+x]&255;lo=Math.min(lo,v);hi=Math.max(hi,v);}check(hi-lo<=2,"high frequency text stripe suppressed");
  int[] step=new int[81*21];for(int y=0;y<21;y++)for(int x=0;x<81;x++)step[y*81+x]=x<40?0xff000000:0xffffffff;FrostRules.blur(step,new int[step.length],81,21,5);check((step[0]&255)==0&&(step[80]&255)==255&&(step[40]&255)>0&&(step[40]&255)<255,"low-frequency tone and smooth transition");check(FrostRules.radius(80,1000,250)==10,"density and sample scaling");
 }
}
