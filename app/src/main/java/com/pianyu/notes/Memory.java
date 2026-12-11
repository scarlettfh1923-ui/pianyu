package com.pianyu.notes;
import java.util.*;
final class Memory {
    static List<String> plan(List<Store.Note> notes){List<MemoryPlan.Entry> entries=new ArrayList<>();for(int i=notes.size()-1;i>=0;i--){Store.Note n=notes.get(i);entries.add(new MemoryPlan.Entry(n.id,Core.date(n.created),n.body));}return MemoryPlan.chunks(entries);}
    static String analyze(Store store,DeepSeek api,List<String> plan,String model,String prompt,MemoryPlan.Progress progress,int budget)throws Exception{return MemoryPlan.analyze(plan,model,prompt,(p,s)->api.chat(p,s,false),new MemoryPlan.Cache(){public String get(String k){return store.memory(k);}public void put(String k,String v){store.memory(k,v);}},progress,budget);}
}
