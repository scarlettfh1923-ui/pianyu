package com.pianyu.notes;

import java.util.ArrayDeque;
import java.util.Deque;

/** Same forty undo steps, retaining just the changed UTF-16 ranges and selection endpoints. */
final class EditHistory {
    static final class State {
        final String text;
        final int start,end;
        State(String text,int start,int end){
            this.text=text;
            this.start=Math.max(0,Math.min(text.length(),start));
            this.end=Math.max(0,Math.min(text.length(),end));
        }
    }
    private static final class Change {
        final int offset;
        final String removed,added;
        int start,end;
        Change(State from,String to){
            String before=from.text;
            int left=0,a=before.length(),b=to.length();
            while(left<a&&left<b&&before.charAt(left)==to.charAt(left))left++;
            while(a>left&&b>left&&before.charAt(a-1)==to.charAt(b-1)){a--;b--;}
            offset=left;
            removed=before.substring(left,a);
            added=to.substring(left,b);
            start=from.start;
            end=from.end;
        }
        State apply(State now,boolean undo){
            String old=undo?added:removed;
            String replacement=undo?removed:added;
            String next=new StringBuilder(now.text).replace(offset,offset+old.length(),replacement).toString();
            State result=new State(next,start,end);
            start=now.start;
            end=now.end;
            return result;
        }
    }
    private final Deque<Change> past=new ArrayDeque<>(),future=new ArrayDeque<>();
    boolean canUndo(){return !past.isEmpty();}
    boolean canRedo(){return !future.isEmpty();}
    void record(State from,String next){
        if(from.text.equals(next))return;
        if(past.size()==40)past.removeLast();
        past.push(new Change(from,next));
        future.clear();
    }
    State step(State now,boolean undo){
        Deque<Change> source=undo?past:future;
        if(source.isEmpty())return now;
        Change change=source.pop();
        State result=change.apply(now,undo);
        (undo?future:past).push(change);
        return result;
    }
}
