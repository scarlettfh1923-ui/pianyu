package com.pianyu.notes;
import java.util.*;
import java.util.regex.*;
/** Deliberately bounded, non-HTML Markdown reading subset. Raw storage remains unchanged. */
final class MarkdownRules {
    enum Kind { TEXT,H1,H2,H3,QUOTE,BULLET,NUMBER,RULE,CODE,TABLE }
    record Block(Kind kind,String text){}
    private static final Pattern HEAD=Pattern.compile("^ {0,3}(#{1,6})[ \\t]+(.+?)\\s*$"), QUOTE=Pattern.compile("^ {0,3}>[ \\t]?(.*)$"), BULLET=Pattern.compile("^ {0,3}[-+*][ \\t]+(.+)$"), NUMBER=Pattern.compile("^ {0,3}(\\d{1,9}[.)])[ \\t]+(.+)$");
    private static final Pattern TABLE_SEP=Pattern.compile("^\\s*\\|?\\s*:?-{3,}:?\\s*(?:\\|\\s*:?-{3,}:?\\s*)+\\|?\\s*$");
    private static String unwrapArticle(String raw){String clean=raw.trim();int first=clean.indexOf('\n');if(first<0||!clean.endsWith("\n```"))return raw;String opening=clean.substring(0,first).trim().toLowerCase(Locale.ROOT);String inside=clean.substring(first+1,clean.length()-4);if((opening.equals("```markdown")||opening.equals("```md")||opening.equals("```")&&Pattern.compile("(?m)^#{1,6} +\\S").matcher(inside).find())&&!inside.contains("\n```"))return inside;return raw;}
    // Historical auto/manual summaries prepend a plain metadata block to the model output.
    // Unwrap only that known prefix, not arbitrary user code blocks.
    private static String unwrapWithMetadata(String raw){
        int split=raw.indexOf("\n\n");
        if(split>=0){String prefix=raw.substring(0,split);if(prefix.startsWith("周期回顾 · ")||prefix.startsWith("分层洞察 · "))return prefix+"\n\n"+unwrapArticle(raw.substring(split+2));}
        return unwrapArticle(raw);
    }
    static boolean blankParagraph(Block block){return block.kind()==Kind.TEXT&&block.text().replace('\u00a0',' ').trim().isEmpty();}
    static List<Block> blocks(String raw,boolean article){
        List<Block> out=new ArrayList<>();String normalized=(raw==null?"":raw).replace("\r\n","\n").replace('\r','\n');if(article)normalized=unwrapWithMetadata(normalized);String[] lines=normalized.split("\n",-1);boolean code=false;String fence="";StringBuilder block=new StringBuilder();int codeLines=0;
        for(int i=0;i<lines.length;i++){String line=lines[i],trim=line.trim();
            if(code){if(trim.startsWith(fence)&&trim.substring(fence.length()).replace(String.valueOf(fence.charAt(0)), "").isEmpty()){out.add(new Block(Kind.CODE,block.toString()));block.setLength(0);codeLines=0;code=false;}else{if(codeLines++>0)block.append('\n');block.append(line);}continue;}
            if(trim.startsWith("```")||trim.startsWith("~~~")){code=true;char ch=trim.charAt(0);int n=0;while(n<trim.length()&&trim.charAt(n)==ch)n++;fence=trim.substring(0,n);continue;}
            if(i+1<lines.length&&line.contains("|")&&TABLE_SEP.matcher(lines[i+1]).matches()){StringBuilder table=new StringBuilder(line);i++;while(i+1<lines.length&&lines[i+1].contains("|")&&!lines[i+1].trim().isEmpty())table.append('\n').append(lines[++i]);out.add(new Block(Kind.TABLE,table.toString()));continue;}
            Matcher h=HEAD.matcher(article?line.replaceFirst("^(#{2,6})(?=[^#\\s])","$1 "):line),q=QUOTE.matcher(line),b=BULLET.matcher(line),n=NUMBER.matcher(line);
            if(h.matches())out.add(new Block(h.group(1).length()==1?Kind.H1:h.group(1).length()==2?Kind.H2:Kind.H3,h.group(2).replaceFirst("[ \\t]+#+$","")));
            else if(q.matches()){StringBuilder quote=new StringBuilder(q.group(1));while(i+1<lines.length){Matcher next=QUOTE.matcher(lines[i+1]);if(!next.matches())break;i++;if(quote.length()>0)quote.append('\n');quote.append(next.group(1));}out.add(new Block(Kind.QUOTE,quote.toString()));}
            else if(trim.matches("(?:-\\s*){3,}|(?:\\*\\s*){3,}|(?:_\\s*){3,}"))out.add(new Block(Kind.RULE,""));
            else if(b.matches())out.add(new Block(Kind.BULLET,"•  "+b.group(1)));
            else if(n.matches())out.add(new Block(Kind.NUMBER,n.group(1)+"  "+n.group(2)));
            else out.add(new Block(Kind.TEXT,line));
        }
        if(code){out.add(new Block(Kind.CODE,block.toString()));}return out;
    }
    static List<String[]> tableRows(String raw){List<String[]> rows=new ArrayList<>();for(String row:raw.split("\n",-1)){String t=row.trim().replaceAll("^\\||\\|$","");String[] cells=t.split("\\|",-1);for(int i=0;i<cells.length;i++)cells[i]=cells[i].trim();rows.add(cells);}return rows;}
    static String tablePreview(String raw){StringBuilder out=new StringBuilder();for(String[] cells:tableRows(raw)){if(out.length()>0)out.append('\n');out.append(String.join("  ·  ",cells));}return out.toString();}
    enum Style { BOLD,ITALIC,CODE,LINK }
    record Part(String text,Style style){}
    // Escaped syntax remains literal. Links are readable text, never automatically executed.
    private static final Pattern INLINE=Pattern.compile("\\\\([\\\\`*_#>\\[\\]])|`([^`\\n]+)`|\\*\\*([^*\\n]+)\\*\\*|__([^_\\n]+)__|(?<![\\p{L}\\p{N}])\\*([^*\\n]+)\\*(?![\\p{L}\\p{N}])|(?<![\\p{L}\\p{N}])_([^_\\n]+)_(?![\\p{L}\\p{N}])|\\[([^]\\n]+)]\\((https?://[^ )\\n]+)\\)");
    static List<Part> inline(String s){List<Part> result=new ArrayList<>();Matcher m=INLINE.matcher(s);int at=0;while(m.find()){if(m.start()>at)result.add(new Part(s.substring(at,m.start()),null));if(m.group(1)!=null)result.add(new Part(m.group(1),null));else if(m.group(2)!=null)result.add(new Part(m.group(2),Style.CODE));else if(m.group(3)!=null||m.group(4)!=null)result.add(new Part(m.group(3)!=null?m.group(3):m.group(4),Style.BOLD));else if(m.group(5)!=null||m.group(6)!=null)result.add(new Part(m.group(5)!=null?m.group(5):m.group(6),Style.ITALIC));else result.add(new Part(m.group(7)+" ("+m.group(8)+")",Style.LINK));at=m.end();}if(at<s.length())result.add(new Part(s.substring(at),null));return result;}
    private MarkdownRules(){}
}
