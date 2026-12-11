package com.pianyu.notes;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import java.io.*;
import java.util.*;
import java.util.zip.ZipOutputStream;
import org.json.*;

/** No API key, no external service and no writes to the user's actual database. */
public final class SmokeInstrumentation extends Instrumentation {
    private int assertions;
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    private void check(boolean ok,String name){if(!ok)throw new AssertionError(name);assertions++;}
    @Override public void onStart(){Bundle result=new Bundle();try{exercise();result.putString("stream","\nPIANYU_SMOKE_PASS "+assertions+" assertions\n");finish(Activity.RESULT_OK,result);}catch(Throwable e){result.putString("stream","\nPIANYU_SMOKE_FAIL "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
    private void exercise()throws Exception{
        Context c=getTargetContext();String key="smoke-"+UUID.randomUUID();Store s=new Store(c,key+"-source.db"),r=new Store(c,key+"-restored.db");File dir=new File(c.getCacheDir(),key);if(!dir.mkdirs())throw new IOException("test cache");SharedPreferences prefs=c.getSharedPreferences(key,0);
        try{
            Knowledge k=new Knowledge(s);Store.Note n=new Store.Note();n.original="原始文本";n.body=n.original;long id=s.save(n);
            check(k.book(id).id==1,"default book");s.editBody(id,"修改后的正文");check(s.get(id).original.equals("原始文本")&&s.revisions(id).contains("原始文本"),"original and revisions");s.toggleStar(id);check(s.get(id).starred,"star");check(s.notes(0,"修改",true,false,10).size()==1,"search");
            long book=k.addBook("读书");k.move(id,book);check(k.book(id).id==book,"move");k.renameBook(book,"读书记录");check(k.book(id).name.equals("读书记录"),"rename");k.removeBook(book);check(k.book(id).id==1&&s.get(id)!=null,"delete book only");
            k.seedFoundations();
            long base=k.tags().get(0).id;
            int seeded=k.aiCount();
            long tag=k.addManual("手动");k.attach(id,tag,true);
            check(k.tags(id).size()==1,"manual attach");
            long epoch=k.epoch();
            JSONObject reply=new JSONObject().put("ids",new JSONArray().put(tag).put(base))
                    .put("candidate","思想").put("summary","主题");
            check(k.apply(id,s.get(id).body,epoch,reply),"AI classification");
            check(k.aiCount()==seeded&&k.tags(id).size()==2,"manual plus foundation, no single-note promotion");
            k.attach(id,tag,false);
            check(!k.apply(id,s.get(id).body,epoch,reply),"reject stale epoch");
            check(k.apply(id,s.get(id).body,k.epoch(),reply),"fresh classification");
            check(k.tags(id).size()==1&&k.tags(id).get(0).id==base,"manual exclusion");
            check(!s.setPolishedIfCurrent(id,"过时正文","过时建议"),"stale polish rejected");check(s.setPolishedIfCurrent(id,s.get(id).body,"新建议"),"matching polish persisted");check(!s.adoptPolished(id,s.get(id).body,"未展示的建议"),"cannot adopt a different unseen suggestion");s.setPolished(id,"");
            Store.Note extra=new Store.Note();extra.original="书册测试";extra.body=extra.original;long b2=k.addBook("事务书册");long id2=s.saveNewInBook(extra,b2);check(k.book(id2).id==b2,"new note and notebook commit");k.attach(id2,tag,true);check(k.apply(id2,extra.body,k.epoch(),new JSONObject().put("ids",new JSONArray()).put("new","新主题").put("summary","测试")),"classify extra note");check(s.editBody(id2,"　"),"edit audio-like note to whitespace");check(k.tags(id2).size()==1&&k.tags(id2).get(0).manual,"blank edit clears AI but preserves manual assignment");
            s.trash(id,true);s.setPolished(id,"不应写入");check(s.isTrashed(id)&&s.get(id).polished.isEmpty(),"trash rejects late AI write");s.trash(id,false);check(!s.isTrashed(id),"restore from trash");
            s.task(id,"继续研究");s.task(id,"继续研究");check(s.tasks().size()==1,"task deduplication");long tid=s.tasks().get(0).id;s.due(tid,1);check(s.claimReminder(tid,1)&&!s.claimReminder(tid,1),"reminder deduplication");s.releaseReminder(tid,1);check(s.claimReminder(tid,1),"failed delivery can be reclaimed");s.done(tid,true);check(s.tasks().get(0).done,"task completion");s.insight(1,"洞察样本");check(s.latest(1).text.equals("洞察样本"),"insight persistence");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(bytes)){Archive.write(s,dir,Collections.emptyMap(),zip);}check(Restore.read(r,dir,dir,prefs,new ByteArrayInputStream(bytes.toByteArray()))==2,"archive round trip");check(r.get(id).body.equals(s.get(id).body)&&r.get(id).original.equals(s.get(id).original),"restored text");check(new Knowledge(r).tags(id).size()==1&&r.tasks().size()==1&&r.latest(1)!=null,"restored taxonomy and related data");boolean blocked=false;try{Restore.read(r,dir,dir,prefs,new ByteArrayInputStream(bytes.toByteArray()));}catch(Exception expected){blocked=true;}check(blocked,"nonempty restore rejected");
            check(c.checkSelfPermission(android.Manifest.permission.ACCESS_NETWORK_STATE)==android.content.pm.PackageManager.PERMISSION_GRANTED,"network-state permission granted");
            final int testJobId=981102;
            android.app.job.JobScheduler js=c.getSystemService(android.app.job.JobScheduler.class);
            try{check(PeriodicReview.schedule(c,testJobId),"real network-constrained JobScheduler registration");android.app.job.JobInfo pending=js.getPendingJob(testJobId);check(pending!=null&&pending.isPersisted()&&pending.isPeriodic(),"persisted periodic job registered");check(PeriodicReview.cancel(c,testJobId)&&js.getPendingJob(testJobId)==null,"real scheduler cancellation");}finally{js.cancel(testJobId);}
            android.content.ContextWrapper rejected=new android.content.ContextWrapper(c){
                @Override public Object getSystemService(String name){if(Context.JOB_SCHEDULER_SERVICE.equals(name))throw new SecurityException("simulated scheduler rejection");return super.getSystemService(name);}
                @Override public SharedPreferences getSharedPreferences(String name,int mode){return prefs;}
            };
            check(!PeriodicReview.configure(rejected,true)&&!PeriodicReview.enabled(rejected),"failed registration leaves switch disabled");
            prefs.edit().putBoolean("enabled",true).putString("consent_version","old-consent").apply();
            check(!PeriodicReview.ensureScheduled(rejected)&&!PeriodicReview.enabled(rejected),"orphaned enabled preference recovered safely");
            check(!PeriodicReview.authorized(rejected,"old-consent"),"old consent rejected");
            prefs.edit().putBoolean("enabled",true).putString("consent_version","new-consent").apply();
            check(!PeriodicReview.authorized(rejected,"old-consent")&&PeriodicReview.authorized(rejected,"new-consent"),"re-enable does not revive old request");
            check(!PeriodicReview.configure(rejected,false)&&!PeriodicReview.enabled(rejected),"cancel failure still revokes consent");
            check(!ReminderJob.schedule(rejected),"reminder scheduler failure contained");
            Design d=new Design(c);for(GlassGrade grade:GlassGrade.values()){Drawable surface=MaterialSurface.surface(d,20,grade,false);Bitmap bitmap=Bitmap.createBitmap(300,120,Bitmap.Config.ARGB_8888);surface.setBounds(0,0,300,120);surface.draw(new Canvas(bitmap));check((bitmap.getPixel(150,60)>>>24)==255,"solid fallback "+grade);check(bitmap.getPixel(150,1)==bitmap.getPixel(150,60),"no decorative rim "+grade);bitmap.recycle();}
            runOnMainSync(()->{android.widget.TextView md=d.markdown("# 标题\n\n## 小标题\n> 引用\n**重点**",true);check(md.getText().toString().equals("标题\n\n小标题\n引用\n重点"),"Markdown symbols rendered, raw data untouched");android.text.Spanned spans=(android.text.Spanned)md.getText();check(spans.getSpans(0,spans.length(),android.text.style.QuoteSpan.class).length==1,"native quote span");check(spans.getSpans(0,spans.length(),android.text.style.RelativeSizeSpan.class).length==2,"native heading spans");android.widget.LinearLayout article=d.col();d.addMarkdown(article,"# 标题\n\n|A|B|\n|---|---|\n|1|2|");boolean table=false;for(int i=0;i<article.getChildCount();i++)if(article.getChildAt(i) instanceof android.widget.HorizontalScrollView)table=true;check(table,"wide table uses native horizontal scroll");android.widget.FrameLayout host=new android.widget.FrameLayout(c);TabMotion motion=new TabMotion(host,d);android.view.View first=new TabMotion.Layer(c),second=new TabMotion.Layer(c);motion.present(first,false,false,1);motion.present(second,true,false,1);check(host.getChildCount()==1&&host.getChildAt(0)==second,"reduced motion retains only selected layer");motion.clear();check(host.getChildCount()==0,"transition host cleared");});
            if(android.os.Build.VERSION.SDK_INT>=33){new LiquidLens();check(true,"AGSL shader compiles on Android");}
        }finally{s.close();r.close();c.deleteDatabase(key+"-source.db");c.deleteDatabase(key+"-restored.db");prefs.edit().clear().commit();File[] files=dir.listFiles();if(files!=null)for(File f:files){if(f.isDirectory()){File[] nested=f.listFiles();if(nested!=null)for(File child:nested)child.delete();}f.delete();}dir.delete();}
    }
}
