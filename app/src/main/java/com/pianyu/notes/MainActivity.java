package com.pianyu.notes;

import android.Manifest;
import static com.pianyu.notes.DesignTokens.*;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

@SuppressWarnings("deprecation")
public final class MainActivity extends Activity {
    private TagJobs tagJobs; private Knowledge knowledge; private long bookFilter,tagFilter; private final Runnable tagsListener=this::tagsChanged; private Design d; private Store store; private VoiceJobs voice; private CapturePanel capturePanel; private boolean captureFinishing; private volatile boolean discardCapture; private int reviewPeriod=1; private boolean reviewCollectionVisible=false; private long reviewCollectionStart,reviewCollectionEnd,reviewCollectionTag; private boolean reviewCollectionFavorite; private String reviewCollectionTitle=""; private int reviewCollectionLimit=50; private final Map<Long,CardText> voiceCards=new LinkedHashMap<>(); private final VoiceJobs.Listener voiceListener=this::voiceChanged; private KeyVault vault; private Recorder recorder=new Recorder(this);
    private final ExecutorService searchWorker=Executors.newSingleThreadExecutor();
    private final ExecutorService worker=Executors.newSingleThreadExecutor(); private final ExecutorService networkWorker=Executors.newFixedThreadPool(2); private final Handler handler=new Handler(Looper.getMainLooper());
    private LinearLayout root, content, header, pageLayer, navigationBar; private final LinearLayout[] navItems=new LinearLayout[4]; private boolean dockHidden; private int dockScrollAccum; private View captureAnchor; private FrameLayout mainHost, pageHost; private TabMotion tabMotion; private EditText searchInput; private Runnable pendingSearch; private boolean searchMode,focusSearch; private int trashLimit=50; private int searchOffset,searchRelative,searchLimit=50; private long searchAnchor; private String previousQuery=""; private boolean animateNav,animatePeriod; private final Set<Long> expandedCards=new HashSet<>();
    private boolean batchMode=false; private final Set<Long> batchSelected=new LinkedHashSet<>(); private LinearLayout batchBar; private TextView batchCountLabel;
    private boolean isPinned(long id){return getSharedPreferences("pinned_notes",0).getBoolean("p_"+id,false);}
    private void togglePin(long id){boolean next=!isPinned(id);getSharedPreferences("pinned_notes",0).edit().putBoolean("p_"+id,next).apply();toast(next?"已置顶到首页顶部":"已取消置顶");}
    private Set<Long> pinnedNoteIds(){Set<Long> out=new LinkedHashSet<>();for(Map.Entry<String,?> e:getSharedPreferences("pinned_notes",0).getAll().entrySet()){if(e.getKey().startsWith("p_")&&Boolean.TRUE.equals(e.getValue())){try{out.add(Long.parseLong(e.getKey().substring(2)));}catch(Exception ignored){}}}return out;} private ReadingFocus readingFocus; private boolean fontLoading; private int fileJobs; private ScrollView pageScroll; private AlertDialog restoreProgress; private final NavigationState nav=new NavigationState(); private ScrollView pendingScroll; private long scrollGeneration; private long editReturnNote; private int editReturnOffset; private Set<String> editReturnSections=Collections.emptySet(); private int renderedTab=-1; private boolean showingDetail=false,resetOffset=false; private int tab=0, period=1, limit=50; private boolean starred=false, trash=false, notionOptionsScreen=false, busy=false, detail=false, recording=false, destroyed=false, restoring=false;
    private volatile boolean cancelInsight=false;private boolean insightCancelable; private String query=""; private long opened=0; private MediaPlayer player; private long playingNote; private float playbackSpeed=1.0f; private Glyph playingButton;private TextView playingTime; private SeekBar playingSeek; private boolean seeking,playerReady;private int pendingSeek=-1; private TextView busyLabel; private LinearLayout busyRow; private EditText draftEditor; private android.content.SharedPreferences drafts; private static final int PICK_EDITOR_IMAGE=619;private int pendingImageStart=-1,pendingImageEnd=-1;
    private static final String[] TABS={"笔记","回顾","洞察","我的"};
    @Override public void onCreate(Bundle state){super.onCreate(state);boolean guide=OnboardingActivity.shouldShow(this);d=new Design(this);voice=VoiceJobs.get(this);store=voice.store;int recovered=RecordingRecovery.restore(getFilesDir(),store);if(recovered>0)toast("已恢复 "+recovered+" 则录音");tagJobs=TagJobs.get(this,store);knowledge=tagJobs.data;tagJobs.listen(tagsListener);voice.listen(voiceListener);vault=new KeyVault(this);drafts=getSharedPreferences("draft",MODE_PRIVATE);if(state!=null){exportYear=state.getInt("exportYear",0);exportBookId=state.getLong("exportBookId",0);pendingImportBookId=state.getLong("pendingImportBookId",1);pendingImportBookName=state.getString("pendingImportBookName","随记");tab=Math.max(0,Math.min(TABS.length-1,state.getInt("tab",0)));period=Math.max(0,Math.min(1,state.getInt("period",1)));reviewPeriod=Math.max(0,Math.min(Core.PERIODS.length-1,state.getInt("reviewPeriod",1)));nav.restore(state.getIntArray("scroll"));nav.anchor(state.getLong("homeAnchor"),state.getInt("homeRelative"));bookFilter=state.getLong("bookFilter");tagFilter=state.getLong("tagFilter");tagFilterReturn=state.getBoolean("tagFilterReturn",tagFilter>0);starred=state.getBoolean("starred");long[] savedExpanded=state.getLongArray("expandedCards");if(savedExpanded!=null)for(long id:savedExpanded)if(id>0)expandedCards.add(id);query=state.getString("query","");searchMode=state.getBoolean("searchMode",false);searchOffset=state.getInt("searchOffset");searchRelative=state.getInt("searchRelative");searchAnchor=state.getLong("searchAnchor");searchLimit=state.getInt("searchLimit",50);previousQuery=state.getString("previousQuery","");limit=Math.max(50,state.getInt("limit",50));}else if(getIntent().getBooleanExtra("review",false)){tab=2;period=getIntent().getIntExtra("review_period",1)==0?0:1;}else if((getIntent().getBooleanExtra("actions",false)||getIntent().getBooleanExtra("revisit",false))){tab=1;}ReminderJob.schedule(this);boolean reviewReady=PeriodicReview.ensureScheduled(this);render();if(state!=null){long note=state.getLong("openedNote");boolean editing=state.getBoolean("editingNote");Store.Note saved=note>0?store.get(note):null;if(editing&&(note==0||saved!=null&&!store.isTrashed(note))){edit(saved);int length=draftEditor.length();draftEditor.setSelection(Math.max(0,Math.min(length,state.getInt("cursor",length))));restoreScroll(pageScroll,state.getInt("detailOffset"),0,0);}else if(saved!=null){trash=state.getBoolean("trash");showNote(note);restoreScroll(pageScroll,state.getInt("detailOffset"),0,0);}else if(state.getBoolean("trash"))openTrash();else if(state.getBoolean("notionOptionsScreen",false)){openNotionOptions(false);restoreScroll(pageScroll,state.getInt("detailOffset"),0,0);}else if(state.getBoolean("reviewCollectionVisible",false)){reviewCollection(state.getLong("reviewCollectionStart"),state.getLong("reviewCollectionEnd"),state.getLong("reviewCollectionTag"),state.getBoolean("reviewCollectionFavorite"),state.getString("reviewCollectionTitle","时段笔记"),Math.max(1,state.getInt("reviewCollectionLimit",50)));restoreScroll(pageScroll,state.getInt("detailOffset"),0,0);}else if(state.getInt("knowledgeScreen",0)==3&&(bookFilter>0||tagFilter>0)){classificationDetail(0);restoreScroll(pageScroll,state.getInt("detailOffset"),0,0);}else if(state.getInt("knowledgeScreen",0)==2||state.getInt("knowledgeScreen",0)==1){knowledgePage(state.getInt("knowledgeScreen",0)==2);restoreScroll(pageScroll,state.getInt("detailOffset"),0,0);}else if(state.getInt("insightScreen",0)==1){archiveFilter=Math.max(0,Math.min(3,state.getInt("archiveFilter",0)));archiveLimit=Math.max(50,state.getInt("archiveLimit",50));insightBack.push(this::render);insightHistory();restoreScroll(pageScroll,state.getInt("detailOffset"),0,0);}else if(state.getInt("insightScreen",0)==2){Store.Insight article=store.insightById(state.getLong("insightArticleId",0));if(article!=null){archiveFilter=Math.max(0,Math.min(3,state.getInt("archiveFilter",0)));archiveLimit=Math.max(50,state.getInt("archiveLimit",50));insightBack.push(this::render);insightBack.push(this::insightHistory);showInsight(article);restoreScroll(pageScroll,state.getInt("detailOffset"),0,0);}}}if(state==null&&getIntent().getBooleanExtra("review",false))openReviewNotification(getIntent());if(state==null){long rn=getIntent().getLongExtra("revisit_note_id",0);if(rn>0&&store.get(rn)!=null&&!store.isTrashed(rn))showNote(rn);}if(getLastNonConfigurationInstance() instanceof PendingPurge job)observePurge(job);
        if(!reviewReady)toast("自动回顾调度失败，已关闭，可在我的页面重试");tagJobs.kick();if(state==null)handleCapture(getIntent());if(guide&&state==null)startActivityForResult(new Intent(this,OnboardingActivity.class),48);}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("exportYear",exportYear);b.putLong("exportBookId",exportBookId);b.putLong("pendingImportBookId",pendingImportBookId);b.putString("pendingImportBookName",pendingImportBookName==null?"随记":pendingImportBookName);b.putInt("tab",tab);b.putInt("period",period);b.putInt("reviewPeriod",reviewPeriod);rememberScroll();b.putIntArray("scroll",nav.snapshot());b.putLong("homeAnchor",nav.anchorId());b.putInt("homeRelative",nav.anchorRelative());b.putLong("bookFilter",bookFilter);b.putLong("tagFilter",tagFilter);b.putBoolean("tagFilterReturn",tagFilterReturn);b.putBoolean("starred",starred);b.putBoolean("trash",trash);b.putBoolean("notionOptionsScreen",showingDetail&&opened==0&&notionOptionsScreen);b.putString("query",query);b.putBoolean("searchMode",searchMode);b.putInt("searchOffset",searchOffset);b.putInt("searchRelative",searchRelative);b.putLong("searchAnchor",searchAnchor);b.putInt("searchLimit",searchLimit);b.putString("previousQuery",previousQuery);b.putInt("limit",limit);b.putLongArray("expandedCards",expandedCards.stream().filter(id->id>0).sorted().limit(2048).mapToLong(Long::longValue).toArray());b.putLong("openedNote",showingDetail?opened:0);b.putBoolean("editingNote",draftEditor!=null);if(draftEditor!=null){persistDraft();b.putInt("cursor",draftEditor.getSelectionStart());}b.putInt("detailOffset",showingDetail&&pageScroll!=null?pageScroll.getScrollY():0);b.putInt("knowledgeScreen",showingDetail&&opened==0?knowledgeScreen:0);b.putInt("insightScreen",showingDetail&&opened==0?insightScreen:0);b.putLong("insightArticleId",insightArticleId);b.putInt("archiveFilter",archiveFilter);b.putInt("archiveLimit",archiveLimit);b.putBoolean("reviewCollectionVisible",showingDetail&&opened==0&&reviewCollectionVisible);b.putLong("reviewCollectionStart",reviewCollectionStart);b.putLong("reviewCollectionEnd",reviewCollectionEnd);b.putLong("reviewCollectionTag",reviewCollectionTag);b.putBoolean("reviewCollectionFavorite",reviewCollectionFavorite);b.putString("reviewCollectionTitle",reviewCollectionTitle);b.putInt("reviewCollectionLimit",reviewCollectionLimit);}
    private void rememberScroll(){if(showingDetail||pageScroll==null||pageScroll==pendingScroll||renderedTab<0)return;int y=pageScroll.getScrollY();nav.save(renderedTab,y);if(renderedTab==0){nav.anchor(0,0);if(y>0)for(int i=0;i<content.getChildCount();i++){View card=content.getChildAt(i);if(card.getTag() instanceof Long&&card.getBottom()>y){nav.anchor((Long)card.getTag(),y-card.getTop());break;}}}}
    private void restoreScroll(ScrollView target,int offset,long anchor,int relative){pendingScroll=target;long generation=++scrollGeneration;AppMotion.afterLayout(target,()->{if(destroyed||pageScroll!=target||pendingScroll!=target||generation!=scrollGeneration)return;int top=0;boolean found=false;if(anchor>0)for(int i=0;i<content.getChildCount();i++){View card=content.getChildAt(i);if(card.getTag() instanceof Long&&((Long)card.getTag()).longValue()==anchor){top=card.getTop();found=true;break;}}target.scrollTo(0,InteractionRules.scrollForAnchor(top,relative,offset,found));if(pendingScroll==target)pendingScroll=null;});}
    private void resetScroll(){if(renderedTab!=tab)rememberScroll();resetOffset=true;nav.reset(tab);}
    private void render(){if(destroyed||restoring)return;reviewCollectionVisible=false;reviewReturn=null;insightScreen=0;insightArticleId=0;noteBack.clear();insightBack.clear();insightNoteReturn=null;trash=false;notionOptionsScreen=false;knowledgeScreen=0;editReturnNote=0;editReturnSections=Collections.emptySet();if(!resetOffset)rememberScroll();else nav.reset(tab);resetOffset=false;boolean transition=renderedTab!=tab||showingDetail;int priorTab=renderedTab;boolean fromDetail=showingDetail;boolean keepFocus=!transition&&tab==2&&readingFocus!=null&&readingFocus.active();stopPlayer();draftEditor=null;detail=false;opened=0;showingDetail=false;renderedTab=tab;buildShell(false);switch(tab){case 0:home();break;case 1:review();break;case 2:insight();break;default:settings();}animatePeriod=false;if(keepFocus&&readingFocus!=null)readingFocus.set(true);restoreScroll(pageScroll,nav.offset(tab),tab==0?nav.anchorId():0,nav.anchorRelative());if(tabMotion!=null)tabMotion.present(pageLayer,transition&&!fromDetail&&priorTab>=0,d.motion(),tab>=priorTab?1:-1);if(fromDetail&&d.motion())AppMotion.appear(pageLayer,RETURN_MOTION,0,.96f);}
    private void buildShell(boolean isDetail){cancelPendingSearch();searchInput=null;voiceCards.clear();readingFocus=null;pendingScroll=null;
        boolean reuse=!isDetail&&mainHost!=null&&mainHost.getParent()==root&&pageHost!=null;
        if(!reuse){if(tabMotion!=null)tabMotion.clear();root=d.col();root.setClipChildren(false);root.setClipToPadding(false);root.setBackgroundColor(d.paper());setContentView(root);d.applySystemBars(getWindow());QuietInsets.install(root,d.motion(),isDetail);mainHost=null;pageHost=null;tabMotion=null;navigationBar=null;captureAnchor=null;batchBar=null;if(!isDetail){mainHost=new FrameLayout(this);mainHost.setClipChildren(false);mainHost.setClipToPadding(false);pageHost=new FrameLayout(this);mainHost.addView(pageHost,new FrameLayout.LayoutParams(-1,-1));root.addView(mainHost,new LinearLayout.LayoutParams(-1,0,1));tabMotion=new TabMotion(pageHost,d);}}
        pageLayer=new TabMotion.Layer(this);pageLayer.setBackgroundColor(d.paper());pageLayer.setClipChildren(false);pageLayer.setClipToPadding(false);if(isDetail)root.addView(pageLayer,new LinearLayout.LayoutParams(-1,0,1));
        header=d.toolbar();header.setVisibility(View.GONE);d.pad(header,isDetail?LG:NOTE_PAGE,isDetail?XS:SM,isDetail?LG:NOTE_PAGE,isDetail?XS:SM);if(!isDetail)header.setMinimumHeight(d.dp(44));if(!isDetail)d.addCentered(pageLayer,header);busyLabel=d.status(busy?"AI 正在处理，可继续浏览":"");busyLabel.setVisibility(busy?View.VISIBLE:View.GONE);busyLabel.setOnClickListener(v->{if(busy&&insightCancelable)d.dialog().setTitle("停止分层洞察？").setMessage("只会在当前模型请求结束后停止后续分段；已发出的请求可能产生费用。普通润色和转写不受影响。").setPositiveButton("停止后续分段",(a,b)->cancelInsight=true).setNegativeButton("继续",null).show();});busyRow=d.row();busyRow.setGravity(Gravity.CENTER_VERTICAL);d.pad(busyRow,LG,isDetail?XS:0,LG,isDetail?XS:0);busyRow.addView(new ProcessingDot(this,d),new LinearLayout.LayoutParams(d.dp(XL),d.dp(XL)));busyRow.addView(busyLabel,new LinearLayout.LayoutParams(0,-2,1));busyRow.setVisibility((busy||fontLoading||fileJobs>0)?View.VISIBLE:View.GONE);if(!busy&&(fontLoading||fileJobs>0)){busyLabel.setText(fontLoading?"正在导入字体…":"正在导出文件…");busyLabel.setVisibility(View.VISIBLE);}if(!isDetail)d.add(pageLayer,busyRow);pageScroll=new ScrollView(this);pageScroll.setClipToPadding(false);pageScroll.setVerticalScrollBarEnabled(false);final View toolbar=header;toolbar.setBackgroundColor(d.paper());pageScroll.setOnScrollChangeListener((v,x,y,ox,oy)->{toolbar.setElevation(isDetail?0:d.dp(y>0?HEADER_LIFT:0));if(!isDetail)onPrimaryScroll(y,oy);});content=d.readingColumn();int pageInset=!isDetail&&(tab==0||tab==1||tab==2)?NOTE_PAGE:PAGE;d.pad(content,pageInset,isDetail?SM:XS,pageInset,isDetail?XL:96);pageScroll.addView(content,new ScrollView.LayoutParams(-1,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));if(isDetail){
            FrameLayout detailStack=new FrameLayout(this);
            detailStack.addView(pageScroll,new FrameLayout.LayoutParams(-1,-1));
            // Overlay header + busy status bar together below the status bar.
            // Reserve their combined height in pageScroll so content and busyRow never collide with system bars.
            LinearLayout detailTopOverlay=d.col();
            detailTopOverlay.addView(header,new LinearLayout.LayoutParams(-1,-2));
            busyRow.setBackground(new android.graphics.drawable.ColorDrawable(d.headerTranslucent()));
            detailTopOverlay.addView(busyRow,new LinearLayout.LayoutParams(-1,-2));
            detailStack.addView(detailTopOverlay,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
            header.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            header.setBackground(new android.graphics.drawable.ColorDrawable(d.headerTranslucent()));
            // Root draws behind the status bar on detail pages. Keep the toolbar's
            // interactive children below the status/cutout inset, while its
            // background continues seamlessly to the physical screen top.
            final int toolbarLeft=header.getPaddingLeft(), toolbarRight=header.getPaddingRight(), toolbarBottom=header.getPaddingBottom();
            header.setOnApplyWindowInsetsListener((v,insets)->{
                int top;
                if(Build.VERSION.SDK_INT>=30)top=insets.getInsets(android.view.WindowInsets.Type.statusBars()|android.view.WindowInsets.Type.displayCutout()).top;
                else top=insets.getSystemWindowInsetTop();
                if(v.getPaddingTop()!=top+d.dp(XS))v.setPadding(toolbarLeft,top+d.dp(XS),toolbarRight,toolbarBottom);
                return insets;
            });
            header.requestApplyInsets();
            header.setElevation(0f);
            detailTopOverlay.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or_,ob)->{
                int height=b-t;
                if(pageScroll.getPaddingTop()!=height){pageScroll.setPadding(pageScroll.getPaddingLeft(),height,pageScroll.getPaddingRight(),pageScroll.getPaddingBottom());}
            });
            pageLayer.addView(detailStack,new LinearLayout.LayoutParams(-1,0,1));
        }else pageLayer.addView(pageScroll,new LinearLayout.LayoutParams(-1,0,1));
        if(InteractionRules.showPrimaryNavigation(isDetail,searchMode,trash))bottom();else if(navigationBar!=null)navigationBar.setVisibility(View.GONE);}
    private void head(String title,String subtitle,Runnable action,String actionText){header.setVisibility(View.VISIBLE);if(detail)d.toolbarIcon(header,7,"返回",()->onBackPressed());LinearLayout words=d.col();if(!title.isEmpty())d.add(words,d.title(title));if(!subtitle.isEmpty())d.add(words,d.label(subtitle));header.addView(words,new LinearLayout.LayoutParams(0,-2,1));if(detail&&!title.isEmpty())d.centerHeader(header,words);if(action!=null&&!(detail&&"返回".equals(actionText)))header.addView(d.button(actionText,false,action));}
    /** Full-width navigation with a fixed center capture action; never a floating capsule. */
    private void bottom(){
        if(navigationBar==null&&mainHost!=null){
            navigationBar=d.dock();navigationBar.setClipChildren(false);navigationBar.setClipToPadding(false);
            android.graphics.drawable.GradientDrawable fade=new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                d.dockScrimColors());
            navigationBar.setBackground(fade);
            LinearLayout outer=d.readingColumn();outer.setClipChildren(false);outer.setClipToPadding(false);
            d.pad(outer,LG,MD,LG,14);
            LinearLayout islands=d.row();islands.setGravity(Gravity.CENTER_VERTICAL);islands.setClipChildren(false);islands.setClipToPadding(false);
            // Left island: floating pure-white pill holding the 4 navigation tabs.
            LinearLayout pill=d.row();pill.setGravity(Gravity.CENTER_VERTICAL);
            pill.setBackground(d.borderedShape(d.cardColor(),d.noteBorder(),0.75f,27f));
            pill.setElevation(d.dp(6));
            if(Build.VERSION.SDK_INT>=28){pill.setOutlineAmbientShadowColor(CARD_SHADOW);pill.setOutlineSpotShadowColor(CARD_SHADOW);}
            d.pad(pill,XS,XS,XS,XS);
            for(int i=0;i<4;i++){
                final int index=i;
                navItems[i]=d.navigationItem(index,TABS[index],tab==index,false,()->switchTab(index));
                d.weighted(pill,navItems[i]);
            }
            islands.addView(pill,new LinearLayout.LayoutParams(0,d.dp(54),1));
            d.hgap(islands,MD);
            // Right island: independent circular quick-capture FAB (tap = write, long-press = record).
            View add=d.captureNavigationButton(()->edit(null),()->{if(recording||restoring)return;startRecording();});
            captureAnchor=add;
            islands.addView(add,new LinearLayout.LayoutParams(d.dp(54),d.dp(54)));
            d.add(outer,islands);
            d.addCentered(navigationBar,outer);
            mainHost.addView(navigationBar,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        }
        if(batchBar!=null&&batchBar.getParent()==mainHost){mainHost.removeView(batchBar);batchBar=null;}
        if(batchMode&&tab==0&&!detail){
            if(navigationBar!=null)navigationBar.setVisibility(View.GONE);
            showBatchBar();
        }else{
            if(navigationBar!=null){navigationBar.setVisibility(View.VISIBLE);setDockHidden(false,false);dockScrollAccum=0;}
            for(int i=0;i<4;i++)if(navItems[i]!=null)d.selectNavigation(navItems[i],TABS[i],tab==i,animateNav);
            animateNav=false;
        }
    }
    private void showBatchBar(){
        if(mainHost==null)return;
        batchBar=d.dock();batchBar.setClipChildren(false);
        LinearLayout outer=d.readingColumn();d.pad(outer,LG,SM,LG,14);
        LinearLayout pill=d.row();pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(d.borderedShape(d.cardColor(),d.noteBorder(),0.75f,26f));
        pill.setElevation(d.dp(6));d.pad(pill,SM,XS,SM,XS);
        TextView moveBtn=d.text("移笔记本",13,d.ink(),true);moveBtn.setGravity(Gravity.CENTER);moveBtn.setMinHeight(d.dp(42));moveBtn.setBackground(d.ripple(Color.TRANSPARENT,18f));
        moveBtn.setOnClickListener(v->batchMoveBook());AppMotion.press(moveBtn,d::motion);
        TextView tagBtn=d.text("打标签",13,d.accent(),true);tagBtn.setGravity(Gravity.CENTER);tagBtn.setMinHeight(d.dp(42));tagBtn.setBackground(d.ripple(Color.TRANSPARENT,18f));
        tagBtn.setOnClickListener(v->batchAddTag());AppMotion.press(tagBtn,d::motion);
        TextView delBtn=d.text("移回收站",13,d.errorColor(),true);delBtn.setGravity(Gravity.CENTER);delBtn.setMinHeight(d.dp(42));delBtn.setBackground(d.ripple(Color.TRANSPARENT,18f));
        delBtn.setOnClickListener(v->batchTrash());AppMotion.press(delBtn,d::motion);
        d.weighted(pill,moveBtn);d.verticalDivider(pill);d.weighted(pill,tagBtn);d.verticalDivider(pill);d.weighted(pill,delBtn);
        d.add(outer,pill);d.addCentered(batchBar,outer);
        mainHost.addView(batchBar,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        if(d.motion())AppMotion.appear(pill,MOTION,d.dp(14),0.85f);
    }
    private void exitBatchMode(){batchMode=false;batchSelected.clear();render();}
    private void batchMoveBook(){
        if(batchSelected.isEmpty()){toast("请先勾选笔记");return;}
        List<Knowledge.Entry> a=knowledge.books();String[] names=new String[a.size()];
        for(int i=0;i<a.size();i++)names[i]=a.get(i).name;
        d.menu(names,i->{
            long bid=a.get(i).id;
            for(long id:batchSelected)knowledge.move(id,bid);
            toast("已移动 "+batchSelected.size()+" 则笔记至「"+a.get(i).name+"」");
            exitBatchMode();
        });
    }
    private void batchAddTag(){
        if(batchSelected.isEmpty()){toast("请先勾选笔记");return;}
        List<Knowledge.Entry> a=knowledge.tags();
        String[] labels=new String[a.size()+1];
        for(int i=0;i<a.size();i++)labels[i]="#"+a.get(i).name;
        labels[a.size()]="+ 新建标签并应用";
        d.menu(labels,i->{
            if(i==a.size()){
                nameDialog("新建标签","",text->{
                    long tid=knowledge.addManual(text);
                    for(long id:batchSelected)knowledge.attach(id,tid,true);
                    toast("已为 "+batchSelected.size()+" 则笔记添加 #"+text.trim());
                    exitBatchMode();
                });
            }else{
                long tid=a.get(i).id;
                for(long id:batchSelected)knowledge.attach(id,tid,true);
                toast("已为 "+batchSelected.size()+" 则笔记添加 #"+a.get(i).name);
                exitBatchMode();
            }
        });
    }
    private void batchTrash(){
        if(batchSelected.isEmpty()){toast("请先勾选笔记");return;}
        int n=batchSelected.size();
        d.dangerDialog().setTitle("移入回收站？").setMessage("将所选 "+n+" 则笔记移入回收站，可在回收站中恢复。").setPositiveButton("移入",(a,b)->{
            List<Long> trashedIds=new ArrayList<>(batchSelected);
            SharedPreferences.Editor pe=getSharedPreferences("pinned_notes",0).edit();
            for(long id:trashedIds){store.trash(id,true);expandedCards.remove(id);pe.remove("p_"+id);}
            pe.apply();
            DesktopWidgets.refresh(this);
            toast("已移入回收站 "+n+" 则笔记");
            exitBatchMode();
        }).setNegativeButton("取消",null).show();
    }
    private void onPrimaryScroll(int y,int oy){
        if(navigationBar==null||navigationBar.getVisibility()!=View.VISIBLE)return;
        if(y<=d.dp(XL)){dockScrollAccum=0;setDockHidden(false,true);return;}
        int dy=y-oy;
        if(dy==0)return;
        if((dy>0&&dockScrollAccum<0)||(dy<0&&dockScrollAccum>0))dockScrollAccum=dy;
        else dockScrollAccum+=dy;
        if(dockScrollAccum>d.dp(28))setDockHidden(true,true);
        else if(dockScrollAccum<-d.dp(18))setDockHidden(false,true);
    }
    private void setDockHidden(boolean hidden,boolean animate){
        if(navigationBar==null)return;
        if(dockHidden==hidden&&animate)return;
        dockHidden=hidden;
        navigationBar.animate().cancel();
        float targetY=hidden?(navigationBar.getHeight()>0?navigationBar.getHeight()+d.dp(LG):d.dp(104)):0f;
        float targetAlpha=hidden?0f:1f;
        if(animate&&d.motion()){
            navigationBar.animate().translationY(targetY).alpha(targetAlpha)
                .setDuration(hidden?DIALOG_OUT:300)
                .setInterpolator(hidden?AppMotion.easing():AppMotion.spring(MotionRules.Spring.SOFT)).start();
        }else{
            navigationBar.setTranslationY(targetY);
            navigationBar.setAlpha(targetAlpha);
        }
    }
    private void switchTab(int index){if(restoring||index==tab)return;if(recording){toast("请先结束录音");return;}if(searchMode)return;tab=index;animateNav=true;render();}
    private void buildHomeFilterHeader(){
        header.removeAllViews();
        header.setVisibility(View.VISIBLE);
        boolean filtered=starred||bookFilter>0||tagFilter>0;
        LinearLayout bar=d.row();
        bar.setBackground(d.borderedShape(d.cardColor(),d.noteBorder(),0.75f,21f));
        bar.setMinimumHeight(d.dp(42));
        d.pad(bar,14,0,4,0);
        LinearLayout searchZone=d.row();
        searchZone.setMinimumHeight(d.dp(42));
        Glyph mag=new Glyph(this,5,d.muted(),17);
        mag.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        searchZone.addView(mag,new LinearLayout.LayoutParams(d.dp(20),d.dp(20)));
        d.hgap(searchZone,SM);
        String hintText="搜索笔记或标签…";
        if(starred)hintText="收藏笔记 · 点此搜索…";
        else if(bookFilter>0){for(Knowledge.Entry bk:knowledge.books())if(bk.id==bookFilter){hintText="笔记本 · "+bk.name;break;}}
        else if(tagFilter>0){for(Knowledge.Entry tg:knowledge.tags())if(tg.id==tagFilter){hintText="#"+tg.name;break;}}
        TextView hint=d.text(hintText,ACTION,filtered?d.ink():d.muted(),filtered);
        hint.setSingleLine(true);hint.setEllipsize(TextUtils.TruncateAt.END);
        searchZone.addView(hint,new LinearLayout.LayoutParams(0,-2,1));
        searchZone.setContentDescription("搜索笔记");searchZone.setFocusable(true);
        searchZone.setOnClickListener(v->search());
        bar.addView(searchZone,new LinearLayout.LayoutParams(0,-2,1));
        View sep=new View(this);sep.setBackgroundColor(d.line());
        bar.addView(sep,new LinearLayout.LayoutParams(Math.max(1,d.dp(0.75f)),d.dp(18)));
        Glyph filterIcon=new Glyph(this,23,filtered?d.accent():d.second(),18);
        filterIcon.setBackground(d.ripple(Color.TRANSPARENT,CAPSULE));
        filterIcon.setContentDescription("筛选笔记本与收藏");filterIcon.setFocusable(true);
        filterIcon.setOnClickListener(v->openHomeFilterSheet());
        AppMotion.press(filterIcon,d::motion);
        bar.addView(filterIcon,new LinearLayout.LayoutParams(d.dp(48),d.dp(46)));
        header.addView(bar,new LinearLayout.LayoutParams(-1,-2));
    }
    private void openHomeFilterSheet(){
        AppSheet.custom(this,d,"筛选笔记","按收藏、笔记本或标签查看",(body,dismissThen)->{
            LinearLayout list=d.settingCard();
            boolean isAll=!starred&&bookFilter==0&&tagFilter==0;
            d.add(list,d.settingValue("全部笔记",isAll?"当前":"",isAll,()->dismissThen.accept(()->{starred=false;bookFilter=0;tagFilter=0;limit=50;buildHomeFilterHeader();refreshHomeList(true);d.fade(content);})));
            d.divider(list);
            d.add(list,d.settingValue("收藏笔记",starred?"当前":"",starred,()->dismissThen.accept(()->{starred=true;bookFilter=0;tagFilter=0;limit=50;buildHomeFilterHeader();refreshHomeList(true);d.fade(content);})));
            for(Knowledge.Entry bk:knowledge.books()){
                d.divider(list);
                final long bid=bk.id;
                boolean active=!starred&&bookFilter==bid;
                d.add(list,d.settingValue("笔记本 · "+bk.name,active?"当前 · "+bk.count:bk.count+" 则",active,()->dismissThen.accept(()->{starred=false;bookFilter=bid;tagFilter=0;limit=50;buildHomeFilterHeader();refreshHomeList(true);d.fade(content);})));
            }
            d.add(body,list);
            List<Knowledge.Entry> tags=new ArrayList<>(knowledge.tags());
            tags.removeIf(t->t.count<=0);
            if(!tags.isEmpty()){
                tags.sort((a,b)->Integer.compare(b.count,a.count));
                d.gap(body,MD);
                d.add(body,d.label("按标签筛选"));
                d.gap(body,SM);
                WrappingRow flow=d.flow(SM,SM);
                for(int i=0;i<Math.min(18,tags.size());i++){
                    Knowledge.Entry tg=tags.get(i);
                    final long tid=tg.id;
                    TextView pill=d.text("#"+tg.name+" · "+tg.count,12,d.knowledgeInk(tg.color),true);
                    pill.setBackground(d.ripple(d.knowledgeTint(tg.color),12f));
                    d.pad(pill,10,6,10,6);pill.setFocusable(true);
                    pill.setOnClickListener(v->dismissThen.accept(()->{starred=false;bookFilter=0;tagFilter=tid;limit=50;render();}));
                    AppMotion.press(pill,d::motion);
                    flow.addView(pill);
                }
                d.add(body,flow);
            }
            d.gap(body,MD);
            d.add(body,d.captureAction("批量整理笔记",false,()->dismissThen.accept(()->{batchMode=true;batchSelected.clear();render();})));
        });
    }
    private void home(){
        if(searchMode){
            header.setVisibility(View.VISIBLE);
            d.toolbarIcon(header,7,"退出搜索",()->onBackPressed());
            searchInput=d.searchField(query);
            header.addView(searchInput,new LinearLayout.LayoutParams(0,-2,1));
            header.addView(d.iconButton("×","清空搜索内容",()->{if(searchInput!=null){searchInput.setText("");searchInput.requestFocus();}}),new LinearLayout.LayoutParams(d.dp(CONTROL),-2));
            final EditText field=searchInput;
            if(d.motion()&&focusSearch){
                field.setAlpha(0f);
                AppMotion.afterLayout(field,()->{
                    if(field!=searchInput)return;
                    field.setPivotX(field.getWidth());field.setPivotY(field.getHeight()/2f);
                    field.setScaleX(.25f);
                    field.animate().scaleX(1f).alpha(1f).setDuration(180).setInterpolator(AppMotion.linear()).start();
                });
            }
            field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence a,int st,int c,int after){}public void onTextChanged(CharSequence a,int st,int before,int c){if(field!=searchInput)return;query=a.toString().trim();limit=50;cancelPendingSearch();pendingSearch=()->{pendingSearch=null;if(field==searchInput&&!destroyed)refreshHomeList(true);};handler.postDelayed(pendingSearch,SEARCH_DELAY);}public void afterTextChanged(Editable e){}});
            field.setOnEditorActionListener((v,action,event)->{cancelPendingSearch();refreshHomeList(true);hideKeyboard();return true;});
            if(focusSearch){focusSearch=false;field.post(()->{if(field==searchInput){field.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);}});}
        }else if(batchMode){
            header.setVisibility(View.VISIBLE);
            TextView cnt=d.text("已选 "+batchSelected.size()+" 则",SUBTITLE,d.ink(),true);d.digits(cnt);batchCountLabel=cnt;
            header.addView(cnt,new LinearLayout.LayoutParams(0,-2,1));
            header.addView(d.edgeAction("全选",false,()->{
                List<Store.Note> vis=homeNotes(limit);
                if(batchSelected.size()>=vis.size())batchSelected.clear();
                else for(Store.Note x:vis)batchSelected.add(x.id);
                render();
            }));
            d.hgap(header,SM);
            header.addView(d.headerPillAction("完成",this::exitBatchMode));
        }else if(!trash&&query.isEmpty()&&tagFilter==0){
            buildHomeFilterHeader();
        }else{
            header.setVisibility(View.VISIBLE);
            header.addView(d.label(query.isEmpty()?"筛选笔记":"搜索："+query),new LinearLayout.LayoutParams(0,-2,1));
            d.toolbarIcon(header,5,"搜索笔记",()->search());
        }
        homeList();
    }
    private String timelineDayLabel(long created){
        LocalDate date=Instant.ofEpochMilli(created).atZone(ZoneId.systemDefault()).toLocalDate();
        LocalDate today=LocalDate.now();
        if(date.equals(today))return "今天";
        if(date.equals(today.minusDays(1)))return "昨天";
        String[] wk={"","周一","周二","周三","周四","周五","周六","周日"};
        if(date.getYear()==today.getYear())return date.getMonthValue()+"月"+date.getDayOfMonth()+"日 · "+wk[date.getDayOfWeek().getValue()];
        return date.getYear()+"年"+date.getMonthValue()+"月"+date.getDayOfMonth()+"日";
    }
    private String cardTimeOnly(long created){
        LocalTime t=Instant.ofEpochMilli(created).atZone(ZoneId.systemDefault()).toLocalTime();
        return String.format(Locale.ROOT,"%02d:%02d",t.getHour(),t.getMinute());
    }
    private final NoteSearch homeSearch=new NoteSearch();
    private List<Store.Note> homeNotes(int count){
        Set<Long> pins=!searchMode&&!trash&&query.isEmpty()?pinnedNoteIds():Collections.emptySet();
        return store.findNotes(0,query,starred,trash,count,bookFilter,tagFilter,pins,false,null);
    }
    private void homeList(){homeList(null);}
    private void homeList(List<Store.Note> ready){
        if(starred||bookFilter>0||tagFilter>0||(!searchMode&&!query.isEmpty())){
            if(starred){LinearLayout active=d.row();active.addView(d.label("收藏笔记"),new LinearLayout.LayoutParams(0,-2,1));active.addView(d.button("清除",false,()->filter(false,false)));d.add(content,active);}
            if(!searchMode&&!query.isEmpty()){LinearLayout active=d.row();active.addView(d.label("搜索："+query),new LinearLayout.LayoutParams(0,-2,1));active.addView(d.button("清除",false,()->{if(recording)return;query="";resetScroll();render();}));d.add(content,active);}
            if(bookFilter>0||tagFilter>0){LinearLayout active=d.row();String label="分类阅读";for(Knowledge.Entry e:bookFilter>0?knowledge.books():knowledge.tags())if(e.id==(bookFilter>0?bookFilter:tagFilter))label=(bookFilter>0?"笔记本 · ":"#")+e.name;active.addView(d.label(label),new LinearLayout.LayoutParams(0,-2,1));active.addView(d.button("清除",false,()->filter(false,false)));d.add(content,active);}
        }
        if(searchMode&&SearchRanges.terms(query).isEmpty()){d.gap(content,LG);d.add(content,d.label("可搜正文、原文、转写和标签。用空格分隔多个关键词。"));return;}
        List<Store.Note> notes=ready==null?homeNotes(limit+1):ready;
        boolean more=notes.size()>limit;
        if(more)notes=notes.subList(0,limit);
        if(searchMode&&!notes.isEmpty()){d.add(content,d.label((more?"已显示 ":"找到 ")+notes.size()+" 则笔记"));d.gap(content,SM);}
        if(notes.isEmpty()){empty(trash?"回收站是空的":query.isEmpty()?(starred?"还没有收藏笔记":"暂无笔记"):"未找到相关笔记",trash?"移入回收站的笔记可恢复。":searchMode?"试试更短的关键词，或检查输入是否有错别字。":"写下此刻的想法，或长按右下角按钮直接语音记录。");if(!trash&&!searchMode&&!starred&&query.isEmpty()){LinearLayout ctaRow=d.row();d.pad(ctaRow,XS,0,0,0);ctaRow.addView(d.headerPillAction("写下第一则片羽",()->edit(null)));d.add(content,ctaRow);}}
        Map<Long,Knowledge.CardInfo> page=knowledge.loadPage(notes);
        boolean grouped=!searchMode&&!trash&&query.isEmpty();
        if(batchMode){
            for(Store.Note n:notes){
                LinearLayout wrap=d.col();
                boolean sel=batchSelected.contains(n.id);
                LinearLayout pickBar=d.row();d.pad(pickBar,XS,SM,XS,2);
                TextView dt=d.noteDate(Core.date(n.created));d.digits(dt);
                pickBar.addView(dt,new LinearLayout.LayoutParams(0,-2,1));
                TextView pill=d.text(sel?"✓ 已选":"○ 选择",11,sel?d.softAccentInk():d.muted(),sel);
                pill.setBackground(d.ripple(sel?d.tint():d.softNeutral(),8f));
                d.pad(pill,10,4,10,4);pill.setFocusable(true);
                pill.setOnClickListener(v->{
                    boolean nowSel=!batchSelected.contains(n.id);
                    if(nowSel)batchSelected.add(n.id);else batchSelected.remove(n.id);
                    pill.setText(nowSel?"✓ 已选":"○ 选择");
                    pill.setTextColor(nowSel?d.softAccentInk():d.muted());
                    pill.setTypeface(null,nowSel?Typeface.BOLD:Typeface.NORMAL);
                    pill.setBackground(d.ripple(nowSel?d.tint():d.softNeutral(),8f));
                    if(batchCountLabel!=null)batchCountLabel.setText("已选 "+batchSelected.size()+" 则");
                });
                AppMotion.press(pill,d::motion);
                pickBar.addView(pill);
                d.add(wrap,pickBar);
                noteCard(n,wrap,false,page.get(n.id));
                d.add(content,wrap);
            }
        }else{
            List<Store.Note> pinnedList=new ArrayList<>(), regularList=new ArrayList<>();
            if(grouped){
                for(Store.Note n:notes){if(isPinned(n.id))pinnedList.add(n);else regularList.add(n);}
                if(!pinnedList.isEmpty()){
                    d.add(content,d.timelineHeader("置顶",true));
                    for(Store.Note n:pinnedList)noteCard(n,content,false,page.get(n.id));
                }
            }else regularList=notes;
            String lastDay="";
            for(Store.Note n:regularList){
                if(grouped){
                    String day=timelineDayLabel(n.created);
                    if(!day.equals(lastDay)){
                        boolean isFirstDay=lastDay.isEmpty()&&pinnedList.isEmpty();
                        lastDay=day;
                        d.add(content,d.timelineHeader(day,isFirstDay));
                    }
                    noteCard(n,content,true,page.get(n.id));
                }else noteCard(n,content,false,page.get(n.id));
            }
        }
        if(more)addHomeMore();
    }
    private void addHomeMore(){
        final LinearLayout owner=content;
        final int footer=owner.getChildCount();
        final LocalDate day=LocalDate.now();
        final int previousLimit=limit;
        d.gap(owner,SM);
        d.add(owner,d.button("加载更多",false,()->{
            if(owner!=content||detail||tab!=0||limit!=previousLimit)return;
            limit+=50;
            if(batchMode||searchMode||trash||!query.isEmpty()||!day.equals(LocalDate.now())){
                refreshHomeList(false);
                return;
            }
            List<Store.Note> rows=homeNotes(limit+1);
            int shown=voiceCards.size();
            // A pin, edit, deletion or import can move the page boundary while the list is open.
            if(shown!=previousLimit||!sameHomePrefix(rows)||isPinned(rows.get(shown).id)){
                replaceHomeList(false,rows);
                return;
            }
            owner.removeViews(footer,owner.getChildCount()-footer);
            Store.Note previous=rows.get(shown-1);
            String lastDay=isPinned(previous.id)?"":timelineDayLabel(previous.created);
            List<Store.Note> next=rows.subList(shown,Math.min(limit,rows.size()));
            Map<Long,Knowledge.CardInfo> page=knowledge.loadPage(next);
            for(Store.Note note:next){
                String label=timelineDayLabel(note.created);
                if(!label.equals(lastDay))d.add(owner,d.timelineHeader(label,false));
                lastDay=label;
                noteCard(note,owner,true,page.get(note.id));
            }
            if(rows.size()>limit)addHomeMore();
        }));
    }
    private boolean sameHomePrefix(List<Store.Note> rows){
        if(voiceCards.isEmpty()||rows.size()<=voiceCards.size())return false;
        int i=0;
        for(CardText card:voiceCards.values()){
            Store.Note row=rows.get(i++),prev=card.note;
            if(row.id!=prev.id||row.created!=prev.created||row.updated!=prev.updated
                    ||row.starred!=prev.starred||!row.body.equals(prev.body)||card.pinned!=isPinned(row.id))return false;
        }
        return true;
    }
    private void refreshHomeList(boolean top){
        if(detail||tab!=0||content==null)return;
        homeSearch.cancel();
        if(searchMode&&!SearchRanges.terms(query).isEmpty()){
            final LinearLayout target=content;
            homeSearch.submit(searchWorker,handler,store,query,starred,bookFilter,tagFilter,limit+1,false,
                results->{if(!destroyed&&content==target&&searchMode)replaceHomeList(top,results);},
                ()->{if(!destroyed&&content==target)toast("搜索未完成，请重试");});
        }else replaceHomeList(top,null);
    }
    private void replaceHomeList(boolean top,List<Store.Note> ready){
        int y=pageScroll.getScrollY(),relative=0;
        long anchor=0;
        if(!top&&y>0)for(CardText card:voiceCards.values()){
            if(card.card.getBottom()>y){anchor=card.note.id;relative=y-card.card.getTop();break;}
        }
        stopPlayer();voiceCards.clear();content.removeAllViews();homeList(ready);
        if(top){nav.reset(0);pageScroll.scrollTo(0,0);}
        else restoreScroll(pageScroll,y,anchor,relative);
    }
    private void cancelPendingSearch(){
        homeSearch.cancel();
        if(pendingSearch!=null){handler.removeCallbacks(pendingSearch);pendingSearch=null;}
    }
    private void leaveSearch(boolean redraw){if(!searchMode)return;cancelPendingSearch();hideKeyboard();searchMode=false;query=previousQuery;limit=searchLimit;nav.save(0,searchOffset);nav.anchor(searchAnchor,searchRelative);pendingScroll=pageScroll;if(redraw)render();}
    private void openTrash(){if(recording||restoring)return;trash=true;detail=true;opened=0;buildDetailShell();List<Store.Note> deleted=store.notes(0,"",false,true,trashLimit);head("回收站","",deleted.isEmpty()?null:this::confirmEmptyTrash,deleted.isEmpty()?"":"清空");if(deleted.isEmpty())empty("回收站是空的","移入回收站的笔记会保留在这里，可以从笔记菜单中恢复或彻底删除。");Map<Long,Knowledge.CardInfo> page=knowledge.loadPage(deleted);for(Store.Note n:deleted)noteCard(n,content,false,page.get(n.id));if(deleted.size()==trashLimit)d.add(content,d.button("加载更多",false,()->{trashLimit+=50;openTrash();}));}
    private static final class PendingPurge {
        final long id;
        final CompletableFuture<Integer> result;
        PendingPurge(long id,Store store,List<Long> ids,File dir,Executor worker){
            this.id=id;
            result=CompletableFuture.supplyAsync(()->store.purgeSelected(ids,dir),worker);
        }
    }
    private PendingPurge pendingPurge;
    @Override public Object onRetainNonConfigurationInstance(){return pendingPurge;}
    private void observePurge(PendingPurge job){
        pendingPurge=job;
        job.result.whenCompleteAsync((count,error)->{
            if(destroyed||job!=pendingPurge)return;
            pendingPurge=null;
            if(error!=null){toast("删除失败，请重试");return;}
            toast(job.id==0?"已彻底清除 "+count+" 则笔记":count==0?"回收站已更新":"已彻底删除");
            if(trash&&detail&&draftEditor==null&&!restoring&&(opened==0||opened==job.id))openTrash();
        },handler::post);
    }
    private void purgeConfirmed(long id){
        if(pendingPurge!=null||restoring||destroyed)return;
        // A later addition to the trash must never be covered by an earlier confirmation.
        final List<Long> ids;
        try{ids=id==0?store.trashSnapshot():Collections.singletonList(id);}
        catch(RuntimeException unavailable){toast("读取回收站失败，请重试");return;}
        Context app=getApplicationContext();
        PendingPurge job=new PendingPurge(id,store,ids,getFilesDir(),worker);
        job.result.thenAcceptAsync(count->{if(count>0)DesktopWidgets.refresh(app);},handler::post);
        observePurge(job);
    }
    private void confirmEmptyTrash(){if(pendingPurge!=null)return;d.dangerDialog().setTitle("清空回收站？").setMessage("将永久删除回收站中的全部笔记及其孤立录音、图片，此操作不可撤销。").setPositiveButton("清空",(a,b)->purgeConfirmed(0)).setNegativeButton("取消",null).show();}
    private void confirmPurgeNote(long id){d.dangerDialog().setTitle("彻底删除这则笔记？").setMessage("笔记正文、历史版本及仅此笔记使用的录音与图片将被永久删除，无法恢复。").setPositiveButton("彻底删除",(a,b)->purgeConfirmed(id)).setNegativeButton("取消",null).show();}
    private void filter(boolean favorite,boolean deleted){if(recording)return;if(searchMode){leaveSearch(false);}starred=favorite;trash=deleted;bookFilter=tagFilter=0;query="";limit=50;resetScroll();render();}
    private void noteCard(Store.Note n){noteCard(n,content,false);}
    private void noteCard(Store.Note n,LinearLayout parent){noteCard(n,parent,false);}
    private void noteCard(Store.Note n,LinearLayout parent,boolean timeOnly){noteCard(n,parent,timeOnly,null);}
    private void noteCard(Store.Note n,LinearLayout parent,boolean timeOnly,Knowledge.CardInfo info){LinearLayout c=d.noteSurface();c.setTag(n.id);String vis=n.visible();boolean shortNote=vis.length()<=68&&!vis.contains("\n")&&n.audio.isEmpty()&&!vis.contains("pianyu-image://");d.pad(c,15,shortNote?14:16,15,shortNote?6:7);boolean searching=searchMode&&!detail&&tab==0&&!query.isEmpty();
        TextView sourceHint=searching?d.label(""):null;
        if(searching)d.add(c,sourceHint);
        TextView t=d.noteCardBody(searching?"":vis);t.setTextIsSelectable(true);c.addView(t,new LinearLayout.LayoutParams(-1,-2));ReadOnlyPreview preview=new ReadOnlyPreview(d,t,searching?new HashSet<>():expandedCards,n.id);d.add(c,preview.control());LinearLayout images=d.col();d.add(c,images);LinearLayout status=d.col();d.add(c,status);if(!n.audio.isEmpty()){d.gap(c,6);audioRow(c,n);}WrappingRow tags=d.flow(6,XS);d.add(c,tags);LinearLayout meta=d.row();LinearLayout.LayoutParams metaLp=new LinearLayout.LayoutParams(-1,-2);metaLp.topMargin=d.dp(4);
        TextView date=d.noteDate(timeOnly?cardTimeOnly(n.created):Core.date(n.created));
        d.digits(date);
        date.setMinHeight(d.dp(40));date.setGravity(Gravity.CENTER_VERTICAL);
        // Home and search cards stay inline. Only their menu leads to details or editing.
        if(!batchMode&&(detail||tab!=0)){
            date.setContentDescription(date.getText()+"，打开笔记");
            date.setOnClickListener(v->{if(c.isAttachedToWindow())showNote(n.id,CardTransition.capture(c));});
        }
        meta.addView(date,new LinearLayout.LayoutParams(-2,-2));d.hgap(meta,SM);TextView book=d.noteDate("");book.setMaxLines(1);book.setEllipsize(TextUtils.TruncateAt.END);book.setMinHeight(d.dp(40));
        LinearLayout bookSpace=d.row();
        bookSpace.addView(book,new LinearLayout.LayoutParams(-2,-2));
        meta.addView(bookSpace,new LinearLayout.LayoutParams(0,-2,1));
        d.compactIcon(meta,6,"笔记菜单",()->menu(n,c));c.addView(meta,metaLp);CardText binding=new CardText(c,t,images,status,tags,preview,book);binding.sourceHint=sourceHint;updateCard(binding,n,info);if(parent==content&&!detail&&tab==0)voiceCards.put(n.id,binding);d.addListCard(parent,c);}
    private static final class CardText {Store.Note note;boolean pinned;final LinearLayout card,images,status;final TextView body,book;TextView sourceHint;final WrappingRow tags;final ReadOnlyPreview preview;String lastPhase;String taxonomySignature;String rawBody;String highlightedQuery;CardText(LinearLayout card,TextView body,LinearLayout images,LinearLayout status,WrappingRow tags,ReadOnlyPreview preview,TextView book){this.book=book;this.card=card;this.body=body;this.images=images;this.status=status;this.tags=tags;this.preview=preview;}}
    private void updateCard(CardText binding,Store.Note n){updateCard(binding,n,null);}
    private void updateCard(CardText binding,Store.Note n,Knowledge.CardInfo info){
        binding.note=n;
        binding.pinned=isPinned(n.id);
        String vis=n.visible();
        if(binding.sourceHint!=null){
            NoteSearch.Preview snippet=NoteSearch.preview(n,query,145);
            vis=snippet.text;
            binding.sourceHint.setText(snippet.source);
            binding.sourceHint.setVisibility(snippet.source.isEmpty()?View.GONE:View.VISIBLE);
        }
        boolean hasText=!PlainNoteTypography.display(NoteImages.stripImageLines(vis)).isEmpty();String match=!detail&&tab==0?query:"";boolean bodyChanged=!TextUtils.equals(binding.rawBody,vis)||!TextUtils.equals(binding.highlightedQuery,match);if(bodyChanged){binding.rawBody=vis;binding.highlightedQuery=match;d.markdownInto(binding.body,vis,false,match);binding.images.removeAllViews();boolean hasImages=NoteImages.addGallery(binding.images,d,this,n.body,true,null);binding.images.setVisibility(hasImages?View.VISIBLE:View.GONE);d.pad(binding.images,0,hasImages&&hasText?SM:0,0,0);}binding.body.setVisibility(hasText?View.VISIBLE:View.GONE);binding.preview.refresh();binding.status.removeAllViews();String phase=voice.state(n.id);boolean phaseChanged=binding.lastPhase!=null&&!binding.lastPhase.equals(phase);binding.lastPhase=phase;String label=n.audio.isEmpty()?"":VoiceRules.label(phase,!n.transcript.isEmpty());binding.status.setVisibility(label.isEmpty()?View.GONE:View.VISIBLE);if(!label.isEmpty()){d.add(binding.status,VoiceRules.inFlight(phase)?d.processingLabel(label):d.text(label,ACTION,AI_INK,true));if(!trash&&VoiceRules.retry(phase,!n.transcript.isEmpty())){d.add(binding.status,d.button(VoiceRules.retryLabel(phase),false,()->retryVoice(n.id,phase)));}else if(VoiceRules.inFlight(phase)){d.add(binding.status,d.label("原始录音已保存，可继续记录"));}}updateTaxonomy(binding,n,info);d.pad(binding.tags,0,binding.tags.getVisibility()==View.VISIBLE?SM:0,0,0);if(phaseChanged&&d.motion()){if(bodyChanged&&hasText)d.fade(binding.body);else if(!label.isEmpty())d.fade(binding.status);}}
    private void voiceChanged(long id,boolean added){tagJobs.kick();if(destroyed||restoring)return;Store.Note n=store.get(id);if(n==null)return;if(added){if(searchMode&&!detail&&tab==0){refreshHomeList(false);return;}if(!detail&&tab==0&&!starred&&!trash&&query.isEmpty()&&bookFilter==0&&tagFilter==0&&!recording&&!voiceCards.containsKey(id)){resetScroll();render();}return;}CardText binding=voiceCards.get(id);if(binding!=null&&binding.card.getParent()!=null){updateCard(binding,n);}else if(detail&&opened==id&&draftEditor==null&&!recording&&playingNote!=id)showNote(id);}
    private boolean featherShown;
    private void empty(String title,String desc){if(!detail&&tab==0&&!searchMode&&!starred&&bookFilter==0&&tagFilter==0&&query.isEmpty()&&title.equals("暂无笔记")&&!featherShown){featherShown=true;FeatherMark mark=new FeatherMark(this,d);content.addView(mark,new LinearLayout.LayoutParams(d.dp(FEATHER_WIDTH),d.dp(FEATHER_HEIGHT)));mark.enter();}d.add(content,d.emptyState(title,desc));}
    private void search(){if(recording||searchMode)return;rememberScroll();searchOffset=nav.offset(0);searchAnchor=nav.anchorId();searchRelative=nav.anchorRelative();searchLimit=limit;previousQuery=query;query="";searchMode=true;focusSearch=true;limit=50;resetScroll();render();}
    private void menu(Store.Note n){menu(n,null);}
    private void menu(Store.Note n,View source){if(recording||restoring||(trash&&pendingPurge!=null)){toast("请先结束当前操作");return;}Store.Note fresh=store.get(n.id);if(fresh==null)return;boolean inTrash=store.isTrashed(fresh.id);String[] opts=inTrash?new String[]{"恢复笔记","查看完整笔记","彻底删除"}:new String[]{"编辑笔记",fresh.starred?"取消收藏":"收藏笔记","AI 润色","提取行动","查看原文与历史版本","复制全文","分享笔记","移入回收站","移动至笔记本","管理本则标签",isPinned(fresh.id)?"取消置顶":"置顶笔记"};d.menu(opts,i->{if(inTrash){if(i==0){confirmRestoreNote(fresh.id);}else if(i==1)showNote(fresh.id);else confirmPurgeNote(fresh.id);return;}switch(i){case 0:edit(fresh);break;case 1:store.toggleStar(fresh.id);if(detail&&opened==fresh.id)showNote(fresh.id);else if(!detail&&tab==0&&!starred&&voiceCards.containsKey(fresh.id))refreshNote(fresh.id);else render();break;case 2:polish(fresh.id);break;case 3:extract(fresh.id);break;case 4:showNote(fresh.id,source==null?null:CardTransition.capture(source));break;case 5:((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("片羽",fresh.visible()));toast("已复制全文");break;case 6:{Knowledge.Entry bk=knowledge.book(fresh.id);ShareCard.show(this,d,bk.name,"",fresh.visible(),Core.day(fresh.created).replace('-','.'));break;}case 7:deleteNote(fresh.id);break;case 8:chooseNotebook(fresh.id);break;case 9:chooseTags(fresh.id);break;case 10:togglePin(fresh.id);if(detail&&opened==fresh.id)showNote(fresh.id);else if(!detail&&tab==0)refreshHomeList(false);else render();break;}});}
    private void confirmRestoreNote(long id){d.dialog().setTitle("恢复这则笔记？").setMessage("笔记将移出回收站，正文与原始录音保持不变。").setPositiveButton("恢复",(a,b)->{if(store.get(id)==null){toast("笔记不存在");return;}store.trash(id,false);DesktopWidgets.refresh(this);tagJobs.kick();if(trash)openTrash();else render();}).setNegativeButton("取消",null).show();}
    private void deleteNote(long id){d.dangerDialog().setTitle("移入回收站？").setMessage("原文和录音仍会保留。").setPositiveButton("移入",(x,y)->{store.trash(id,true);getSharedPreferences("pinned_notes",0).edit().remove("p_"+id).apply();DesktopWidgets.refresh(this);expandedCards.remove(id);render();}).setNegativeButton("取消",null).show();}
    private void showNote(long id){showNote(id,null);}
    private void showNote(long id,android.graphics.Rect origin){boolean sameDetail=showingDetail&&opened==id&&draftEditor==null&&pageScroll!=null;boolean returningEdit=editReturnNote==id&&draftEditor!=null;boolean wasFocused=sameDetail&&readingFocus!=null&&readingFocus.active();int priorOffset=sameDetail?pageScroll.getScrollY():returningEdit?editReturnOffset:0;Set<String> expanded=sameDetail?d.expandedSections(content):returningEdit?editReturnSections:restoringNoteParent?parentSections:Collections.emptySet();if(restoring)return;if(recording){toast("请先结束录音");return;}Store.Note n=store.get(id);if(n==null)return;if(showingDetail&&opened==0&&pageScroll!=null){if(insightNoteReturn!=null){insightNoteOffset=pageScroll.getScrollY();insightSections=d.expandedSections(content);}if(reviewReturn!=null)reviewNoteOffset=pageScroll.getScrollY();if(trash)trashNoteOffset=pageScroll.getScrollY();}if(!restoringNoteParent&&knowledgeScreen==3&&opened==0&&draftEditor==null){
            int backOffset=pageScroll.getScrollY();noteBack.push(()->classificationDetail(backOffset));
        }if(!restoringNoteParent&&showingDetail&&opened>0&&opened!=id&&draftEditor==null){long parent=opened;int offset=pageScroll.getScrollY();Set<String> sections=d.expandedSections(content);noteBack.push(()->{restoringNoteParent=true;parentSections=sections;try{if(store.get(parent)==null){backDetail();return;}showNote(parent);restoreScroll(pageScroll,offset,0,0);}finally{restoringNoteParent=false;parentSections=Collections.emptySet();}});}detail=true;opened=id;buildDetailShell(!sameDetail&&!returningEdit);pageLayer.setBackgroundColor(d.cardColor());header.setBackground(new android.graphics.drawable.ColorDrawable(d.readingHeaderTranslucent()));content.setTag(expanded);editReturnNote=0;editReturnSections=Collections.emptySet();head("","",null,"");boolean deleted=store.isTrashed(id);if(!deleted){d.toolbarIcon(header,17,"编辑这则笔记",()->edit(n));d.toolbarIcon(header,6,"更多笔记操作",()->menu(n));}LinearLayout c=d.article();d.add(c,d.label(Core.date(n.created)+(n.starred?"  ·  已收藏":"")));d.gap(c,LG);String displayText=PlainNoteTypography.display(NoteImages.stripImageLines(n.body));if(!displayText.isEmpty()||NoteImages.orderedReferenced(n.body).isEmpty()){TextView b=d.markdown(n.body.isEmpty()?"暂无文字":n.body,false);b.setTextIsSelectable(true);d.add(c,b);}if(!NoteImages.orderedReferenced(n.body).isEmpty()){if(!displayText.isEmpty())d.gap(c,MD);NoteImages.addGallery(c,d,this,n.body,false,null);}if(!n.audio.isEmpty()){d.gap(c,LG);audioRow(c,n);}if(!deleted&&StabilityRules.meaningful(n.body)){d.gap(c,LG);LinearLayout diveRow=d.row();TextView dive=d.text("单篇深挖洞察 →",13,d.warmInk(),true);dive.setBackground(d.ripple(d.warmTint(),14f));d.pad(dive,14,8,14,8);dive.setFocusable(true);dive.setOnClickListener(v->generateSingleNoteInsight(n));AppMotion.press(dive,d::motion);diveRow.addView(dive);d.add(c,diveRow);}d.add(content,c);if(deleted){d.add(content,d.button("恢复笔记",true,()->confirmRestoreNote(id)));if(priorOffset>0)restoreScroll(pageScroll,priorOffset,0,0);return;}if(!n.audio.isEmpty()){String phase=voice.state(id);String label=VoiceRules.label(phase,!n.transcript.isEmpty());if(!label.isEmpty())d.add(content,VoiceRules.inFlight(phase)?d.processingLabel(label):d.text(label,ACTION,AI_INK,true));if(VoiceRules.retry(phase,!n.transcript.isEmpty()))d.add(content,d.button(VoiceRules.retryLabel(phase),false,()->retryVoice(id,phase)));}if(!n.polished.isEmpty()&&!n.polished.equals(n.body)){d.disclosure(content,"AI 润色建议 · 未覆盖原文",group->{d.add(group,d.markdown(n.polished,true));d.gap(group,MD);d.add(group,d.button("采用建议作为显示正文",true,()->{if(!store.adoptPolished(id,n.body,n.polished)){toast("正文或 AI 建议已更新，请重新确认");showNote(id);return;}tagJobs.kick();showNote(id);}));});}if(!n.original.isEmpty()&&!n.original.equals(n.body))d.disclosure(content,"初始原文",group->d.add(group,d.markdown(n.original,false)));if(!n.transcript.isEmpty()&&!n.transcript.equals(n.body))d.disclosure(content,"原始语音转写",group->d.add(group,d.markdown(n.transcript,false)));List<String> rev=store.revisions(id);if(!rev.isEmpty())d.disclosure(content,"历史版本 · "+rev.size(),group->{for(String version:rev){d.add(group,d.markdown(version,false));d.add(group,d.button("恢复此版本",false,()->{store.editBody(id,version);tagJobs.kick();showNote(id);}));d.divider(group);}});d.disclosure(content,"相关手记",group->relatedNotes(n,group));installReadingFocus(c,wasFocused);if(priorOffset>0)restoreScroll(pageScroll,priorOffset,0,0);if(!sameDetail&&!returningEdit)CardTransition.enter(root,pageScroll,content,origin,d);}
    private void installReadingFocus(View article,boolean active){View control=d.icon(14,"沉浸阅读",()->{if(readingFocus!=null)readingFocus.toggle();});header.addView(control,new LinearLayout.LayoutParams(d.dp(CONTROL),d.dp(CONTROL)));readingFocus=new ReadingFocus(content,header,pageScroll,article,control,showingDetail,showingDetail?null:navigationBar);if(active)readingFocus.set(true);}
    private void retryVoice(long id,String phase){if(vault.autoAsr())transcribe(id);else confirmTranscribe(id);}
    private void confirmTranscribe(long id){if(voice.active(id))return;if(!vault.configured()){toast("请先在「我的」设置 API Key");return;}AlertDialog.Builder dialog=d.dialog().setTitle("处理原始录音？").setMessage("将录音或转写文字发送至 DeepSeek，可能产生费用。原录音与原始转写仍保存在本机。选择「以后自动转写」也将授权未来录音自动上传，可在设置关闭。").setPositiveButton("仅本次",(a,b)->transcribe(id)).setNegativeButton("取消",null);if(!vault.autoAsr())dialog.setNeutralButton("以后自动转写",(a,b)->{vault.autoAsr(true);transcribe(id);});dialog.show();}
    private void buildDetailShell(){buildDetailShell(true);}
    private void buildDetailShell(boolean transition){reviewCollectionVisible=false;rememberScroll();showingDetail=true;stopPlayer();draftEditor=null;buildShell(true);if(transition)d.enter(content,true);}
    private boolean editorNormalizing=false;
    private Runnable refreshEditorImages;
    private final List<String> draftImages=new ArrayList<>();
    private DraftState draftState;
    private String initialEditorBody;
    private boolean openedWithDraft;
    private Set<Long> draftTags=new LinkedHashSet<>();
    private static EditHistory.State editState(String text,EditText field){
        return new EditHistory.State(text,field.getSelectionStart(),field.getSelectionEnd());
    }
    private void chooseDraftTags(TextView tagPill){
        AppSheet.custom(this,d,"选择标签","点击即可快速勾选或取消标签",(body,dismissThen)->{
            WrappingRow flow=d.flow(8,8);
            List<Knowledge.Entry> allTags=knowledge.tags();
            for(Knowledge.Entry tg:allTags){
                boolean sel=draftTags.contains(tg.id);
                TextView chip=d.text("#"+tg.name,13,sel?d.softAccentInk():d.ink(),sel);
                chip.setBackground(d.ripple(sel?d.tint():d.softNeutral(),14f));
                d.pad(chip,12,7,12,7);
                chip.setOnClickListener(v->{
                    boolean next=!draftTags.contains(tg.id);
                    if(next)draftTags.add(tg.id);else draftTags.remove(tg.id);
                    chip.setTextColor(next?d.softAccentInk():d.ink());
                    chip.setTypeface(null,next?Typeface.BOLD:Typeface.NORMAL);
                    chip.setBackground(d.ripple(next?d.tint():d.softNeutral(),14f));
                    persistDraftAsync();
                tagPill.setText(draftTags.isEmpty()?"+ 标签":"标签 · "+draftTags.size()+" ▾");
                });
                AppMotion.press(chip,d::motion);
                flow.addView(chip);
            }
            d.add(body,flow);
            d.gap(body,MD);
            d.add(body,d.captureAction("+ 新建标签",false,()->dismissThen.accept(()->nameDialog("新建标签","",text->{
                long tid=knowledge.addManual(text);
                draftTags.add(tid);
                persistDraftAsync();
                tagPill.setText("标签 · "+draftTags.size()+" ▾");
            }))));
        });
    }
    private void edit(Store.Note n){if(recording||restoring||draftEditor!=null)return;editReturnNote=n!=null&&showingDetail&&draftEditor==null&&opened==n.id?n.id:0;editReturnOffset=editReturnNote!=0?pageScroll.getScrollY():0;editReturnSections=editReturnNote!=0?d.expandedSections(content):Collections.emptySet();detail=true;opened=n==null?0:n.id;buildDetailShell();pageLayer.setBackgroundColor(d.cardColor());header.setBackgroundColor(d.cardColor());String key="draft_"+opened;
        long preferred=bookFilter>0?bookFilter:1;
        if(n==null&&drafts.contains(key))preferred=getSharedPreferences("composer",0).getLong("draftBook",1);
        draftState=DraftState.read(drafts,key,n,knowledge,preferred);
        final DraftState session=draftState;
        head("","",()->{if(draftEditor!=null&&session==draftState)saveDraft(n,key,false);},"完成");LinearLayout paper=d.article();
        draftTags=draftState.tags;
        LinearLayout metaRow=d.row();
        if(n==null){
            draftBook=draftState.book;String bookName="随记";boolean found=false;
            for(Knowledge.Entry entry:knowledge.books())if(entry.id==draftBook){bookName=entry.name;found=true;break;}
            if(!found){draftBook=1;for(Knowledge.Entry entry:knowledge.books())if(entry.id==1){bookName=entry.name;break;}}
            TextView target=d.headerPillAction("笔记本 · "+bookName+" ▾",()->{});
            target.setOnClickListener(v->{List<Knowledge.Entry> a=knowledge.books();String[] names=new String[a.size()];for(int i=0;i<a.size();i++)names[i]=a.get(i).name;if(a.isEmpty()){toast("暂无可选笔记本");return;}d.menu(names,i->{if(i<0||i>=a.size())return;draftBook=a.get(i).id;persistDraftAsync();getSharedPreferences("composer",0).edit().putLong("draftBook",draftBook).apply();target.setText("笔记本 · "+a.get(i).name+" ▾");});});
            metaRow.addView(target);
            d.hgap(metaRow,SM);
        }
        TextView tagPill=d.headerPillAction(draftTags.isEmpty()?"+ 标签":"标签 · "+draftTags.size()+" ▾",()->{});
        tagPill.setOnClickListener(v->chooseDraftTags(tagPill));
        metaRow.addView(tagPill);
        d.add(paper,metaRow);d.gap(paper,SM);
        draftEditor=d.editor();draftEditor.setHint("此刻，你在想什么？");
        openedWithDraft=drafts.contains(key);
        String initial=drafts.getString(key,n==null?"":n.body);
        draftImages.clear();
        draftImages.addAll(NoteImages.orderedReferenced(initial));
        String normalizedDraft=PlainNoteTypography.display(NoteImages.stripImageLines(PlainNoteTypography.display(initial)));
        initialEditorBody=NoteImages.attachImages(normalizedDraft,draftImages);
        draftEditor.setText(normalizedDraft);NoteParagraphSpacing.apply(draftEditor);draftEditor.setSelection(Math.min(draftState.cursor,normalizedDraft.length()));pageScroll.setFillViewport(true);paper.addView(draftEditor,new LinearLayout.LayoutParams(-1,-2,1));
        LinearLayout editorImages=d.col();d.add(paper,editorImages);
        TextView count=d.label(Core.count(normalizedDraft)+(draftImages.isEmpty()?"":" · "+draftImages.size()+" 图")+" · 草稿自动保存");d.add(paper,count);
        final String[] lastSnapshot={normalizedDraft};
        Runnable syncMeta=()->{
            if(draftEditor==null||session!=draftState)return;
            String cur=lastSnapshot[0];
            writeDraft(key,cur,false);
            count.setText(Core.count(cur)+(draftImages.isEmpty()?"":" · "+draftImages.size()+" 图")+" · 草稿自动保存");
        };
        final EditHistory history=new EditHistory();
        final EditHistory.State[] beforeEdit={null};
        final TextView[] undoBtnRef={null}, redoBtnRef={null};
        Runnable syncUndoUi=()->{
            if(undoBtnRef[0]!=null){undoBtnRef[0].setAlpha(!history.canUndo()?0.35f:1f);undoBtnRef[0].setEnabled(history.canUndo());}
            if(redoBtnRef[0]!=null){redoBtnRef[0].setAlpha(!history.canRedo()?0.35f:1f);redoBtnRef[0].setEnabled(history.canRedo());}
        };
        Runnable updateImgPreview=()->{
            if(draftEditor==null)return;
            editorImages.removeAllViews();
            boolean has=NoteImages.addGalleryNames(editorImages,d,this,draftImages,true,removeName->{
                if(draftEditor==null)return;
                draftImages.remove(removeName);
                if(refreshEditorImages!=null)refreshEditorImages.run();
            });
            editorImages.setVisibility(has?View.VISIBLE:View.GONE);
            d.pad(editorImages,0,has?SM:0,0,has?SM:0);
            syncMeta.run();
        };
        refreshEditorImages=updateImgPreview;
        updateImgPreview.run();
        final int[] enteredAt={-1};
        draftEditor.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int c,int f){
                if(!editorNormalizing&&session==draftState&&draftEditor!=null)beforeEdit[0]=editState(lastSnapshot[0],draftEditor);
            }
            public void onTextChanged(CharSequence s,int start,int beforeLen,int addedLen){
                if(session!=draftState||draftEditor==null)return;
                enteredAt[0]=(!editorNormalizing&&addedLen==1&&start>=0&&start<s.length()&&s.charAt(start)=='\n')?start+1:-1;
            }
            public void afterTextChanged(Editable e){
                if(editorNormalizing||session!=draftState||draftEditor==null)return;
                String before=e.toString();
                EditHistory.State previous=beforeEdit[0]!=null?beforeEdit[0]:editState(lastSnapshot[0],draftEditor);
                beforeEdit[0]=null;
                int enterPos=enteredAt[0];
                enteredAt[0]=-1;
                if(enterPos>0&&enterPos<=before.length()){
                    MarkdownActions.Result cont=MarkdownActions.onEnter(before,enterPos);
                    if(cont!=null){
                        editorNormalizing=true;
                        try{
                            e.replace(0,e.length(),cont.text);
                            draftEditor.setSelection(Math.min(e.length(),cont.start));
                            NoteParagraphSpacing.apply(e,draftEditor.getResources().getDisplayMetrics().density);
                        }finally{editorNormalizing=false;}
                        lastSnapshot[0]=e.toString();
                        history.record(previous,lastSnapshot[0]);
                        syncMeta.run();
                        syncUndoUi.run();
                        return;
                    }
                }
                String clean=PlainNoteTypography.editing(before);
                if(!before.equals(clean)){
                    int cursor=Math.max(0,draftEditor.getSelectionStart());
                    int newCursor=PlainNoteTypography.editing(before.substring(0,Math.min(cursor,before.length()))).length();
                    editorNormalizing=true;
                    try{draftEditor.setText(clean);draftEditor.setSelection(Math.min(newCursor,clean.length()));}finally{editorNormalizing=false;}
                }
                editorNormalizing=true;
                try{NoteParagraphSpacing.apply(draftEditor);}finally{editorNormalizing=false;}
                lastSnapshot[0]=clean;
                history.record(previous,clean);
                syncMeta.run();
                syncUndoUi.run();
            }
        });
        content.addView(paper,new LinearLayout.LayoutParams(-1,-2,1));
        LinearLayout markdownTools=d.row();
        // Keep the editor tools on one horizontal line on narrow screens.
        markdownTools.setOrientation(LinearLayout.HORIZONTAL);
        String[] markdownLabels={"标题","加粗","斜体","引用","列表","编号"};
        String[] markdownGlyphs={"H2","B","I","“”","•","1."};
        d.pad(markdownTools,SM,0,SM,0);
        for(int mi=0;mi<markdownLabels.length;mi++){
            final int action=mi;
            int style=mi==1?Typeface.BOLD:mi==2?Typeface.ITALIC:Typeface.NORMAL;
            TextView tool=d.editorTool(markdownGlyphs[mi],"Markdown "+markdownLabels[mi],style,()->{
                if(draftEditor==null)return;
                int a=Math.max(0,draftEditor.getSelectionStart()),b=Math.max(0,draftEditor.getSelectionEnd());
                String raw=draftEditor.getText().toString();
                MarkdownActions.Result change;
                if(action==0)change=MarkdownActions.lines(raw,a,b,"## ");
                else if(action==3)change=MarkdownActions.lines(raw,a,b,"> ");
                else if(action==4)change=MarkdownActions.lines(raw,a,b,"- ");
                else if(action==5)change=MarkdownActions.ordered(raw,a,b);
                else change=MarkdownActions.wrap(raw,a,b,action==1?"**":"*");
                EditHistory.State previous=editState(raw,draftEditor);
                editorNormalizing=true;
                try{
                    Editable ed=draftEditor.getText();
                    ed.replace(0,ed.length(),change.text);
                    draftEditor.setSelection(Math.min(ed.length(),change.start),Math.min(ed.length(),change.end));
                    NoteParagraphSpacing.apply(ed,draftEditor.getResources().getDisplayMetrics().density);
                }finally{editorNormalizing=false;}
                lastSnapshot[0]=draftEditor.getText().toString();
                history.record(previous,lastSnapshot[0]);
                syncMeta.run();
                syncUndoUi.run();
                draftEditor.requestFocus();
                ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(draftEditor,InputMethodManager.SHOW_IMPLICIT);
            });
            markdownTools.addView(tool,new LinearLayout.LayoutParams(d.dp(46),d.dp(46)));
        }
        TextView insertImage=d.editorTool("图","插入图片（支持多选）",Typeface.NORMAL,()->{
            if(draftEditor==null)return;
            if(draftImages.size()>=9){toast("单则笔记最多支持 9 张图片");return;}
            pendingImageStart=Math.max(0,draftEditor.getSelectionStart());
            pendingImageEnd=Math.max(pendingImageStart,draftEditor.getSelectionEnd());
            Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            picker.addCategory(Intent.CATEGORY_OPENABLE);picker.setType("image/*");
            picker.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
            picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try{startActivityForResult(picker,PICK_EDITOR_IMAGE);}catch(android.content.ActivityNotFoundException ex){toast("没有可用的图片选择器");}
        });
        markdownTools.addView(insertImage,new LinearLayout.LayoutParams(d.dp(46),d.dp(46)));
        java.util.function.Consumer<Boolean> step=undo->{
            if(draftEditor==null||draftState!=session)return;
            EditHistory.State result=history.step(editState(lastSnapshot[0],draftEditor),undo);
            editorNormalizing=true;
            try{
                draftEditor.setText(result.text);
                draftEditor.setSelection(result.start,result.end);
                NoteParagraphSpacing.apply(draftEditor);
            }finally{editorNormalizing=false;}
            lastSnapshot[0]=result.text;
            syncMeta.run();
            syncUndoUi.run();
        };
        TextView undoBtn=d.editorTool("↶","撤销",Typeface.NORMAL,()->step.accept(true));
        TextView redoBtn=d.editorTool("↷","重做",Typeface.NORMAL,()->step.accept(false));
        undoBtnRef[0]=undoBtn;redoBtnRef[0]=redoBtn;syncUndoUi.run();
        markdownTools.addView(undoBtn,new LinearLayout.LayoutParams(d.dp(42),d.dp(46)));
        markdownTools.addView(redoBtn,new LinearLayout.LayoutParams(d.dp(42),d.dp(46)));
        TextView hideKb=d.editorTool("⌄","收起键盘",Typeface.NORMAL,this::hideKeyboard);
        markdownTools.addView(hideKb,new LinearLayout.LayoutParams(d.dp(42),d.dp(46)));
        markdownTools.setBackgroundColor(d.cardColor());
        android.widget.HorizontalScrollView toolsViewport=new android.widget.HorizontalScrollView(this);
        toolsViewport.setHorizontalScrollBarEnabled(false);
        toolsViewport.setFillViewport(false);
        toolsViewport.setOverScrollMode(View.OVER_SCROLL_NEVER);
        toolsViewport.setBackgroundColor(d.cardColor());
        toolsViewport.addView(markdownTools,new android.widget.HorizontalScrollView.LayoutParams(-2,d.dp(46)));
        d.divider(pageLayer);
        pageLayer.addView(toolsViewport,new LinearLayout.LayoutParams(-1,d.dp(46)));
        // Do not keep a blank scroll-view bottom inset underneath the editor toolbar.
        d.pad(content,PAGE,SM,PAGE,0);
        draftEditor.requestFocus();final EditText targetEditor=draftEditor;
        // A delayed keyboard request must never target an editor the user already left.
        targetEditor.postDelayed(()->{if(draftEditor==targetEditor&&!destroyed&&targetEditor.isAttachedToWindow()&&targetEditor.hasFocus())((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(targetEditor,InputMethodManager.SHOW_IMPLICIT);},d.motion()?MICRO:0);}
    private void handleEditorImageResult(int resultCode,Intent data){
        if(resultCode!=RESULT_OK||data==null||draftEditor==null){pendingImageStart=pendingImageEnd=-1;return;}
        List<android.net.Uri> uris=new ArrayList<>();
        android.content.ClipData clip=data.getClipData();
        if(clip!=null&&clip.getItemCount()>0){
            for(int i=0;i<clip.getItemCount();i++){
                android.net.Uri u=clip.getItemAt(i).getUri();
                if(u!=null)uris.add(u);
            }
        }else if(data.getData()!=null){
            uris.add(data.getData());
        }
        if(uris.isEmpty()){pendingImageStart=pendingImageEnd=-1;return;}
        int added=0, skippedLimit=0, failed=0;
        try{
            for(android.net.Uri uri:uris){
                if(draftImages.size()>=9){skippedLimit++;continue;}
                try{
                    File image=NoteImages.copyFrom(this,uri);
                    draftImages.add(image.getName());
                    added++;
                }catch(Exception ex){failed++;}
            }
            if(added>0){
                if(refreshEditorImages!=null)refreshEditorImages.run();
                if(skippedLimit>0)toast("已添加 "+added+" 张图片（单则最多 9 张）");
                else toast(added==1?"图片已添加，可自由输入文字":"已添加 "+added+" 张图片，可自由输入文字");
            }else if(skippedLimit>0){
                toast("单则笔记最多支持 9 张图片");
            }else if(failed>0){
                toast("图片导入失败，请重试");
            }
        }finally{pendingImageStart=pendingImageEnd=-1;}
    }
    private void saveDraft(Store.Note note,String key,boolean copy){
        if(draftEditor==null)return;
        EditText editor=draftEditor;
        String clean=PlainNoteTypography.display(editor.getText().toString());
        String text=NoteImages.attachImages(clean,draftImages);
        if(!StabilityRules.meaningful(clean)&&draftImages.isEmpty()&&(copy||note==null||note.audio.isEmpty())){
            toast("请先写一点内容或添加图片");return;
        }
        if(note==null)draftState.book=draftBook;
        else if(!copy&&!openedWithDraft&&text.equals(initialEditorBody))text=note.body;
        try{
            draftState.save(store,knowledge,note==null?0:note.id,text,copy);
        }catch(DraftState.Changed changed){
            persistDraft();
            d.dialog().setTitle("原笔记已有更新").setMessage("为保留新内容，可以将草稿的文字和图片另存为新笔记。原录音留在原笔记。")
                    .setPositiveButton("另存一则",(dialog,which)->{if(editor==draftEditor)saveDraft(note,key,true);})
                    .setNegativeButton("继续编辑",null).show();
            return;
        }catch(RuntimeException error){toast(persistDraft()?"保存失败，草稿仍保留":"笔记和草稿均未保存，请检查存储空间");return;}
        if(note==null)getSharedPreferences("composer",0).edit().remove("draftBook").apply();
        draftImages.clear();
        drafts.edit().remove(key).remove(DraftState.PREFIX+key).apply();
        DesktopWidgets.refresh(this);tagJobs.kick();hideKeyboard();
        if(editReturnNote!=0)showNote(editReturnNote);
        else if(knowledgeScreen==3&&!noteBack.isEmpty())noteBack.pop().run();
        else render();
        toast(copy?"已另存为新笔记":"已保存");
    }
    private void backDetail(){if(readingFocus!=null&&readingFocus.active()){readingFocus.set(false);return;}if(!persistDraft()){toast("草稿未能保存，请检查存储空间后重试");return;}hideKeyboard();if(draftEditor!=null&&editReturnNote!=0){showNote(editReturnNote);return;}if((draftEditor==null||knowledgeScreen==3)&&!noteBack.isEmpty()){noteBack.pop().run();return;}if(notionOptionsScreen){notionOptionsScreen=false;render();return;}if(trash){if(opened>0){openTrash();restoreScroll(pageScroll,trashNoteOffset,0,0);return;}trash=false;render();return;}if(reviewReturn!=null&&opened>0){reviewReturn.run();restoreScroll(pageScroll,reviewNoteOffset,0,0);return;}if(opened>0&&insightNoteReturn!=null){int offset=insightNoteOffset;restoringInsightSource=true;
        try{insightNoteReturn.run();restoreScroll(pageScroll,offset,0,0);}
        finally{restoringInsightSource=false;insightSections=Collections.emptySet();}return;}if(!insightBack.isEmpty()){insightNoteReturn=null;insightBack.pop().run();return;}if(knowledgeScreen==3){boolean returnToTags=tagFilterReturn;knowledgeScreen=0;bookFilter=tagFilter=0;knowledgePage(returnToTags);return;}render();}
    private void hideKeyboard(){View v=getCurrentFocus();if(v!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(),0);}
    private void section(String s){d.gap(content,XL);d.add(content,tab==3&&!detail?d.settingHeading(s):d.subheading(s));d.gap(content,MD);}
    private final Map<Long,Float> audioSpeeds=new HashMap<>();
    private String rowSpeed(long id){
        float speed=audioSpeeds.getOrDefault(id,1f);
        return speed==1f?"":" · "+VoiceRules.speedName(speed);
    }
    private String speedLabel(){return VoiceRules.speedName(playbackSpeed);}
    private String speedSuffix(){return playbackSpeed==1.0f?"":" · "+speedLabel();}
    private void applyPlayerSpeed(){
        if(player==null||!playerReady)return;
        try{
            if(player.isPlaying())player.setPlaybackParams(player.getPlaybackParams().setSpeed(playbackSpeed));
        }catch(RuntimeException unsupported){
            try{playbackSpeed=player.getPlaybackParams().getSpeed();}catch(RuntimeException invalid){playbackSpeed=1f;}
            audioSpeeds.put(playingNote,playbackSpeed);toast("当前设备不支持此倍速");
        }
    }
    private void audioRow(LinearLayout target,Store.Note n){
        Glyph play=d.playbackButton();
        TextView time=d.text("00:00 / "+Core.duration(n.duration)+rowSpeed(n.id),11,d.muted(),false);d.digits(time);
        time.setContentDescription("点击切换播放倍速");
        SeekBar seek=d.seek();seek.setMax((int)Math.min(Integer.MAX_VALUE,Math.max(1,n.duration)));seek.setContentDescription("录音播放进度");
        AudioStrip row=d.audioSurface(play,seek,time);
        time.setOnClickListener(v->{
            float next=VoiceRules.nextSpeed(audioSpeeds.getOrDefault(n.id,1f));
            audioSpeeds.put(n.id,next);
            if(player!=null&&playingNote==n.id){playbackSpeed=next;applyPlayerSpeed();}
            time.setText(Core.duration(seek.getProgress())+" / "+Core.duration(seek.getMax())+rowSpeed(n.id));
            time.setContentDescription("当前 "+VoiceRules.speedName(audioSpeeds.get(n.id))+"，点击切换播放倍速");
        });
        play.setOnClickListener(v->{if(player!=null&&playingNote==n.id){if(!playerReady){stopPlayer();return;}try{if(player.isPlaying()){player.pause();handler.removeCallbacks(playTick);d.playbackState(play,false,"继续播放");}else{player.start();applyPlayerSpeed();handler.removeCallbacks(playTick);handler.post(playTick);d.playbackState(play,true,"暂停播放");}}catch(Exception e){stopPlayer();}return;}startPlayer(n,play,time,seek);});
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){if(playingNote==n.id)seeking=true;}public void onProgressChanged(SeekBar s,int value,boolean user){if(user)time.setText(Core.duration(value)+" / "+Core.duration(n.duration)+rowSpeed(n.id));}public void onStopTrackingTouch(SeekBar s){int position=s.getProgress();if(player==null||playingNote!=n.id)startPlayer(n,play,time,seek);if(player!=null&&playingNote==n.id){if(!playerReady)pendingSeek=position;else try{player.seekTo(Math.min(position,player.getDuration()));}catch(Exception ignored){}}seeking=false;}});d.add(target,row);
    }
    private File audioFile(String name){return new File(new File(getFilesDir(),"audio"),name);}
    private void startPlayer(Store.Note n,Glyph button,TextView time,SeekBar seek){stopPlayer();try{player=new MediaPlayer();player.setDataSource(audioFile(n.audio).getAbsolutePath());playingNote=n.id;playbackSpeed=audioSpeeds.getOrDefault(n.id,1f);playingButton=button;playingTime=time;playingSeek=seek;playerReady=false;pendingSeek=-1;d.playbackState(button,true,"取消加载录音");player.setOnCompletionListener(p->{if(player==p)stopPlayer();});player.setOnErrorListener((p,what,extra)->{if(player==p){stopPlayer();toast("无法播放录音");}return true;});player.setOnPreparedListener(p->{if(player!=p||destroyed)return;try{playerReady=true;seek.setMax(p.getDuration());if(pendingSeek>=0)p.seekTo(Math.min(pendingSeek,p.getDuration()));pendingSeek=-1;p.start();if(playbackSpeed!=1.0f)applyPlayerSpeed();d.playbackState(button,true,"暂停播放");handler.post(playTick);}catch(Exception ex){stopPlayer();toast("无法播放录音");}});player.prepareAsync();}catch(Exception e){stopPlayer();toast("无法播放录音");}}
    private final Runnable playTick=new Runnable(){public void run(){if(player==null||!playerReady)return;try{if(!seeking){int pos=player.getCurrentPosition();if(playingSeek.getProgress()!=pos)playingSeek.setProgress(pos);d.updateText(playingTime,Core.duration(pos)+" / "+Core.duration(player.getDuration())+speedSuffix());}handler.postDelayed(this,250);}catch(Exception e){stopPlayer();}}};
    private void stopPlayer(){handler.removeCallbacks(playTick);if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}if(playingButton!=null){d.playbackState(playingButton,false,"播放原始录音");}if(playingSeek!=null){playingSeek.setProgress(0);playingTime.setText("00:00 / "+Core.duration(playingSeek.getMax())+speedSuffix());}playingNote=0;playingButton=null;playingTime=null;playingSeek=null;seeking=false;playerReady=false;pendingSeek=-1;}
    private void startRecording(){if(destroyed||draftEditor!=null||recording||restoring||recorder.isRunning()||capturePanel!=null)return;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},10);return;}final long captureFilter=bookFilter;final long recordingBook=captureFilter>0?captureFilter:1;stopPlayer();File file=audioFile(UUID.randomUUID()+".wav");file.getParentFile().mkdirs();recording=true;captureFinishing=false;discardCapture=false;d.haptic(root);RecordingService.start(this);capturePanel=new CapturePanel(this,d,AppMotion.screenBounds(captureAnchor),()->finishCapture(false),()->{if(!captureFinishing){recorder.pause(!recorder.paused());if(capturePanel!=null)capturePanel.update(recorder.duration(),0,recorder.paused());}},()->d.dangerDialog().setTitle("取消录音？").setMessage("本次尚未保存的录音将被丢弃。").setPositiveButton("丢弃",(a,b)->finishCapture(true)).setNegativeButton("继续录音",null).show());recorder.start(file,(f,ms,error)->{long id=0;String message=null;if(discardCapture){if(f.exists()&&!f.delete())message="临时录音清理失败";}else if(!f.exists()||ms<100){message="录音未保存："+(error==null?"过短":error.getMessage());}else{try{Store.Note n=new Store.Note();n.audio=f.getName();n.duration=ms;id=store.saveNewInBook(n,recordingBook);if(error!=null)message="已保留录音，录音过程出现异常";}catch(Exception e){message="录音文件已保留，但笔记保存失败："+f.getName();}}RecordingRecovery.finish(f,id>0||discardCapture||!f.exists());final long saved=id;final String result=message;handler.post(()->{recording=false;captureFinishing=false;handler.removeCallbacks(tick);RecordingService.stop(this);if(saved>0&&error==null&&VoiceRules.autoAllowed(vault.configured(),vault.autoAsr()))voice.enqueue(saved,true,vault.auto());if(!destroyed){CapturePanel panel=capturePanel;if(panel!=null)panel.close(true,()->{if(capturePanel==panel)capturePanel=null;});if(result!=null)toast(result);if(saved>0){
            if(result==null)toast("录音已保存，可以继续记录");
            if(draftEditor==null&&!detail&&!restoring){
                if(searchMode)leaveSearch(false);
                tab=0;starred=false;trash=false;bookFilter=captureFilter;
                tagFilter=0;query="";resetScroll();render();
            }
        }}if(saved>0){voice.added(saved);DesktopWidgets.refresh(this);}});});handler.post(tick);}
    private void finishCapture(boolean discard){if(!recording||captureFinishing)return;captureFinishing=true;discardCapture=discard;if(capturePanel!=null)capturePanel.finishing();d.haptic(root);recorder.stop();}
    private final Runnable tick=new Runnable(){public void run(){if(recording&&!destroyed){if(capturePanel!=null)capturePanel.update(recorder.duration(),recorder.level(),recorder.paused());handler.postDelayed(this,d.motion()?50:250);}}};
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==10&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED){if(!destroyed&&draftEditor==null&&!detail)startRecording();}else if(r==10)toast("未授予录音权限");else if((r==11||r==12||r==13)&&(g.length==0||g[0]!=PackageManager.PERMISSION_GRANTED))toast("未开启系统通知，已保存的回顾或提醒仍可在应用内查看");}
    interface Work {void run() throws Exception;}
    private DeepSeek api() throws Exception {return new DeepSeek(vault.get(),vault.model());}
    private boolean foreground;
    private static final class StaleSources extends IOException{
        StaleSources(){super("所选笔记已修改或移除，请重新选择后再生成");}
    }
    private void runAI(Work work,Runnable after){runAI(work,after,false,null);}
    private void runAI(Work work,Runnable after,boolean cancellable,Runnable confirmAgain){
        if(busy){toast("已有 AI 任务正在运行");return;}
        if(!vault.configured()){toast("请先在「我的」设置 API Key");return;}
        busy=true;insightCancelable=cancellable;cancelInsight=false;
        final LinearLayout owner=content;
        if(busyLabel!=null){
            busyLabel.setText("AI 正在处理…");busyLabel.setVisibility(View.VISIBLE);busyRow.setVisibility(View.VISIBLE);
        }
        String version=vault.credentialVersion();
        networkWorker.execute(()->{
            Exception error=null;
            try{
                if(!version.equals(vault.credentialVersion()))throw new IOException("API 配置已变化，请重新确认");
                work.run();
            }catch(Exception e){error=e;}
            final Exception result=error;
            handler.post(()->{
                busy=false;insightCancelable=false;
                if(destroyed||isFinishing())return;
                if(busyLabel!=null){
                    busyLabel.setText("");busyLabel.setVisibility(View.GONE);busyRow.setVisibility(View.GONE);fileFeedback();
                }
                boolean sameScreen=owner==content&&foreground&&!recording&&!restoring&&draftEditor==null;
                if(result!=null){
                    String hint=result.getMessage()==null?"AI 处理失败":result.getMessage();
                    if(confirmAgain!=null&&sameScreen&&!cancelInsight&&!(result instanceof StaleSources)
                            &&version.equals(vault.credentialVersion())){
                        d.dialog().setTitle("洞察未完成").setMessage(hint+"\n\n已保留本次选择，重新发送前会再次确认。")
                            .setPositiveButton("重新确认",(dialog,which)->{
                                if(owner==content&&!destroyed&&!busy)confirmAgain.run();
                            }).setNegativeButton("暂不重试",null).show();
                    }else toast(hint);
                    return;
                }
                if(cancellable)DesktopWidgets.refresh(this);
                if(!sameScreen){
                    if(cancellable)toast("洞察已保存到历史洞察");
                    else if(after!=null)toast("润色建议已保存，可到笔记详情查看");
                    return;
                }
                if(after!=null)after.run();
            });
        });
    }
    private void refreshNote(long id){if(draftEditor!=null||recording)return;if(detail&&opened==id&&playingNote!=id)showNote(id);else if(!detail&&tab==0){CardText card=voiceCards.get(id);Store.Note n=store.get(id);if(card!=null&&n!=null)updateCard(card,n);}}
    private void transcribe(long id){Store.Note n=store.get(id);if(n!=null&&n.audio.endsWith(".m4a")){toast("浮墨录音已保留原始转写，暂不支持重新识别 M4A");return;}if(!voice.enqueue(id,false,vault.auto()||voice.retryPolish(id))){toast(vault.configured()?"该录音正在处理":"请先在「我的」配置 API Key");return;}voiceChanged(id,false);}
    private void polish(long id){
        if(voice.active(id)){toast("该录音正在处理");return;}
        Store.Note n=store.get(id);
        if(n==null||n.body.isEmpty()){toast("暂无可润色文字");return;}
        boolean lightPolish=getSharedPreferences("personal",0).getInt("polish_style",0)==1;
        String styleLabel=lightPolish?"仅纠错字":"清晰整理";
        d.dialog().setTitle("AI 润色 · "+styleLabel).setMessage("将正文发送至 DeepSeek 按「"+styleLabel+"」整理，完成后可预览并一键替换，原文自动保留在历史版本。").setPositiveButton("开始润色",(a,b)->{
            final String[] polishedOut={null};
            runAI(()->{
                if(!voice.beginManualPolish(id))throw new IOException("该笔记正在处理");
                try{
                    Store.Note current=store.get(id);
                    if(current==null||!StabilityRules.current(n.body,current.body,store.isTrashed(id)))throw new IOException("正文已变化，请重新确认");
                    String credential=vault.credentialVersion();
                    String p=PlainNoteTypography.display(api().polish(getSharedPreferences("personal",0).getString("glossary",""),n.body,lightPolish));
                    if(!credential.equals(vault.credentialVersion()))throw new IOException("API 配置已变化，请重试");
                    if(!store.setPolishedIfCurrent(id,n.body,p))throw new IOException("正文已变化或笔记已删除，请重新润色");
                    polishedOut[0]=p;
                }finally{voice.endManualPolish(id);}
            },()->{
                if(polishedOut[0]==null){refreshNote(id);return;}
                final String resultText=polishedOut[0];
                AppSheet.custom(this,d,"润色完成 · "+styleLabel,"原文 "+Core.count(n.body)+" 字 → 整理后 "+Core.count(resultText)+" 字",(body,dismissThen)->{
                    LinearLayout box=d.card();box.setBackground(d.shape(d.softSurface(),12f));
                    TextView tv=d.readingBody(resultText);tv.setTextIsSelectable(true);
                    d.add(box,tv);d.add(body,box);d.gap(body,MD);
                    LinearLayout btns=d.row();
                    d.weighted(btns,d.captureAction("暂不替换",false,()->dismissThen.accept(()->refreshNote(id))));
                    d.hgap(btns,SM);
                    d.weighted(btns,d.captureAction("采用并替换",true,()->dismissThen.accept(()->{
                        if(store.adoptPolished(id,n.body,resultText)){
                            DesktopWidgets.refresh(this);tagJobs.kick();
                            toast("已采用润色正文，原文保留在历史版本");
                        }else toast("正文已变化，请重新确认");
                        refreshNote(id);
                    })));
                    d.add(body,btns);
                });
            });
        }).setNegativeButton("取消",null).show();
    }
    private void extract(long id){Store.Note n=store.get(id);if(n==null||n.body.isEmpty()){toast("暂无文字");return;}d.dialog().setMessage("将这则笔记发送至 DeepSeek，提取可能需要跟进的行动。 ").setPositiveButton("提取",(a,b)->runAI(()->{String s=api().chat(DeepSeek.TASKS,n.body,true);JSONArray list=new JSONObject(s).getJSONArray("tasks");ArrayList<String> suggestions=new ArrayList<>();for(int i=0;i<Math.min(20,list.length());i++){String t=list.getJSONObject(i).optString("text").trim();if(!t.isEmpty())suggestions.add(t);}handler.post(()->{if(destroyed||!foreground||draftEditor!=null||recording)return;Store.Note current=store.get(id);if(current==null||!StabilityRules.current(n.body,current.body,store.isTrashed(id))){toast("笔记已变化，请重新提取行动");return;}if(suggestions.isEmpty()){toast("没有发现明确行动");return;}String[] items=suggestions.toArray(new String[0]);boolean[] checked=new boolean[items.length];Arrays.fill(checked,true);d.dialog().setTitle("确认行动建议").setMultiChoiceItems(items,checked,(dialog,which,isChecked)->checked[which]=isChecked).setPositiveButton("加入提醒",(dialog,which)->{Store.Note latest=store.get(id);if(latest==null||!StabilityRules.current(n.body,latest.body,store.isTrashed(id))){toast("笔记已变化，请重新提取行动");return;}for(int i=0;i<items.length;i++)if(checked[i])store.task(id,items[i]);toast("已保存所选行动");}).setNegativeButton("取消",null).show();});},null)).setNegativeButton("取消",null).show();}
    private void review(){
        header.setVisibility(View.VISIBLE);
        header.addView(d.compactPeriods(reviewPeriod,animatePeriod,i->{if(reviewPeriod==i)return;reviewPeriod=i;animatePeriod=true;resetScroll();render();}),new LinearLayout.LayoutParams(-1,-2));
        Set<Long> excludedWr=WeReadSync.excludedReviewNoteIds(this);ReviewStats stats=store.reviewStats(reviewPeriod,Clock.systemDefaultZone(),excludedWr);List<Knowledge.Entry> topics=knowledge.reviewTags(stats.start(),stats.end(),excludedWr);
        LinearLayout summary=d.card();d.pad(summary,NOTE_PAD,SM,NOTE_PAD,SM);LinearLayout revHead=d.row();revHead.setGravity(Gravity.CENTER_VERTICAL);TextView revRange=d.label(stats.from+" 至 "+stats.to.minusDays(1));revRange.setSingleLine(true);revHead.addView(revRange,new LinearLayout.LayoutParams(0,-2,1));if(WeReadSync.hasImportedNotes(this)){WeReadCredentials wrcRev=new WeReadCredentials(this);boolean inc=wrcRev.includeInReview();TextView wrPill=d.text(inc?"含微信读书":"不含微信读书",10,inc?d.softAccentInk():d.muted(),inc);wrPill.setSingleLine(true);wrPill.setBackground(d.ripple(inc?d.tint():d.softNeutral(),8f));d.pad(wrPill,8,3,8,3);wrPill.setOnClickListener(v->{wrcRev.includeInReview(!inc);DesktopWidgets.refresh(this);animatePeriod=false;render();});AppMotion.press(wrPill,d::motion);revHead.addView(wrPill);}d.add(summary,revHead);d.gap(summary,SM);LinearLayout metrics=d.row();metric(metrics,ReviewStats.compact(stats.notes),"则笔记");d.verticalDivider(metrics);metric(metrics,stats.chars<10000?String.format(Locale.ROOT,"%,d",stats.chars):ReviewStats.compact(stats.chars),"字记录");d.verticalDivider(metrics);metric(metrics,""+stats.days,"天记录");d.add(summary,metrics);d.gap(summary,SM);d.divider(summary);d.gap(summary,SM);
        d.add(summary,d.text(reviewPeriod==1?"记录足迹":stats.unit==ReviewStats.Unit.DAY?"每日记录分布":stats.unit==ReviewStats.Unit.WEEK?"每周记录趋势":stats.unit==ReviewStats.Unit.MONTH?"月度记录趋势":"年度记录分布",ACTION,d.ink(),true));d.gap(summary,SM);
        java.util.function.Consumer<ReviewStats.Bucket> open=b->reviewCollection(b.start(),b.end(),0,false,"时段笔记",50);
        View graph=reviewPeriod==1?ReviewVisual.calendar(d,stats,open):ReviewVisual.chart(d,stats,open);d.add(summary,graph);if(animatePeriod)ReviewVisual.appear(d,graph);

        if(stats.notes==0){d.gap(summary,SM);d.add(summary,d.label("这段时间还没有记录。写下第一则笔记，足迹就会从这里开始。"));}d.add(content,summary);
        if(reviewPeriod>=4){section(reviewPeriod==4?"这一年":"长期积累");LinearLayout highlights=d.card(),r1=d.row(),r2=d.row();metric(r1,stats.peak==null?"—":stats.peak.label(stats.unit),stats.unit==ReviewStats.Unit.YEAR?"记录最多的年份":"记录最多的月份");metric(r1,stats.streak+"天","最长连续记录");metric(r2,ReviewStats.compact(stats.average())+"字","日均记录字数");metric(r2,""+topics.size(),"涉及的主题");d.add(highlights,r1);d.gap(highlights,SM);d.divider(highlights);d.gap(highlights,SM);d.add(highlights,r2);d.add(content,highlights);}
        section(reviewPeriod==3?"这半年的关注主题":reviewPeriod==4?"这一年的关注主题":"关注主题");LinearLayout topicCard=d.card();d.pad(topicCard,NOTE_PAD,XS,NOTE_PAD,XS);if(topics.isEmpty())d.add(topicCard,d.label(stats.notes==0?"开始记录后，这里会呈现你关注的主题":"这些笔记尚未形成可展示的主题分类"));else{int max=topics.get(0).count;for(int i=0;i<Math.min(5,topics.size());i++){Knowledge.Entry e=topics.get(i);d.add(topicCard,ReviewVisual.topic(d,e.name,e.count,max,e.color,()->reviewCollection(stats.start(),stats.end(),e.id,false,"#"+e.name,50)));}if(topics.size()>5)d.revealOnce(topicCard,"更多主题 · "+(topics.size()-5)+" 个",g->{for(int i=5;i<topics.size();i++){Knowledge.Entry e=topics.get(i);d.add(g,ReviewVisual.topic(d,e.name,e.count,max,e.color,()->reviewCollection(stats.start(),stats.end(),e.id,false,"#"+e.name,50)));}});}d.add(content,topicCard);
        if(reviewPeriod<=1){section(reviewPeriod==0?"最近7天的记录":"近期记录");reviewPreview(stats,false,3,excludedWr);}
        else if(reviewPeriod==2||reviewPeriod==3||reviewPeriod==5){section(reviewPeriod==3?"半年来的记录":reviewPeriod==2?"按月回顾":stats.unit==ReviewStats.Unit.YEAR?"按年回顾":"按月回顾");LinearLayout index=d.card();int last=stats.index.size()-1;for(int i=last;i>=Math.max(0,last-5);i--)reviewIndexRow(index,stats.index.get(i),stats.unit==ReviewStats.Unit.YEAR,open);if(last>=6)d.revealOnce(index,"更早的记录",g->{for(int i=last-6;i>=0;i--)reviewIndexRow(g,stats.index.get(i),stats.unit==ReviewStats.Unit.YEAR,open);});d.add(content,index);}
        if(reviewPeriod>=4){section("值得重读 · 收藏");reviewPreview(stats,true,2,excludedWr);}
        if(reviewPeriod>=2)d.add(content,d.button("查看当前范围全部笔记",false,()->reviewCollection(stats.start(),stats.end(),0,false,"全部笔记",50)));
        revisitSection(excludedWr);d.gap(content,XL);
        LinearLayout heading=d.row();heading.addView(d.subheading("行动"),new LinearLayout.LayoutParams(0,-2,1));d.toolbarIcon(heading,8,"新增行动",()->newTask());d.add(content,heading);d.gap(content,SM);LinearLayout taskCard=d.card();List<Store.Task> tasks=store.tasks();if(tasks.isEmpty())d.add(taskCard,d.label("暂无行动"));for(int ti=0;ti<tasks.size();ti++){Store.Task t=tasks.get(ti);if(ti>0)d.divider(taskCard);LinearLayout item=d.row();CheckBox box=d.check(t.text,t.done);box.setOnCheckedChangeListener((v,b)->{store.done(t.id,b);DesktopWidgets.refresh(this);render();});item.addView(box,new LinearLayout.LayoutParams(0,-2,1));d.compactIcon(item,6,"行动操作",()->taskMenu(t));d.add(taskCard,item);if(!t.done&&t.due>0){TextView due=d.label("提醒 · "+Core.date(t.due));d.pad(due,XXL,0,0,SM);d.add(taskCard,due);}}d.add(content,taskCard);

    }
    private final Map<LocalDate,Integer> revisitChoices=new HashMap<>();
    private void revisitSection(Set<Long> excluded){
        LocalDate today=LocalDate.now();
        ZoneId zone=ZoneId.systemDefault();
        LinearLayout card=d.card();
        for(LocalDate date:new LocalDate[]{today.minusWeeks(1),today.minusMonths(1),today.minusYears(1)}){
            long start=date.atStartOfDay(zone).toInstant().toEpochMilli();
            long end=date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
            List<Store.Note> notes=store.reviewNotes(start,end,0,false,12,excluded);
            if(notes.isEmpty())continue;
            if(card.getChildCount()>0)d.divider(card);
            LinearLayout row=d.row();
            TextView preview=d.text("",ACTION,d.ink(),false);
            preview.setMinHeight(d.dp(CONTROL));preview.setGravity(Gravity.CENTER_VERTICAL);
            preview.setMaxLines(2);preview.setEllipsize(TextUtils.TruncateAt.END);
            Runnable show=()->{
                int pos=Math.floorMod(revisitChoices.getOrDefault(date,0),notes.size());
                Store.Note n=notes.get(pos);
                String snippet=NoteImages.stripImageLines(n.body).replace('\n',' ').trim();
                if(snippet.isEmpty())snippet=n.audio.isEmpty()?"图片笔记":"语音笔记";
                preview.setText(date+" · "+InsightPresentation.shorten(snippet,32));
            };
            show.run();
            preview.setOnClickListener(v->reviewCollection(start,end,0,false,"往日记录 · "+date,50));
            row.addView(preview,new LinearLayout.LayoutParams(0,-2,1));
            if(notes.size()>1)row.addView(d.edgeAction("换一则",false,()->{
                revisitChoices.put(date,(revisitChoices.getOrDefault(date,0)+1)%notes.size());show.run();
            }));
            d.add(card,row);
        }
        if(card.getChildCount()>0){section("往日记录");d.add(content,card);}
    }
    private void reviewIndexRow(LinearLayout parent,ReviewStats.Bucket b,boolean year,java.util.function.Consumer<ReviewStats.Bucket> open){d.add(parent,ReviewVisual.index(d,b,year,()->open.accept(b)));d.divider(parent);}
    private void reviewPreview(ReviewStats stats,boolean favorite,int count,Set<Long> excluded){List<Store.Note> list=store.reviewNotes(stats.start(),stats.end(),0,favorite,count+1,excluded);if(list.isEmpty())d.add(content,d.label(favorite?"当前范围没有收藏笔记":"当前范围暂无记录"));for(int i=0;i<Math.min(count,list.size());i++)noteCard(list.get(i));if(list.size()>count)d.add(content,d.button(favorite?"查看本期收藏":"查看本期全部笔记",false,()->reviewCollection(stats.start(),stats.end(),0,favorite,favorite?"本期收藏":"本期笔记",50)));}
    private Runnable reviewReturn;
    private int reviewNoteOffset, trashNoteOffset;
    private final Deque<Runnable> noteBack=new ArrayDeque<>();
    private boolean restoringNoteParent;
    private Set<String> parentSections=Collections.emptySet();
    private boolean writeDraft(String key,String text,boolean sync){
        String value=NoteImages.attachImages(text,draftImages);
        SharedPreferences.Editor edit=drafts.edit();
        boolean emptyNew="draft_0".equals(key)&&Core.blank(value)&&draftTags.isEmpty();
        boolean unchanged=opened>0&&!openedWithDraft&&value.equals(initialEditorBody)&&draftTags.equals(draftState.originalTags);
        if(emptyNew||unchanged){
            if(!sync&&!drafts.contains(key)&&!drafts.contains(DraftState.PREFIX+key))return true;
            edit.remove(key).remove(DraftState.PREFIX+key);
        }
        else{
            draftState.cursor=Math.max(0,draftEditor.getSelectionStart());
            if(opened==0)draftState.book=draftBook;
            String metadata=draftState.encode();
            if(!sync&&value.equals(drafts.getString(key,null))
                    &&metadata.equals(drafts.getString(DraftState.PREFIX+key,null)))return true;
            edit.putString(key,value).putString(DraftState.PREFIX+key,metadata);
        }
        if(sync)return edit.commit();
        edit.apply();
        return true;
    }
    private void persistDraftAsync(){
        if(draftEditor!=null)writeDraft("draft_"+opened,draftEditor.getText().toString(),false);
    }
    private boolean persistDraft(){
        return draftEditor==null||writeDraft("draft_"+opened,draftEditor.getText().toString(),true);
    }
    private void reviewCollection(long start,long end,long tag,boolean favorite,String title,int limit){if(restoring||recording)return;detail=true;opened=0;buildDetailShell();reviewCollectionVisible=true;reviewCollectionStart=start;reviewCollectionEnd=end;reviewCollectionTag=tag;reviewCollectionFavorite=favorite;reviewCollectionTitle=title;reviewCollectionLimit=limit;reviewReturn=()->reviewCollection(start,end,tag,favorite,title,limit);head("回顾记录","",null,"");d.add(content,d.subheading(title));d.gap(content,XS);d.add(content,d.label(Core.day(start)+" 至 "+Core.day(end-1)));d.gap(content,MD);List<Store.Note> list=store.reviewNotes(start,end,tag,favorite,limit+1,WeReadSync.excludedReviewNoteIds(this));if(list.isEmpty())empty("这个时段暂无笔记",favorite?"当前时间范围没有收藏的记录。":"试试其他时间段，或返回回顾首页。 ");for(int i=0;i<Math.min(limit,list.size());i++)noteCard(list.get(i));if(list.size()>limit)d.add(content,d.button("继续加载后面的笔记",false,()->{int y=pageScroll.getScrollY();reviewCollection(start,end,tag,favorite,title,limit+50);restoreScroll(pageScroll,y,0,0);}));}
    private void newTask(){EditText e=d.input();e.setSingleLine(true);e.setHint("想要完成的事情");d.dialog().setTitle("新增行动").setView(e).setPositiveButton("保存",(a,b)->{store.task(0,e.getText().toString());DesktopWidgets.refresh(this);render();}).setNegativeButton("取消",null).show();}
    private void taskMenu(Store.Task t){List<String> labels=new ArrayList<>();List<Runnable> actions=new ArrayList<>();labels.add("编辑行动");actions.add(()->{EditText e=d.input();e.setSingleLine(true);e.setText(t.text);e.setSelection(e.length());d.dialog().setTitle("编辑行动").setView(e).setPositiveButton("保存",(a,b)->{String txt=e.getText().toString().trim();if(!StabilityRules.meaningful(txt)){toast("行动内容不能为空");return;}store.updateTask(t.id,txt);DesktopWidgets.refresh(this);render();}).setNegativeButton("取消",null).show();});if(!t.done){labels.add("设置提醒时间");actions.add(()->scheduleTask(t));if(t.due>0){labels.add("取消提醒");actions.add(()->{store.due(t.id,0);render();});}}if(t.note>0){labels.add("查看来源笔记");actions.add(()->showNote(t.note));}labels.add("删除行动");actions.add(()->d.dangerDialog().setTitle("删除这条行动？").setMessage(t.text).setPositiveButton("删除",(a,b)->{store.deleteTask(t.id);DesktopWidgets.refresh(this);toast("已删除行动");render();}).setNegativeButton("取消",null).show());d.menu(labels.toArray(new String[0]),i->actions.get(i).run());}
    private void metric(LinearLayout parent,String value,String label){LinearLayout c=d.col();TextView number=d.metric(value);number.setGravity(Gravity.CENTER);number.setTextColor(d.ink());d.add(c,number);d.gap(c,XS);TextView caption=d.label(label);caption.setGravity(Gravity.CENTER);d.add(c,caption);d.weighted(parent,c);}
    private final Deque<Runnable> insightBack=new ArrayDeque<>();
    private Set<String> insightSections=Collections.emptySet();
    private Runnable insightNoteReturn; private int insightNoteOffset;
    private int archiveFilter=0,archiveLimit=50;
    // Persist the currently displayed insight destination, not its transient Runnable callback.
    private int insightScreen=0; // 0 none, 1 history, 2 article
    private long insightArticleId=0;
    private void openInsightPage(Runnable next,Runnable parent){int offset=pageScroll==null?0:pageScroll.getScrollY();insightBack.push(()->{parent.run();if(showingDetail)restoreScroll(pageScroll,offset,0,0);});next.run();}
    private void insight(){
        header.setVisibility(View.VISIBLE);
        header.addView(d.edgeAction("历史洞察",false,()->openInsightPage(this::insightHistory,this::render)));
        header.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        header.addView(d.headerPillAction("+ 新建洞察",this::chooseInsightRange));
        List<Store.Insight> recent=store.insights(1);Store.Insight last=recent.isEmpty()?null:recent.get(0);
        if(last==null){
            LinearLayout c=d.insightCard(true,this::chooseInsightRange);
            d.add(c,d.text("从记录中理解自己",TITLE,d.ink(),true));
            d.gap(c,SM);
            d.add(c,d.body("选一条笔记、一个念头或一段时光，慢慢聊开。"));
            d.gap(c,MD);
            d.add(c,d.text("开启第一篇洞察 →",ACTION,d.accent(),true));
            AppMotion.press(c,d::motion);
            d.add(content,c);
        }else{
            InsightPresentation.Presentation p=InsightPresentation.parse(last.text);
            LinearLayout c=d.insightCard(true,()->openInsightPage(()->showInsight(last),this::render));
            LinearLayout top=d.row();
            top.addView(d.knowledgeTag(InsightPresentation.modeLabel(last.period,p.automatic()),InsightPresentation.modeColor(last.period,p.automatic())));
            d.hgap(top,SM);
            TextView meta=d.text(Core.date(last.created)+(p.count()>=0?" · "+p.count()+"则笔记":""),META,d.muted(),false);
            d.digits(meta);
            top.addView(meta,new LinearLayout.LayoutParams(0,-2,1));
            d.add(c,top);
            d.gap(c,SM);
            d.add(c,d.text(p.title(),TITLE,d.ink(),true));
            if(!Core.blank(p.summary())){d.gap(c,SM);TextView summary=d.body(p.summary());summary.setTextIsSelectable(false);summary.setMaxLines(4);summary.setEllipsize(TextUtils.TruncateAt.END);d.add(c,summary);}
            d.gap(c,MD);d.divider(c);d.gap(c,SM);
            LinearLayout foot=d.row();
            foot.addView(d.text("阅读全文 →",ACTION,d.accent(),true),new LinearLayout.LayoutParams(0,-2,1));
            if(!Core.blank(p.range())){TextView r=d.label(InsightPresentation.shorten(p.range(),22));r.setGravity(Gravity.END);foot.addView(r);}
            d.add(c,foot);
            AppMotion.press(c,d::motion);
            d.add(content,c);
        }
        if(last!=null){long freshCount=store.countAfter(last.created);if(freshCount>0){d.gap(content,SM);d.add(content,d.label(freshCount+" 则新笔记待回顾"));}}d.gap(content,LG);
        if(last!=null){InsightPresentation.Presentation p=InsightPresentation.parse(last.text);if(!p.threads().isEmpty()){d.add(content,d.subheading("洞察发现"));d.gap(content,SM);LinearLayout c=d.card();int i=0;for(InsightPresentation.Thread t:p.threads()){if(i>0)d.divider(c);LinearLayout line=d.row();d.pad(line,0,XS,0,XS);TextView number=d.text(String.format(Locale.ROOT,"%02d",++i),ACTION,d.accent(),true);d.digits(number);line.addView(number);LinearLayout words=d.col();d.pad(words,SM,0,XS,0);d.add(words,d.text(t.title(),BODY,d.ink(),true));d.gap(words,XS);d.add(words,d.label(t.description()));d.gap(words,XS);int sourceCount=availableSources(t.ids()).size();if(sourceCount>0)d.add(words,d.label(sourceCount+" 则可查阅来源"));line.addView(words,new LinearLayout.LayoutParams(0,-2,1));d.indexRow(line,()->openInsightPage(()->showThread(last,t),this::render));d.add(c,line);}d.add(content,c);d.gap(content,LG);}}

        d.add(content,d.subheading("探索与回顾"));d.gap(content,SM);
        LinearLayout tools=d.card();
        d.add(tools,insightToolRow(5,3,"命题追问","带着问题，从笔记里找线索",()->thoughtSearch()));
        d.divider(tools);
        d.add(tools,insightToolRow(16,2,"主题变化","对比相邻周期的标签热度",()->topicEvolution()));
        d.add(content,tools);
    }
    private View insightToolRow(int glyphType,int colorSlot,String title,String desc,Runnable click){
        LinearLayout row=d.row();row.setMinimumHeight(d.dp(60));d.pad(row,0,SM,0,SM);
        row.setBackground(d.ripple(Color.TRANSPARENT,SMALL_RADIUS));
        FrameLayout iconBox=new FrameLayout(this);
        iconBox.setBackground(d.shape(d.knowledgeTint(colorSlot),12f));
        Glyph g=new Glyph(this,glyphType,d.knowledgeInk(colorSlot),19);
        g.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        iconBox.addView(g,new FrameLayout.LayoutParams(d.dp(22),d.dp(22),Gravity.CENTER));
        row.addView(iconBox,new LinearLayout.LayoutParams(d.dp(40),d.dp(40)));
        d.hgap(row,MD);
        LinearLayout words=d.col();
        d.add(words,d.text(title,ACTION,d.ink(),true));
        d.gap(words,2);
        d.add(words,d.label(desc));
        row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        d.hgap(row,SM);
        Glyph arrow=new Glyph(this,11,d.muted());
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow,new LinearLayout.LayoutParams(d.dp(GLYPH_ARROW_BOX),d.dp(GLYPH_ARROW_BOX)));
        row.setContentDescription(title+"，"+desc);row.setFocusable(true);
        row.setOnClickListener(v->click.run());
        AppMotion.press(row,d::motion);
        return row;
    }
    private String insightMeta(Store.Insight x,InsightPresentation.Presentation p){return Core.date(x.created)+" · "+InsightPresentation.modeLabel(x.period,p.automatic())+(p.count()>=0?" · "+p.count()+"则笔记":"");}
    private void addInsightCard(Store.Insight x,Runnable parent){
        InsightPresentation.Presentation p=InsightPresentation.parse(x.text);
        LinearLayout c=d.insightCard(false,()->openInsightPage(()->showInsight(x),parent));
        LinearLayout top=d.row();
        top.addView(d.knowledgeTag(InsightPresentation.modeLabel(x.period,p.automatic()),InsightPresentation.modeColor(x.period,p.automatic())));
        d.hgap(top,SM);
        TextView meta=d.label(Core.date(x.created)+(p.count()>=0?" · "+p.count()+"则笔记":""));
        d.digits(meta);
        top.addView(meta,new LinearLayout.LayoutParams(0,-2,1));
        d.add(c,top);
        d.gap(c,SM);d.add(c,d.text(p.title(),SUBTITLE,d.ink(),true));
        if(!Core.blank(p.summary())){d.gap(c,XS);TextView snippet=d.text(p.summary(),ACTION,d.second(),false);snippet.setMaxLines(2);snippet.setEllipsize(TextUtils.TruncateAt.END);d.add(c,snippet);}
        AppMotion.press(c,d::motion);
        d.add(content,c);d.gap(content,SM);
    }
    private void insightHistory(){insightScreen=1;insightArticleId=0;insightNoteReturn=null;detail=true;opened=0;buildDetailShell();head("历史洞察","",null,"");WrappingRow filters=d.flow(SM,0);String[] names={"全部","手动洞察","周回顾","月总结"};for(int i=0;i<names.length;i++){final int index=i;filters.addView(d.chip(names[i],archiveFilter==i,()->{archiveFilter=index;archiveLimit=50;insightHistory();}));}d.add(content,filters);d.gap(content,MD);List<Store.Insight> all=store.insights(archiveFilter,archiveLimit+1);if(all.isEmpty())empty("暂无相关洞察","可以从洞察首页选择时间范围、单篇笔记、命题或主题，生成第一篇洞察。");String month="";for(int i=0;i<Math.min(archiveLimit,all.size());i++){Store.Insight x=all.get(i);String key=Core.day(x.created).substring(0,7);if(!key.equals(month)){month=key;d.add(content,d.subheading(month));d.gap(content,SM);}addInsightCard(x,this::insightHistory);}if(all.size()>archiveLimit){d.gap(content,SM);d.add(content,d.button("加载更多",false,()->{int offset=pageScroll.getScrollY();archiveLimit+=50;insightHistory();restoreScroll(pageScroll,offset,0,0);}));}}
    private boolean restoringInsightSource;
    private void showInsight(Store.Insight x){insightScreen=2;insightArticleId=x.id;detail=true;opened=0;buildDetailShell();pageLayer.setBackgroundColor(d.cardColor());header.setBackground(new android.graphics.drawable.ColorDrawable(d.readingHeaderTranslucent()));head("","",null,"");InsightPresentation.Presentation p=InsightPresentation.parse(x.text);d.toolbarIcon(header,6,"洞察操作",()->d.menu(new String[]{"生成分享图","复制全文","分享文字","删除洞察"},i->{if(i==0){ShareCard.show(this,d,InsightPresentation.modeLabel(x.period,p.automatic()),p.title(),p.summary(),InsightPresentation.readingArticle(p),Core.day(x.created).replace('-','.'),true);}else if(i==1){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("思想洞察",p.article()));toast("已复制");}else if(i==2){startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,p.article()),"分享洞察"));}else{d.dangerDialog().setTitle("删除这篇洞察？").setMessage("删除后无法恢复，原始笔记不受影响。").setPositiveButton("删除",(a,b)->{store.deleteInsight(x.id);DesktopWidgets.refresh(this);toast("已删除洞察");backDetail();}).setNegativeButton("取消",null).show();}}));LinearLayout c=d.article();String article=InsightPresentation.readingArticle(p);String[] lines=article.split("\n",2);LinearLayout badgeRow=d.row();badgeRow.addView(d.knowledgeTag(InsightPresentation.modeLabel(x.period,p.automatic()),InsightPresentation.modeColor(x.period,p.automatic())));d.add(c,badgeRow);d.gap(c,SM);if(lines[0].startsWith("# ")){d.add(c,d.text(lines[0].substring(2),MD_H1,d.ink(),true));article=lines.length>1?lines[1].trim():"";}else d.add(c,d.text(p.title(),MD_H1,d.ink(),true));d.gap(c,SM);String context=Core.day(x.created)+(Core.blank(p.range())?"":" · "+p.range())+(p.count()>=0?" · "+p.count()+" 则笔记":"");d.add(c,d.label(context));if(!Core.blank(p.summary())){d.gap(c,MD);LinearLayout lead=d.row();lead.setBackground(d.shape(d.softSurface(),12f));d.pad(lead,MD,MD,MD,MD);View bar=new View(this);bar.setBackground(d.shape(d.accent(),2f));lead.addView(bar,new LinearLayout.LayoutParams(d.dp(3),-1));d.hgap(lead,MD);TextView leadText=d.text(p.summary(),ACTION,d.second(),false);leadText.setLineSpacing(0,1.5f);lead.addView(leadText,new LinearLayout.LayoutParams(0,-2,1));d.add(c,lead);}d.gap(c,LG);d.addMarkdown(c,article);d.gap(c,LG);
        LinearLayout insActs=d.row();
        TextView followUp=d.text("顺着继续追问",13,d.slateInk(),true);
        followUp.setBackground(d.ripple(d.slateTint(),14f));d.pad(followUp,14,8,14,8);followUp.setFocusable(true);
        followUp.setOnClickListener(v->thoughtSearch(p.title()));AppMotion.press(followUp,d::motion);
        insActs.addView(followUp);d.hgap(insActs,SM);
        TextView cardShare=d.text("生成分享图",13,d.softAccentInk(),true);
        cardShare.setBackground(d.ripple(d.tint(),14f));d.pad(cardShare,14,8,14,8);cardShare.setFocusable(true);
        cardShare.setOnClickListener(v->ShareCard.show(this,d,InsightPresentation.modeLabel(x.period,p.automatic()),p.title(),p.summary(),InsightPresentation.readingArticle(p),Core.day(x.created).replace('-','.'),true));AppMotion.press(cardShare,d::motion);
        insActs.addView(cardShare);
        d.add(c,insActs);d.gap(c,MD);d.add(content,c);if(restoringInsightSource)content.setTag(insightSections);sourceLinks(x.text,null);installReadingFocus(c,false);insightNoteReturn=()->showInsight(x);}
    private List<Store.Note> availableSources(List<Long> ids){List<Store.Note> notes=new ArrayList<>();for(long id:ids){Store.Note n=store.get(id);if(n!=null&&!store.isTrashed(id))notes.add(n);}return notes;}
    private void showThread(Store.Insight x,InsightPresentation.Thread t){detail=true;opened=0;buildDetailShell();head("洞察发现","",null,"");d.add(content,d.title(t.title()));d.gap(content,SM);d.add(content,d.label(insightMeta(x,InsightPresentation.parse(x.text))));d.gap(content,MD);LinearLayout c=d.insightCard(true,null);d.add(c,d.subheading("洞察依据"));d.gap(c,SM);d.add(c,d.body(t.description()));d.add(content,c);d.gap(content,LG);d.add(content,d.subheading("相关笔记"));d.gap(content,SM);List<Store.Note> notes=availableSources(t.ids());if(notes.isEmpty())empty("暂无可查阅的来源","原笔记可能已移入回收站或删除。");for(Store.Note n:notes)noteCard(n);if(notes.size()<t.ids().size()){d.gap(content,SM);d.add(content,d.label("部分来源已不可用，以下仅显示仍然存在的笔记。"));}insightNoteReturn=()->showThread(x,t);}
    private void chooseInsightRange(){
        if(busy){toast("已有 AI 任务正在运行");return;}
        boolean autoOn=PeriodicReview.enabled(this);
        AppSheet.custom(this,d,"新建洞察","选择一个切入点",(body,dismissThen)->{
            LinearLayout list=d.col();
            list.setBackground(d.shape(d.softSurface(),14f));
            d.pad(list,MD,XS,MD,XS);
            d.add(list,insightToolRow(0,1,"单篇深挖","从一条笔记展开深聊",()->dismissThen.accept(this::chooseSingleNoteInsight)));
            d.divider(list);
            d.add(list,insightToolRow(5,3,"命题追问","带着问题检索笔记并深聊",()->dismissThen.accept(this::thoughtSearch)));
            d.divider(list);
            d.add(list,insightToolRow(21,2,"主题纵深","梳理某个标签的思考脉络",()->dismissThen.accept(this::chooseTagInsight)));
            d.divider(list);
            d.add(list,insightToolRow(22,0,"笔记本漫谈","整体回望一个笔记本",()->dismissThen.accept(this::chooseBookInsight)));
            d.divider(list);
            d.add(list,insightToolRow(1,0,"周期回望","按时间跨度阶段性回顾",()->dismissThen.accept(this::choosePeriodInsight)));
            d.add(body,list);
        });
    }
    private void chooseSingleNoteInsight(){
        if(busy){toast("已有 AI 任务正在运行");return;}
        AppSheet.custom(this,d,"单篇深挖","选择一条笔记",(body,dismissThen)->{
            EditText search=d.input();search.setSingleLine(true);search.setHint("搜索全部文字笔记…");
            d.add(body,search);d.gap(body,MD);
            LinearLayout list=d.col();d.add(body,list);
            NoteSearch lookup=new NoteSearch();
            final int[] count={25};
            class Load implements Runnable {
                public void run(){
                    String kw=search.getText().toString().trim();
                    lookup.submit(searchWorker,handler,store,kw,false,0,0,count[0]+1,true,
                        notes->{if(!destroyed&&list.isAttachedToWindow())show(notes,kw);},
                        ()->{if(!destroyed&&list.isAttachedToWindow())toast("查询未完成，请重试");});
                }
                void show(List<Store.Note> notes,String kw){
                    list.removeAllViews();
                    int shown=0;
                    for(Store.Note n:notes){
                    if(shown>=count[0])break;
                    NoteSearch.Preview preview=NoteSearch.preview(n,kw,72);
                    String vis=preview.text;
                    if(shown>0)d.gap(list,SM);
                    LinearLayout item=d.col();
                    item.setBackground(d.ripple(d.softSurface(),12f));
                    d.pad(item,MD,SM,MD,SM);
                    TextView excerpt=d.text(InsightPresentation.shorten(vis.replace('\n',' '),72),ACTION,d.ink(),false);
                    excerpt.setMaxLines(2);excerpt.setEllipsize(TextUtils.TruncateAt.END);
                    d.add(item,excerpt);
                    d.gap(item,XS);
                    TextView meta=d.label(Core.date(n.created)+" · "+Core.count(n.body)+" 字"+(preview.source.isEmpty()?"":" · "+preview.source));
                    d.digits(meta);
                    d.add(item,meta);
                    item.setFocusable(true);
                    item.setOnClickListener(v->dismissThen.accept(()->{
                        Store.Note fresh=store.get(n.id);
                        if(fresh==null||store.isTrashed(n.id)){toast("笔记已移除");return;}
                        generateSingleNoteInsight(fresh);
                    }));
                    AppMotion.press(item,d::motion);
                    d.add(list,item);
                    shown++;
                }
                    if(shown==0)d.add(list,d.label("没有匹配的文字笔记"));
                    if(notes.size()>shown)d.add(list,d.button("加载更多",false,()->{count[0]+=25;run();}));
                }
            }
            Load load=new Load();
            list.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                public void onViewAttachedToWindow(View v){load.run();}
                public void onViewDetachedFromWindow(View v){handler.removeCallbacks(load);lookup.cancel();}
            });
            search.addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int a,int b,int c){}
                public void onTextChanged(CharSequence s,int a,int b,int c){
                    count[0]=25;lookup.cancel();handler.removeCallbacks(load);
                    handler.postDelayed(load,SEARCH_DELAY);
                }
                public void afterTextChanged(Editable e){}
            });
        });
    }
    private void generateSingleNoteInsight(Store.Note n){
        String snippet=InsightPresentation.shorten(n.visible().replace('\n',' '),22);
        List<Store.Note> single=Collections.singletonList(n);
        generateCustomInsight(InsightPresentation.PERIOD_SINGLE,"单篇深挖 · "+snippet,single,InsightPresentation.focusSingle(),"单篇深挖");
    }
    private void chooseTagInsight(){
        if(busy){toast("已有 AI 任务正在运行");return;}
        List<Knowledge.Entry> tags=new ArrayList<>(knowledge.tags());
        tags.removeIf(t->t.count<=0);
        if(tags.isEmpty()){toast("还没有带标签的笔记，可以先在首页或设置里打标签");return;}
        tags.sort((a,b)->Integer.compare(b.count,a.count));
        AppSheet.custom(this,d,"主题纵深","选择一个标签",(body,dismissThen)->{
            WrappingRow flow=d.flow(SM,SM);
            for(Knowledge.Entry tag:tags){
                TextView pill=d.text("#"+tag.name+" · "+tag.count,13,d.knowledgeInk(tag.color),true);
                pill.setBackground(d.ripple(d.knowledgeTint(tag.color),14f));
                d.pad(pill,12,8,12,8);pill.setGravity(Gravity.CENTER);pill.setFocusable(true);
                pill.setOnClickListener(v->dismissThen.accept(()->generateTagInsight(tag.id,tag.name)));
                AppMotion.press(pill,d::motion);
                flow.addView(pill);
            }
            d.add(body,flow);
        });
    }
    private void generateTagInsight(long tagId,String tagName){
        List<Store.Note> notes=store.notes(0,"",false,false,0,0,tagId);
        notes.removeIf(n->!StabilityRules.meaningful(n.body));
        if(notes.isEmpty()){toast("主题「#"+tagName+"」下暂无可分析文字");return;}
        generateCustomInsight(InsightPresentation.PERIOD_TAG,"主题纵深 · #"+tagName,notes,InsightPresentation.focusTag(tagName),"主题纵深");
    }
    private void chooseBookInsight(){
        if(busy){toast("已有 AI 任务正在运行");return;}
        List<Knowledge.Entry> books=new ArrayList<>(knowledge.books());
        books.removeIf(b->b.count<=0);
        if(books.isEmpty()){toast("暂无包含笔记的笔记本");return;}
        AppSheet.custom(this,d,"笔记本漫谈","选择一个笔记本",(body,dismissThen)->{
            LinearLayout list=d.col();
            list.setBackground(d.shape(d.softSurface(),14f));
            d.pad(list,MD,XS,MD,XS);
            for(int i=0;i<books.size();i++){
                Knowledge.Entry book=books.get(i);
                if(i>0)d.divider(list);
                LinearLayout row=d.row();row.setMinimumHeight(d.dp(50));d.pad(row,XS,SM,XS,SM);
                row.setBackground(d.ripple(Color.TRANSPARENT,SMALL_RADIUS));
                TextView name=d.text(book.name,ACTION,d.ink(),true);
                row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
                TextView cnt=d.label(book.count+" 则笔记");d.digits(cnt);
                row.addView(cnt);
                d.hgap(row,SM);
                Glyph arrow=new Glyph(this,11,d.muted());arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                row.addView(arrow,new LinearLayout.LayoutParams(d.dp(GLYPH_ARROW_BOX),d.dp(GLYPH_ARROW_BOX)));
                row.setFocusable(true);
                row.setOnClickListener(v->dismissThen.accept(()->generateBookInsight(book)));
                AppMotion.press(row,d::motion);
                d.add(list,row);
            }
            d.add(body,list);
        });
    }
    private void generateBookInsight(Knowledge.Entry book){
        List<Store.Note> notes=store.notes(0,"",false,false,0,book.id,0);
        notes.removeIf(n->!StabilityRules.meaningful(n.body));
        if(notes.isEmpty()){toast("笔记本「"+book.name+"」暂无可分析文字");return;}
        generateCustomInsight(InsightPresentation.PERIOD_BOOK,"笔记本漫谈 · "+book.name,notes,InsightPresentation.focusBook(book.name),"笔记本漫谈");
    }
    private void choosePeriodInsight(){
        if(busy){toast("已有 AI 任务正在运行");return;}
        boolean autoOn=PeriodicReview.enabled(this);
        int[] indices=autoOn?new int[]{2,3,4,5}:new int[]{0,1,2,3,4,5};
        AppSheet.custom(this,d,"周期回望",autoOn?"已开启自动周/月回顾":"选择时间跨度",(body,dismissThen)->{
            if(autoOn){
                LinearLayout note=d.row();
                note.setBackground(d.shape(d.aiTint(),10f));
                d.pad(note,MD,SM,MD,SM);
                d.add(note,d.text("已自动省略 7天 / 30天",META,d.aiInk(),true));
                d.add(body,note);d.gap(body,MD);
            }
            WrappingRow pills=d.flow(SM,SM);
            for(int idx:indices){
                final int p=idx;
                TextView pill=d.text(Core.PERIODS[p],ACTION,d.softAccentInk(),true);
                pill.setBackground(d.ripple(d.tint(),14f));
                d.pad(pill,18,12,18,12);pill.setGravity(Gravity.CENTER);pill.setFocusable(true);
                pill.setOnClickListener(v->dismissThen.accept(()->{period=p;generateInsight(p);}));
                AppMotion.press(pill,d::motion);
                pills.addView(pill);
            }
            d.add(body,pills);
            d.gap(body,MD);
            TextView custom=d.captureAction("自定义起止日期…",false,()->dismissThen.accept(this::chooseCustomDateRangeInsight));
            d.add(body,custom);
        });
    }
    private void chooseCustomDateRangeInsight(){
        Calendar now=Calendar.getInstance();
        Calendar startCal=Calendar.getInstance();startCal.add(Calendar.DAY_OF_MONTH,-30);
        d.datePicker((v1,sy,sm,sd)->{
            LocalDate startDate=LocalDate.of(sy,sm+1,sd);
            d.datePicker((v2,ey,em,ed)->{
                LocalDate endDate=LocalDate.of(ey,em+1,ed);
                if(endDate.isBefore(startDate)){toast("结束日期不能早于开始日期");return;}
                ZoneId z=ZoneId.systemDefault();
                long from=startDate.atStartOfDay(z).toInstant().toEpochMilli();
                long to=endDate.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli();
                List<Store.Note> notes=store.between(from,to,Integer.MAX_VALUE);
                notes.removeIf(n->!StabilityRules.meaningful(n.body));
                if(notes.isEmpty()){toast("所选区间暂无可分析文字");return;}
                String range=startDate+" 至 "+endDate;
                generateCustomInsight(InsightPresentation.PERIOD_CUSTOM,"洞察范围 · "+range,notes,InsightPresentation.focusCustom(range),"自定义区间回望");
            },now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH));
        },startCal.get(Calendar.YEAR),startCal.get(Calendar.MONTH),startCal.get(Calendar.DAY_OF_MONTH));
    }
    private void generateCustomInsight(int modePeriod,String headerLine,List<Store.Note> notes,String modeFocus,String dialogTitle){
        Map<Long,String> selection=new LinkedHashMap<>();
        for(Store.Note n:notes)selection.put(n.id,n.body);
        Set<Long> allowed=selection.keySet();
        final List<String> plan;
        try{plan=Memory.plan(notes);}catch(IllegalArgumentException e){toast(e.getMessage());return;}
        if(plan.isEmpty()){toast("所选范围暂无可分析文字");return;}
        int budget=MemoryPlan.estimatedCalls(plan.size());
        long totalChars=notes.stream().mapToLong(n->Core.count(n.body)).sum();
        String message=headerLine+"\n将 "+notes.size()+" 则笔记（约 "+totalChars+" 字）发送至 DeepSeek 生成洞察并自动保存，不会修改原文，可能产生 API 费用。";
        d.dialog().setTitle(dialogTitle).setMessage(message).setPositiveButton("生成",(a,b)->{
            final long[] savedId={0};
            runAI(()->{
                String credential=vault.credentialVersion();String model=vault.model();
                if(!store.sameSources(selection))throw new StaleSources();
                String result=Memory.analyze(store,new DeepSeek(vault.get(),model),plan,model,DeepSeek.INSIGHT+modeFocus+InsightPresentation.FORMAT,(calls,hits)->{
                    if(cancelInsight||!credential.equals(vault.credentialVersion()))throw new IllegalStateException("已停止后续分段或凭证已变更");
                    handler.post(()->{if(!destroyed&&busyLabel!=null)busyLabel.setText("正在生成洞察 · 已发起 "+calls+" 次请求 · 复用 "+hits+" 段 · 点击停止");});
                },budget);
                if(cancelInsight||!credential.equals(vault.credentialVersion()))throw new IllegalStateException("已停止生成洞察或凭证已变更");
                savedId[0]=store.insight(modePeriod,headerLine+"\n"+notes.size()+" 则笔记 · "+totalChars+" 字\n\n"+(plan.size()>1?"分层洞察 · "+plan.size()+" 个分段（摘要可能遗漏细节）\n\n":"")+InsightPresentation.verified(result,allowed));
            },()->{
                if(savedId[0]>0){
                    Store.Insight created=store.insightById(savedId[0]);
                    if(created!=null){openInsightPage(()->showInsight(created),this::render);return;}
                }
                if(!detail&&tab==2)render();
            },true,()->generateCustomInsight(modePeriod,headerLine,notes,modeFocus,dialogTitle));
        }).setNegativeButton("取消",null).show();
    }
    private void relatedNotes(Store.Note n,LinearLayout target){Set<String> terms=Related.terms(n.body);if(terms.size()<2){d.add(target,d.label("暂无相关手记"));return;}List<Store.Note> candidates=store.notes(0,"",false,false,500);List<Store.Note> best=new ArrayList<>();Map<Long,Double> scores=new HashMap<>();for(Store.Note other:candidates){if(other.id==n.id)continue;double score=Related.score(terms,Related.terms(other.body));if(score>=0.12){scores.put(other.id,score);best.add(other);}}best.sort((a,b)->Double.compare(scores.get(b.id),scores.get(a.id)));if(best.isEmpty()){d.add(target,d.label("暂无相关手记"));return;}d.add(target,d.label("本地词语匹配"));d.gap(target,SM);for(int i=0;i<Math.min(5,best.size());i++)noteCard(best.get(i),target);}
    private void generateInsight(int p){
        long through=System.currentTimeMillis();
        long since=Core.since(p,Clock.fixed(Instant.ofEpochMilli(through),ZoneId.systemDefault()));
        List<Store.Note> notes=store.between(since,through+1,Integer.MAX_VALUE);
        notes.removeIf(n->!StabilityRules.meaningful(n.body));
        String range=p==5?"全部截至 "+Core.day(through):Core.day(since)+" 至 "+Core.day(through);
        generateCustomInsight(p,"洞察范围 · "+range,notes,InsightPresentation.focus(p),"生成洞察");
    }
    private void scheduleTask(Store.Task task){Calendar c=Calendar.getInstance();if(task.due>0)c.setTimeInMillis(task.due);else c.add(Calendar.DAY_OF_MONTH,1);d.datePicker((view,y,m,day)->{c.set(Calendar.YEAR,y);c.set(Calendar.MONTH,m);c.set(Calendar.DAY_OF_MONTH,day);d.timePicker((time,h,minute)->{c.set(Calendar.HOUR_OF_DAY,h);c.set(Calendar.MINUTE,minute);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);if(c.getTimeInMillis()<=System.currentTimeMillis()){toast("请选择未来时间");return;}store.due(task.id,c.getTimeInMillis());boolean scheduled=ReminderJob.schedule(this);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},12);toast(scheduled?"已保存提醒；系统可能延迟通知":"提醒时间已保存，后台调度失败，请重新打开应用重试");render();},c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE));},c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH));}
    private long draftBook=1; private int knowledgeScreen; private TextView tagProgress;
    private void tagsChanged(){
        if(destroyed||restoring)return;
        if(knowledgeScreen==2&&tagProgress!=null){tagProgress.setText(tagStatus());updateTagLoading();}
        if(detail||tab!=0||recording||batchMode)return;
        if((tagFilter>0||!query.isEmpty())&&player==null){
            if(searchMode){refreshHomeList(false);return;}
            Set<Long> ids=new HashSet<>();
            for(Store.Note n:homeNotes(limit))ids.add(n.id);
            if(!ids.equals(voiceCards.keySet())){refreshHomeList(false);return;}
        }
        List<Store.Note> visible=new ArrayList<>(voiceCards.size());
        for(CardText card:voiceCards.values())visible.add(card.note);
        Map<Long,Knowledge.CardInfo> page=knowledge.loadPage(visible);
        for(CardText card:voiceCards.values()){
            Knowledge.CardInfo info=page.get(card.note.id);
            if(info!=null)updateTaxonomy(card,card.note,info);
        }
    }
    private void updateTaxonomy(CardText b,Store.Note n,Knowledge.CardInfo info){
        Knowledge.Entry book=info==null?knowledge.book(n.id):info.book;
        List<Knowledge.Entry> assigned=info==null?knowledge.tags(n.id):info.tags;
        StringBuilder signature=new StringBuilder().append(book.id).append(":").append(book.color).append(":").append(book.name).append("|").append(n.starred).append("|").append(isPinned(n.id)).append("|").append(!n.polished.isEmpty());for(Knowledge.Entry e:assigned)signature.append("|").append(e.id).append(":").append(e.color).append(":").append(e.name);String next=signature.toString();if(next.equals(b.taxonomySignature))return;b.taxonomySignature=next;b.book.setText(bookFilter==book.id?"":"·  "+book.name);b.book.setVisibility(bookFilter==book.id?View.INVISIBLE:View.VISIBLE);b.book.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.book.setContentDescription("笔记本 "+book.name+(trash?"":"，筛选笔记"));b.book.setTextColor(d.second());if(!trash){b.book.setOnClickListener(v->classify(book.id,0));b.book.setFocusable(true);}b.tags.removeAllViews();for(Knowledge.Entry e:assigned){TextView t=d.knowledgeTag("#"+e.name,e.color);if(!trash){t.setOnClickListener(v->classify(0,e.id));t.setFocusable(true);}b.tags.addView(t);}if(isPinned(n.id))b.tags.addView(d.knowledgeTag("置顶",0));if(n.starred)b.tags.addView(d.stateTag("★ 收藏",false));if(!trash&&assigned.isEmpty())b.tags.addView(d.addTagPill(()->chooseTags(n.id)));b.tags.setVisibility(b.tags.getChildCount()==0?View.GONE:View.VISIBLE);d.pad(b.tags,0,b.tags.getChildCount()==0?0:SM,0,0);}
    private void classify(long book,long tag){if(recording||restoring||trash)return;if(searchMode)leaveSearch(false);tab=0;starred=false;trash=false;query="";bookFilter=book;tagFilter=tag;limit=50;classificationDetail(0);}
    /** Dedicated second-level page, not a filtered home screen. */
    private boolean tagFilterReturn;
    /** Shared third-level classification page: one consistent hierarchy for tags and notebooks. */
    private void classificationDetail(int offset){
        if(bookFilter<=0&&tagFilter<=0){render();return;}
        boolean isTag=tagFilter>0;tagFilterReturn=isTag;Knowledge.Entry current=null;
        for(Knowledge.Entry e:isTag?knowledge.tags():knowledge.books())if(e.id==(isTag?tagFilter:bookFilter)){current=e;break;}
        if(current==null){bookFilter=tagFilter=0;render();return;}
        detail=true;opened=0;buildDetailShell(offset==0);knowledgeScreen=3;
        head(isTag?"标签详情":"笔记本详情","",isTag?null:()->{
            int y=pageScroll.getScrollY();
            noteBack.push(()->classificationDetail(y));edit(null);
        },isTag?"":"新建");
        // Use a single bounded surface, not a floating title plus unrelated metadata.
        // This matches the grouped taxonomy rows while retaining existing reading colors.
        LinearLayout hero=d.card();
        TextView name=d.text((isTag?"#":"")+current.name,TITLE,d.knowledgeInk(current.color),true);
        name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
        d.add(hero,name);
        d.gap(hero,XS);
        d.add(hero,d.label(current.count+" 则笔记"+(isTag?(Knowledge.foundation(current.name)?" · 基础标签":" · 成长标签"):current.id==1?" · 默认笔记本":"")));
        d.add(content,hero);
        d.gap(content,MD);
        List<Store.Note> notes=store.notes(0,"",false,false,limit,bookFilter,tagFilter);
        if(notes.isEmpty()){
            empty(isTag?"这个标签还没有笔记":"这个笔记本还没有笔记",isTag?"保存笔记并添加此标签后，记录会出现在这里。":"将笔记归入这个笔记本后，记录会出现在这里。");
        }else{
            d.add(content,d.label("相关记录"));
            d.gap(content,XS);
            for(Store.Note n:notes)noteCard(n);
        }
        if(notes.size()==limit)d.add(content,d.button("加载更多",false,()->{int y=pageScroll.getScrollY();limit+=50;classificationDetail(y);}));
        if(offset>0)restoreScroll(pageScroll,offset,0,0);
    }
    private void chooseNotebook(long note){List<Knowledge.Entry> a=knowledge.books();String[] names=new String[a.size()];for(int i=0;i<a.size();i++)names[i]=a.get(i).name;d.menu(names,i->{knowledge.move(note,a.get(i).id);if(detail)showNote(note);else render();});}
    private void chooseTags(long note){List<Knowledge.Entry> a=knowledge.tags();if(a.isEmpty()){nameDialog("新建并添加标签","",text->{long id=knowledge.addManual(text);knowledge.attach(note,id,true);if(detail)showNote(note);else render();});return;}String[] labels=new String[a.size()+1];Set<Long> current=new HashSet<>();for(Knowledge.Entry e:knowledge.tags(note))current.add(e.id);for(int i=0;i<a.size();i++)labels[i]=(current.contains(a.get(i).id)?"✓  ":"＋  ")+a.get(i).name;labels[a.size()]="新建并添加标签";d.menu(labels,i->{if(i==a.size()){nameDialog("新建并添加标签","",text->{long id=knowledge.addManual(text);knowledge.attach(note,id,true);if(detail)showNote(note);else render();});}else{long id=a.get(i).id;knowledge.attach(note,id,!current.contains(id));if(detail)showNote(note);else render();}});}
    private interface NamedAction{void run(String text)throws Exception;}
    private void nameDialog(String title,String initial,NamedAction action){EditText e=d.input();e.setSingleLine(true);e.setText(initial);e.setHint("名称");d.dialog().setTitle(title).setView(e).setPositiveButton("保存",(a,b)->{try{action.run(e.getText().toString());}catch(Exception err){toast("名称无效或已存在，请重试");}}).setNegativeButton("取消",null).show();}
    private String tagStatus(){List<String> cands=knowledge.candidates();String candLine=cands.isEmpty()?"":("\n候选中（满 "+Knowledge.CANDIDATE_THRESHOLD+" 则自动晋升）："+String.join("、",cands));return "核心 "+knowledge.foundationCount()+" / "+Knowledge.FOUNDATION_CAP+" · 成长 "+knowledge.dynamicCount()+" / "+Knowledge.CAP+"（总控 "+Knowledge.TOTAL_CAP+"）· 已整理 "+knowledge.processed()+" 则\n"+(tagJobs.working()?tagJobs.batchStatus():!tagJobs.error().isEmpty()?tagJobs.error():tagJobs.enabled()?"自动打标已开启（新增/导入自动批量整理）":"自动打标未开启")+candLine;}
    private View tagLoading; private void updateTagLoading(){if(tagLoading!=null)tagLoading.setVisibility(tagJobs.working()?View.VISIBLE:View.GONE);}
    // 3.0.6: both taxonomy screens use a single quiet, compact secondary-page language.
    private void taxonomySection(String title){d.gap(content,MD);TextView h=d.settingHeading(title);d.add(content,h);d.gap(content,SM);}
    private void taxonomyAction(LinearLayout parent,String title,Runnable click){d.add(parent,d.setting(title,click));}
    // v3.1.15: grouped taxonomy rows share ONE rounded surface. No touching rounded cards.
    private LinearLayout taxonomyGroup(){
        LinearLayout group=d.settingCard();
        d.add(content,group);
        return group;
    }
    private void taxonomyEntry(LinearLayout group,Knowledge.Entry entry,boolean tags){
        if(group.getChildCount()>0)d.divider(group);
        LinearLayout line=d.row();
        line.setMinimumHeight(d.dp(60));
        line.setGravity(android.view.Gravity.CENTER_VERTICAL);
        d.pad(line,LG,14,SM,14);
        line.setBackground(d.ripple(Color.TRANSPARENT,SMALL_RADIUS));
        View dot=new View(this);
        dot.setBackground(d.shape(d.knowledgeInk(entry.color),5f));
        line.addView(dot,new LinearLayout.LayoutParams(d.dp(8),d.dp(8)));
        d.hgap(line,MD);
        LinearLayout description=d.col();
        description.setGravity(Gravity.CENTER_VERTICAL);
        TextView name=d.text((tags?"#":"")+entry.name,ACTION,d.ink(),true);
        name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        d.add(description,name);
        TextView meta=d.label(entry.count+" 则笔记"+(tags?(Knowledge.foundation(entry.name)?" · 基础":" · 成长"):entry.id==1?" · 默认":""));
        meta.setSingleLine(true);meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        d.gap(description,3);d.add(description,meta);
        line.addView(description,new LinearLayout.LayoutParams(0,-2,1));
        d.toolbarIcon(line,6,"管理"+entry.name,()->entryMenu(entry,tags));
        line.setContentDescription((tags?"标签 ":"笔记本 ")+entry.name+"，"+entry.count+" 则笔记，点击查看");
        line.setOnClickListener(v->classify(tags?0:entry.id,tags?entry.id:0));
        line.setFocusable(true);
        d.add(group,line);
    }
    private void knowledgePage(boolean tags){
        detail=true;opened=0;buildDetailShell();knowledgeScreen=tags?2:1;
        head(tags?"标签池":"笔记本","",tags?null:()->nameDialog("新建笔记本","",text->{knowledge.addBook(text);knowledgePage(false);}),tags?"":"新建");
        if(tags){
            LinearLayout overview=d.card();
            TextView count=d.text("核心 "+knowledge.foundationCount()+" / "+Knowledge.FOUNDATION_CAP+" · 成长 "+knowledge.dynamicCount()+" / "+Knowledge.CAP,TITLE,d.knowledgeInk(0),true);d.add(overview,count);
            d.gap(overview,XS);tagProgress=d.label(tagStatus());d.add(overview,tagProgress);
            tagLoading=d.processingLabel("正在整理标签");d.add(overview,tagLoading);updateTagLoading();
            d.add(content,overview);
            taxonomySection("自动分类");
            LinearLayout controls=d.card();
            Switch autoTag=d.toggle("AI 自动打标签",tagJobs.enabled());
            autoTag.setOnCheckedChangeListener((v,on)->{if(!on){tagJobs.enable(false);return;}if(!vault.configured()){toast("请先配置 API Key");knowledgePage(true);return;}d.dialog().setTitle("开启 AI 自动标签？").setMessage("允许将现有及新增笔记的完整正文、主题摘要发送至 DeepSeek 分类，可能产生费用。可随时关闭；已发送请求无法撤回。人工标签与归属受保护。").setPositiveButton("开启",(a,x)->{tagJobs.enable(true);knowledgePage(true);}).setNegativeButton("取消",(a,x)->knowledgePage(true)).setOnCancelListener(a->knowledgePage(true)).show();});
            d.add(controls,autoTag);d.divider(controls);
            taxonomyAction(controls,"继续整理 / 重试",()->{tagJobs.kick();tagProgress.setText(tagStatus());});
            d.divider(controls);
            taxonomyAction(controls,"重新整理全部标签",()->{if(tagJobs.working()||!tagJobs.enabled()||!vault.configured()){toast("请开启自动标签并等待当前任务结束");return;}d.dialog().setTitle("重新整理全部标签？").setMessage("完整正文将发送至 DeepSeek 重新分类，可能产生费用。仅替换 AI 标签，保留人工归属及原文。可关闭自动标签暂停，再开启继续。").setPositiveButton("开始",(a,b)->tagJobs.reclassify()).setNegativeButton("取消",null).show();});
            d.divider(controls);
            taxonomyAction(controls,"体检并合并碎片标签",this::auditTagPool);
            d.divider(controls);
            taxonomyAction(controls,"撤销最近一次标签结构优化",()->{try{if(tagJobs.working()){toast("请等待当前分类任务结束");return;}if(knowledge.undo()){knowledgePage(true);toast("已恢复最近一次标签结构");}else toast("没有可撤销版本，或之后已有结构修改");}catch(Exception e){toast("撤销失败，原数据未变");}});
            d.add(content,controls);
            taxonomySection("全部标签");
        }else{
            int nbTotalNotes=0;for(Knowledge.Entry bk:knowledge.books())nbTotalNotes+=bk.count;
            d.gap(content,XS);
            TextView nbSub=d.label("共 "+knowledge.books().size()+" 个笔记本 · "+nbTotalNotes+" 则笔记 · 点击查看");
            d.pad(nbSub,XS,0,XS,0);
            d.add(content,nbSub);
            taxonomySection("全部笔记本");
        }
        List<Knowledge.Entry> entries=tags?knowledge.tags():knowledge.books();
        if(entries.isEmpty())empty(tags?"还没有标签":"还没有笔记本",tags?"开启自动分类后将自动整理笔记。":"点击右上角新建笔记本。");
        if(tags){
            for(String[] foundationGroup:Knowledge.FOUNDATIONS){
                taxonomySection(foundationGroup[0]);
                LinearLayout groupedRows=taxonomyGroup();
                for(String label:foundationGroup) {
                    if(label.equals(foundationGroup[0]))continue;
                    for(Knowledge.Entry entry:entries)if(entry.name.equals(label)){taxonomyEntry(groupedRows,entry,true);break;}
                }
            }
            LinearLayout growthRows=null;
            for(Knowledge.Entry entry:entries)if(!Knowledge.foundation(entry.name)){
                if(growthRows==null){taxonomySection("成长标签与自定义标签");growthRows=taxonomyGroup();}
                taxonomyEntry(growthRows,entry,true);
            }
        }else{
            LinearLayout groupedRows=entries.isEmpty()?null:taxonomyGroup();
            for(Knowledge.Entry entry:entries)taxonomyEntry(groupedRows,entry,false);
        }
    }
    private void entryMenu(Knowledge.Entry e,boolean tags){if(!tags&&e.id==1){toast("默认笔记本不可删除或改名");return;}String[] items=tags?new String[]{"重命名",e.locked?"解除锁定":"锁定标签","合并到其他标签","删除标签"}:new String[]{"重命名","向上移动","代表色","删除笔记本"};d.menu(items,i->{if(i==0){nameDialog("重命名",e.name,text->{if(tags)knowledge.renameTag(e.id,text);else knowledge.renameBook(e.id,text);knowledgePage(tags);});}else if(tags&&i==1){if(e.manual){toast("人工标签始终受保护");return;}knowledge.lock(e.id,!e.locked);knowledgePage(true);}else if(tags&&i==2){mergeTag(e);}else if(!tags&&i==1){knowledge.bookUp(e.id);knowledgePage(false);}else if(!tags&&i==2){d.menu(new String[]{"青黛","雾蓝","琥珀","烟紫"},c->{knowledge.bookColor(e.id,c);knowledgePage(false);});}else d.dangerDialog().setTitle(tags?"删除标签？":"删除笔记本？").setMessage(tags?"仅删除分类关系，不删除任何笔记。":"其中的笔记将归入随记，不删除正文。").setPositiveButton("删除",(a,b)->{if(tags)knowledge.removeTag(e.id);else knowledge.removeBook(e.id);knowledgePage(tags);}).setNegativeButton("取消",null).show();});}
    private void mergeTag(Knowledge.Entry from){if(tagJobs.working()){toast("请等待标签任务结束");return;}List<Knowledge.Entry> targets=new ArrayList<>(knowledge.tags());targets.removeIf(e->e.id==from.id);if(targets.isEmpty()){toast("没有其他标签");return;}String[] names=new String[targets.size()];for(int i=0;i<names.length;i++)names[i]=targets.get(i).name;d.menu(names,i->{Knowledge.Entry to=targets.get(i);d.dialog().setTitle("合并标签？").setMessage("将「"+from.name+"」合并到「"+to.name+"」。保留目标标签的排除设置，不修改笔记正文。此操作不可撤销。").setPositiveButton("合并",(a,b)->{if(tagJobs.working()){toast("请等待标签任务结束");return;}try{knowledge.mergeManual(from.id,to.id);knowledgePage(true);}catch(Exception ex){toast("合并失败，原数据未变");}}).setNegativeButton("取消",null).show();});}
    private void auditTagPool(){
        if(tagJobs.working()){toast("请等待当前标签整理任务结束");return;}
        if(!vault.configured()){toast("请先配置 DeepSeek API Key");return;}
        LinearLayout row=d.processingLabel("正在扫描碎片与同义标签…");d.pad(row,DIALOG_PAD,SM,DIALOG_PAD,SM);
        AlertDialog progress=d.dialog().setTitle("标签池体检").setView(row).setCancelable(false).show();
        networkWorker.execute(()->{
            try{
                TagJobs.AuditProposal proposal=tagJobs.auditPool();
                handler.post(()->{
                    if(destroyed)return;
                    if(progress.isShowing())progress.dismiss();
                    if(proposal.descriptions.isEmpty()){toast("标签池很干净，暂无需合并的碎片标签");return;}
                    StringBuilder msg=new StringBuilder("AI 发现以下可收敛的标签（确认后自动合并并记住别名，可随时撤销）：\n");
                    for(String line:proposal.descriptions)msg.append("\n• ").append(line);
                    d.dialog().setTitle("确认合并建议").setMessage(msg.toString())
                        .setPositiveButton("确认执行",(a,b)->{
                            try{
                                if(knowledge.optimize(proposal.epoch,proposal.raw)){toast("已完成标签收敛");knowledgePage(true);}
                                else toast("标签池已变动，请重新体检");
                            }catch(Exception ex){toast("合并失败："+ex.getMessage());}
                        }).setNegativeButton("取消",null).show();
                });
            }catch(Exception ex){
                handler.post(()->{if(destroyed)return;if(progress.isShowing())progress.dismiss();toast("体检失败："+ex.getMessage());});
            }
        });
    }
    private void batchTags(){if(!tagJobs.enabled()){toast("请先开启 AI 自动标签，再执行批量分类");return;}int count=knowledge.untagged().size();if(tagJobs.working()){d.dialog().setTitle("标签整理").setMessage(tagJobs.batchStatus()).setPositiveButton("关闭",null).setNeutralButton("停止批量补全",(a,b)->tagJobs.stopBatch()).show();return;}if(count==0){toast("没有待补全标签的笔记");return;}if(!vault.configured()){toast("请先配置 API Key");return;}d.dialog().setTitle("批量补全标签").setMessage("共有 "+count+" 则无标签文字笔记。仅补全缺失标签，正文不变。完整正文将发送至 DeepSeek，可能产生费用。可在此查看进度或停止；再次执行会跳过已有标签的笔记。\n"+tagJobs.batchStatus()).setPositiveButton("开始补全",(a,b)->{tagJobs.batch();toast("已开始批量补全");}).setNegativeButton("取消",null).show();}
    private void settings(){
        header.setVisibility(View.VISIBLE);
        header.addView(d.text("片羽 · "+BuildConfig.VERSION_NAME,13,d.second(),true));
        header.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        long totalNotes=store.noteCount();
        TextView stat=d.label("共 "+totalNotes+" 则笔记");d.digits(stat);header.addView(stat);

        d.add(content,d.settingHeading("知识管理"));d.gap(content,SM);
        LinearLayout knowledgeCard=d.settingCard();
        d.add(knowledgeCard,d.settingValue("收藏笔记","",false,()->{tab=0;filter(true,false);}));
        d.divider(knowledgeCard);
        d.add(knowledgeCard,d.settingValue("笔记本",""+knowledge.books().size(),false,()->knowledgePage(false)));
        d.divider(knowledgeCard);
        d.add(knowledgeCard,d.settingValue("标签池",knowledge.foundationCount()+"+"+knowledge.dynamicCount()+" / "+(Knowledge.FOUNDATION_CAP+Knowledge.CAP),false,()->knowledgePage(true)));
        d.add(content,knowledgeCard);

        section("DeepSeek");
        LinearLayout c=d.settingCard();
        d.add(c,d.settingValue("API Key",vault.configured()?"● 已连接":"未连接",vault.configured(),()->{EditText e=d.input();e.setSingleLine(true);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);e.setHint("输入新的 API Key");d.dialog().setTitle("DeepSeek API Key").setView(e).setPositiveButton("保存",(a,b)->{try{String key=e.getText().toString().trim();if(key.isEmpty()){toast("请输入 API Key，清除请使用清除按钮");return;}vault.set(key);tagJobs.kick();render();}catch(Exception ex){toast("密钥保存失败");}}).setNeutralButton("清除",(a,b)->{try{vault.set("");tagJobs.enable(false);vault.autoAsr(false);PeriodicReview.configure(this,false);render();}catch(Exception ignored){}}).setNegativeButton("取消",null).show();}));
        d.divider(c);
        d.add(c,d.settingValue("模型",vault.model(),false,()->{String[] m={"deepseek-flash","deepseek-v4-pro"};d.singleChoiceDialog("选择模型 · 思考模式默认开启",m,vault.model().equals(m[1])?1:0,i->{vault.model(m[i]);render();});}));
        d.add(content,c);

        section("智能自动化");
        c=d.settingCard();
        int untagged=knowledge.untagged().size();
        d.add(c,d.settingValue("整理无标签笔记",untagged+" 则",untagged>0,this::batchTags));
        d.divider(c);
        Switch autoAsr=d.toggle("录音完成后自动转写",vault.autoAsr());autoAsr.setOnCheckedChangeListener((v,b)->{if(!b){vault.autoAsr(false);return;}if(!vault.configured()){toast("请先配置 API Key");render();return;}d.dialog().setTitle("开启自动转写？").setMessage("允许录音完成后自动将录音发送至 DeepSeek，可能产生费用。关闭后不再自动发起新请求，已发送的请求无法撤回。原录音保存在本机。").setPositiveButton("开启",(a,x)->{vault.autoAsr(true);render();}).setNegativeButton("取消",(a,x)->render()).setOnCancelListener(a->render()).show();});
        d.add(c,autoAsr);
        d.divider(c);
        Switch sw=d.toggle("转写后自动润色",vault.auto());sw.setOnCheckedChangeListener((v,b)->vault.auto(b));
        d.add(c,sw);
        d.divider(c);
        int polishStyle=getSharedPreferences("personal",0).getInt("polish_style",0);
        String[] polishNames={"清晰整理（推荐）","仅纠错字"};
        d.add(c,d.settingValue("润色风格",polishStyle==0?"清晰整理":"仅纠错字",false,()->d.singleChoiceDialog("润色风格",polishNames,polishStyle,i->{getSharedPreferences("personal",0).edit().putInt("polish_style",i).apply();render();})));
        d.divider(c);
        Switch periodic=d.toggle("自动周回顾与月度总结",PeriodicReview.enabled(this));periodic.setOnCheckedChangeListener((v,b)->{if(!b){if(!PeriodicReview.configure(this,false))toast("已关闭自动回顾；系统取消任务失败，不再自动上传");return;}if(!vault.configured()){toast("请先配置 API Key");render();return;}d.dialog().setTitle("开启自动回顾？").setMessage("允许片羽在后台将上一完整自然周、自然月的笔记发送至 DeepSeek，生成并保存回顾，可能产生 API 费用。可随时关闭。Android 后台调度不保证准时。 ").setPositiveButton("开启",(a,x)->{if(!PeriodicReview.configure(this,true)){toast("开启失败：系统未能注册后台任务，请重试");render();return;}if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);render();}).setNegativeButton("取消",(a,x)->render()).setOnCancelListener(a->render()).show();});
        d.add(c,periodic);
        d.divider(c);
        boolean hasGlossary=!getSharedPreferences("personal",0).getString("glossary","").trim().isEmpty();
        d.add(c,d.settingValue("个人词库",hasGlossary?"已设置":"未设置",hasGlossary,()->editGlossary()));
        d.divider(c);
        boolean hasRevisit=getSharedPreferences("personal",0).getBoolean("revisit_notice",false);
        d.add(c,d.settingValue("回顾通知",hasRevisit?"已开启":"已关闭",hasRevisit,()->revisitSettings()));
        d.add(content,c);

        section("阅读与排版");
        LinearLayout previewCard=d.card();
        d.add(previewCard,d.body("记录不是为了对抗遗忘，而是为了在漫长的岁月里，仍然能够辨认出曾经的自己。"));
        d.add(content,previewCard);
        d.gap(content,SM);
        LinearLayout typography=d.settingCard();
        d.add(typography,d.settingValue("外观主题",Design.THEME_NAMES[d.themeMode()],false,()->d.singleChoiceDialog("外观主题",Design.THEME_NAMES,d.themeMode(),i->{d.themeMode(i);mainHost=null;navigationBar=null;DesktopWidgets.refresh(this);render();})));
        d.divider(typography);
        LinearLayout accentRow=d.row();accentRow.setMinimumHeight(d.dp(52));d.pad(accentRow,0,XS,0,XS);
        TextView accentLabel=d.text("主题色",ACTION,d.ink(),false);
        accentRow.addView(accentLabel,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout swatches=d.row();
        int curAccent=d.accentMode();
        for(int ai=0;ai<Design.ACCENT_NAMES.length;ai++){
            final int idx=ai;
            boolean picked=ai==curAccent;
            int swatchColor=d.isDark()?Design.ACCENT_SWATCH_DARK[ai]:Design.ACCENT_SWATCH_LIGHT[ai];
            FrameLayout ring=new FrameLayout(this);
            ring.setBackground(picked?d.borderedShape(Color.TRANSPARENT,swatchColor,2f,18f):d.shape(Color.TRANSPARENT,18f));
            d.pad(ring,3,3,3,3);
            TextView dot=d.text(picked?"✓":"",12,(d.isDark()&&ai==4)?D_PAPER:WHITE,true);
            dot.setGravity(Gravity.CENTER);
            dot.setBackground(d.shape(swatchColor,14f));
            ring.addView(dot,new FrameLayout.LayoutParams(d.dp(24),d.dp(24),Gravity.CENTER));
            ring.setContentDescription("主题色 "+Design.ACCENT_NAMES[ai]+(picked?"，当前使用":""));
            ring.setFocusable(true);
            ring.setOnClickListener(v->{
                if(d.accentMode()==idx)return;
                d.accentMode(idx);
                mainHost=null;navigationBar=null;captureAnchor=null;
                DesktopWidgets.refresh(this);
                render();
            });
            AppMotion.press(ring,d::motion);
            LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(d.dp(32),d.dp(32));
            if(ai>0)rlp.leftMargin=d.dp(XS+2);
            swatches.addView(ring,rlp);
        }
        accentRow.addView(swatches);
        d.add(typography,accentRow);
        d.divider(typography);
        d.add(typography,d.settingValue("阅读样式",Design.READING_NAMES[d.readingMode()],false,()->d.singleChoiceDialog("阅读样式",Design.READING_NAMES,d.readingMode(),i->{d.readingMode(i);render();})));
        d.divider(typography);
        d.add(typography,d.settingValue("字体",d.fonts.activeName(),d.fonts.custom(),()->chooseFont()));
        d.divider(typography);
        Switch motion=d.toggle("减少界面动效",d.reducedMotion());motion.setOnCheckedChangeListener((v,b)->{d.reducedMotion(b);QuietInsets.install(root,d.motion());});
        d.add(typography,motion);
        d.add(content,typography);

        section("Notion 同步");
        LinearLayout notionCard=d.settingCard();
        NotionCredentials nc=new NotionCredentials(this);
        String notionStatus=nc.configured()?("● 已连接"+(nc.parentTitle().isEmpty()?"":" · "+InsightPresentation.shorten(nc.parentTitle(),10))):"未连接";
        d.add(notionCard,d.settingValue("Notion 连接",notionStatus,nc.configured(),this::configureNotion));
        d.divider(notionCard);
        Switch autoNotion=d.toggle("笔记变更后自动同步",nc.autoSync());
        autoNotion.setOnCheckedChangeListener((v,on)->{
            if(!on){nc.autoSync(false);NotionAutoSync.cancel(this);return;}
            if(!nc.configured()){v.setChecked(false);toast("请先配置 Notion");return;}
            d.dialog().setTitle("允许自动同步到 Notion？").setMessage(notionScope(nc))
                .setPositiveButton("允许并同步",(a,b)->{
                    nc.autoSync(true);
                    if(!NotionAutoSync.changed(this))toast("未能注册后台任务，请稍后手动同步");
                }).setNegativeButton("取消",(a,b)->v.setChecked(false))
                .setOnCancelListener(a->v.setChecked(false)).show();
        });
        d.add(notionCard,autoNotion);
        d.divider(notionCard);
        d.add(notionCard,d.settingValue("同步与映射选项",nc.titleModeShortLabel(),false,()->openNotionOptions(true)));
        d.divider(notionCard);
        d.add(notionCard,d.settingValue("测试连接","",false,this::testNotionConnection));
        d.divider(notionCard);
        d.add(notionCard,d.settingValue("立即同步","",false,this::syncNotion));
        if(nc.lastSyncAt()>0){
            d.divider(notionCard);
            String lastMeta=nc.lastSyncOk()?(Core.date(nc.lastSyncAt()).substring(5)+" · "+nc.lastSyncCount()+"则"):"上次失败";
            d.add(notionCard,d.settingValue("同步记录",lastMeta,false,this::showNotionLog));
        }
        d.add(content,notionCard);

        section("微信读书同步");
        LinearLayout wrCard=d.settingCard();
        WeReadCredentials wrc=new WeReadCredentials(this);
        String wrStatus=wrc.configured()?("● 已连接"+(wrc.syncedTotal()>0?" · 已同步 "+wrc.syncedTotal()+" 条":"")):"未配置";
        d.add(wrCard,d.settingValue("Skill 密钥",wrStatus,wrc.configured(),this::configureWeRead));
        d.divider(wrCard);
        String wrBookName="微信读书";
        long wrTargetId=wrc.targetBookId();
        if(wrTargetId>0){for(Knowledge.Entry bk:knowledge.books())if(bk.id==wrTargetId){wrBookName=bk.name;break;}}
        d.add(wrCard,d.settingValue("同步目标笔记本",wrBookName,false,this::chooseWeReadBook));
        d.divider(wrCard);
        d.add(wrCard,d.settingValue("同步内容",wrc.syncModeLabel(),false,this::chooseWeReadMode));
        d.divider(wrCard);
        Switch wrIncludeRev=d.toggle("计入回顾页与足迹统计",wrc.includeInReview());
        wrIncludeRev.setOnCheckedChangeListener((v,on)->{wrc.includeInReview(on);DesktopWidgets.refresh(this);toast(on?"微信读书已计入回顾与足迹统计":"已从回顾与足迹统计中排除微信读书");});
        d.add(wrCard,wrIncludeRev);
        d.divider(wrCard);
        d.add(wrCard,d.settingValue("测试连接","",false,this::testWeReadConnection));
        d.divider(wrCard);
        d.add(wrCard,d.settingValue("按书勾选同步","",false,this::chooseWeReadBooksToSync));
        d.divider(wrCard);
        d.add(wrCard,d.settingValue("同步全部书籍","",false,()->runWeReadSync(null)));
        d.add(content,wrCard);

        section("数据与隐私");
        LinearLayout privacy=d.settingCard();
        d.add(privacy,d.settingValue("回收站","",false,()->{trashLimit=50;openTrash();}));
        d.divider(privacy);
        d.add(privacy,d.settingValue("导出备份","ZIP",false,()->export()));
        d.divider(privacy);
        d.add(privacy,d.settingValue("思想年鉴","MD / PDF",false,()->chooseBook()));
        d.divider(privacy);
        d.add(privacy,d.settingValue("恢复备份","ZIP",false,()->chooseRestore()));
        d.divider(privacy);
        d.add(privacy,d.settingValue("导入长篇日记","MD",false,()->chooseTimedMarkdown()));
        d.divider(privacy);
        d.add(privacy,d.settingValue("导入浮墨","ZIP",false,()->chooseFlomo()));
        d.divider(privacy);
        d.add(privacy,d.settingValue("清除 AI 缓存","",false,()->{if(busy||voice.working()){toast("请先完成 AI 任务");return;}d.dangerDialog().setTitle("清除摘要缓存？").setMessage("不会删除原始笔记、已保存的转写和洞察。下次分层分析可能需要重新调用模型。后台自动回顾可能重新生成缓存。").setPositiveButton("清除",(a,b)->{store.clearMemory();toast("已清除本地摘要缓存");}).setNegativeButton("取消",null).show();}));
        d.divider(privacy);
        d.disclosure(privacy,"隐私与本地数据说明",group->d.add(group,d.body("文字、原始录音与 AI 建议分开保存。除非主动确认或开启自动转写、自动回顾、自动标签，否则不会将笔记或录音上传至 DeepSeek。卸载会清除本地数据，请定期导出。")));
        d.add(content,privacy);

        section("关于片羽");
        empty("吉光片羽","人的生命有限，而文字让片刻得以保存。\n\n片羽 · "+BuildConfig.VERSION_NAME);
        LinearLayout aboutCard=d.settingCard();
        d.add(aboutCard,d.settingValue("重新体验引导","",false,()->startActivityForResult(new Intent(this,OnboardingActivity.class).putExtra("replay",true),48)));
        d.add(content,aboutCard);
    }
    private String pendingFontSlot="custom";
    private void launchFontPicker(String slot){
        pendingFontSlot=slot;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i,46);
    }
    private void chooseFont(){
        if(fontLoading)return;
        AppSheet.custom(this,d,"阅读字体","官方下载后直接导入 TTF / OTF 或官方 ZIP 包，可多套共存随时切换",(body,dismissThen)->{
            String active=d.fonts.activeId();
            boolean isSys=active.isEmpty()||!d.fonts.installed(active);
            LinearLayout list=d.col();
            list.setBackground(d.shape(d.softSurface(),14f));
            d.pad(list,MD,XS,MD,XS);
            // System default row
            LinearLayout sysRow=d.row();sysRow.setMinimumHeight(d.dp(52));d.pad(sysRow,XS,SM,XS,SM);
            sysRow.setBackground(d.ripple(Color.TRANSPARENT,SMALL_RADIUS));
            LinearLayout sysWords=d.col();
            d.add(sysWords,d.text("系统默认",ACTION,d.ink(),true));
            d.gap(sysWords,2);
            d.add(sysWords,d.label("跟随设备系统字体"));
            sysRow.addView(sysWords,new LinearLayout.LayoutParams(0,-2,1));
            TextView sysState=d.text(isSys?"使用中":"切换",12,isSys?d.softAccentInk():d.second(),isSys);
            sysState.setBackground(d.shape(isSys?d.tint():d.softNeutral(),10f));
            d.pad(sysState,10,5,10,5);
            sysRow.addView(sysState);
            sysRow.setOnClickListener(v->dismissThen.accept(()->{d.fonts.select("");render();}));
            AppMotion.press(sysRow,d::motion);
            d.add(list,sysRow);

            for(ReadingTypeface.Preset p:ReadingTypeface.CATALOG){
                d.divider(list);
                boolean has=d.fonts.installed(p.id);
                boolean using=has&&p.id.equals(active);
                LinearLayout row=d.col();d.pad(row,XS,SM,XS,SM);
                LinearLayout top=d.row();
                LinearLayout words=d.col();
                d.add(words,d.text(p.name,ACTION,d.ink(),true));
                d.gap(words,2);
                d.add(words,d.label(p.tagline));
                top.addView(words,new LinearLayout.LayoutParams(0,-2,1));
                if(using){
                    TextView pill=d.text("使用中",11,d.softAccentInk(),true);
                    pill.setBackground(d.shape(d.tint(),10f));
                    d.pad(pill,10,4,10,4);
                    top.addView(pill);
                }else if(has){
                    TextView use=d.text("启用",12,d.softAccentInk(),true);
                    use.setBackground(d.ripple(d.tint(),10f));
                    d.pad(use,12,5,12,5);
                    use.setOnClickListener(v->dismissThen.accept(()->{d.fonts.select(p.id);toast("已切换为 "+p.name);render();}));
                    AppMotion.press(use,d::motion);
                    top.addView(use);
                }
                d.add(row,top);
                d.gap(row,SM);
                LinearLayout acts=d.row();
                TextView dl=d.text("官方下载 ↗",12,d.accent(),true);
                dl.setBackground(d.ripple(d.tint(),8f));
                d.pad(dl,10,5,10,5);
                dl.setOnClickListener(v->{
                    try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(p.url)));}
                    catch(Exception ex){toast("无法打开浏览器");}
                });
                AppMotion.press(dl,d::motion);
                acts.addView(dl);
                d.hgap(acts,SM);
                TextView imp=d.text(has?"重新导入":"导入安装",12,d.second(),true);
                imp.setBackground(d.ripple(d.softNeutral(),8f));
                d.pad(imp,10,5,10,5);
                imp.setOnClickListener(v->dismissThen.accept(()->launchFontPicker(p.id)));
                AppMotion.press(imp,d::motion);
                acts.addView(imp);
                if(has){
                    d.hgap(acts,SM);
                    TextView del=d.text("移除",12,d.errorColor(),false);
                    del.setBackground(d.ripple(d.errorTint(),8f));
                    d.pad(del,10,5,10,5);
                    del.setOnClickListener(v->dismissThen.accept(()->{d.fonts.remove(p.id);toast("已移除 "+p.name);render();}));
                    AppMotion.press(del,d::motion);
                    acts.addView(del);
                }
                d.add(row,acts);
                d.add(list,row);
            }
            d.add(body,list);
            d.gap(body,MD);
            d.add(body,d.captureAction("导入其他本地字体（TTF / OTF / ZIP）",false,()->dismissThen.accept(()->launchFontPicker("custom"))));
        });
    }
    private void fileFeedback(){if(destroyed||busy||busyRow==null)return;boolean active=fontLoading||fileJobs>0;busyLabel.setText(fontLoading?"正在导入字体…":"正在导出文件…");busyLabel.setVisibility(active?View.VISIBLE:View.GONE);busyRow.setVisibility(active?View.VISIBLE:View.GONE);}
    private void importFont(android.net.Uri uri){if(fontLoading)return;final String slot=pendingFontSlot;fontLoading=true;fileFeedback();worker.execute(()->{String error=null;try(InputStream in=getContentResolver().openInputStream(uri)){d.fonts.install(slot,in);}catch(Exception e){error=e.getMessage()==null?"无法读取字体":e.getMessage();}String result=error;handler.post(()->{fontLoading=false;fileFeedback();if(destroyed)return;d.fonts.reload();toast(result==null?"已安装并切换为 "+d.fonts.activeName():"导入失败："+result);if(!detail&&tab==3&&!recording)render();});});}
    private void safeStartForResult(Intent i,int req){try{startActivityForResult(i,req);}catch(android.content.ActivityNotFoundException e){toast("未找到系统文件管理器");}}
    private void export(){
        d.dialog().setTitle("导出本地备份？").setMessage("ZIP 未加密，包含笔记、历史版本、回收站、草稿、图片与录音。请保存到可信位置并保留上一份备份。")
            .setPositiveButton("选择位置",(a,b)->chooseExportFile()).setNegativeButton("取消",null).show();
    }
    private void chooseExportFile(){if(recording||restoring||fileJobs>0){toast("请先完成当前任务");return;}Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/zip");i.putExtra(Intent.EXTRA_TITLE,"片羽-"+LocalDate.now()+".zip");safeStartForResult(i,42);}
    private long pendingImportBookId=1;
    private String pendingImportBookName="随记";
    private void chooseImportBook(String title,String subtitle,Runnable onPicked){
        AppSheet.custom(this,d,title,subtitle,(body,dismissThen)->{
            LinearLayout list=d.settingCard();
            List<Knowledge.Entry> books=knowledge.books();
            for(int i=0;i<books.size();i++){
                if(i>0)d.divider(list);
                Knowledge.Entry bk=books.get(i);
                d.add(list,d.settingValue(bk.name,bk.count+" 则",false,()->dismissThen.accept(()->{
                    pendingImportBookId=bk.id;
                    pendingImportBookName=bk.name;
                    onPicked.run();
                })));
            }
            d.add(body,list);
            d.gap(body,MD);
            d.add(body,d.captureAction("+ 新建笔记本并导入",true,()->dismissThen.accept(()->{
                nameDialog("新建笔记本","",name->{
                    long newId=knowledge.addBook(name);
                    pendingImportBookId=newId;
                    pendingImportBookName=name.trim();
                    onPicked.run();
                });
            })));
        });
    }
    private void chooseTimedMarkdown(){
        if(busy||voice.working()||tagJobs.working()||recording||restoring){toast("请先完成当前任务");return;}
        chooseImportBook("导入长篇日记（MD）","自动提取日期时间与正文，忽略标题与编后记；先选目标笔记本",()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/markdown","text/plain","*/*"});
            safeStartForResult(i,49);
        });
    }
    private void importTimedMarkdown(android.net.Uri uri){
        if(restoring||busy||voice.working()||tagJobs.working()||recording){toast("请先完成当前任务");return;}
        final long bookId=pendingImportBookId;
        final String bookName=pendingImportBookName;
        restoring=true;
        AlertDialog progress=d.dialog().setTitle("导入长篇日记").setView(d.processingLabel("正在提取日期并导入至「"+bookName+"」…")).setCancelable(false).show();
        restoreProgress=progress;
        worker.execute(()->{
            String message;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                message=TimedMarkdownImport.read(store,in,bookId,bookName);
            }catch(Exception e){message="导入失败："+e.getMessage();}
            String result=message;
            handler.post(()->{
                restoring=false;
                if(destroyed)return;
                progress.dismiss();restoreProgress=null;
                DesktopWidgets.refresh(this);
                toast(result);render();tagJobs.kick();
            });
        });
    }
    private void chooseFlomo(){
        if(busy||voice.working()||tagJobs.working()||recording||restoring){toast("请先完成当前任务");return;}
        chooseImportBook("导入浮墨（ZIP）","保留正文、录音与原始时间；先选目标笔记本",()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/zip");
            safeStartForResult(i,47);
        });
    }
    private void importFlomo(android.net.Uri uri){
        if(restoring||busy||voice.working()||tagJobs.working()||recording){toast("请先完成正在进行的任务，再导入或恢复档案");return;}
        final long bookId=pendingImportBookId;
        final String bookName=pendingImportBookName;
        restoring=true;
        AlertDialog progress=d.dialog().setTitle("导入浮墨").setView(d.processingLabel("正在导入至「"+bookName+"」…")).setCancelable(false).show();
        restoreProgress=progress;
        worker.execute(()->{
            String message;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException("无法读取档案");
                message=FlomoImport.read(store,getFilesDir(),getCacheDir(),in,bookId,bookName);
            }catch(Exception e){message="导入失败："+e.getMessage();}
            String result=message;
            handler.post(()->{
                restoring=false;
                if(destroyed)return;
                progress.dismiss();restoreProgress=null;
                DesktopWidgets.refresh(this);
                toast(result);render();tagJobs.kick();
            });
        });
    }
    private void chooseRestore(){if(busy||voice.working()||tagJobs.working()||recording||restoring){toast("请先完成当前任务");return;}d.dialog().setTitle("恢复本地档案").setMessage("仅恢复到没有笔记、行动、洞察和草稿的空白资料库，保留原始 ID，不覆盖任何现有数据。请选择片羽导出的 ZIP；API Key 不包含在档案中。").setPositiveButton("选择档案",(a,b)->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/zip");safeStartForResult(i,43);}).setNegativeButton("取消",null).show();}
    private void restore(android.net.Uri uri){
        if(restoring||busy||voice.working()||tagJobs.working()||recording||WeReadSync.isRunning()
                ||NotionSync.isRunning()||fileJobs>0){toast("请先完成当前任务");return;}
        restoring=true;
        AlertDialog progress=d.dialog().setTitle("恢复本地档案").setView(d.processingLabel("正在验证并恢复档案…")).setCancelable(false).show();
        restoreProgress=progress;
        worker.execute(()->{
            List<String> warnings=new ArrayList<>();
            String message;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException("无法读取档案");
                int count=Restore.read(store,getFilesDir(),getCacheDir(),drafts,getSharedPreferences("pinned_notes",0),
                        getSharedPreferences("weread_sync",MODE_PRIVATE),in,warnings);
                message="已恢复 "+count+" 则笔记";
            }catch(Exception e){warnings.clear();message="恢复提示："+e.getMessage();}
            String result=message;
            handler.post(()->{
                restoring=false;
                if(destroyed)return;
                progress.dismiss();restoreProgress=null;
                DesktopWidgets.refresh(this);render();tagJobs.kick();
                if(warnings.isEmpty())toast(result);
                else d.dialog().setTitle(result).setMessage(String.join("\n",warnings)).setPositiveButton("知道了",null).show();
            });
        });
    }
    private void writeArchive(android.net.Uri uri){
        if(recording||restoring||fileJobs>0){toast("请先完成当前任务");return;}
        fileJobs++;fileFeedback();
        worker.execute(()->{
            File staged=null;
            String message;
            try{
                // Finish and close the ZIP before touching the user's document.
                staged=File.createTempFile("pianyu-backup-",".zip",getCacheDir());
                try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(
                        new BufferedOutputStream(new FileOutputStream(staged)))){
                    Archive.write(store,getFilesDir(),drafts.getAll(),pinnedNoteIds(),WeReadSync.allImportedNoteIds(this),zip);
                }
                try(InputStream in=new FileInputStream(staged);OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException("无法写入目标文件");
                    byte[] buffer=new byte[32768];int n;
                    while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
                }
                message="档案已导出";
            }catch(Exception e){message="导出失败，请保留原数据："+e.getMessage();}
            finally{if(staged!=null)staged.delete();}
            String result=message;
            handler.post(()->{fileJobs--;fileFeedback();if(!destroyed)toast(result);});
        });
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==PICK_EDITOR_IMAGE){handleEditorImageResult(result,data);return;}if(req==48){if(result==RESULT_OK&&data!=null){String action=data.getStringExtra("action");if("ai".equals(action)){tab=3;resetScroll();render();}else if("flomo".equals(action))chooseFlomo();else if("restore".equals(action))chooseRestore();}return;}if(result!=RESULT_OK||data==null||data.getData()==null)return;android.net.Uri uri=data.getData();if(req==46){importFont(uri);return;}if(req==47){importFlomo(uri);return;}if(req==49){importTimedMarkdown(uri);return;}if(req==43){restore(uri);return;}if(req==44||req==45){writeBook(uri,req==45,exportYear);return;}if(req==42)writeArchive(uri);}
    private int exportYear; private long exportBookId=0;
    private void showIncomingShareSheet(String incoming){
        final long[] targetBook={getSharedPreferences("composer",0).getLong("draftBook",1)};
        String initBook="随记";
        for(Knowledge.Entry bk:knowledge.books())if(bk.id==targetBook[0]){initBook=bk.name;break;}
        final String[] targetName={initBook};
        AppSheet.custom(this,d,"收录分享内容","可直接保存至指定笔记本，或附一句想法",(body,dismissThen)->{
            LinearLayout bookRow=d.row();
            TextView bookPill=d.headerPillAction("笔记本 · "+targetName[0]+" ▾",()->{});
            bookPill.setOnClickListener(v->{
                List<Knowledge.Entry> a=knowledge.books();String[] names=new String[a.size()];
                for(int i=0;i<a.size();i++)names[i]=a.get(i).name;
                d.menu(names,i->{targetBook[0]=a.get(i).id;targetName[0]=a.get(i).name;bookPill.setText("笔记本 · "+targetName[0]+" ▾");});
            });
            bookRow.addView(bookPill);d.add(body,bookRow);d.gap(body,SM);
            LinearLayout quoteBox=d.card();quoteBox.setBackground(d.shape(d.softSurface(),12f));
            TextView prev=d.text(InsightPresentation.shorten(incoming,180),ACTION,d.second(),false);
            prev.setMaxLines(4);prev.setEllipsize(TextUtils.TruncateAt.END);
            d.add(quoteBox,prev);d.add(body,quoteBox);d.gap(body,SM);
            EditText comment=d.input();comment.setSingleLine(true);comment.setHint("顺手记一句想法（可选）");
            d.add(body,comment);d.gap(body,MD);
            LinearLayout btns=d.row();
            d.weighted(btns,d.captureAction("进入编辑",false,()->dismissThen.accept(()->{
                String note=comment.getText().toString().trim();
                String merged=note.isEmpty()?incoming:note+"\n"+incoming;
                String old=drafts.getString("draft_0","");
                DraftState shared=DraftState.read(drafts,"draft_0",null,knowledge,targetBook[0]);
                shared.book=targetBook[0];shared.cursor=Integer.MAX_VALUE;
                drafts.edit().putString("draft_0",old.isEmpty()?merged:old+"\n"+merged)
                        .putString(DraftState.PREFIX+"draft_0",shared.encode()).apply();
                getSharedPreferences("composer",0).edit().putLong("draftBook",targetBook[0]).apply();
                edit(null);
            })));
            d.hgap(btns,SM);
            d.weighted(btns,d.captureAction("直接保存",true,()->dismissThen.accept(()->{
                String note=comment.getText().toString().trim();
                String merged=note.isEmpty()?incoming:note+"\n"+incoming;
                Store.Note n=new Store.Note();n.original=merged;n.body=merged;
                store.saveNewInBook(n,targetBook[0]);
                DesktopWidgets.refresh(this);tagJobs.kick();
                toast("已收录至「"+targetName[0]+"」");
                render();
            })));
            d.add(body,btns);
        });
    }
    private void handleCapture(Intent intent){if(intent==null||restoring||recording||draftEditor!=null)return;String action=intent.getAction();boolean write="com.pianyu.notes.WRITE".equals(action),voice="com.pianyu.notes.VOICE".equals(action),share=Intent.ACTION_SEND.equals(action)&&"text/plain".equals(intent.getType());if(!write&&!voice&&!share)return;if(searchMode)leaveSearch(false);tab=0;starred=false;trash=false;bookFilter=tagFilter=0;query="";limit=50;resetScroll();render();if(voice){d.dialog().setTitle("开始语音记录？").setPositiveButton("录音",(dialog,which)->startRecording()).setNegativeButton("取消",null).show();}else if(share){CharSequence shared=intent.getCharSequenceExtra(Intent.EXTRA_TEXT);String incoming=shared==null?null:shared.toString();if(incoming==null||incoming.isEmpty())return;showIncomingShareSheet(incoming);}else edit(null);}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(recording||restoring||draftEditor!=null){toast("请先完成当前记录，再使用快捷入口");return;}if(i.getBooleanExtra("actions",false)||i.getBooleanExtra("revisit",false)){if(searchMode)leaveSearch(false);tab=1;resetScroll();render();long id=i.getLongExtra("revisit_note_id",0);if(id>0&&store.get(id)!=null&&!store.isTrashed(id))showNote(id);}else if(i.getBooleanExtra("review",false)){if(searchMode)leaveSearch(false);tab=2;period=i.getIntExtra("review_period",1)==0?0:1;resetScroll();render();openReviewNotification(i);}else handleCapture(i);}
    private List<Thought.Entry> entries(List<Store.Note> notes){List<Thought.Entry> out=new ArrayList<>();for(Store.Note n:notes)if(StabilityRules.meaningful(n.body))out.add(new Thought.Entry(n.id,n.created,n.body));return out;}
    private String polishPrompt(){String glossary=getSharedPreferences("personal",0).getString("glossary","");return DeepSeek.polishPrompt(glossary);}
    private void revisitSettings(){boolean active=getSharedPreferences("personal",0).getBoolean("revisit_notice",false);d.dialog().setTitle("主动回顾通知").setMessage((active?"当前已开启。":"当前已关闭。")+"每天最多提醒一次，检查一周、一个月或一年前的同日手记。仅在本机查找，不上传文字；通知不显示正文。系统可能延迟推送。").setPositiveButton(active?"关闭":"开启",(a,b)->{if(!active&&!ReminderJob.schedule(this)){toast("开启失败：系统未能注册通知任务，请重试");return;}getSharedPreferences("personal",0).edit().putBoolean("revisit_notice",!active).apply();if(!active&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},13);toast(active?"已关闭":"已开启");render();}).setNegativeButton("取消",null).show();}
    private void editGlossary(){EditText input=d.input();input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);input.setMinLines(4);input.setMaxLines(8);input.setGravity(Gravity.TOP|Gravity.START);input.setHint("每行填写一个易错词、专有名词或表达偏好");input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4000)});input.setText(getSharedPreferences("personal",0).getString("glossary",""));d.dialog().setTitle("个人词库").setMessage("可逐行填写常见误识别词和偏好的表达方式。仅在润色时随正文发送给 DeepSeek；不会修改原始转写。最多 4000 字。").setView(input).setPositiveButton("保存",(a,b)->{getSharedPreferences("personal",0).edit().putString("glossary",input.getText().toString().trim()).apply();render();}).setNegativeButton("取消",null).show();}
    private void openReviewNotification(Intent intent){long id=intent.getLongExtra("review_id",0);if(id<0)return;Store.Insight x=id>0?store.insightById(id):store.latestAutomatic(period);if(x!=null)openInsightPage(()->showInsight(x),this::render);}
    private void openNotionOptions(boolean transition){
        if(recording||restoring)return;
        int prevScroll=(!transition&&notionOptionsScreen&&pageScroll!=null)?pageScroll.getScrollY():0;
        detail=true;opened=0;notionOptionsScreen=true;
        buildDetailShell(transition);
        head("Notion 同步选项","",null,"");
        NotionCredentials nc=new NotionCredentials(this);
        int cMode=nc.contentMode();

        // Live mapping preview card
        LinearLayout previewCard=d.card();
        d.add(previewCard,d.text("映射效果预览",12,d.accent(),true));
        d.gap(previewCard,SM);
        long now=System.currentTimeMillis();
        Store.Note sampleHeading=new Store.Note();
        sampleHeading.created=now;
        sampleHeading.body="# 周末阅读摘录\n今天读完第三章，对地方财政结构有了新理解。";
        NotionSync.TitleBody tb1=NotionSync.resolveTitleAndBody(sampleHeading,nc.titleMode(),nc.dedupTitleFromBody());
        String prop1=NotionSync.plainTextForProperty(tb1.body);
        d.add(previewCard,d.label("带 # 标题的笔记"));
        d.add(previewCard,d.text("名称："+tb1.title,ACTION,d.ink(),true));
        if(cMode!=NotionCredentials.CONTENT_BODY_ONLY){
            d.add(previewCard,d.text("内容（属性）："+(prop1.isEmpty()?"（空）":prop1.replace("\n"," / ")),13,d.second(),false));
        }
        if(cMode!=NotionCredentials.CONTENT_PROP_ONLY){
            d.add(previewCard,d.text("页面正文："+(tb1.body.isEmpty()?"（空）":tb1.body.replace("\n"," / ")),13,d.second(),false));
        }else{
            d.add(previewCard,d.text("页面正文：仅在含图片或录音时写入媒体块",12,d.muted(),false));
        }
        d.gap(previewCard,SM);
        d.divider(previewCard);
        d.gap(previewCard,SM);
        Store.Note samplePlain=new Store.Note();
        samplePlain.created=now;
        samplePlain.body="刚才散步想到一个产品点子，回去立刻整理。";
        NotionSync.TitleBody tb2=NotionSync.resolveTitleAndBody(samplePlain,nc.titleMode(),nc.dedupTitleFromBody());
        String prop2=NotionSync.plainTextForProperty(tb2.body);
        d.add(previewCard,d.label("普通无标题随记"));
        d.add(previewCard,d.text("名称："+tb2.title,ACTION,d.ink(),true));
        if(cMode!=NotionCredentials.CONTENT_BODY_ONLY){
            d.add(previewCard,d.text("内容（属性）："+(prop2.isEmpty()?"（空）":prop2.replace("\n"," / ")),13,d.second(),false));
        }
        if(cMode!=NotionCredentials.CONTENT_PROP_ONLY){
            d.add(previewCard,d.text("页面正文："+(tb2.body.isEmpty()?"（空）":tb2.body.replace("\n"," / ")),13,d.second(),false));
        }else{
            d.add(previewCard,d.text("页面正文：仅在含图片或录音时写入媒体块",12,d.muted(),false));
        }
        if(nc.includeOriginToggle()){
            d.gap(previewCard,XS);
            d.add(previewCard,d.text("+ 底部折叠块：原始转写 / 润色前原文",12,d.muted(),false));
        }
        d.add(content,previewCard);

        d.gap(content,XL);d.add(content,d.settingHeading("内容与映射"));d.gap(content,MD);
        LinearLayout mapCard=d.settingCard();
        d.add(mapCard,d.settingValue("名称生成方式",nc.titleModeShortLabel(),true,()->d.singleChoiceDialog("Notion 页面名称",NotionCredentials.TITLE_MODE_NAMES,nc.titleMode(),i->{
            nc.titleMode(i);
            openNotionOptions(false);
        })));
        d.divider(mapCard);
        d.add(mapCard,d.settingValue("文字写入位置",nc.contentModeShortLabel(),true,()->d.singleChoiceDialog("文字写入位置",NotionCredentials.CONTENT_MODE_NAMES,nc.contentMode(),i->{
            nc.contentMode(i);
            openNotionOptions(false);
        })));
        d.divider(mapCard);
        Switch dedupSw=d.toggle("标题与正文去重（首行作名称时正文不重复）",nc.dedupTitleFromBody());
        dedupSw.setOnCheckedChangeListener((v,on)->{nc.dedupTitleFromBody(on);openNotionOptions(false);});
        d.add(mapCard,dedupSw);
        d.divider(mapCard);
        Switch originSw=d.toggle("正文末尾折叠附带原始转写 / 润色前原文",nc.includeOriginToggle());
        originSw.setOnCheckedChangeListener((v,on)->{nc.includeOriginToggle(on);openNotionOptions(false);});
        d.add(mapCard,originSw);
        d.add(content,mapCard);

        d.gap(content,XL);d.add(content,d.settingHeading("同步范围与删除策略"));d.gap(content,MD);
        LinearLayout scopeCard=d.settingCard();
        List<Knowledge.Entry> allBooks=knowledge.books();
        
        int syncedCount=0;
        for(Knowledge.Entry bk:allBooks)if(nc.isBookSynced(bk.id))syncedCount++;
        String bookScopeLabel=allBooks.isEmpty()?"暂无笔记本":(syncedCount==allBooks.size()?("全部 "+allBooks.size()+" 本"):("已选 "+syncedCount+" / "+allBooks.size()+" 本"));
        d.add(scopeCard,d.settingValue("参与同步的笔记本",bookScopeLabel,false,()->chooseNotionBooks(nc)));
        d.divider(scopeCard);
        Switch trashSw=d.toggle("同步时归档已移入回收站的对应页面",nc.archiveOnTrash());
        trashSw.setOnCheckedChangeListener((v,on)->{nc.archiveOnTrash(on);toast(on?"下次同步时将归档可确认由片羽管理的页面":"Notion 将保留历史归档，不再随本地删除");});
        d.add(scopeCard,trashSw);
        d.add(content,scopeCard);

        d.gap(content,XL);d.add(content,d.settingHeading("附件与网络"));d.gap(content,MD);
        LinearLayout netCard=d.settingCard();
        d.add(netCard,d.settingValue("原始录音同步",nc.audioSyncShortLabel(),false,()->d.singleChoiceDialog("原始录音同步策略",NotionCredentials.AUDIO_MODE_NAMES,nc.audioSyncMode(),i->{
            nc.audioSyncMode(i);
            openNotionOptions(false);
        })));
        d.divider(netCard);
        Switch wifiSw=d.toggle("仅在 Wi-Fi 下自动同步",nc.autoSyncWifiOnly());
        wifiSw.setOnCheckedChangeListener((v,on)->{
            nc.autoSyncWifiOnly(on);
            if(nc.configured()&&nc.autoSync())NotionAutoSync.changed(this);
            toast(on?"已切换为仅 Wi-Fi 自动同步":"已允许移动网络与 Wi-Fi 自动同步");
        });
        d.add(netCard,wifiSw);
        d.add(content,netCard);

        d.gap(content,XL);d.add(content,d.settingHeading("维护操作"));d.gap(content,MD);
        LinearLayout maintCard=d.settingCard();
        d.add(maintCard,d.settingValue("按当前规则重新同步全部笔记","",false,()->{
            if(!nc.configured()){toast("请先配置 Notion 密钥和父页面");return;}
            if(notionSyncRunning||NotionSync.isRunning()){toast("Notion 同步正在后台进行，请稍候");return;}
            d.dialog().setTitle("按当前规则重新同步？")
                .setMessage("将为已有数据库自动补充「内容」文本列，并原地刷新全部已选笔记的名称、内容属性与页面正文，保留无法确认归属的旧段落。")
                .setPositiveButton("开始刷新",(a,b)->{
                    if(notionSyncRunning||NotionSync.isRunning()){toast("Notion 同步正在后台进行，请稍候");return;}
                    nc.resetAllSignatures();
                    startNotionSync();
                })
                .setNegativeButton("取消",null).show();
        }));
        d.add(content,maintCard);
        if(prevScroll>0)restoreScroll(pageScroll,prevScroll,0,0);
    }
    private void chooseNotionBooks(NotionCredentials nc){
        List<Knowledge.Entry> books=knowledge.books();
        if(books.isEmpty()){toast("暂无笔记本");return;}
        
        String[] names=new String[books.size()];
        boolean[] checked=new boolean[books.size()];
        for(int i=0;i<books.size();i++){
            names[i]=books.get(i).name;
            checked[i]=nc.isBookSynced(books.get(i).id);
        }
        d.dialog().setTitle("选择参与同步的笔记本")
            .setMultiChoiceItems(names,checked,(dialog,which,isChecked)->checked[which]=isChecked)
            .setPositiveButton("保存",(dialog,which)->{
                Set<Long> included=new LinkedHashSet<>();
                int selected=0;
                for(int i=0;i<books.size();i++){
                    if(checked[i]){selected++;included.add(books.get(i).id);}
                }
                nc.selectBooks(included);
                toast(selected==0?"已暂停所有笔记本同步":"已保存，将同步 "+selected+" 个笔记本");
                openNotionOptions(false);
            })
            .setNegativeButton("取消",null).show();
    }
    private void configureNotion(){
        NotionCredentials nc=new NotionCredentials(this);
        LinearLayout form=d.col();d.pad(form,DIALOG_PAD,SM,DIALOG_PAD,SM);
        d.add(form,d.label("集成密钥（Internal Integration Secret）"));d.gap(form,XS);
        EditText token=d.input();token.setSingleLine(true);token.setHint(nc.configured()?"已安全加密保存；留空保持不变":"ntn_ 或 secret_ 开头");token.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);d.add(form,token);
        d.gap(form,MD);
        d.add(form,d.label("父页面链接或 ID（支持直接粘贴 Notion 页面链接）"));d.gap(form,XS);
        EditText parent=d.input();parent.setHint("粘贴 Notion 页面链接或 32 位 ID");parent.setSingleLine(true);parent.setText(nc.parent());d.add(form,parent);
        d.gap(form,SM);
        d.add(form,d.label("提示：请在 Notion 父页面右上角「··· → Connections」添加此集成，否则无法写入。"));
        d.dialog().setTitle("连接 Notion").setView(form).setPositiveButton("保存",(dialog,which)->{
            String page=NotionSync.id(parent.getText().toString());if(page.isEmpty()){toast("未能识别有效的 Notion 页面链接或 ID");return;}
            String rawToken=token.getText().toString().trim();
            if(rawToken.isEmpty()&&!nc.configured()){toast("请填写 Notion 集成密钥");return;}
            try{
                if(!rawToken.isEmpty())nc.token(rawToken);
                if(!page.equals(nc.parent()))nc.parentTitle("");
                nc.parent(page);
                toast("配置已保存，请检查同步范围和自动同步选项");
                if(!detail&&tab==3)render();
            }catch(Exception ex){toast("Notion 密钥加密保存失败");}
        }).setNeutralButton("清除连接",(dialog,which)->{
            try{nc.clearConnection();NotionAutoSync.cancel(this);toast("已清除 Notion 连接");if(!detail&&tab==3)render();}
            catch(Exception ex){toast("清除失败");}
        }).setNegativeButton("取消",null).show();
    }
    private void testNotionConnection(){
        NotionCredentials nc=new NotionCredentials(this);
        if(!nc.configured()){toast("请先配置 Notion 密钥和父页面");return;}
        LinearLayout testRow=d.processingLabel("正在验证密钥与父页面权限…");d.pad(testRow,DIALOG_PAD,SM,DIALOG_PAD,SM);AlertDialog progress=d.dialog().setTitle("测试 Notion 连接").setView(testRow).setCancelable(false).show();
        networkWorker.execute(()->{
            try{
                String title=new NotionSync(this,store,knowledge).testConnection();
                handler.post(()->{if(destroyed)return;progress.dismiss();toast("连接成功 · 目标页面："+title);if(!detail&&tab==3)render();});
            }catch(Exception ex){
                handler.post(()->{if(destroyed)return;progress.dismiss();toast("连接失败："+ex.getMessage());});
            }
        });
    }
    private void showNotionLog(){
        NotionCredentials nc=new NotionCredentials(this);
        String time=nc.lastSyncAt()>0?Core.date(nc.lastSyncAt()):"暂无记录";
        String log=nc.lastSyncLog();
        if(log.isEmpty())log=nc.lastSyncOk()?("更新 "+nc.lastSyncCount()+" 则笔记"):nc.lastSyncError();
        d.dialog().setTitle("最近同步详情")
            .setMessage("时间："+time+"\n\n"+log)
            .setPositiveButton("立即重试",(a,b)->syncNotion())
            .setNegativeButton("关闭",null).show();
    }
    private volatile boolean notionSyncRunning=false;
    private volatile boolean cancelNotionSync=false;
    private String notionScope(NotionCredentials nc){
        List<String> books=new ArrayList<>();
        for(Knowledge.Entry entry:knowledge.books())if(nc.isBookSynced(entry.id))books.add(entry.name);
        String to=nc.parentTitle().isEmpty()?nc.parent():nc.parentTitle();
        return "目标页面："+to+"\n笔记本："+(books.isEmpty()?"未选择":String.join("、",books))
                +(nc.prefs().contains("selected_books")?"":"（包括以后新增的笔记本）")
                +"\n发送正文、标签、时间、收藏与图片。"+nc.audioSyncLabel()+"。"
                +(nc.includeOriginToggle()?"包含原文和转写。":"")
                +(nc.archiveOnTrash()?"回收站内的对应页面将尝试归档。":"")
                +"\n片羽会更新映射属性，旧版未标记的内容块保留，首次更新可能出现重复段落。";
    }
    private void syncNotion(){
        NotionCredentials nc=new NotionCredentials(this);if(!nc.configured()){toast("请先配置 Notion 密钥和父页面");return;}
        if(notionSyncRunning||NotionSync.isRunning()){toast("Notion 同步正在后台进行，请稍候");return;}
        d.dialog().setTitle("同步到 Notion？").setMessage(notionScope(nc))
            .setPositiveButton("开始同步",(dialog,which)->startNotionSync())
            .setNegativeButton("取消",null).show();
    }
    private void startNotionSync(){
        NotionCredentials nc=new NotionCredentials(this);if(!nc.configured()){toast("请先配置 Notion 密钥和父页面");return;}
        if(notionSyncRunning||NotionSync.isRunning()){toast("Notion 同步正在后台进行，请稍候");return;}
        notionSyncRunning=true;cancelNotionSync=false;
                LinearLayout progressRow=d.processingLabel("准备同步到 Notion…");d.pad(progressRow,DIALOG_PAD,SM,DIALOG_PAD,SM);
                
                AlertDialog progress=d.dialog().setTitle("正在同步到 Notion").setView(progressRow).setCancelable(true)
                    .setPositiveButton("转入后台",(a,b)->toast("Notion 同步已转入后台继续运行"))
                    .setNegativeButton("取消同步",(a,b)->{cancelNotionSync=true;toast("正在停止后续笔记同步…");})
                    .show();
                networkWorker.execute(()->{
                    try{
                        NotionSync.SyncReport report=new NotionSync(this,store,knowledge).syncDetailed(
                            message->handler.post(()->{if(!destroyed&&progress.isShowing())d.updateProcessing(progressRow,message);}),
                            ()->cancelNotionSync);
                        handler.post(()->{
                            notionSyncRunning=false;if(destroyed)return;
                            if(progress.isShowing())progress.dismiss();
                            toast(report.summary());
                            if(!detail&&tab==3)render();
                        });
                    }catch(Exception ex){
                        handler.post(()->{
                            notionSyncRunning=false;if(destroyed)return;
                            if(progress.isShowing())progress.dismiss();
                            toast("Notion 同步失败："+ex.getMessage());
                            if(!detail&&tab==3)render();
                        });
                    }
                });
    }
    private void thoughtSearch(){thoughtSearch("");}
    private void thoughtSearch(String initialSeed){
        AppSheet.custom(this,d,"命题追问","输入一个问题或关键词",(body,dismissThen)->{
            EditText input=d.input();input.setSingleLine(true);input.setHint("例如：自由与稳定的拉扯");
            if(initialSeed!=null&&!Core.blank(initialSeed)){input.setText(initialSeed);input.setSelection(initialSeed.length());}
            d.add(body,input);
            d.gap(body,MD);
            d.add(body,d.label("或点一个常见话头"));
            d.gap(body,SM);
            WrappingRow prompts=d.flow(SM,SM);
            String[] seeds={"孤独与独处","自由与秩序","最近的犹豫","写作与表达"};
            for(String seed:seeds){
                TextView chip=d.text(seed,12,d.slateInk(),true);
                chip.setBackground(d.ripple(d.slateTint(),12f));
                d.pad(chip,10,6,10,6);chip.setFocusable(true);
                chip.setOnClickListener(v->{input.setText(seed);input.setSelection(seed.length());});
                AppMotion.press(chip,d::motion);
                prompts.addView(chip);
            }
            d.add(body,prompts);
            d.gap(body,LG);
            TextView go=d.captureAction("查找相关笔记",true,()->{
                String q=input.getText().toString().trim();
                if(q.isEmpty()){toast("先输入一个想聊的词或命题");return;}
                dismissThen.accept(()->searchThought(q));
            });
            d.add(body,go);
        });
    }
    private void searchThought(String q){
        if(restoring)return;
        detail=true;opened=0;buildDetailShell();
        head("命题追问",q,()->render(),"返回");
        final LinearLayout target=content;
        View loading=d.processingLabel("正在离线检索最近 2000 则笔记…");
        d.add(target,loading);
        searchWorker.execute(()->{
            List<Store.Note> raw=store.notes(0,"",false,false,2000);
            Map<Long,Knowledge.CardInfo> page=knowledge.loadPage(raw);
            List<Thought.Entry> pool=entries(raw);
            Map<Long,List<String>> tagMap=new HashMap<>();
            for(Thought.Entry e:pool){
                Knowledge.CardInfo info=page.get(e.id);
                if(info==null)continue;
                List<Knowledge.Entry> ts=info.tags;
                if(!ts.isEmpty()){
                    List<String> names=new ArrayList<>(ts.size());
                    for(Knowledge.Entry ke:ts)names.add(ke.name);
                    tagMap.put(e.id,names);
                }
            }
            List<Thought.Entry> found=Thought.rankWithTags(q,pool,tagMap,12);
            handler.post(()->{
                if(destroyed||target!=content)return;
                target.removeView(loading);
                if(found.isEmpty()){
                    LinearLayout emptyCard=d.card();
                    d.add(emptyCard,d.knowledgeTag("0 命中 · 自由对谈可选",3));
                    d.gap(emptyCard,SM);
                    d.add(emptyCard,d.text("笔记里还没怎么聊过这个话题",SUBTITLE,d.ink(),true));
                    d.gap(emptyCard,XS);
                    d.add(emptyCard,d.label("你可以换个关键词重新召回，或者直接就「"+q+"」跟老友聊一聊（生成后同样会自动保存，且不会捏造你的笔记经历）。"));
                    d.gap(emptyCard,MD);
                    LinearLayout btns=d.row();
                    d.weighted(btns,d.captureAction("换个词重搜",false,this::thoughtSearch));
                    d.hgap(btns,SM);
                    d.weighted(btns,d.captureAction("直接聊聊此命题",true,()->startQueryInsight(q,Collections.emptyList())));
                    d.add(emptyCard,btns);
                    d.add(content,emptyCard);
                    return;
                }
                Set<Long> selectedIds=new LinkedHashSet<>();
                for(Thought.Entry e:found)selectedIds.add(e.id);
                LinearLayout hero=d.card();
                LinearLayout badgeRow=d.row();
                badgeRow.addView(d.knowledgeTag("命题追问",3));
                badgeRow.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
                TextView countLabel=d.text("已选 "+selectedIds.size()+" / "+found.size(),META,d.accent(),true);
                d.digits(countLabel);
                badgeRow.addView(countLabel);
                d.add(hero,badgeRow);
                d.gap(hero,SM);
                d.add(hero,d.label("点选参与对谈的笔记，结果将自动保存。"));
                d.gap(hero,MD);
                TextView cta=d.captureAction("开始对谈（"+selectedIds.size()+" 则）",true,()->{
                    List<Thought.Entry> picked=new ArrayList<>();
                    for(Thought.Entry e:found)if(selectedIds.contains(e.id))picked.add(e);
                    if(picked.isEmpty()){toast("请至少勾选 1 则笔记，或直接清空后自由对谈");return;}
                    startQueryInsight(q,picked);
                });
                d.add(hero,cta);
                d.add(content,hero);
                d.gap(content,MD);
                int idx=0;
                for(Thought.Entry e:found){
                    Store.Note n=store.get(e.id);
                    if(n==null||store.isTrashed(n.id))continue;
                    LinearLayout wrap=d.col();
                    LinearLayout bar=d.row();
                    d.pad(bar,XS,0,XS,XS);
                    TextView dateTag=d.noteDate("#"+n.id+" · "+Core.date(n.created));
                    d.digits(dateTag);
                    bar.addView(dateTag,new LinearLayout.LayoutParams(0,-2,1));
                    TextView toggle=d.text("✓ 已选",11,d.softAccentInk(),true);
                    toggle.setBackground(d.ripple(d.tint(),8f));
                    d.pad(toggle,10,4,10,4);toggle.setFocusable(true);
                    toggle.setOnClickListener(v->{
                        boolean on;
                        if(selectedIds.contains(e.id)){selectedIds.remove(e.id);on=false;}
                        else{selectedIds.add(e.id);on=true;}
                        toggle.setText(on?"✓ 已选":"未选");
                        toggle.setTextColor(on?d.softAccentInk():d.muted());
                        toggle.setBackground(d.ripple(on?d.tint():d.softNeutral(),8f));
                        countLabel.setText("已选 "+selectedIds.size()+" / "+found.size());
                        cta.setText("开始对谈（"+selectedIds.size()+" 则）");
                    });
                    AppMotion.press(toggle,d::motion);
                    bar.addView(toggle);
                    d.add(wrap,bar);
                    noteCard(n,wrap);
                    d.add(content,wrap);
                    d.gap(content,SM);
                    AppMotion.reveal(wrap,d,Math.min(idx*CHART_STAGGER_MS,CHART_DELAY_MAX));
                    idx++;
                }
            });
        });
    }
    private void startQueryInsight(String q,List<Thought.Entry> picked){
        if(busy){toast("已有 AI 任务正在运行");return;}
        Set<Long> allowed=new HashSet<>();
        long chars=0;
        Map<Long,String> selection=new LinkedHashMap<>();
        for(Thought.Entry e:picked){allowed.add(e.id);chars+=Core.count(e.text);selection.put(e.id,e.text);}
        final long totalChars=chars;
        String msg=picked.isEmpty()
            ?"未附带本地笔记，将直接围绕「"+q+"」与 DeepSeek 展开一次老友哲学对谈并保存到历史洞察，可能产生 API 费用。"
            :"将已选 "+picked.size()+" 则笔记的节选发送至 DeepSeek，围绕「"+q+"」生成老友对谈并自动存入历史洞察，可能产生 API 费用。";
        d.dialog().setTitle("开启命题追问").setMessage(msg).setPositiveButton("开始对谈",(a,b)->{
            final long[] savedId={0};
            runAI(()->{
                String credential=vault.credentialVersion();
                if(!store.sameSources(selection))throw new StaleSources();
                if(cancelInsight||!credential.equals(vault.credentialVersion()))throw new IOException("已停止生成洞察或凭证已变更");
                String inputData=picked.isEmpty()
                    ?"命题："+q+"\n\n（本次未检索到相关本地笔记，请直接围绕此命题与我娓娓深聊，不要虚构任何笔记记录。）"
                    :"命题："+q+"\n\n"+Thought.evidence(picked);
                String result=api().chat(DeepSeek.INSIGHT+InsightPresentation.focusQuery(q)+InsightPresentation.FORMAT,inputData,false);
                if(cancelInsight||!credential.equals(vault.credentialVersion()))throw new IOException("已停止生成洞察或凭证已变更");
                savedId[0]=store.insight(InsightPresentation.PERIOD_QUERY,"命题追问 · "+q+"\n"+picked.size()+" 则笔记 · "+totalChars+" 字\n\n"+InsightPresentation.verified(result,allowed));
            },()->{
                if(savedId[0]>0){
                    Store.Insight created=store.insightById(savedId[0]);
                    if(created!=null){openInsightPage(()->showInsight(created),this::render);return;}
                }
                if(!detail&&tab==2)render();
            },true,()->startQueryInsight(q,picked));
        }).setNegativeButton("取消",null).show();
    }
    private void sourceLinks(String result,Set<Long> allowed){
        List<Long> ids=new ArrayList<>();
        for(long id:InsightPresentation.ids(result)){
            if((allowed==null||allowed.contains(id))&&store.get(id)!=null&&!store.isTrashed(id))ids.add(id);
        }
        if(ids.isEmpty())return;d.disclosure(content,"关联笔记 · "+ids.size()+" 则",group->{
            for(long id:ids){
                Store.Note source=store.get(id);
                if(source==null||store.isTrashed(id))continue;
                String snippet=NoteImages.stripImageLines(source.body).replace('\n',' ').trim();
                String title=Core.day(source.created)+" · "+(snippet.isEmpty()?"笔记 #"+id:InsightPresentation.shorten(snippet,34));
                d.add(group,d.setting(title,()->{if(store.get(id)==null||store.isTrashed(id))toast("来源笔记已移除");else showNote(id);}));
            }
        });}
    private int topicEvolutionDays=30;
    private int topicTrendFilter=0; // 0全部 1新冒头 2升温 3降温 4稳定
    private void topicEvolution(){topicEvolution(topicEvolutionDays);}
    private void topicEvolution(int days){
        topicEvolutionDays=days;
        detail=true;opened=0;buildDetailShell();head("主题变化","相邻周期对比",()->render(),"返回");
        final LinearLayout target=content;
        // Top segmented period pills matching Home filterPill style
        LinearLayout periodBar=d.row();
        int[] spans={7,30,90,180};
        String[] labels={"7天","30天","3个月","半年"};
        for(int i=0;i<spans.length;i++){
            final int sp=spans[i];
            TextView pill=d.filterPill(labels[i],days==sp,()->{if(days!=sp)topicEvolution(sp);});
            periodBar.addView(pill,new LinearLayout.LayoutParams(0,-2,1));
            if(i+1<spans.length)d.hgap(periodBar,SM);
        }
        d.add(content,periodBar);
        d.gap(content,MD);
        View loading=d.processingLabel("正在对比两期主题脉络…");d.add(content,loading);
        worker.execute(()->{
          try {
            LocalDate today=LocalDate.now();ZoneId zone=ZoneId.systemDefault();
            long end=today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
            long middle=today.minusDays(days-1).atStartOfDay(zone).toInstant().toEpochMilli();
            long start=today.minusDays(days*2L-1).atStartOfDay(zone).toInstant().toEpochMilli();
            int oldTotal=store.reviewNotes(start,middle,0,false,0,WeReadSync.excludedReviewNoteIds(this)).size();
            int newTotal=store.reviewNotes(middle,end,0,false,0,WeReadSync.excludedReviewNoteIds(this)).size();
            Map<Long,Integer> tagColors=new HashMap<>();
            List<Thought.Theme> themes=new ArrayList<>();
            for(Knowledge.Entry tag:knowledge.tags()){
                tagColors.put(tag.id,tag.color);
                int oldCount=store.reviewNotes(start,middle,tag.id,false,0,WeReadSync.excludedReviewNoteIds(this)).size();
                int newCount=store.reviewNotes(middle,end,tag.id,false,0,WeReadSync.excludedReviewNoteIds(this)).size();
                if(oldCount+newCount>0)themes.add(new Thought.Theme(tag.id,tag.name,oldCount,newCount,oldTotal,newTotal));
            }
            themes=Thought.compareThemes(themes,18);
            final List<Thought.Theme> results=themes;
            final String oldRange=Core.day(start).substring(5)+" ~ "+Core.day(middle-1).substring(5);
            final String newRange=Core.day(middle).substring(5)+" ~ "+Core.day(end-1).substring(5);
            handler.post(()->{
                if(destroyed||content!=target)return;
                target.removeView(loading);
                // Hero Bold Color-Blocking Summary Card
                LinearLayout hero=d.card();
                LinearLayout metrics=d.row();
                LinearLayout leftCol=d.col();
                d.add(leftCol,d.label("前期 · "+oldRange));
                d.gap(leftCol,XS);
                TextView oldNum=d.metric(oldTotal+" 则");
                oldNum.setTextColor(d.second());
                d.add(leftCol,oldNum);
                d.weighted(metrics,leftCol);
                d.verticalDivider(metrics);
                d.hgap(metrics,MD);
                LinearLayout rightCol=d.col();
                d.add(rightCol,d.text("近期 · "+newRange,META,d.accent(),true));
                d.gap(rightCol,XS);
                TextView newNum=d.metric(newTotal+" 则");
                newNum.setTextColor(d.ink());
                d.add(rightCol,newNum);
                d.weighted(metrics,rightCol);
                d.add(hero,metrics);
                d.gap(hero,SM);
                LinearLayout legend=d.row();
                View dotNew=new View(this);dotNew.setBackground(d.shape(d.accent(),4f));
                legend.addView(dotNew,new LinearLayout.LayoutParams(d.dp(8),d.dp(8)));
                d.hgap(legend,XS);
                legend.addView(d.label("近期占比"));
                d.hgap(legend,MD);
                View dotOld=new View(this);dotOld.setBackground(d.shape(d.muted(),4f));
                legend.addView(dotOld,new LinearLayout.LayoutParams(d.dp(8),d.dp(8)));
                d.hgap(legend,XS);
                legend.addView(d.label("前期占比"));
                d.add(hero,legend);
                d.add(content,hero);
                AppMotion.appear(hero,MOTION,d.dp(6),0.92f);

                if(results.isEmpty()){d.gap(content,MD);empty("暂无可比较的主题","可以先为笔记添加标签，再查看关注变化。");return;}

                d.gap(content,MD);
                // Trend category filter chips
                WrappingRow trendBar=d.flow(SM,SM);
                LinearLayout cardsHost=d.col();
                String[] trendNames={"全部","新冒头","升温","降温","稳定"};
                Runnable[] renderCards={null};
                renderCards[0]=()->{
                    trendBar.removeAllViews();
                    for(int i=0;i<trendNames.length;i++){
                        final int fi=i;
                        trendBar.addView(d.filterPill(trendNames[i],topicTrendFilter==fi,()->{
                            if(topicTrendFilter!=fi){topicTrendFilter=fi;renderCards[0].run();}
                        }));
                    }
                    cardsHost.removeAllViews();
                    int shown=0;
                    for(Thought.Theme t:results){
                        String cat=t.category();
                        boolean match=switch(topicTrendFilter){
                            case 1->"新近出现".equals(cat);
                            case 2->"记录占比上升".equals(cat);
                            case 3->"记录占比下降".equals(cat)||"近期未记录".equals(cat);
                            case 4->"持续记录".equals(cat);
                            default->true;
                        };
                        if(!match)continue;
                        LinearLayout item=d.card();
                        LinearLayout top=d.row();
                        int tagColor=tagColors.getOrDefault(t.id,0);
                        top.addView(d.knowledgeTag("#"+t.name,tagColor));
                        top.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
                        int deltaPct=t.newerPercent()-t.olderPercent();
                        String badgeText="新近出现".equals(cat)?"新冒头":("近期未记录".equals(cat)?"近期淡出":(deltaPct>0?"+"+deltaPct+"% 升温":(deltaPct<0?deltaPct+"% 降温":"稳定关注")));
                        int badgeBg="新近出现".equals(cat)?d.warmTint():("记录占比上升".equals(cat)?d.aiTint():(("记录占比下降".equals(cat)||"近期未记录".equals(cat))?d.amberTint():d.tint()));
                        int badgeFg="新近出现".equals(cat)?d.warmInk():("记录占比上升".equals(cat)?d.aiInk():(("记录占比下降".equals(cat)||"近期未记录".equals(cat))?d.amberInk():d.softAccentInk()));
                        TextView badge=d.text(badgeText,11,badgeFg,true);
                        badge.setBackground(d.shape(badgeBg,8f));
                        d.pad(badge,8,3,8,3);d.digits(badge);
                        top.addView(badge);
                        item.setContentDescription(t.name+"，"+cat+"，近期"+t.newer+"则，共"+t.newerTotal+"则；前期"+t.older+"则，共"+t.olderTotal+"则");
                        d.add(item,top);
                        d.gap(item,MD);
                        int stagger=Math.min(shown*CHART_STAGGER_MS,CHART_DELAY_MAX);
                        topicEvolutionBar(item,"近期",t.newer,t.newerTotal,d.accent(),8,stagger);
                        d.gap(item,SM);
                        topicEvolutionBar(item,"前期",t.older,t.olderTotal,d.muted(),6,stagger+20);
                        d.gap(item,MD);
                        d.divider(item);
                        d.gap(item,SM);
                        LinearLayout actions=d.row();
                        TextView viewNotes=d.text("查看笔记",13,d.second(),false);
                        viewNotes.setBackground(d.ripple(Color.TRANSPARENT,SMALL_RADIUS));
                        d.pad(viewNotes,XS,XS,SM,XS);viewNotes.setFocusable(true);
                        viewNotes.setOnClickListener(v->topicEvolutionNotes(t,start,middle,end));
                        AppMotion.press(viewNotes,d::motion);
                        actions.addView(viewNotes);
                        actions.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
                        TextView deepDive=d.text("深入聊聊 →",13,d.accent(),true);
                        deepDive.setBackground(d.ripple(d.tint(),10f));
                        d.pad(deepDive,10,5,10,5);deepDive.setFocusable(true);
                        deepDive.setOnClickListener(v->generateTagInsight(t.id,t.name));
                        AppMotion.press(deepDive,d::motion);
                        actions.addView(deepDive);
                        d.add(item,actions);
                        d.add(cardsHost,item);
                        d.gap(cardsHost,SM);
                        AppMotion.reveal(item,d,stagger);
                        shown++;
                    }
                    if(shown==0){
                        LinearLayout none=d.card();
                        d.add(none,d.label("该变化分类下暂无主题，试试切换到「全部」。"));
                        d.add(cardsHost,none);
                    }
                };
                d.add(content,trendBar);
                d.gap(content,MD);
                d.add(content,cardsHost);
                renderCards[0].run();
            });
          } catch (RuntimeException error) {
            android.util.Log.w("PianyuTopics","主题比较失败: "+error.getClass().getSimpleName());
            handler.post(()->{
                if(destroyed||content!=target)return;
                target.removeView(loading);
                d.add(content,d.label("主题比较暂时不可用，请稍后重试。原始笔记未被修改。"));
                d.gap(content,SM);
                d.add(content,d.button("重新计算",false,()->topicEvolution(days)));
            });
          }
        });
    }
    private void topicEvolutionBar(LinearLayout parent,String periodLabel,int count,int total,int color,int heightDp,int delayMs){
        LinearLayout row=d.row();row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label=d.text(periodLabel,META,d.second(),false);
        row.addView(label,new LinearLayout.LayoutParams(d.dp(34),-2));
        float fraction=total<=0?0f:Math.max(0f,Math.min(1f,(float)count/total));
        FrameLayout track=new FrameLayout(this);
        track.setBackground(d.shape(d.softNeutral(),heightDp/2f));
        View fill=new View(this);
        fill.setBackground(d.shape(color,heightDp/2f));
        track.addView(fill,new FrameLayout.LayoutParams(0,d.dp(heightDp)));
        track.setContentDescription(periodLabel+"涉及"+count+"则，占本期"+(total==0?0:(int)Math.round(100d*count/total))+"%");
        AppMotion.afterLayout(track,()->{
            int w=track.getWidth();
            if(w<=0)return;
            int targetW=fraction<=0f?0:Math.max(d.dp(heightDp),Math.round(w*fraction));
            ViewGroup.LayoutParams lp=fill.getLayoutParams();
            lp.width=targetW;
            fill.setLayoutParams(lp);
            if(targetW>0)AppMotion.grow(fill,d,false,delayMs);
        });
        row.addView(track,new LinearLayout.LayoutParams(0,d.dp(heightDp),1));
        d.hgap(row,SM);
        TextView number=d.text(count+" 则 · "+(total==0?0:(int)Math.round(100d*count/total))+"%",META,d.second(),false);
        d.digits(number);
        number.setGravity(Gravity.END);
        row.addView(number,new LinearLayout.LayoutParams(d.dp(WAVE_WIDTH),-2));
        d.add(parent,row);
    }
    private void topicEvolutionNotes(Thought.Theme theme,long start,long middle,long end){
        detail=true;opened=0;buildDetailShell();head("#"+theme.name,"前期与近期的原始笔记",()->topicEvolution(),"返回");
        final LinearLayout target=content;
        d.add(content,d.captureAction("围绕「#"+theme.name+"」开启主题纵深洞察",true,()->generateTagInsight(theme.id,theme.name)));
        d.gap(content,MD);
        View loading=d.processingLabel("正在读取相关笔记…");d.add(content,loading);
        worker.execute(()->{
          try {
            List<Store.Note> older=store.reviewNotes(start,middle,theme.id,false,0,WeReadSync.excludedReviewNoteIds(this));
            List<Store.Note> newer=store.reviewNotes(middle,end,theme.id,false,0,WeReadSync.excludedReviewNoteIds(this));
            handler.post(()->{
                if(destroyed||content!=target)return;target.removeView(loading);
                d.add(content,d.subheading("近期 · "+newer.size()+" 则"));d.gap(content,SM);
                if(newer.isEmpty())d.add(content,d.label("这一周期没有该主题的记录。"));
                for(Store.Note note:newer)noteCard(note);
                d.gap(content,LG);d.add(content,d.subheading("前期 · "+older.size()+" 则"));d.gap(content,SM);
                if(older.isEmpty())d.add(content,d.label("这一周期没有该主题的记录。"));
                for(Store.Note note:older)noteCard(note);
            });
          } catch (RuntimeException error) {
            android.util.Log.w("PianyuTopics","主题笔记读取失败: "+error.getClass().getSimpleName());
            handler.post(()->{
                if(destroyed||content!=target)return;
                target.removeView(loading);
                d.add(content,d.label("暂时无法读取相关记录，请返回后重试。"));
            });
          }
        });
    }
    private void chooseBook(){
        int thisYear=LocalDate.now().getYear();
        final int[] pickedYear={0};
        final long[] pickedBook={0};
        final String[] pickedBookName={"全部笔记本"};
        AppSheet.custom(this,d,"导出个人文集","按笔记本与年份导出可读 Markdown 或排版 PDF（不含录音与草稿）",(body,dismissThen)->{
            LinearLayout card=d.settingCard();
            TextView bookVal=d.text("全部笔记本",13,d.accent(),true);
            LinearLayout bookRow=d.row();bookRow.setGravity(Gravity.CENTER_VERTICAL);bookRow.setMinimumHeight(d.dp(52));d.pad(bookRow,LG,0,LG,0);
            bookRow.setBackground(d.ripple(Color.TRANSPARENT,SMALL_RADIUS));
            bookRow.addView(d.text("笔记本范围",ACTION,d.ink(),false),new LinearLayout.LayoutParams(0,-2,1));
            bookRow.addView(bookVal);
            bookRow.setOnClickListener(v->{
                List<Knowledge.Entry> bks=knowledge.books();
                String[] names=new String[bks.size()+1];
                names[0]="全部笔记本";
                for(int i=0;i<bks.size();i++)names[i+1]=bks.get(i).name+"（"+bks.get(i).count+" 则）";
                d.menu(names,idx->{
                    if(idx==0){pickedBook[0]=0;pickedBookName[0]="全部笔记本";}
                    else if(idx>0&&idx<=bks.size()){pickedBook[0]=bks.get(idx-1).id;pickedBookName[0]=bks.get(idx-1).name;}
                    bookVal.setText(pickedBookName[0]);
                });
            });
            d.add(card,bookRow);
            d.add(body,card);
            d.gap(body,MD);

            d.add(body,d.label("年份范围"));
            d.gap(body,XS);
            int[] yrOpts={0,thisYear,thisYear-1};
            String[] yrLabels={"全部年份",thisYear+" 年",(thisYear-1)+" 年"};
            LinearLayout yrRow=d.row();
            TextView[] yrPills=new TextView[yrOpts.length];
            Runnable syncYrs=()->{
                for(int i=0;i<yrPills.length;i++){
                    boolean on=pickedYear[0]==yrOpts[i];
                    yrPills[i].setTextColor(on?d.softAccentInk():d.second());
                    yrPills[i].setBackground(d.ripple(on?d.tint():d.softNeutral(),12f));
                    yrPills[i].setTypeface(d.fonts.get(on));
                }
            };
            for(int i=0;i<yrOpts.length;i++){
                final int yv=yrOpts[i];
                TextView p=d.text(yrLabels[i],12,d.second(),false);
                p.setGravity(Gravity.CENTER);p.setMinHeight(d.dp(36));d.pad(p,10,6,10,6);
                p.setOnClickListener(v->{pickedYear[0]=yv;syncYrs.run();});
                AppMotion.press(p,d::motion);
                yrPills[i]=p;
                d.weighted(yrRow,p);
                if(i+1<yrOpts.length)d.hgap(yrRow,SM);
            }
            syncYrs.run();
            d.add(body,yrRow);
            d.gap(body,LG);

            LinearLayout btns=d.row();
            TextView mdBtn=d.captureAction("导出 Markdown",false,()->dismissThen.accept(()->launchBookExport(pickedBook[0],pickedBookName[0],pickedYear[0],false)));
            TextView pdfBtn=d.captureAction("导出排版 PDF",true,()->dismissThen.accept(()->launchBookExport(pickedBook[0],pickedBookName[0],pickedYear[0],true)));
            d.weighted(btns,mdBtn);d.hgap(btns,SM);d.weighted(btns,pdfBtn);
            d.add(body,btns);
        });
    }
    private void launchBookExport(long bookId,String bookName,int year,boolean pdf){
        exportBookId=bookId;
        exportYear=year;
        String scope=(bookId==0?"":bookName+"-")+(year==0?"全部手记":year+"年鉴");
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(pdf?"application/pdf":"text/markdown");
        i.putExtra(Intent.EXTRA_TITLE,"片羽-"+scope+(pdf?".pdf":".md"));
        safeStartForResult(i,pdf?45:44);
    }
    private void writeBook(android.net.Uri uri,boolean pdf,int year){fileJobs++;fileFeedback();final long bId=exportBookId;worker.execute(()->{try{List<Thought.Entry> list=Almanac.select(entries(store.notes(0,"",false,false,0,bId,0)),year,ZoneId.systemDefault());if(list.isEmpty())throw new IOException("当前筛选范围内没有可导出的笔记");if(pdf&&(Almanac.chars(list)>500000||list.stream().mapToLong(e->e.text.length()).sum()>1000000))throw new IOException("PDF 文集超过 50 万字，请选择较短年份或 Markdown");try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("无法写入文件");if(pdf)BookPdf.write(out,list,year);else Almanac.markdown(new OutputStreamWriter(out,java.nio.charset.StandardCharsets.UTF_8),list,year);}handler.post(()->{fileJobs--;fileFeedback();if(!destroyed)toast("已导出 "+list.size()+" 则手记");});}catch(Exception e){handler.post(()->{fileJobs--;fileFeedback();if(!destroyed)toast("导出失败："+e.getMessage());});}});}
    private void toast(String s){if(!destroyed)d.showFeedback(s);}
    @Override public void onBackPressed(){if(restoring)return;if(recording){finishCapture(false);return;}if(readingFocus!=null&&readingFocus.active()){readingFocus.set(false);return;}if(detail){backDetail();return;}if(batchMode){exitBatchMode();return;}if(searchMode){leaveSearch(true);return;}if(tab!=0){switchTab(0);return;}if(starred||bookFilter>0||tagFilter>0){filter(false,false);return;}super.onBackPressed();}
    @Override protected void onResume(){super.onResume();foreground=true;}
    @Override protected void onPause(){foreground=false;persistDraft();super.onPause();}
    @Override protected void onStop(){super.onStop();persistDraft();rememberScroll();if(tabMotion!=null)tabMotion.finish();if(!recording)stopPlayer();}
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=TRIM_MEMORY_RUNNING_LOW)NoteImageView.trim();
    }
    @Override protected void onDestroy(){cancelPendingSearch();if(tabMotion!=null)tabMotion.clear();destroyed=true;tagJobs.unlisten(tagsListener);voice.unlisten(voiceListener);if(capturePanel!=null){capturePanel.close(false,()->{});capturePanel=null;}cancelInsight=true;if(restoreProgress!=null){restoreProgress.dismiss();restoreProgress=null;}handler.removeCallbacks(tick);recorder.stop();RecordingService.stop(this);stopPlayer();searchWorker.shutdownNow();worker.shutdown();networkWorker.shutdown();super.onDestroy();}

    private void configureWeRead(){
        WeReadCredentials wrc=new WeReadCredentials(this);
        LinearLayout box=d.col();d.pad(box,LG,SM,LG,SM);
        TextView tip=d.label("前往 weread.qq.com/r/weread-skills 获取个人 Skill 密钥（wrk- 开头），加密保存在本机。");
        d.add(box,tip);d.gap(box,SM);
        EditText keyInput=d.input();keyInput.setHint("wrk-xxxxxxxx");
        keyInput.setSingleLine(true);
        try{String cur=wrc.apiKey();if(!cur.isEmpty())keyInput.setText(cur);}catch(Exception ignored){}
        d.add(box,keyInput);
        d.dialog().setTitle("配置微信读书 Skill 密钥").setView(box)
            .setPositiveButton("保存",(a,b)->{
                String val=keyInput.getText().toString().trim();
                try{
                    wrc.apiKey(val);
                    toast(val.isEmpty()?"已清除微信读书密钥":"已保存微信读书密钥");
                    if(!detail&&tab==3)render();
                }catch(Exception ex){toast("保存失败："+ex.getMessage());}
            })
            .setNeutralButton("清除",(a,b)->{wrc.clearKey();toast("已清除密钥");if(!detail&&tab==3)render();})
            .setNegativeButton("取消",null).show();
    }
    private void chooseWeReadMode(){
        WeReadCredentials wrc=new WeReadCredentials(this);
        d.menu(WeReadCredentials.MODE_LABELS,i->{
            if(i<0||i>=WeReadCredentials.MODE_LABELS.length)return;
            wrc.syncMode(i);
            toast("同步内容已切换为："+WeReadCredentials.MODE_LABELS[i]);
            if(!detail&&tab==3)render();
        });
    }
    private void chooseWeReadBook(){
        List<Knowledge.Entry> books=knowledge.books();
        String[] names=new String[books.size()+1];
        for(int i=0;i<books.size();i++)names[i]=books.get(i).name;
        names[books.size()]="+ 新建笔记本";
        d.menu(names,i->{
            WeReadCredentials wrc=new WeReadCredentials(this);
            if(i==books.size()){
                nameDialog("新建笔记本","微信读书",text->{
                    long bid=knowledge.addBook(text);
                    wrc.targetBookId(bid);
                    toast("同步目标已设为「"+text.trim()+"」");
                    if(!detail&&tab==3)render();
                });
            }else if(i>=0&&i<books.size()){
                wrc.targetBookId(books.get(i).id);
                toast("同步目标已设为「"+books.get(i).name+"」");
                if(!detail&&tab==3)render();
            }
        });
    }
    private void testWeReadConnection(){
        WeReadCredentials wrc=new WeReadCredentials(this);
        if(!wrc.configured()){toast("请先配置微信读书 Skill 密钥");return;}
        toast("正在测试微信读书连接…");
        networkWorker.execute(()->{
            try{
                String msg=new WeReadSync(this,store,knowledge).testConnection();
                handler.post(()->{if(!destroyed)toast(msg);});
            }catch(Exception ex){
                handler.post(()->{if(!destroyed)toast("连接失败："+(ex.getMessage()==null?"请检查密钥与网络":ex.getMessage()));});
            }
        });
    }
    private void chooseWeReadBooksToSync(){
        WeReadCredentials wrc=new WeReadCredentials(this);
        if(!wrc.configured()){toast("请先配置微信读书 Skill 密钥");return;}
        if(WeReadSync.isRunning()){toast("微信读书同步正在进行中");return;}
        AlertDialog loading=d.dialog().setTitle("拉取书单").setView(d.processingLabel("正在读取微信读书有笔记的书籍…")).setCancelable(false).show();
        networkWorker.execute(()->{
            try{
                List<WeReadSync.BookSummary> books=new WeReadSync(this,store,knowledge).listNotebooks();
                handler.post(()->{
                    loading.dismiss();
                    if(destroyed)return;
                    if(books.isEmpty()){toast("未找到有划线或想法的书籍");return;}
                    Set<String> picked=new LinkedHashSet<>();
                    AppSheet.custom(this,d,"选择要同步的书籍","共 "+books.size()+" 本有笔记的书籍，已同步内容自动去重",(body,dismissThen)->{
                        LinearLayout list=d.settingCard();
                        for(int i=0;i<books.size();i++){
                            if(i>0)d.divider(list);
                            WeReadSync.BookSummary bk=books.get(i);
                            LinearLayout row=d.row();row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(d.dp(54));
                            d.pad(row,MD,SM,MD,SM);row.setBackground(d.ripple(Color.TRANSPARENT,SMALL_RADIUS));
                            LinearLayout info=d.col();
                            TextView t=d.text(bk.title,ACTION,d.ink(),true);t.setMaxLines(1);t.setEllipsize(TextUtils.TruncateAt.END);
                            String sub=(bk.author.isEmpty()?"":bk.author+" · ")+bk.reviewCount+" 想法 · "+bk.noteCount+" 划线";
                            TextView s=d.label(sub);s.setMaxLines(1);s.setEllipsize(TextUtils.TruncateAt.END);
                            d.add(info,t);d.add(info,s);
                            row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
                            d.hgap(row,SM);
                            TextView pill=d.text("○ 选择",11,d.muted(),false);
                            pill.setBackground(d.shape(d.softNeutral(),8f));d.pad(pill,10,4,10,4);
                            row.addView(pill);
                            row.setOnClickListener(v->{
                                boolean on=!picked.contains(bk.bookId);
                                if(on)picked.add(bk.bookId);else picked.remove(bk.bookId);
                                pill.setText(on?"✓ 已选":"○ 选择");
                                pill.setTextColor(on?d.softAccentInk():d.muted());
                                pill.setTypeface(null,on?Typeface.BOLD:Typeface.NORMAL);
                                pill.setBackground(d.shape(on?d.tint():d.softNeutral(),8f));
                            });
                            d.add(list,row);
                        }
                        d.add(body,list);
                        d.gap(body,MD);
                        d.add(body,d.captureAction("同步所选书籍",true,()->{
                            if(picked.isEmpty()){toast("请至少勾选一本书");return;}
                            dismissThen.accept(()->runWeReadSync(picked));
                        }));
                    });
                });
            }catch(Exception ex){
                handler.post(()->{loading.dismiss();if(!destroyed)toast("拉取书单失败："+(ex.getMessage()==null?"网络异常":ex.getMessage()));});
            }
        });
    }
    private void runWeReadSync(Set<String> selectedBookIds){
        WeReadCredentials wrc=new WeReadCredentials(this);
        if(!wrc.configured()){toast("请先配置微信读书 Skill 密钥");return;}
        if(WeReadSync.isRunning()){toast("微信读书同步正在进行中");return;}
        LinearLayout progressView=d.processingLabel("正在连接微信读书…");
        AlertDialog progress=d.dialog().setTitle("同步微信读书").setView(progressView).setCancelable(false).show();
        networkWorker.execute(()->{
            try{
                WeReadSync sync=new WeReadSync(this,store,knowledge);
                long targetBook=sync.ensureDefaultBookId();
                WeReadSync.SyncReport rep=sync.syncBooks(selectedBookIds,wrc.syncMode(),targetBook,
                    step->handler.post(()->{if(!destroyed)d.updateProcessing(progressView,step);}));
                handler.post(()->{
                    progress.dismiss();
                    if(destroyed)return;
                    DesktopWidgets.refresh(this);
                    String repairNote=rep.repairedTimes>0?("，已校准 "+rep.repairedTimes+" 条原时间"):"";
                    if(rep.totalImported()==0){
                        toast(rep.repairedTimes>0?("已校准 "+rep.repairedTimes+" 条笔记的原始划线时间"):("同步完成，暂无新增内容（已跳过 "+rep.skippedExisting+" 条）"));
                    }else{
                        toast("已同步 "+rep.importedThoughts+" 条想法、"+rep.importedHighlights+" 条划线"+repairNote);
                    }
                    if(!detail)render();
                });
            }catch(Exception ex){
                handler.post(()->{
                    progress.dismiss();
                    if(!destroyed)toast("同步失败："+(ex.getMessage()==null?"请稍后重试":ex.getMessage()));
                });
            }
        });
    }
}
