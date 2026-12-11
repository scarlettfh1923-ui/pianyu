package com.pianyu.notes;
import java.util.*;
import java.util.regex.*;
/** A backward-compatible textual envelope: legacy articles remain readable, new ones carry real AI indexes and multi-mode insight metadata. */
final class InsightPresentation {
    static final int PERIOD_SINGLE=10, PERIOD_QUERY=11, PERIOD_TAG=12, PERIOD_BOOK=13, PERIOD_CUSTOM=14;
    static final String FORMAT="\n在完整 Markdown 随笔前按以下固定格式给出索引（不要代码围栏）：\n## 思想概览\n一句温润而有辨识度的概括（不超过35字）\n\n50至80字导语摘要\n\n## 思想线索\n- 线索标题｜一句解释 [笔记 数字ID] [笔记 数字ID]\n（最多3条，各自必须引用确实支持该判断的输入笔记；内容不足或无输入笔记时可少写或不写，禁止杜撰）\n\n# 文章标题\n约1000至1300字娓娓道来的深度随笔，使用二级小标题；选取真正值得停顿的洞见句用 **加粗**（通常2至4处，不强求）；仅当笔记原话可逐字核实时，使用独立的 > 引用块（最多2处，允许0处），不得把改写或AI总结伪装成原话。正文不输出笔记编号，证据仅放在上述索引。";
    private static final Pattern REF=Pattern.compile("\\[笔记\\s+(\\d+)\\]");
    private static final Pattern AUTO=Pattern.compile("^周期回顾 · ([^\\n]+)\\n(\\d+) 则笔记 · [^\\n]+\\n\\n");
    private static final Pattern MANUAL=Pattern.compile("^(?:洞察范围|单篇深挖|命题追问|主题纵深|笔记本漫谈) · ([^\\n]+)\\n(\\d+) 则笔记(?: · [^\\n]+)?\\n\\n");
    private static final Pattern H2_OVERVIEW=Pattern.compile("(?m)^##\\s+思想概览\\s*$");
    private static final Pattern H2_THREADS=Pattern.compile("(?m)^##\\s+思想线索\\s*$");
    private static final Pattern H2_LEAD=Pattern.compile("(?m)^##\\s+导语\\s*$");
    private static final Pattern ANY_HEADING=Pattern.compile("(?m)^#{1,2}\\s+[^\\n]+$");
    record Thread(String title,String description,List<Long> ids){}
    record Presentation(String title,String summary,String article,String range,int count,boolean automatic,List<Thread> threads){}
    static List<Long> ids(String s){LinkedHashSet<Long> out=new LinkedHashSet<>();Matcher m=REF.matcher(s);while(m.find()&&out.size()<30){try{long id=Long.parseLong(m.group(1));if(id>0)out.add(id);}catch(NumberFormatException ignored){}}return Collections.unmodifiableList(new ArrayList<>(out));}
    static String verified(String text,Set<Long> allowed){Matcher m=REF.matcher(text);StringBuffer b=new StringBuffer();while(m.find()){boolean ok=false;try{ok=allowed.contains(Long.parseLong(m.group(1)));}catch(NumberFormatException ignored){}m.appendReplacement(b,Matcher.quoteReplacement(ok?m.group():"（来源待核实）"));}m.appendTail(b);return b.toString();}
    static String focus(int p){return switch(p){
        case 0->"聚焦近一周的生活片段、心境起伏与悬而未决的小念头，由此慢慢聊开。";
        case 1->"回顾近一个月的日常节奏、心境变化与新浮现的关切，并自然延展到更深层的思考。";
        case 2->"对照近三个月的生活切面、反复回响的主题，以及行动与观念之间的呼应与拉扯。";
        case 3->"站在半年的尺度上，凝视生活、关系与内在关切的潜移默化，并往更宽阔的人生哲学里聊开。";
        case 4->"梳理这一年的轨迹、转折与价值重心，以真实记录为锚，谈谈时间沉淀下来的东西。";
        default->"回望长期的记录脉络与思想演变，在不同时期的声音之间建立对话。";
    };}
    static String focusSingle(){return "这是一次「单篇深挖」夜谈：把这一则笔记当作推开一扇门的钥匙，先细读字面背后的心境、微妙张力与未尽之意，再顺着它引出的核心命题向哲学、文学或人生经验深处自然发散，陪用户聊透它。";}
    static String focusQuery(String question){return "这是一次「命题追问」对谈，用户此刻最想聊的问题是：「"+question+"」。请先从提供的跨时间线笔记中串起用户自己关于这个命题的思考暗线、矛盾或演变，再跳出笔记本身，结合更广阔的哲学与生活视角与用户娓娓深聊。若未提供任何笔记，则明确说明这是直接围绕命题的自由对谈，不捏造笔记经历。";}
    static String focusTag(String tagName){return "这是一次围绕主题「#"+tagName+"」的纵深漫谈：沿着时间观察用户在这个主题上反复触碰的关切与心境变化，再跳出个案，聊聊这个主题在更长远的人生图景里意味着什么。";}
    static String focusBook(String bookName){return "这是一次围绕笔记本「"+bookName+"」的整体漫谈：捕捉这一块生活或思考切片的底层节奏与心境底色，并顺势展开温和而有深度的延伸思考。";}
    static String focusCustom(String range){return "这是一次跨越「"+range+"」的自定义区间回望：以这段时间的真实记录为起点，捕捉其中的主旋律与潜台词，并自然发散到更广阔的生命思考。";}
    static String modeLabel(int period,boolean automatic){
        if(automatic)return period==0?"自动周回顾":"自动月总结";
        return switch(period){
            case PERIOD_SINGLE->"单篇深挖";
            case PERIOD_QUERY->"命题追问";
            case PERIOD_TAG->"主题纵深";
            case PERIOD_BOOK->"笔记本漫谈";
            case PERIOD_CUSTOM->"区间回望";
            default->(period>=0&&period<Core.PERIODS.length?Core.PERIODS[period]:"历史")+"洞察";
        };
    }
    /** Maps each insight mode to one of the 4 Bold Color-Blocking semantic slots (0=Klein Blue, 1=Vermilion, 2=Emerald, 3=Electric Violet). */
    static int modeColor(int period,boolean automatic){
        if(automatic)return 0;
        return switch(period){
            case PERIOD_SINGLE->1;
            case PERIOD_QUERY->3;
            case PERIOD_TAG->2;
            case PERIOD_BOOK,PERIOD_CUSTOM->0;
            default->0;
        };
    }
    private static List<Thread> parseThreads(String block){
        List<Thread> out=new ArrayList<>();
        for(String line:block.split("\n")){
            if(out.size()>=3)break;
            String item=line.trim();
            if(item.startsWith("- ")||item.startsWith("* ")||item.startsWith("• "))item=item.substring(2).trim();
            else continue;
            int split=item.indexOf('｜');
            if(split<1)split=item.indexOf('|');
            if(split<1)continue;
            List<Long> refs=ids(item);
            String tTitle=item.substring(0,split).trim();
            String desc=REF.matcher(item.substring(split+1)).replaceAll("").trim();
            if(!refs.isEmpty()&&!tTitle.isEmpty()&&!desc.isEmpty())out.add(new Thread(shorten(plain(tTitle),70),plain(desc),refs));
        }
        return out;
    }
    private static int nextHeadingStart(String s,int from){
        Matcher m=ANY_HEADING.matcher(s);
        return m.find(from)?m.start():s.length();
    }
    static boolean supportsPeriod(int p){
        return (p>=0 && p<Core.PERIODS.length) || p==PERIOD_SINGLE || p==PERIOD_QUERY
                || p==PERIOD_TAG || p==PERIOD_BOOK || p==PERIOD_CUSTOM;
    }
    static Presentation parse(String raw){
        String s=raw.replace("\r\n","\n").trim(),range="",prefix="";int count=-1;boolean auto=false;
        Matcher m=AUTO.matcher(s);if(m.find()){auto=true;}else m=MANUAL.matcher(s);
        if(m.find(0)){range=m.group(1);try{count=Integer.parseInt(m.group(2));}catch(NumberFormatException ignored){}prefix=s.substring(0,m.end());s=s.substring(m.end());}
        if(s.startsWith("分层洞察 · ")){int i=s.indexOf("\n\n");if(i>=0){prefix+=s.substring(0,i+2);s=s.substring(i+2);}}
        if((s.startsWith("```markdown\n")||s.startsWith("```md\n")||s.startsWith("```\n"))&&s.endsWith("\n```"))s=s.substring(s.indexOf('\n')+1,s.length()-4).trim();

        String title="",summary="",article=s;
        List<Thread> threads=new ArrayList<>();

        // Handle optional leading # Title placed before ## 思想概览
        String work=s;
        if(work.startsWith("# ")){
            int nl=work.indexOf('\n');
            String firstH1=(nl>=0?work.substring(2,nl):work.substring(2)).trim();
            String rest=(nl>=0?work.substring(nl+1):"").trim();
            if(H2_OVERVIEW.matcher(rest).lookingAt()){
                title=firstH1;
                work=rest;
            }
        }

        Matcher ovM=H2_OVERVIEW.matcher(work);
        if(ovM.find()&&ovM.start()==0){
            int ovBodyStart=ovM.end();
            int ovBodyEnd=nextHeadingStart(work,ovBodyStart);
            String ovBody=work.substring(ovBodyStart,ovBodyEnd).trim();
            String[] ovParts=ovBody.split("\\n\\s*\\n",2);
            if(ovParts.length==2&&!Core.blank(ovParts[0])&&!Core.blank(ovParts[1])){
                if(title.isEmpty())title=ovParts[0].trim();
                summary=ovParts[1].trim();
            }else if(!Core.blank(ovBody)){
                summary=ovBody;
            }
            int cursor=ovBodyEnd;
            // Optional ## 思想线索 right after ## 思想概览
            Matcher thM=H2_THREADS.matcher(work);
            if(thM.find(cursor)&&thM.start()==cursor){
                int thEnd=nextHeadingStart(work,thM.end());
                threads=parseThreads(work.substring(thM.end(),thEnd));
                cursor=thEnd;
            }
            // Optional ## 导语 right after ## 思想线索: keep its first paragraph as complete lead-in (never truncated)
            Matcher ldM=H2_LEAD.matcher(work);
            if(ldM.find(cursor)&&ldM.start()==cursor){
                int ldEnd=nextHeadingStart(work,ldM.end());
                String ldBody=work.substring(ldM.end(),ldEnd).trim();
                String[] ldParts=ldBody.split("\\n\\s*\\n",2);
                String leadPara=ldParts[0].trim();
                if(!Core.blank(leadPara)){
                    summary=summary.isEmpty()?leadPara:(summary+"\n\n"+leadPara);
                }
                String remainLead=ldParts.length>1?ldParts[1].trim():"";
                String tail=work.substring(ldEnd).trim();
                article=remainLead.isEmpty()?tail:(tail.isEmpty()?remainLead:remainLead+"\n\n"+tail);
            }else{
                article=work.substring(cursor).trim();
            }
        }

        // An incomplete index must not swallow the only readable copy of the article.
        if(article.trim().isEmpty() || (ovM.reset().lookingAt() && threads.isEmpty()
                && H2_THREADS.matcher(work).find() && !summary.isEmpty() && title.isEmpty())){
            article=s;summary="";threads.clear();
        }
        String heading="";
        for(MarkdownRules.Block block:MarkdownRules.blocks(article,true)){
            if(heading.isEmpty()&&block.kind()==MarkdownRules.Kind.H1){heading=block.text();break;}
        }
        if(title.isEmpty())title=heading.isEmpty()?"思想洞察":heading;
        // Preserve complete lead-in summary with zero mid-sentence "..." truncation; legacy non-envelope articles leave summary empty rather than duplicating & chopping the opening paragraph.
        return new Presentation(plain(title),plain(summary),prefix+article,range,count,auto,Collections.unmodifiableList(new ArrayList<>(threads)));
    }
    static String readingArticle(Presentation p){String s=p.article();Matcher m=(p.automatic()?AUTO:MANUAL).matcher(s);if(m.find())s=s.substring(m.end());if(s.startsWith("分层洞察 · ")){int i=s.indexOf("\n\n");if(i>=0)s=s.substring(i+2);}return REF.matcher(s).replaceAll("").replace("（来源待核实）","");}
    static String plainExcerpt(Presentation p,int max){
        if(!Core.blank(p.summary()))return shorten(p.summary().replace('\n',' '),max);
        StringBuilder out=new StringBuilder();
        for(MarkdownRules.Block b:MarkdownRules.blocks(readingArticle(p),true)){
            if(b.kind()==MarkdownRules.Kind.TEXT&&!Core.blank(b.text())){
                if(out.length()>0)out.append(' ');
                out.append(plain(b.text()));
                if(out.length()>=max)break;
            }
        }
        return shorten(out.toString(),max);
    }
    private static String plain(String text){StringBuilder b=new StringBuilder();for(MarkdownRules.Part part:MarkdownRules.inline(text))b.append(part.text());return b.toString();}
    static String shorten(String text,int max){String s=text.trim();if(s.codePointCount(0,s.length())<=max)return s;return s.substring(0,s.offsetByCodePoints(0,max))+"…";}
    private InsightPresentation(){}
}
