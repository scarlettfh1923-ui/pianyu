package com.pianyu.notes;

public final class Release594Test {
    public static void main(String[] args){
        for(int p=-1;p<20;p++){
            boolean valid=(p>=0&&p<=5)||(p>=10&&p<=14);
            if(InsightPresentation.supportsPeriod(p)!=valid)throw new AssertionError("period "+p);
        }
        if(!ArchiveInput.withinEntryLimit(9999,1)||ArchiveInput.withinEntryLimit(5001,5000)
                ||ArchiveInput.withinEntryLimit(Integer.MAX_VALUE,1))throw new AssertionError("ZIP capacity");
        if(ArchiveInput.imageName("../aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee.png")
                ||!ArchiveInput.imageName("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee.png"))throw new AssertionError("image paths");
        String raw="# 标题\n## 思想概览\n概括\n\n摘要\n## 思想线索\n- 线索｜正文 [笔记 1]\n# 文章\n正文";
        var p=InsightPresentation.parse(raw);
        if(!p.title().equals("标题")||p.threads().size()!=1||!p.article().contains("正文"))throw new AssertionError("header");
        if(!InsightPresentation.parse("## 思想概览\n只有概览").article().contains("只有概览"))throw new AssertionError("truncated output");
        System.out.println("PASS 5.9.4 archive limits, modes, image paths and insight fallback");
    }
}
