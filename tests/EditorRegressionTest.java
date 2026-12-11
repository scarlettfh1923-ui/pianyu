package com.pianyu.notes;
import java.util.*;
public final class EditorRegressionTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        Random rng=new Random(5101);
        String[] pieces={" ","\n","\t","\r","\r\n","甲","乙","\u3000","🌱","ab","\u0001"};
        for(int round=0;round<10000;round++){
            StringBuilder raw=new StringBuilder();
            for(int i=0,limit=rng.nextInt(60);i<limit;i++)raw.append(pieces[rng.nextInt(pieces.length)]);
            String s=raw.toString();
            String normalized=s.replace("\r\n","\n").replace('\r','\n');
            StringJoiner lines=new StringJoiner("\n");
            for(String line:normalized.split("\n",-1))if(!line.trim().isEmpty())lines.add(line);
            String expected=lines.toString();
            check(expected.equals(PlainNoteTypography.display(s)));
            if(!expected.isEmpty()&&normalized.endsWith("\n"))expected+="\n";
            check(expected.equals(PlainNoteTypography.editing(s)));
            check(Core.count(s)==s.codePoints().filter(c->!Character.isWhitespace(c)&&!Character.isSpaceChar(c)).count());
        }
        EditHistory history=new EditHistory();
        String s="春天🌱".repeat(15000);
        List<EditHistory.State> states=new ArrayList<>();
        for(int i=0;i<46;i++){
            int pos=(i*1171)%s.length();
            EditHistory.State state=new EditHistory.State(s,pos+1,pos);
            states.add(state);
            String next=s.substring(0,pos)+pieces[i%pieces.length]+s.substring(pos);
            history.record(state,next);
            s=next;
        }
        EditHistory.State current=new EditHistory.State(s,3,6);
        for(int i=45;i>=6;i--){
            check(history.canUndo());
            current=history.step(current,true);
            EditHistory.State old=states.get(i);
            check(current.text.equals(old.text)&&current.start==old.start&&current.end==old.end);
        }
        check(!history.canUndo());
        for(int i=0;i<40;i++)current=history.step(current,false);
        check(!history.canRedo()&&current.text.equals(s)&&current.start==3&&current.end==6);
        current=history.step(current,true);history.record(current,"重写");
        check(!history.canRedo());
        System.out.println("PASS 10,000 formatting and count comparisons, long text undo/redo and branch");
    }
}
