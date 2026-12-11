package com.pianyu.notes;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import static com.pianyu.notes.DesignTokens.*;

/** Optional, local-only introduction. No permission or network requests. */
@SuppressWarnings("deprecation")
public final class OnboardingActivity extends Activity {
    private static final String PREF="onboarding";
    private static final String[] TITLES={"片羽","想到，就记下","在记录中认识自己","开启你的片羽"};
    private static final String[] SUB={"生命有限，文字留痕。","文字或声音，随时记录。","让散落的思想彼此相遇。","每一次记录，都是时间留下的印记。"};
    private static final String[] BODY={"收藏散落在时间里的思想与生活。","AI 帮你整理，但不改变你的本意。","回顾生活，发现变化，获得新的理解。","AI 配置与笔记导入均可稍后完成。"};
    private Design d; private int page; private boolean replay; private float downX,downY;
    static boolean shouldShow(Context c){
        SharedPreferences p=c.getSharedPreferences(PREF,0);
        if(!p.contains("done")){
            boolean existing=c.getDatabasePath("pianyu.db").exists();
            p.edit().putBoolean("done",existing).commit();
        }
        return !p.getBoolean("done",false);
    }
    @Override public void onCreate(Bundle state){super.onCreate(state);d=new Design(this);replay=getIntent().getBooleanExtra("replay",false);page=state!=null?state.getInt("page"):replay?0:getSharedPreferences(PREF,0).getInt("page",0);page=Math.max(0,Math.min(3,page));show(0);}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("page",page);}
    private void move(int delta){int next=page+delta;if(next<0||next>3)return;page=next;if(!replay)getSharedPreferences(PREF,0).edit().putInt("page",page).commit();show(delta);}
    private void finishGuide(String action){if(!replay)getSharedPreferences(PREF,0).edit().putBoolean("done",true).remove("page").commit();setResult(RESULT_OK,new Intent().putExtra("action",action));finish();}
    @Override public void onBackPressed(){if(page>0)move(-1);else if(replay)finish();else finishGuide("");}
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_DOWN){downX=e.getX();downY=e.getY();}else if(e.getActionMasked()==MotionEvent.ACTION_UP){float dx=e.getX()-downX,dy=e.getY()-downY;if(Math.abs(dx)>d.dp(64)&&Math.abs(dx)>Math.abs(dy)*1.5f){MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();move(dx<0?1:-1);return true;}}return super.dispatchTouchEvent(e);}
    private TextView centered(String text,int size,int color,boolean strong){TextView v=d.text(text,size,color,strong);v.setGravity(Gravity.CENTER);return v;}
    private void show(int direction){
        LinearLayout root=d.col();root.setBackgroundColor(d.paper());setContentView(root);d.applySystemBars(getWindow());QuietInsets.install(root,d.motion());
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout panel=d.readingColumn();d.pad(panel,XL,SM,XL,XL);scroll.addView(panel,new ScrollView.LayoutParams(-1,-2,Gravity.CENTER_HORIZONTAL));
        LinearLayout top=d.row();top.addView(d.button(page>0?"上一步":"",false,()->move(-1)),new LinearLayout.LayoutParams(0,-2,1));if(page==0)top.getChildAt(0).setVisibility(View.INVISIBLE);top.addView(d.button("跳过",false,()->finishGuide("")));d.add(panel,top);
        panel.addView(new View(this),new LinearLayout.LayoutParams(1,0,1));
        Art art=new Art();panel.addView(art,new LinearLayout.LayoutParams(-1,d.dp(156)));d.gap(panel,XL);d.add(panel,centered(TITLES[page],HOME_TITLE,d.ink(),true));d.gap(panel,MD);d.add(panel,centered(SUB[page],SUBTITLE,d.accent(),true));d.gap(panel,SM);d.add(panel,centered(BODY[page],DesignTokens.BODY,d.muted(),false));
        if(page==3){d.gap(panel,LG);LinearLayout card=d.card();d.add(card,d.setting("配置 AI 能力",()->finishGuide("ai")));d.divider(card);d.add(card,d.setting("导入浮墨笔记",()->finishGuide("flomo")));d.divider(card);d.add(card,d.setting("恢复片羽备份",()->finishGuide("restore")));d.add(panel,card);}
        panel.addView(new View(this),new LinearLayout.LayoutParams(1,0,1));d.gap(panel,LG);LinearLayout dots=d.row();dots.setGravity(Gravity.CENTER);dots.setContentDescription("第 "+(page+1)+" 页，共 4 页");for(int i=0;i<4;i++){View dot=new View(this);dot.setBackground(d.shape(i==page?d.accent():d.line(),CAPSULE));dots.addView(dot,new LinearLayout.LayoutParams(d.dp(i==page?18:6),d.dp(6)));if(i<3)d.hgap(dots,SM);}d.add(panel,dots);d.gap(panel,SM);d.add(panel,d.captureAction(page==3?"开始记录":"下一页",true,()->{if(page==3)finishGuide("");else move(1);}));
        if(d.motion()){AppMotion.appear(art,DETAIL_MOTION,d.dp(direction*DETAIL_SHIFT),.65f);}
    }
    private final class Art extends View {
        private final Paint p=new Paint(3);Art(){super(OnboardingActivity.this);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        private void circle(Canvas c,float x,float y,float r,int color){p.setColor(color);c.drawCircle(x,y,r,p);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float scale=Math.min(getWidth()/240f,getHeight()/156f);c.save();c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);circle(c,0,0,70,TINT);circle(c,48,-39,22,WARM_TINT);
            if(page==0){p.setColor(ACCENT);Path leaf=new Path();leaf.moveTo(-42,48);leaf.cubicTo(-38,-40,25,-65,47,-54);leaf.cubicTo(51,12,9,49,-42,48);c.drawPath(leaf,p);p.setColor(WHITE);p.setStrokeWidth(2);c.drawLine(-42,48,30,-39,p);}
            else if(page==1){p.setColor(CARD);c.drawRoundRect(-86,-47,86,47,18,18,p);for(int i=0;i<9;i++){float h=12+(i*17%37);p.setColor(i==8?WARM_INK:ACCENT);c.drawRoundRect(-66+i*15,-h/2,-61+i*15,h/2,3,3,p);}}
            else if(page==2){circle(c,0,0,52,REVIEW_HEAT_2);circle(c,0,0,34,REVIEW_HEAT_3);circle(c,0,0,15,ACCENT);circle(c,48,-39,9,WARM_INK);}
            else{p.setColor(CARD);c.drawRoundRect(-65,-43,65,43,18,18,p);for(int i=0;i<3;i++){circle(c,-44,-25+i*25,6,i==0?WARM_INK:ACCENT);p.setColor(LINE);c.drawRoundRect(-28,-28+i*25,45,-22+i*25,3,3,p);}}c.restore();}
    }
}
