package com.pianyu.notes;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure cursor/selection-safe Markdown editing operations with smart list/quote auto-continuation. */
final class MarkdownActions {
    private static final Pattern ORDERED_LINE=Pattern.compile("^([0-9]+)\\. (.*)$");
    private static final Pattern ORDERED_EMPTY=Pattern.compile("^[0-9]+\\. ?$");
    private static final Pattern BULLET_LINE=Pattern.compile("^(- |• )(.*)$");
    private static final Pattern BULLET_EMPTY=Pattern.compile("^(-|•) ?$");
    private static final Pattern QUOTE_LINE=Pattern.compile("^(> )(.*)$");
    private static final Pattern QUOTE_EMPTY=Pattern.compile("^> ?$");

    static final class Result {
        final String text; final int start,end;
        Result(String text,int start,int end){this.text=text;this.start=start;this.end=end;}
    }
    static Result wrap(String raw,int a,int b,String marker){
        String s=raw==null?"":raw;
        int start=clamp(Math.min(a,b),s.length()),end=clamp(Math.max(a,b),s.length());
        int m=marker.length();
        // Toggle OFF when selection OR empty cursor sits directly inside matching markers (prevents **** stacking).
        if(start>=m && end+m<=s.length() && s.startsWith(marker,start-m) && s.startsWith(marker,end)){
            String changed=s.substring(0,start-m)+s.substring(start,end)+s.substring(end+m);
            return new Result(changed,start-m,end-m);
        }
        String changed=s.substring(0,start)+marker+s.substring(start,end)+marker+s.substring(end);
        return new Result(changed,start+m,end+m);
    }
    /** Smart Enter continuation for ordered lists (1. -> 2.), bullets (- ), and quotes (> ); exits cleanly on empty items. */
    static Result onEnter(String raw,int cursorAfterNewline){
        if(raw==null||cursorAfterNewline<=0||cursorAfterNewline>raw.length())return null;
        if(raw.charAt(cursorAfterNewline-1)!='\n')return null;
        int nl=cursorAfterNewline-1;
        int lineStart=raw.lastIndexOf('\n',Math.max(0,nl-1))+1;
        String prevLine=raw.substring(lineStart,nl);
        String after=raw.substring(cursorAfterNewline);
        // Empty item -> remove prefix and the newline to exit the list/quote cleanly
        if(ORDERED_EMPTY.matcher(prevLine).matches()||BULLET_EMPTY.matcher(prevLine).matches()||QUOTE_EMPTY.matcher(prevLine).matches()){
            String changed=raw.substring(0,lineStart)+after;
            return new Result(changed,lineStart,lineStart);
        }
        Matcher om=ORDERED_LINE.matcher(prevLine);
        if(om.matches()){
            if(om.group(2).trim().isEmpty()){
                String changed=raw.substring(0,lineStart)+after;
                return new Result(changed,lineStart,lineStart);
            }
            int nextNum=1;
            try{nextNum=Integer.parseInt(om.group(1))+1;}catch(NumberFormatException ignored){}
            String insert=nextNum+". ";
            String changed=raw.substring(0,cursorAfterNewline)+insert+after;
            return new Result(changed,cursorAfterNewline+insert.length(),cursorAfterNewline+insert.length());
        }
        Matcher bm=BULLET_LINE.matcher(prevLine);
        if(bm.matches()){
            if(bm.group(2).trim().isEmpty()){
                String changed=raw.substring(0,lineStart)+after;
                return new Result(changed,lineStart,lineStart);
            }
            String insert=bm.group(1);
            String changed=raw.substring(0,cursorAfterNewline)+insert+after;
            return new Result(changed,cursorAfterNewline+insert.length(),cursorAfterNewline+insert.length());
        }
        Matcher qm=QUOTE_LINE.matcher(prevLine);
        if(qm.matches()){
            if(qm.group(2).trim().isEmpty()){
                String changed=raw.substring(0,lineStart)+after;
                return new Result(changed,lineStart,lineStart);
            }
            String insert="> ";
            String changed=raw.substring(0,cursorAfterNewline)+insert+after;
            return new Result(changed,cursorAfterNewline+insert.length(),cursorAfterNewline+insert.length());
        }
        return null;
    }
    static Result line(String raw,int cursor,String prefix){return lines(raw,cursor,cursor,prefix);}
    /** Toggle a prefix on each selected paragraph, preserving the selected text and cursor. */
    static Result lines(String raw,int a,int b,String prefix){
        String s=raw==null?"":raw;
        int from=clamp(Math.min(a,b),s.length()),to=clamp(Math.max(a,b),s.length());
        int first=s.lastIndexOf('\n',Math.max(0,from-1))+1;
        // A selection ending at the beginning of a line does not include that line.
        int lastPos=to>from && to>0 && s.charAt(to-1)=='\n'?to-1:to;
        int last=s.indexOf('\n',lastPos);if(last<0)last=s.length();
        String segment=s.substring(first,last);
        String[] parts=segment.split("\n",-1);
        boolean remove=true;
        for(String part:parts){if(!part.startsWith(prefix)){remove=false;break;}}
        StringBuilder changed=new StringBuilder();int newFrom=from,newTo=to,oldOffset=first,newOffset=first;
        for(int i=0;i<parts.length;i++){
            String part=parts[i];int delta=remove?-prefix.length():prefix.length();
            if(i>0){changed.append('\n');oldOffset++;newOffset++;}
            if(remove)changed.append(part.substring(prefix.length()));else changed.append(prefix).append(part);
            if(from>=oldOffset){newFrom=map(from,oldOffset,part.length(),newOffset,delta,remove?prefix.length():0);}
            if(to>=oldOffset){newTo=map(to,oldOffset,part.length(),newOffset,delta,remove?prefix.length():0);}
            oldOffset+=part.length();newOffset+=part.length()+delta;
        }
        String result=s.substring(0,first)+changed+s.substring(last);
        return new Result(result,clamp(newFrom,result.length()),clamp(newTo,result.length()));
    }
    /** Toggle an ordered list across selected paragraphs, numbering from 1. */
    static Result ordered(String raw,int a,int b){
        String s=raw==null?"":raw;
        int from=clamp(Math.min(a,b),s.length()),to=clamp(Math.max(a,b),s.length());
        int first=s.lastIndexOf('\n',Math.max(0,from-1))+1;
        int lastPos=to>from&&to>0&&s.charAt(to-1)=='\n'?to-1:to;
        int last=s.indexOf('\n',lastPos);if(last<0)last=s.length();
        String[] parts=s.substring(first,last).split("\n",-1);
        boolean remove=true;
        for(String part:parts)if(!part.matches("[0-9]+\\. .*")){remove=false;break;}
        StringBuilder out=new StringBuilder();int newFrom=from,newTo=to,oldOffset=first,newOffset=first;
        for(int i=0;i<parts.length;i++){
            if(i>0){out.append('\n');oldOffset++;newOffset++;}
            String part=parts[i];int oldPrefix=0;
            Matcher m=Pattern.compile("^[0-9]+\\. ").matcher(part);
            if(m.find())oldPrefix=m.end();
            String body=oldPrefix>0?part.substring(oldPrefix):part;
            String prefix=remove?"":(i+1)+". ";
            out.append(prefix).append(body);
            int delta=prefix.length()-oldPrefix;
            if(from>=oldOffset)newFrom=mapPrefix(from,oldOffset,part.length(),newOffset,oldPrefix,prefix.length());
            if(to>=oldOffset)newTo=mapPrefix(to,oldOffset,part.length(),newOffset,oldPrefix,prefix.length());
            oldOffset+=part.length();newOffset+=part.length()+delta;
        }
        String result=s.substring(0,first)+out+s.substring(last);
        return new Result(result,clamp(newFrom,result.length()),clamp(newTo,result.length()));
    }
    private static int mapPrefix(int pos,int oldStart,int oldLength,int newStart,int oldPrefix,int newPrefix){
        if(pos>oldStart+oldLength)return pos+newPrefix-oldPrefix;
        return newStart+newPrefix+Math.max(0,pos-oldStart-oldPrefix);
    }
    private static int map(int pos,int oldStart,int oldLength,int newStart,int delta,int removed){
        if(pos>oldStart+oldLength)return pos+delta;
        return newStart+Math.max(0,pos-oldStart-removed)+(removed==0?delta:0);
    }
    private static int clamp(int p,int n){return Math.max(0,Math.min(n,p));}
    private MarkdownActions(){}
}
