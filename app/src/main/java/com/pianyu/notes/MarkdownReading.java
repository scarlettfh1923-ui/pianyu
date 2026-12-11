package com.pianyu.notes;
import android.graphics.Typeface;
import android.text.*;
import android.text.style.*;
import android.widget.*;
import java.util.*;
import java.util.regex.*;
import static com.pianyu.notes.DesignTokens.*;
/** Selectable native text with M3 light/dark colors, rich inline Markdown on plain notes, and editorial hierarchy. */
final class MarkdownReading {
    private static final Pattern TAG_PATTERN=Pattern.compile("(?<=^|[\\s(（])#[\\p{L}\\p{N}_/\\-]{1,24}");
    private static final Pattern ORDERED_PREFIX=Pattern.compile("^([0-9]{1,9}\\.)[ \\t]+(.+)$");

    static void apply(TextView view,Design d,String raw,boolean article,String query){
        if(!article){applyPlain(view,raw,query);return;}
        applyBlocks(view,d,MarkdownRules.blocks(raw,true),true,query);
    }
    static void applyPlain(TextView view,String raw,String query){applyPlain(view,new Design(view.getContext()),raw,query);}
    // Plain notes: preserve single-line-break compactness while rendering headings, bold, italic, code, quotes, bullets, numbers, and #tags.
    static void applyPlain(TextView view,Design d,String raw,String query){
        String normalized=PlainNoteTypography.display(NoteImages.stripImageLines(PlainNoteTypography.display(raw)));
        SpannableStringBuilder text=new SpannableStringBuilder();
        if(!normalized.isEmpty()){
            String[] lines=normalized.split("\n",-1);
            boolean hasBlankSeparator=raw!=null&&raw.replace("\r\n","\n").contains("\n\n");
            for(int li=0;li<lines.length;li++){
                if(li>0)text.append('\n');
                String line=lines[li];
                int lineStart=text.length();
                String trimmed=line.trim();
                int hashLen=trimmed.startsWith("### ")?4:trimmed.startsWith("## ")?3:trimmed.startsWith("# ")?2:0;
                if(hashLen>0){
                    String headingBody=trimmed.substring(hashLen).trim();
                    appendInline(text,d,headingBody);
                    int end=text.length();
                    if(end>lineStart){
                        float scale=hashLen==2?1.14f:hashLen==3?1.08f:1.04f;
                        text.setSpan(new StyleSpan(Typeface.BOLD),lineStart,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        text.setSpan(new RelativeSizeSpan(scale),lineStart,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }else if(trimmed.startsWith("> ")||trimmed.equals(">")){
                    String quoteBody=trimmed.length()>1?trimmed.substring(1).trim():"";
                    appendInline(text,d,quoteBody);
                    int end=text.length();
                    if(end>lineStart){
                        text.setSpan(new ForegroundColorSpan(d.second()),lineStart,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        text.setSpan(android.os.Build.VERSION.SDK_INT>=28?new QuoteSpan(d.accent(),d.dp(3),d.dp(10)):new QuoteSpan(d.accent()),lineStart,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }else if(trimmed.startsWith("——《")){
                    appendInline(text,d,trimmed);
                    int end=text.length();
                    if(end>lineStart){
                        text.setSpan(new ForegroundColorSpan(d.muted()),lineStart,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        text.setSpan(new RelativeSizeSpan(0.86f),lineStart,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }else if(trimmed.startsWith("- ")||trimmed.startsWith("* ")){
                    int dotStart=text.length();
                    text.append("•  ");
                    text.setSpan(new ForegroundColorSpan(d.accent()),dotStart,dotStart+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    text.setSpan(new StyleSpan(Typeface.BOLD),dotStart,dotStart+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    appendInline(text,d,trimmed.substring(2));
                }else{
                    Matcher om=ORDERED_PREFIX.matcher(trimmed);
                    if(om.matches()){
                        int numStart=text.length();
                        String num=om.group(1);
                        text.append(num).append(" ");
                        text.setSpan(new ForegroundColorSpan(d.accent()),numStart,numStart+num.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        text.setSpan(new StyleSpan(Typeface.BOLD),numStart,numStart+num.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        appendInline(text,d,om.group(2));
                    }else{
                        appendInline(text,d,line);
                        int end=text.length();
                        boolean isStandaloneTitle=li==0&&lines.length>1&&hasBlankSeparator&&!trimmed.isEmpty()&&trimmed.length()<=24&&!trimmed.endsWith("。")&&!trimmed.endsWith("，")&&!trimmed.endsWith("、")&&!trimmed.endsWith("？")&&!trimmed.endsWith("！")&&!trimmed.startsWith("http")&&!trimmed.startsWith("![");
                        if(isStandaloneTitle&&end>lineStart){
                            text.setSpan(new StyleSpan(Typeface.BOLD),lineStart,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                            text.setSpan(new RelativeSizeSpan(1.06f),lineStart,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        }
                    }
                }
            }
            String rendered=text.toString();
            Matcher tagMatcher=TAG_PATTERN.matcher(rendered);
            while(tagMatcher.find()){
                text.setSpan(new ForegroundColorSpan(d.accent()),tagMatcher.start(),tagMatcher.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.setSpan(new StyleSpan(Typeface.BOLD),tagMatcher.start(),tagMatcher.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            for(int[] range:SearchRanges.highlights(rendered,query))
                text.setSpan(new SearchHighlight(view,range[0],range[1],d.tint()),range[0],range[1],Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        view.setText(text,TextView.BufferType.SPANNABLE);
        NoteParagraphSpacing.apply(view);
    }
    private static void appendInline(SpannableStringBuilder text,Design d,String s){
        for(MarkdownRules.Part part:MarkdownRules.inline(s)){
            int a=text.length();
            text.append(part.text());
            if(part.style()!=null&&a<text.length()){
                switch(part.style()){
                    case BOLD:span(text,new StyleSpan(Typeface.BOLD),a);break;
                    case ITALIC:span(text,new StyleSpan(Typeface.ITALIC),a);break;
                    case CODE:span(text,new TypefaceSpan("monospace"),a);span(text,new BackgroundColorSpan(d.softNeutral()),a);break;
                    case LINK:span(text,new ForegroundColorSpan(d.accent()),a);break;
                }
            }
        }
    }
    private static void applyBlocks(TextView view,Design d,List<MarkdownRules.Block> blocks,boolean article,String query){
        SpannableStringBuilder text=new SpannableStringBuilder();boolean first=true;int previousStart=-1;
        for(MarkdownRules.Block block:blocks){
            MarkdownRules.Kind kind=block.kind();boolean heading=kind==MarkdownRules.Kind.H1||kind==MarkdownRules.Kind.H2||kind==MarkdownRules.Kind.H3;
            if(MarkdownRules.blankParagraph(block)&&article){continue;}
            if(!first){int boundary=text.length();text.append('\n');if(article&&previousStart>=0&&boundary>previousStart){text.append('\n');text.setSpan(new SpacerLine(d.dp(heading?26:14)),boundary+1,boundary+2,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}}first=false;int start=text.length();previousStart=start;
            if(kind==MarkdownRules.Kind.RULE)text.append("────────────");
            else if(kind==MarkdownRules.Kind.CODE)text.append(block.text());else if(kind==MarkdownRules.Kind.TABLE)text.append(MarkdownRules.tablePreview(block.text()));
            else appendInline(text,d,block.text());
            if(text.length()>start){if(heading){int size=kind==MarkdownRules.Kind.H1?MD_H1:kind==MarkdownRules.Kind.H2?MD_H2:MD_H3;span(text,new RelativeSizeSpan((float)(article?size:Math.min(size,MD_H2))/BODY),start);span(text,new StyleSpan(Typeface.BOLD),start);}
                else if(kind==MarkdownRules.Kind.QUOTE){span(text,new ForegroundColorSpan(d.second()),start);span(text,new StyleSpan(Typeface.ITALIC),start);span(text,android.os.Build.VERSION.SDK_INT>=28?new QuoteSpan(d.accent(),d.dp(3),d.dp(MD)):new QuoteSpan(d.accent()),start);}
                else if(kind==MarkdownRules.Kind.CODE||kind==MarkdownRules.Kind.TABLE){span(text,new TypefaceSpan("monospace"),start);span(text,new BackgroundColorSpan(d.softNeutral()),start);}
                else if(kind==MarkdownRules.Kind.RULE)span(text,new ForegroundColorSpan(d.line()),start);
            }
        }
        for(int[] range:SearchRanges.highlights(text.toString(),query))text.setSpan(new SearchHighlight(view,range[0],range[1],d.tint()),range[0],range[1],Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(text,TextView.BufferType.SPANNABLE);
    }
    static void addArticle(LinearLayout parent,Design d,String raw){List<MarkdownRules.Block> batch=new ArrayList<>();for(MarkdownRules.Block block:MarkdownRules.blocks(raw,true)){if(block.kind()!=MarkdownRules.Kind.TABLE){batch.add(block);continue;}flush(parent,d,batch);addTable(parent,d,block.text());}flush(parent,d,batch);}
    private static void flush(LinearLayout parent,Design d,List<MarkdownRules.Block> batch){if(batch.isEmpty())return;TextView body=d.readingBody("");applyBlocks(body,d,batch,true,"");body.setTextIsSelectable(true);d.add(parent,body);batch.clear();}
    private static void addTable(LinearLayout parent,Design d,String raw){HorizontalScrollView scroller=new HorizontalScrollView(parent.getContext());scroller.setFillViewport(true);TableLayout table=new TableLayout(parent.getContext());table.setStretchAllColumns(true);table.setBackground(d.borderedShape(d.cardColor(),d.noteBorder(),0.75f,SMALL_RADIUS));List<String[]> rows=MarkdownRules.tableRows(raw);int rowIndex=0;for(String[] cells:rows){TableRow row=new TableRow(parent.getContext());if(rowIndex==0)row.setBackgroundColor(d.softSurface());for(String value:cells){TextView t=d.text(value,ACTION,rowIndex==0?d.softAccentInk():d.ink(),rowIndex==0);d.pad(t,MD,SM,MD,SM);t.setTextIsSelectable(true);t.setMaxWidth(d.dp(READING_MAX_WIDTH/2));row.addView(t,new TableRow.LayoutParams(-2,-2));}table.addView(row,new TableLayout.LayoutParams(-1,-2));rowIndex++;if(rowIndex<rows.size())d.divider(table);}scroller.addView(table,new HorizontalScrollView.LayoutParams(-2,-2));d.gap(parent,SM);d.add(parent,scroller);d.gap(parent,SM);}
    private static void span(SpannableStringBuilder b,Object style,int start){if(start<b.length())b.setSpan(style,start,b.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
    static final class SpacerLine implements LineHeightSpan {
        private final int gap;
        SpacerLine(int gap){this.gap=gap;}
        public void chooseHeight(CharSequence text,int start,int finish,int spanstartv,int v,android.graphics.Paint.FontMetricsInt fm){
            if(finish-start==1&&text.charAt(start)=='\n'){fm.top=fm.ascent=-gap;fm.bottom=fm.descent=0;}
        }
    }
    private MarkdownReading(){}
}
