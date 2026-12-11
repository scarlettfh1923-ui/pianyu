package com.pianyu.notes;

import android.os.CancellationSignal;
import android.os.Handler;
import android.os.OperationCanceledException;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** Each search surface owns one pending query. Only its most recent request may update the view. */
final class NoteSearch {
    private CancellationSignal active;
    void cancel(){if(active!=null)active.cancel();active=null;}
    void submit(Executor background,Handler ui,Store store,String query,boolean stars,long book,long tag,
                int limit,boolean textOnly,Consumer<List<Store.Note>> onResult,Runnable onError){
        cancel();
        CancellationSignal request=new CancellationSignal();
        active=request;
        background.execute(()->{
            try{
                List<Store.Note> result=store.findNotes(0,query,stars,false,limit,book,tag,
                        Collections.emptySet(),textOnly,request);
                ui.post(()->{if(active==request){active=null;onResult.accept(result);}});
            }catch(OperationCanceledException cancelled){ /* superseded */ }
            catch(RuntimeException failure){ui.post(()->{if(active==request){active=null;onError.run();}});}
        });
    }

    static final class Preview {
        final String source,text;
        Preview(String source,String text){this.source=source;this.text=text;}
    }
    static Preview preview(Store.Note note,String query,int width){
        String[] labels={"正文","原文","语音转写","标签"};
        String[] values={NoteImages.stripImageLines(note.body),NoteImages.stripImageLines(note.original),
                NoteImages.stripImageLines(note.transcript)};
        Set<String> sources=new LinkedHashSet<>();
        String text=values[0];int focus=0;boolean found=false;
        for(String term:SearchRanges.terms(query)){
            int index=0;
            for(;index<values.length;index++){
                int position=SearchRanges.position(values[index],term);
                if(position<0)continue;
                if(!found){text=values[index];focus=position;found=true;}
                break;
            }
            sources.add(labels[index]);
        }
        String label=String.join("、",sources);
        if("正文".equals(label))label=text.length()>width?"正文片段":"";
        return new Preview(label,SearchRanges.excerpt(text,focus,width));
    }
}
