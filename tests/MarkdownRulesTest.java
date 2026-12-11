package com.pianyu.notes;
import java.util.*;
final class MarkdownRulesTest {
    static void check(boolean b,String name){if(!b)throw new AssertionError(name);System.out.println("PASS Markdown: "+name);}
    static String text(List<MarkdownRules.Part> p){StringBuilder b=new StringBuilder();for(MarkdownRules.Part x:p)b.append(x.text());return b.toString();}
    public static void main(String[] args){
        var a=MarkdownRules.blocks("# 标题\n\n## 小标题\n> 引用\n- 列表\n1. 顺序\n---",true);
        check(a.get(0).kind()==MarkdownRules.Kind.H1&&a.get(0).text().equals("标题"),"一级标题");
        check(a.get(2).kind()==MarkdownRules.Kind.H2,"二级标题");
        check(a.get(3).kind()==MarkdownRules.Kind.QUOTE&&a.get(3).text().equals("引用"),"引用");
        check(a.get(4).kind()==MarkdownRules.Kind.BULLET&&a.get(5).kind()==MarkdownRules.Kind.NUMBER,"列表");
        check(a.get(6).kind()==MarkdownRules.Kind.RULE,"分隔线");
        check(MarkdownRules.blocks("#标签\nC#\n# C#",false).get(2).text().equals("C#"),"井号与 C# 保持");
        check(MarkdownRules.blocks("#标签",false).get(0).kind()==MarkdownRules.Kind.TEXT,"标签不是标题");
        check(MarkdownRules.blocks("# 标题 ##",true).get(0).text().equals("标题"),"标题尾部标记");
        check(text(MarkdownRules.inline("**加粗** 与 `a*b`" )).equals("加粗 与 a*b"),"加粗和行内代码");
        check(text(MarkdownRules.inline("a_b_c 与 2*3" )).equals("a_b_c 与 2*3"),"普通符号不丢失");
        check(text(MarkdownRules.inline("\\*字面星号" )).equals("*字面星号"),"转义符");
        check(MarkdownRules.blocks("```java\n\n# 不解析\n```",true).get(0).text().equals("\n# 不解析"),"代码块保留内容和空行");
        check(MarkdownRules.blocks("| A | B |\n|---|---|\n| 1 | 2 |",true).get(0).kind()==MarkdownRules.Kind.TABLE,"表格识别");
        check(MarkdownRules.tableRows("| A | B |\n| 1 | 2 |").get(1)[1].equals("2"),"表格单元格");
        check(text(MarkdownRules.inline("[网站](https://example.com)" )).equals("网站 (https://example.com)"),"安全链接显示");
        check(text(MarkdownRules.inline("[来源 笔记 2]" )).equals("[来源 笔记 2]"),"来源原样保存");
        check(text(MarkdownRules.inline("<script>abc</script>" )).equals("<script>abc</script>"),"HTML 仅文本");
        check(MarkdownRules.blocks("```markdown\n# 标题\n## 小标题\n```",true).get(0).kind()==MarkdownRules.Kind.H1,"整篇 Markdown 包装围栏自动解包");
        check(MarkdownRules.blocks("##小标题",true).get(0).kind()==MarkdownRules.Kind.H2,"AI 紧贴标题井号兼容");
        check(MarkdownRules.blocks("##小标题",false).get(0).kind()==MarkdownRules.Kind.TEXT,"普通笔记紧贴井号不误改");
        check(MarkdownRules.blocks("周期回顾 · 2026-11-01 至 2026-11-07\n8 则笔记 · 600 字\n\n```markdown\n# 标题\n> 引用\n```",true).get(3).kind()==MarkdownRules.Kind.H1,"周期回顾元信息后的 Markdown 围栏");
        check(MarkdownRules.blocks("分层洞察 · 2 个分段\n\n```md\n## 小标题\n```",true).get(2).kind()==MarkdownRules.Kind.H2,"分层洞察元信息后的 Markdown 围栏");
        check(MarkdownRules.blocks("普通文字\n\n```markdown\n# 代码示例\n```",true).get(2).kind()==MarkdownRules.Kind.CODE,"普通前言后的真实代码块不解包");
        var quotes=MarkdownRules.blocks("正文\n\n> 第一行\n> 第二行\n\n**重要判断**",true);
        check(quotes.stream().filter(x->x.kind()==MarkdownRules.Kind.QUOTE).count()==1,"连续引用合并为同一引用块");
        check(quotes.stream().anyMatch(x->x.kind()==MarkdownRules.Kind.QUOTE&&x.text().equals("第一行\n第二行")),"多行引用内容保留");
        check(MarkdownRules.inline("**重要判断**").get(0).style()==MarkdownRules.Style.BOLD,"洞察重点句加粗解析");
        check(MarkdownRules.blocks("",true).size()==1,"空输入");
    }
}
