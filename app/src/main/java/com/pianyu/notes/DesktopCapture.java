package com.pianyu.notes;
import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.util.*;
import static com.pianyu.notes.DesignTokens.*;

@SuppressWarnings("deprecation")
public final class DesktopCapture extends Activity {
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Recorder recorder=new Recorder(this);
    private Design d;
    private LinearLayout surface;
    private TextView titleView;
    private EditText edit;
    private TextView time;
    private RecordingWave wave;
    private TextView bookPill;
    private final List<View> lockableControls=new ArrayList<>();
    private ValueAnimator backdropAnimator;
    private boolean stopping,started,saved,closing;
    private volatile boolean discard;
    private File file;
    private long selectedBook=1;
    private static boolean occupied;
    private boolean owns;

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        if(occupied){finishWithoutFlash();return;}
        occupied=true;owns=true;
        d=new Design(this);
        if(Build.VERSION.SDK_INT>=34){
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN,0,0);
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE,0,0);
        }
        Window w=getWindow();
        if(w!=null){
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            d.styleOverlay(w,GlassGrade.CAPTURE);
            w.setWindowAnimations(0);
        }
        boolean voice="com.pianyu.notes.VOICE".equals(getIntent().getAction());
        if(voice){
            if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},1);
            else record();
        }else text();
    }

    private LinearLayout panel(String title){
        lockableControls.clear();
        LinearLayout p=d.col();
        surface=p;
        MaterialSurface.apply(p,d,DIALOG_RADIUS,GlassGrade.CAPTURE,d.windowBlur());
        d.pad(p,DIALOG_PAD,DIALOG_PAD,DIALOG_PAD,DIALOG_PAD);
        titleView=d.text(title,DIALOG_TITLE,d.ink(),true);
        d.add(p,titleView);
        d.gap(p,MD);
        setContentView(p);
        Window w=getWindow();
        if(w!=null)w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-d.dp(XL),d.dp(400)),-2);
        if(d.motion()){
            p.setAlpha(0f);
            AppMotion.afterLayout(p,()->{
                if(!closing&&!isFinishing()&&p.isAttachedToWindow()){
                    AppMotion.pop(p,DIALOG_IN,d.dp(XS),PANEL_START_SCALE,MotionRules.Spring.SOFT);
                }
            });
        }
        return p;
    }

    private void addBookSelector(LinearLayout p){
        VoiceJobs initJobs=VoiceJobs.get(this);
        Knowledge k=new Knowledge(initJobs.store);
        selectedBook=getSharedPreferences("composer",0).getLong("draftBook",1);
        String bookName="随记";
        for(Knowledge.Entry bk:k.books())if(bk.id==selectedBook){bookName=bk.name;break;}
        LinearLayout bookRow=d.row();
        bookPill=d.headerPillAction("笔记本 · "+bookName+" ▾",()->{});
        bookPill.setOnClickListener(v->{
            if(stopping||closing)return;
            List<Knowledge.Entry> books=k.books();
            if(books.isEmpty())return;
            String[] names=new String[books.size()];
            for(int i=0;i<books.size();i++)names[i]=books.get(i).name;
            d.menu(names,i->{
                selectedBook=books.get(i).id;
                getSharedPreferences("composer",0).edit().putLong("draftBook",selectedBook).apply();
                bookPill.setText("笔记本 · "+books.get(i).name+" ▾");
            });
        });
        bookRow.addView(bookPill);
        lockableControls.add(bookPill);
        d.add(p,bookRow);
    }

    private void lockControls(){
        for(View v:lockableControls){
            if(v==null)continue;
            v.setEnabled(false);
            v.setAlpha(0.45f);
        }
    }

    private void hideSoftKeyboard(){
        View focus=edit!=null?edit:getCurrentFocus();
        if(focus!=null){
            InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if(imm!=null)imm.hideSoftInputFromWindow(focus.getWindowToken(),0);
        }
    }

    private void finishWithoutFlash(){
        finish();
        if(Build.VERSION.SDK_INT<34){
            overridePendingTransition(0,0);
        }
    }

    private void closeAnimated(){
        if(closing)return;
        closing=true;
        hideSoftKeyboard();
        if(!d.motion()||surface==null||!surface.isAttachedToWindow()){
            finishWithoutFlash();
            return;
        }
        surface.animate().cancel();
        Window w=getWindow();
        if(w!=null){
            float startDim=d.isDark()?0.48f:DIM;
            boolean hasBlur=Build.VERSION.SDK_INT>=31&&d.windowBlur();
            int startBlur=hasBlur?d.dp(GlassGrade.CAPTURE.blur):0;
            backdropAnimator=ValueAnimator.ofFloat(1f,0f);
            backdropAnimator.setDuration(190L);
            backdropAnimator.setInterpolator(AppMotion.easing());
            backdropAnimator.addUpdateListener(anim->{
                if(isFinishing()||isDestroyed())return;
                float t=(Float)anim.getAnimatedValue();
                try{
                    WindowManager.LayoutParams lp=w.getAttributes();
                    lp.dimAmount=startDim*t;
                    if(Build.VERSION.SDK_INT>=31&&hasBlur){
                        lp.setBlurBehindRadius(Math.round(startBlur*t));
                    }
                    w.setAttributes(lp);
                }catch(Exception ignored){}
            });
            backdropAnimator.start();
        }
        surface.animate()
            .scaleX(0.94f)
            .scaleY(0.94f)
            .translationY(d.dp(6))
            .alpha(0f)
            .setDuration(190L)
            .setInterpolator(AppMotion.easing())
            .withEndAction(()->{
                if(!isFinishing()&&!isDestroyed())finishWithoutFlash();
            })
            .start();
    }

    private void text(){
        LinearLayout p=panel("随手记");
        addBookSelector(p);
        d.gap(p,SM);
        edit=d.input();
        edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edit.setGravity(Gravity.TOP|Gravity.START);
        edit.setMinLines(4);edit.setMaxLines(8);
        edit.setHint("记录此刻…");
        edit.setText(getPreferences(0).getString("draft",""));
        edit.setSelection(edit.length());
        d.add(p,edit);
        d.gap(p,SM);
        CheckBox auto=d.check("允许后台 AI 润色文字（发送至 DeepSeek）",getSharedPreferences("desktop",0).getBoolean("text_consent",false));
        auto.setOnCheckedChangeListener((a,b)->getSharedPreferences("desktop",0).edit().putBoolean("text_consent",b).commit());
        d.add(p,auto);
        d.gap(p,MD);
        LinearLayout actions=d.row();
        TextView cancel=d.captureAction("取消",false,this::closeAnimated);
        final TextView[] saveRef=new TextView[1];
        saveRef[0]=d.captureAction("保存",true,()->{
            if(stopping||closing)return;
            String s=edit.getText().toString();
            if(!StabilityRules.meaningful(s))return;
            stopping=true;
            lockControls();
            edit.setEnabled(false);
            try{
                Store.Note n=new Store.Note();n.original=s;n.body=s;
                VoiceJobs jobs=VoiceJobs.get(this);
                long id=jobs.store.saveNewInBook(n,selectedBook);
                saved=true;
                getPreferences(0).edit().remove("draft").commit();
                jobs.added(id);
                DesktopWidgets.refresh(this);
                DesktopJobs.submit(this,id,false);
                hideSoftKeyboard();
                titleView.setText("✓ 已保存");
                titleView.setTextColor(d.accent());
                h.postDelayed(this::closeAnimated,d.motion()?240L:120L);
            }catch(Exception e){
                stopping=false;
                for(View v:lockableControls){if(v!=null){v.setEnabled(true);v.setAlpha(1f);}}
                edit.setEnabled(true);
                d.showFeedback("保存失败，草稿仍保留");
            }
        });
        lockableControls.add(cancel);
        lockableControls.add(saveRef[0]);
        lockableControls.add(auto);
        d.weighted(actions,cancel);d.hgap(actions,SM);d.weighted(actions,saveRef[0]);
        d.add(p,actions);
        edit.requestFocus();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }

    private void record(){
        LinearLayout p=panel("正在记录");
        addBookSelector(p);
        d.gap(p,SM);
        time=d.text("00:00",CAPTURE_TIMER,d.ink(),true);d.digits(time);time.setGravity(Gravity.CENTER);
        d.add(p,time);d.gap(p,SM);
        wave=new RecordingWave(this,d);
        p.addView(wave,new LinearLayout.LayoutParams(-1,d.dp(CAPTURE_WAVE)));
        d.gap(p,LG);
        LinearLayout row=d.row();
        TextView cancel=d.captureAction("取消",false,()->{
            if(stopping||closing)return;
            d.dangerDialog().setTitle("取消录音？").setMessage("丢弃本次录音？").setPositiveButton("丢弃",(a,b)->stop(true)).setNegativeButton("继续",null).show();
        });
        final TextView[] pauseRef=new TextView[1];
        pauseRef[0]=d.captureAction("暂停",false,()->{
            if(!stopping&&!closing){
                recorder.pause(!recorder.paused());
                pauseRef[0].setText(recorder.paused()?"继续":"暂停");
                titleView.setText(recorder.paused()?"录音已暂停":"正在记录");
            }
        });
        TextView end=d.captureAction("完成",true,()->stop(false));
        lockableControls.add(cancel);
        lockableControls.add(end);
        lockableControls.add(pauseRef[0]);
        d.weighted(row,cancel);d.hgap(row,SM);d.weighted(row,end);d.hgap(row,SM);d.weighted(row,pauseRef[0]);
        d.add(p,row);
        File dir=new File(getFilesDir(),"audio");dir.mkdirs();
        file=new File(dir,UUID.randomUUID()+".wav");
        if(getWindow()!=null)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        RecordingService.start(this,true);
        started=true;
        recorder.start(file,(f,ms,error)->{
            long id=0;
            if(discard)f.delete();
            else if(f.exists()&&ms>=100){
                try{
                    Store.Note n=new Store.Note();n.audio=f.getName();n.duration=ms;
                    id=VoiceJobs.get(this).store.saveNewInBook(n,selectedBook);
                }catch(Exception ignored){}
            }
            RecordingRecovery.finish(f,id>0||discard||!f.exists());
            final long result=id;
            h.post(()->{
                started=false;h.removeCallbacks(tick);RecordingService.stop(this);
                if(isFinishing()||isDestroyed()){
                    if(result>0){VoiceJobs.get(this).added(result);DesktopWidgets.refresh(this);DesktopJobs.submit(this,result,true);}
                    return;
                }
                if(result>0){
                    VoiceJobs.get(this).added(result);
                    DesktopWidgets.refresh(this);
                    DesktopJobs.submit(this,result,true);
                    titleView.setText("已保存");
                    titleView.setTextColor(d.accent());
                    time.setTextSize(ACTION);
                    time.setTextColor(d.accent());
                    time.setText("✓ 已保存 · 后台转写中");
                    h.postDelayed(this::closeAnimated,d.motion()?380L:200L);
                }else if(discard){
                    closeAnimated();
                }else{
                    d.showFeedback("录音未入库，请检查录音文件");
                    closeAnimated();
                }
            });
        });
        h.post(tick);
    }

    private final Runnable tick=new Runnable(){public void run(){if(!started||stopping)return;long s=recorder.duration()/1000;time.setText(String.format(Locale.ROOT,"%02d:%02d",s/60,s%60));wave.sample(recorder.paused()?0:recorder.level());h.postDelayed(this,d.motion()?50:250);}};
    private void stop(boolean drop){
        if(!started||stopping)return;
        stopping=true;discard=drop;
        h.removeCallbacks(tick);
        lockControls();
        if(wave!=null)wave.clear();
        titleView.setText(drop?"正在取消…":"正在保存…");
        time.setTextColor(d.second());
        recorder.stop();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==1&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)record();else finishWithoutFlash();}
    @Override public void onBackPressed(){if(closing)return;if(started)stop(false);else closeAnimated();}
    @Override protected void onPause(){super.onPause();if(edit!=null&&!saved)getPreferences(0).edit().putString("draft",edit.getText().toString()).commit();}
    @Override protected void onStop(){super.onStop();}
    @Override protected void onDestroy(){
        h.removeCallbacksAndMessages(null);
        if(backdropAnimator!=null){backdropAnimator.cancel();backdropAnimator=null;}
        if(surface!=null)surface.animate().cancel();
        if(started)stop(false);
        RecordingService.stop(this);
        if(owns)occupied=false;
        super.onDestroy();
    }
}
