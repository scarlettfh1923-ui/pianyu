package com.pianyu.notes;
/** Shared single-break rule for editing, persistence and display. */
final class PlainNoteTypography {
    static String normalize(String raw){
        return (raw==null?"":raw).replace("\r\n","\n").replace('\r','\n');
    }
    static String display(String raw){return compact(normalize(raw),false);}
    static String editing(String raw){return compact(normalize(raw),true);}

    // Equivalent to skipping trim().isEmpty() lines. Do not split or copy a clean draft.
    private static String compact(String value,boolean typing){
        int length=value.length();
        StringBuilder out=null;
        int start=0;
        while(start<length){
            int end=value.indexOf('\n',start);
            if(end<0)end=length;
            int i=start;
            while(i<end&&value.charAt(i)<=' ')i++;
            if(i==end){
                if(out==null)out=new StringBuilder(length).append(value,0,Math.max(0,start-1));
            }else if(out!=null){
                if(out.length()>0)out.append('\n');
                out.append(value,start,end);
            }
            start=end+1;
        }
        boolean trailing=value.endsWith("\n");
        if(out==null)return trailing&&!typing?value.substring(0,length-1):value;
        if(typing&&trailing&&out.length()>0)out.append('\n');
        return out.toString();
    }
    private PlainNoteTypography(){}
}
