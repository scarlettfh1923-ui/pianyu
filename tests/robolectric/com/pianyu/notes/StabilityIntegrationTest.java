package com.pianyu.notes;
import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;
import org.junit.*;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class StabilityIntegrationTest {
    private Context context;
    private Store source, target;
    private File data, dest;
    private SharedPreferences drafts;
    @Before public void setup() {
        context=RuntimeEnvironment.getApplication();
        source=new Store(context,"source.db");target=new Store(context,"dest.db");
        data=new File(context.getFilesDir(),"src");dest=new File(context.getFilesDir(),"dest");
        drafts=context.getSharedPreferences("draft",0);
    }
    @After public void close()throws Exception{
        source.close();target.close();
        // Robolectric may reuse the classloader across fresh Application contexts.
        // Never let a UI test inherit another case's database or queued work.
        for(Class<?> type:new Class[]{TagJobs.class,VoiceJobs.class}){
            java.lang.reflect.Field singleton=type.getDeclaredField("instance");
            singleton.setAccessible(true);
            Object value=singleton.get(null);
            if(value!=null){
                ((java.util.concurrent.ExecutorService)field(value,"queue")).shutdownNow();
                if(value instanceof VoiceJobs)((VoiceJobs)value).store.close();
                singleton.set(null,null);
            }
        }
    }
    @Test public void databaseOpens(){
        assertEquals("随记",new Knowledge(source).books().get(0).name);
    }
    private Store.Note note(String text){
        Store.Note n=new Store.Note();n.body=n.original=text;return n;
    }
    private byte[] export()throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            Archive.write(source,data,drafts.getAll(),Collections.singleton(1L),zip);
        }
        return bytes.toByteArray();
    }
    private byte[] manifest(JSONObject root)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            zip.putNextEntry(new ZipEntry("archive.json"));
            zip.write(root.toString().getBytes("UTF-8"));zip.closeEntry();
        }
        return bytes.toByteArray();
    }
    private final List<String> warnings=new ArrayList<>();
    private int restore(byte[] bytes)throws Exception{
        return Restore.read(target,dest,context.getCacheDir(),context.getSharedPreferences("restored",0),
            context.getSharedPreferences("pins",0),context.getSharedPreferences("wr",0),
            new ByteArrayInputStream(bytes),warnings);
    }
    private void file(File dir,String name,byte[] bytes)throws Exception{
        File f=new File(dir,name);f.getParentFile().mkdirs();
        try(FileOutputStream out=new FileOutputStream(f)){out.write(bytes);}
    }
    private static final String IMG="aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee.png";
    private static final String REF="![图](pianyu-image://"+IMG+")";
    @Test public void allInsightModesMediaHistoryAndReadingRoundTrip()throws Exception{
        file(data,"images/"+IMG,new byte[]{9,7,5});
        file(data,"audio/test.wav",new byte[3244]);
        try(RandomAccessFile wav=new RandomAccessFile(new File(data,"audio/test.wav"),"rw")){
            Core.wavHeader(wav,3200);
        }
        Store.Note n=note("初稿\n"+REF);n.audio="test.wav";n.duration=100;
        long id=source.save(n);source.editBody(id,"新正文");
        new Knowledge(source).attach(id,new Knowledge(source).addManual("阅读"),true);
        source.task(id,"行动");source.toggleStar(id);
        drafts.edit().putString("draft_0",REF).commit();
        int[] types={0,1,2,3,4,5,10,11,12,13,14};
        for(int p:types)source.insight(p,"测试"+p);
        long wr=source.importReading("bm_book_item",note("划线"),1);
        assertEquals(wr,source.importReading("bm_book_item",note("重复"),1));
        byte[] bytes=export();
        assertEquals(2,restore(bytes));assertTrue(warnings.isEmpty());
        assertTrue(target.get(id).starred);assertEquals("新正文",target.get(id).body);
        assertEquals(n.original,target.get(id).original);assertTrue(target.revisions(id).contains(n.original));
        assertEquals(1,new Knowledge(target).tags(id).size());assertEquals(1,target.tasks().size());
        assertEquals(types.length,target.insights().size());
        for(int p:types)assertEquals("测试"+p,target.latest(p).text);
        assertEquals(REF,context.getSharedPreferences("restored",0).getString("draft_0",""));
        assertTrue(context.getSharedPreferences("pins",0).getBoolean("p_1",false));
        assertEquals(wr,target.importReading("bm_book_item",note("重试"),1));
        assertEquals(2,target.noteCount());
        for(String path:new String[]{"images/"+IMG,"audio/test.wav"})assertArrayEquals(
            java.nio.file.Files.readAllBytes(new File(data,path).toPath()),
            java.nio.file.Files.readAllBytes(new File(dest,path).toPath()));
        assertThrows(IOException.class,()->restore(bytes));
    }
    @Test public void purgeCleansLinksAndProtectsOtherDraftImages()throws Exception{
        long id=source.save(note(REF));Knowledge k=new Knowledge(source);
        k.attach(id,k.addManual("学习"),false);
        drafts.edit().putString("draft_"+id,REF).putString("draft_0",REF).commit();
        file(data,"images/"+IMG,new byte[]{1});
        source.trash(id,true);source.purgeTrash(data);
        assertFalse(drafts.contains("draft_"+id));assertTrue(new File(data,"images/"+IMG).isFile());
        assertEquals(0,k.exportData().getJSONArray("tag_excluded").length());
        assertEquals(0,restore(export()));assertTrue(warnings.isEmpty());
    }
    @Test public void legacyOrphansAreSalvaged()throws Exception{
        source.save(note("正文"));Knowledge k=new Knowledge(source);k.addManual("学习");
        source.getWritableDatabase().execSQL("INSERT INTO tag_excluded VALUES(99,1)");
        drafts.edit().putString("draft_99","找回我").putString("draft_0","保留我").commit();
        assertEquals(1,restore(export()));assertEquals(2,warnings.size());
        String text=context.getSharedPreferences("restored",0).getString("draft_0","");
        assertTrue(text.contains("保留我")&&text.contains("找回我"));
    }
    @Test public void imageAndPeriodValidation()throws Exception{
        source.save(note(REF));assertThrows(IOException.class,()->export());
        JSONObject base=new JSONObject().put("schema",1).put("notes",new JSONArray())
            .put("drafts",new JSONObject().put("draft_0",REF)).put("tasks",new JSONArray())
            .put("insights",new JSONArray()).put("complete_media",true);
        assertThrows(IOException.class,()->restore(manifest(base)));
        base.remove("complete_media");
        base.getJSONArray("insights").put(new JSONObject().put("period",6).put("id",1).put("text","未知").put("created",1));
        assertThrows(IOException.class,()->restore(manifest(base)));
        assertTrue(target.insights().isEmpty());assertEquals(0,target.noteCount());
        base.put("insights",new JSONArray());warnings.clear();
        assertEquals(0,restore(manifest(base)));assertFalse(warnings.isEmpty());
    }
    @Test public void upgrade6To7RetainsData()throws Exception{
        long id=source.save(note("旧笔记"));
        SQLiteDatabase db=source.getWritableDatabase();
        db.execSQL("INSERT INTO tag_excluded VALUES(333,1)");
        db.execSQL("DROP TABLE weread_sources");db.setVersion(6);source.close();
        source=new Store(context,"source.db");
        assertEquals("旧笔记",source.get(id).body);
        assertTrue(source.readingSources().isEmpty());
        assertEquals(0,new Knowledge(source).exportData().getJSONArray("tag_excluded").length());
    }
    @Test public void starringAndEditingPreserveLegacyOriginal(){
        long id=source.save(note("旧笔记"));
        String raw="第一段\r\n\r\n第二段\n";
        source.getWritableDatabase().execSQL("UPDATE notes SET body=?,original=?,transcript=? WHERE id=?",
                new Object[]{raw,raw,raw,id});
        source.toggleStar(id);
        assertTrue(source.get(id).starred);assertEquals(raw,source.get(id).body);
        assertTrue(source.revisions(id).isEmpty());
        assertTrue(source.editBody(id,"修订"));
        assertEquals(raw,source.get(id).original);assertEquals(raw,source.get(id).transcript);
        assertEquals(Collections.singletonList(raw),source.revisions(id));
    }
    @Test public void interruptedReadingSyncResumesWithoutDuplicates()throws Exception{
        boolean[] offline={true};
        WeReadSync sync=new WeReadSync(context,source,new Knowledge(source),(api,params)->{
            if(api.equals("/user/notebooks"))return new JSONObject().put("books",new JSONArray()
                    .put(new JSONObject().put("bookId","one").put("reviewCount",1))
                    .put(new JSONObject().put("bookId","two").put("noteCount",1)));
            if(api.equals("/review/list/mine"))return new JSONObject().put("reviews",new JSONArray()
                    .put(new JSONObject().put("reviewId","r1").put("content","想法").put("createTime",1700000000L)));
            assertEquals("/book/bookmarklist",api);
            if("one".equals(params.getString("bookId")))return new JSONObject();
            if(offline[0])throw new IOException("断网");
            return new JSONObject().put("updated",new JSONArray().put(new JSONObject()
                    .put("bookmarkId","b2").put("markText","划线").put("createTime",1700000001L)));
        });
        IOException error=assertThrows(IOException.class,()->sync.syncBooks(null,WeReadCredentials.MODE_ALL,1,null));
        assertEquals("断网",error.getMessage());assertFalse(WeReadSync.isRunning());
        assertEquals(1,source.noteCount());
        long first=source.readingSources().get("rv_one_r1");
        assertTrue(WeReadSync.allImportedNoteIds(context).contains(first));
        source.editBody(first,"本地编辑");
        offline[0]=false;
        WeReadSync.SyncReport resumed=sync.syncBooks(null,WeReadCredentials.MODE_ALL,1,null);
        assertEquals(1,resumed.skippedExisting);assertEquals(1,resumed.importedHighlights);
        assertEquals(2,source.noteCount());assertEquals("本地编辑",source.get(first).body);
        assertEquals(0,sync.syncBooks(null,WeReadCredentials.MODE_ALL,1,null).totalImported());
    }
    @Test public void seedingAtTagCapacityPreservesExistingTags(){
        Knowledge k=new Knowledge(source);
        SQLiteDatabase db=source.getWritableDatabase();
        for(int i=0;i<199;i++)db.execSQL("INSERT INTO tags(name,manual) VALUES(?,1)",new Object[]{"T"+i});
        assertEquals(1,k.seedFoundations());assertEquals(0,k.seedFoundations());
        assertEquals(200,k.tags().size());assertEquals(1,k.foundationCount());
    }
    @Test public void onlyUntouchedFoundationTagsPermitRestore()throws Exception{
        Knowledge k=new Knowledge(source);k.seedFoundations();
        long id=source.save(note("测试正文"));
        long base=k.tags().get(0).id,manual=k.addManual("手动");k.attach(id,manual,true);
        JSONObject reply=new JSONObject().put("ids",new JSONArray().put(manual).put(base)).put("candidate","思想");
        long epoch=k.epoch();assertTrue(k.apply(id,source.get(id).body,epoch,reply));
        assertEquals(2,k.tags(id).size());assertEquals(Knowledge.FOUNDATION_CAP,k.aiCount());
        k.attach(id,manual,false);assertFalse(k.apply(id,source.get(id).body,epoch,reply));
        assertTrue(k.apply(id,source.get(id).body,k.epoch(),reply));assertEquals(1,k.tags(id).size());
        Knowledge destTags=new Knowledge(target);
        long userTag=destTags.addManual("阅读");
        byte[] archive=export();
        assertThrows(IOException.class,()->restore(archive));assertEquals(userTag,destTags.tags().get(0).id);
        target.close();target=new Store(context,"fresh.db");
        destTags=new Knowledge(target);destTags.seedFoundations();
        assertEquals(1,restore(archive));assertEquals(base,destTags.tags(id).get(0).id);
    }
    @Test public void mixedHeaderDoesNotCrash(){
        assertEquals("散步",InsightPresentation.parse("# 散步\n\n## 思想概览\n标题\n\n摘要\n\n# 正文\n文字").title());
    }
    private JSONObject block(String id,String timestamp,boolean nested)throws JSONException{
        return new JSONObject().put("id",id).put("type","paragraph")
                .put("has_children",nested).put("last_edited_time",timestamp);
    }
    private void syncOne(NotionSync sync)throws Exception{
        Store.Note n=note("正文");
        sync.syncSingleNote("dummy","db","row","page",n,new NotionSync.TitleBody("标题","正文"),
                Collections.emptyList(),"",false,true,false,false,false,0);
    }
    @Test public void onlyOwnedUnmodifiedLeafIsPruned()throws Exception{
        List<String> deleted=new ArrayList<>();NotionCredentials nc=new NotionCredentials(context);
        nc.prefs().edit().putString("row_owned",new JSONObject().put("edited","t1").put("nested","t1")
                .put("mine","t1").toString()).commit();
        NotionSync sync=new NotionSync(context,source,new Knowledge(source),(method,path,body)->{
            if(method.equals("GET"))return new JSONObject().put("results",new JSONArray()
                .put(block("manual","t1",false)).put(block("mine","t1",false))
                .put(block("edited","t2",false)).put(block("nested","t1",true)));
            if(method.equals("DELETE"))deleted.add(path);
            if(path.endsWith("/children"))return new JSONObject().put("results",new JSONArray().put(block("new","t3",false)));
            return new JSONObject();
        });
        syncOne(sync);
        assertEquals(Collections.singletonList("/blocks/mine"),deleted);
        JSONObject owned=new JSONObject(nc.prefs().getString("row_owned",""));
        assertEquals("t3",owned.getString("new"));assertFalse(owned.has("mine"));
    }
    @Test public void revocationStopsFollowingRequests()throws Exception{
        NotionCredentials nc=new NotionCredentials(context);
        assertFalse(nc.autoSync());assertFalse(nc.archiveOnTrash());
        assertEquals(NotionCredentials.AUDIO_NEVER,nc.audioSyncMode());
        nc.selectBooks(Collections.singleton(1L));assertFalse(nc.isBookSynced(2));
        nc.autoSync(true);
        List<String> calls=new ArrayList<>();
        NotionSync sync=new NotionSync(context,source,new Knowledge(source),(method,path,body)->{
            calls.add(method);nc.autoSync(false);nc.autoSync(true);return new JSONObject();
        });
        assertThrows(InterruptedIOException.class,()->syncOne(sync));
        assertEquals(Collections.singletonList("PATCH"),calls);
    }
    @Test public void appendFailureDoesNotDeleteOldText()throws Exception{
        List<String> deleted=new ArrayList<>();
        new NotionCredentials(context).prefs().edit().putString("row_owned",new JSONObject().put("mine","t1").toString()).commit();
        NotionSync sync=new NotionSync(context,source,new Knowledge(source),(method,path,body)->{
            if(method.equals("GET"))return new JSONObject().put("results",new JSONArray().put(block("mine","t1",false)));
            if(method.equals("DELETE"))deleted.add(path);
            if(path.endsWith("/children"))throw new IOException("offline");
            return new JSONObject();
        });
        assertThrows(IOException.class,()->syncOne(sync));
        assertTrue(deleted.isEmpty());
    }
    @Test @Config(sdk={26,35}) public void mainScreensLaunch()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=controller.get();
            java.lang.reflect.Method switchTab=MainActivity.class.getDeclaredMethod("switchTab",int.class);
            switchTab.setAccessible(true);
            for(int tab:new int[]{1,2,3,0})switchTab.invoke(a,tab);
            assertFalse(a.isFinishing());
        }
    }

    private Object field(Object obj,String key)throws Exception{
        java.lang.reflect.Field f=obj.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(obj);
    }
    private void set(Object obj,String key,Object value)throws Exception{
        java.lang.reflect.Field f=obj.getClass().getDeclaredField(key);f.setAccessible(true);f.set(obj,value);
    }
    private void call(Object obj,String name,Class<?>[] types,Object... args)throws Exception{
        java.lang.reflect.Method m=obj.getClass().getDeclaredMethod(name,types);m.setAccessible(true);m.invoke(obj,args);
    }
    @Test public void draftContextSurvivesArchiveAndDoesNotInventTags()throws Exception{
        Knowledge k=new Knowledge(source);long book=k.addBook("旅行");long tag=k.addManual("春天");
        DraftState state=DraftState.read(drafts,"draft_0",null,k,book);
        state.tags.add(tag);state.tags.add(99999L);state.cursor=2;
        drafts.edit().putString("draft_0","这次回来").putString("context_draft_0",state.encode()).commit();
        assertEquals(0,restore(export()));
        DraftState back=DraftState.read(context.getSharedPreferences("restored",0),"draft_0",null,new Knowledge(target),1);
        assertEquals(book,back.book);assertEquals(Collections.singleton(tag),back.tags);assertEquals(2,back.cursor);
    }
    @Test public void editorReturnAndDoubleSave()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();
            Knowledge k=(Knowledge)field(a,"knowledge");
            Store db=(Store)field(a,"store");
            assertEquals("isolated before first save",0,db.noteCount());
            long book=k.addBook("私人"),tag=k.addManual("短途");
            set(a,"bookFilter",book);
            call(a,"edit",new Class[]{Store.Note.class},(Object)null);
            android.widget.EditText e=(android.widget.EditText)field(a,"draftEditor");
            e.setText("今天从杭州出发");e.setSelection(3);
            ((DraftState)field(a,"draftState")).tags.add(tag);
            a.onBackPressed();
            set(a,"bookFilter",0L);
            call(a,"edit",new Class[]{Store.Note.class},(Object)null);
            e=(android.widget.EditText)field(a,"draftEditor");
            assertEquals(3,e.getSelectionStart());assertEquals(book,field(a,"draftBook"));
            assertTrue(((DraftState)field(a,"draftState")).tags.contains(tag));
            for(int i=0;i<2;i++)call(a,"saveDraft",new Class[]{Store.Note.class,String.class,boolean.class},null,"draft_0",false);
            assertEquals(1,db.noteCount());assertEquals(1,db.notes(0,"杭州",false,false,5,book,tag).size());
            assertFalse(drafts.contains("draft_0"));assertFalse(drafts.contains("context_draft_0"));
        }
    }
    @Test public void staleDraftAndFailedTagWriteDoNotOverwrite()throws Exception{
        Knowledge k=new Knowledge(source);long id=source.save(note("录音"));
        DraftState state=DraftState.read(drafts,"draft_"+id,source.get(id),k,1);
        source.editBody(id,"新正文");
        assertThrows(DraftState.Changed.class,()->state.save(source,k,id,"旧草稿",false));
        assertEquals("新正文",source.get(id).body);
        assertEquals("旧草稿",source.get(state.save(source,k,id,"旧草稿",true)).body);
        DraftState first=new DraftState();first.tags.add(k.addManual("笔记"));
        source.getWritableDatabase().execSQL("CREATE TRIGGER test_abort BEFORE INSERT ON note_tags BEGIN SELECT RAISE(ABORT,'test'); END");
        assertThrows(RuntimeException.class,()->first.save(source,k,0,"失败",false));
        assertEquals(2,source.noteCount());assertTrue(source.notes(0,"失败",false,false,2).isEmpty());
    }


    @Test public void oldPinsAndSearchSurvivePageBoundaries()throws Exception{
        Knowledge k=new Knowledge(source);
        Store.Note first=note("旅行"+"甲".repeat(1400)+"😄杭州的湖畔");
        first.original="原来的内容";first.transcript="春天录音";first.created=1;
        long old=source.saveNewInBook(first,1);long tag=k.addManual("江南");k.attach(old,tag,true);
        long book=k.addBook("别处");
        for(int i=0;i<127;i++){Store.Note n=note("旅行 第"+i+"条");n.created=i+2;source.saveNewInBook(n,book);}
        Set<Long> pins=new HashSet<>(Arrays.asList(old,9999999L));
        List<Store.Note> page=source.findNotes(0,"",false,false,50,0,0,pins,false,null);
        assertEquals(50,page.size());assertEquals(old,page.get(0).id);
        Set<Long> ids=new HashSet<>();
        for(Store.Note n:source.findNotes(0,"",false,false,100,0,0,pins,false,null))assertTrue(ids.add(n.id));
        assertEquals(100,ids.size());
        assertFalse(source.findNotes(0,"",false,false,50,book,0,pins,false,null).stream().anyMatch(n->n.id==old));
        assertEquals(old,source.findNotes(0,"杭州　江南 春天 原来",false,false,25,0,0,Collections.emptySet(),true,null).get(0).id);
        assertEquals(0,source.notes(0,"杭州 出发",false,false,25).size());
        assertEquals(0,source.notes(0,"%_'",false,false,25).size());
        assertTrue(NoteSearch.preview(first,"杭州",72).text.contains("杭州"));
        assertEquals("语音转写、标签",NoteSearch.preview(first,"春天 江南",72).source);
        assertEquals("原文",NoteSearch.preview(first,"原来的",72).source);
        assertEquals(2,SearchRanges.highlights("天 Abc 江南","abc 江南").size());
        source.trash(old,true);
        assertTrue(source.findNotes(0,"杭州",false,false,25,0,0,pins,true,null).isEmpty());
    }
    @Test public void staleSearchResultCannotReplaceNewSearch()throws Exception{
        source.save(note("慢查询"));source.save(note("新结果"));
        NoteSearch lookup=new NoteSearch();
        List<String> seen=new ArrayList<>();
        android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
        for(String q:new String[]{"慢","新"})lookup.submit(Runnable::run,h,source,q,false,0,0,1,false,
            rows->seen.add(rows.get(0).body),()->fail("查询失败"));
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertEquals(Collections.singletonList("新结果"),seen);
    }


    @Test public void microphoneResultNeverReplacesManualEdit()throws Exception{
        Store.Note n=note("");n.audio="test.wav";long id=source.save(n);
        source.editBody(id,"手工输入");
        assertTrue(source.setTranscriptIfCurrent(id,"","识别文字"));
        assertEquals("手工输入",source.get(id).body);assertEquals("识别文字",source.get(id).transcript);
        assertFalse(source.setTranscriptIfCurrent(id,"","迟到结果"));
        assertFalse(source.setVoicePolishedIfCurrent(id,"识别文字","识别文字","新建议"));
        assertTrue(source.setVoicePolishedIfCurrent(id,"识别文字","手工输入","新建议"));
        assertEquals("手工输入",source.get(id).body);
        source.trash(id,true);
        assertFalse(source.setVoicePolishedIfCurrent(id,"识别文字","手工输入","不应入库"));
        assertEquals("新建议",source.get(id).polished);
        assertTrue(VoiceRules.label(VoiceRules.QUEUED,true).contains("润色"));
        float s=1f;for(int i=0;i<4;i++)s=VoiceRules.nextSpeed(s);
        assertEquals(1f,s,0f);
    }
    @Test public void reviewExclusionMatchesCalendarAndDrillDown()throws Exception{
        Knowledge k=new Knowledge(source);long tag=k.addManual("风景");
        java.time.Clock clock=java.time.Clock.fixed(java.time.Instant.parse("2026-03-01T09:00:00Z"),java.time.ZoneId.of("Asia/Shanghai"));
        Set<Long> excluded=new HashSet<>();
        for(int i=0;i<4;i++){
            Store.Note n=note("片段"+i);n.created=clock.millis()-i*86400000L;
            long id=source.save(n);source.toggleStar(id);k.attach(id,tag,true);
            if(i==1||i==3)excluded.add(id);
        }
        ReviewStats stats=source.reviewStats(1,clock,excluded);
        assertEquals(2,stats.notes);
        assertEquals(stats.notes,stats.chart.stream().mapToLong(b->b.notes).sum());
        assertEquals(stats.notes,stats.daily.values().stream().mapToInt(v->v).sum());
        assertEquals(stats.notes,k.reviewTags(stats.start(),stats.end(),excluded).get(0).count);
        assertEquals(stats.notes,source.reviewNotes(stats.start(),stats.end(),tag,true,100,excluded).size());
        assertEquals(4,source.reviewStats(1,clock,Collections.emptySet()).notes);
    }
    @Test public void questionRetryRejectsChangedAndRemovedSources(){
        Map<Long,String> expected=new LinkedHashMap<>();
        for(int i=0;i<403;i++){String text="文章"+i;expected.put(source.save(note(text)),text);}
        assertTrue(source.sameSources(expected));
        source.editBody(403,"改动");assertFalse(source.sameSources(expected));
        expected.put(403L,"改动");assertTrue(source.sameSources(expected));
        source.trash(2L,true);assertFalse(source.sameSources(expected));
    }
    private android.view.View findView(android.view.View root,String key){
        if(key.contentEquals(String.valueOf(root.getContentDescription())))return root;
        if(root instanceof android.widget.TextView&&key.contentEquals(((android.widget.TextView)root).getText()))return root;
        if(root instanceof android.view.ViewGroup){
            android.view.ViewGroup g=(android.view.ViewGroup)root;
            for(int i=0;i<g.getChildCount();i++){android.view.View match=findView(g.getChildAt(i),key);if(match!=null)return match;}
        }
        return null;
    }
    private void selectNoteMenu(android.view.View card,String action){
        android.view.View menu=findView(card,"笔记菜单");
        assertNotNull(menu);assertTrue(menu.performClick());
        android.app.Dialog sheet=org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(sheet.isShowing());
        android.view.View item=findView(sheet.getWindow().getDecorView(),action);
        assertNotNull(item);assertTrue(item.performClick());
    }
    @Test @Config(sdk={26,35}) public void homeReadsInPlaceAndEditsOnlyFromMenu()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        context.getSharedPreferences("appearance",0).edit().putBoolean("reduce_motion",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();
            Store db=(Store)field(a,"store");
            long shortId=db.save(note("短笔记"));
            long longId=db.save(note("这一段在列表中读完。\n".repeat(24)));
            call(a,"render",new Class[0]);
            Map<?,?> cards=(Map<?,?>)field(a,"voiceCards");
            for(long id:new long[]{shortId,longId}){
                Object binding=cards.get(id);
                android.view.ViewGroup card=(android.view.ViewGroup)field(binding,"card");
                android.widget.TextView body=(android.widget.TextView)field(binding,"body");
                android.view.ViewGroup meta=(android.view.ViewGroup)card.getChildAt(card.getChildCount()-1);
                assertNull(findView(card,"打开"));assertNull(findView(card,"打开笔记详情"));
                assertFalse(card.isClickable());assertFalse(card.performClick());
                assertFalse(meta.getChildAt(0).isClickable());assertFalse(meta.getChildAt(0).performClick());
                assertTrue(body.isTextSelectable());body.performClick();
                if(id==longId){
                    android.view.View fold=findView(card,"展开全文");
                    assertNotNull(fold);assertTrue(fold.performClick());
                    assertTrue(((Set<?>)field(a,"expandedCards")).contains(id));
                    assertSame(fold,findView(card,"收起"));assertTrue(fold.performClick());
                    assertFalse(((Set<?>)field(a,"expandedCards")).contains(id));
                }
                assertFalse((Boolean)field(a,"detail"));assertNull(field(a,"draftEditor"));
                assertEquals(0L,field(a,"opened"));
            }
            selectNoteMenu((android.view.View)field(cards.get(longId),"card"),"编辑笔记");
            assertEquals(longId,field(a,"opened"));
            assertNotNull(field(a,"draftEditor"));
        }
    }
    @Test @Config(sdk={26,35}) public void emptySearchAndDetailReturnKeepKeyword()throws Exception{
        context.getSharedPreferences("appearance",0).edit().putBoolean("reduce_motion",true).commit();
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();
            Store db=(Store)field(a,"store");long id=db.save(note("西湖"+"春风".repeat(500)+"雨天"));
            call(a,"search",new Class[0]);
            assertTrue(((Map<?,?>)field(a,"voiceCards")).isEmpty());
            set(a,"query","　 ");call(a,"render",new Class[0]);
            assertTrue(((Map<?,?>)field(a,"voiceCards")).isEmpty());
            set(a,"query","雨天 西湖");call(a,"render",new Class[0]);
            android.view.View results=(android.view.View)field(a,"content");
            assertNull(findView(results,"打开笔记详情"));assertNull(findView(results,"打开"));
            selectNoteMenu(results,"查看原文与历史版本");
            assertNull(field(a,"draftEditor"));
            assertEquals(id,field(a,"opened"));a.onBackPressed();
            assertTrue((Boolean)field(a,"searchMode"));
            assertEquals("雨天 西湖",field(a,"query"));
            assertTrue(((Map<?,?>)field(a,"voiceCards")).containsKey(id));
            a.onBackPressed();assertFalse((Boolean)field(a,"searchMode"));
        }
    }
    @Test public void editUndoRedoRetainSelectionAndAbandonLeavesOriginal()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();
            Store db=(Store)field(a,"store");long id=db.save(note("西湖春天"));
            call(a,"edit",new Class[]{Store.Note.class},db.get(id));
            android.widget.EditText editor=(android.widget.EditText)field(a,"draftEditor");
            editor.setSelection(2);editor.getText().insert(2,"的");
            assertTrue(findView((android.view.View)field(a,"pageLayer"),"撤销").performClick());
            assertEquals("西湖春天",editor.getText().toString());assertEquals(2,editor.getSelectionStart());
            assertTrue(findView((android.view.View)field(a,"pageLayer"),"重做").performClick());
            assertEquals("西湖的春天",editor.getText().toString());a.onBackPressed();
            assertEquals("西湖春天",db.get(id).body);assertEquals("西湖的春天",drafts.getString("draft_"+id,""));
        }
    }
    @Test public void insightReturnReopensSources()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();
            Store db=(Store)field(a,"store");long id=db.save(note("散步"));
            long article=db.insight(10,"# 回看\n正文 [笔记 "+id+"]");
            call(a,"showInsight",new Class[]{Store.Insight.class},db.insightById(article));
            android.view.View toggle=findView((android.view.View)field(a,"content"),"关联笔记 · 1 则，已折叠");
            assertNotNull(toggle);toggle.performClick();
            call(a,"showNote",new Class[]{long.class},id);a.onBackPressed();
            assertEquals(article,field(a,"insightArticleId"));
            assertNotNull(findView((android.view.View)field(a,"content"),"关联笔记 · 1 则，已展开"));
        }
    }


    /** Synthetic ZIP exported by 5.9.4, intentionally independent of the current writer. */
    @Test public void importsReal594Fixture()throws Exception{
        byte[] encoded=java.nio.file.Files.readAllBytes(new File(System.getProperty("pianyu.synthetic594")).toPath());
        assertEquals(2,restore(Base64.getMimeDecoder().decode(encoded)));assertTrue(warnings.isEmpty());
        assertEquals("西湖散步",target.get(1).body);assertTrue(target.get(1).starred);
        assertEquals("杭州旧档",target.get(1).original);assertEquals("杭州旧档",target.revisions(1).get(0));
        assertEquals("短途",new Knowledge(target).tags(1).get(0).name);
        assertEquals("自定义区间",target.latest(14).text);
        assertEquals(Long.valueOf(2),target.readingSources().get("bm_prior_tag"));
        SharedPreferences prefs=context.getSharedPreferences("restored",0);
        assertEquals("昨天没有写完",prefs.getString("draft_0",""));
        assertTrue(context.getSharedPreferences("pins",0).getBoolean("p_1",false));
        assertTrue(DraftState.read(prefs,"draft_0",null,new Knowledge(target),1).tags.isEmpty());
    }
    @Test public void unopenedAndUntouchedDraftDoesNotMaskTranscript()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();Store db=(Store)field(a,"store");
            Store.Note blank=note("");blank.audio="voice.wav";long id=db.save(blank);
            call(a,"edit",new Class[]{Store.Note.class},db.get(id));
            a.onBackPressed();
            assertFalse(drafts.contains("draft_"+id));
            assertTrue(db.setTranscriptIfCurrent(id,"","雨天"));
            call(a,"edit",new Class[]{Store.Note.class},db.get(id));
            assertEquals("雨天",((android.widget.EditText)field(a,"draftEditor")).getText().toString());
        }
    }
    @Test public void notebookQuickAddAndRecreateRetainContext()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();Knowledge k=(Knowledge)field(a,"knowledge");long book=k.addBook("旅行");
            call(a,"classify",new Class[]{long.class,long.class},book,0L);
            android.view.View add=findView((android.view.View)field(a,"header"),"新建");
            assertNotNull(add);add.performClick();
            android.widget.EditText e=(android.widget.EditText)field(a,"draftEditor");
            e.setText("今天去海边");e.setSelection(2);
            c.recreate();a=c.get();
            e=(android.widget.EditText)field(a,"draftEditor");
            assertNotNull(e);assertEquals("今天去海边",e.getText().toString());
            assertEquals(2,e.getSelectionStart());assertEquals(book,field(a,"draftBook"));
            call(a,"saveDraft",new Class[]{Store.Note.class,String.class,boolean.class},null,"draft_0",false);
            Store db=(Store)field(a,"store");assertEquals(1,db.notes(0,"",false,false,50,book,0).size());
        }
    }
    @Test public void pausedSpeedChoiceDoesNotStartPlayback()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();
            class Paused extends android.media.MediaPlayer {
                int calls;
                @Override public boolean isPlaying(){return false;}
                @Override public void setPlaybackParams(android.media.PlaybackParams p){calls++;}
            }
            Paused player=new Paused();
            set(a,"player",player);set(a,"playerReady",true);set(a,"playbackSpeed",1.5f);
            call(a,"applyPlayerSpeed",new Class[0]);assertEquals(0,player.calls);
        }
    }
    @Test public void lightAndDarkMetadataContrast(){
        assertTrue(PolishRules.contrast(DesignTokens.MUTED,DesignTokens.PAPER)>=4.5);
        assertTrue(PolishRules.contrast(DesignTokens.MUTED,DesignTokens.CARD)>=4.5);
        assertTrue(PolishRules.contrast(DesignTokens.D_MUTED,DesignTokens.D_PAPER)>=4.5);
        assertTrue(PolishRules.contrast(DesignTokens.D_MUTED,DesignTokens.D_CARD)>=4.5);
    }


    @Test public void delayedInsightCompletionCannotCloseEditor()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();
            context.getSharedPreferences("settings",0).edit().putString("secret","test-only").commit();
            java.util.concurrent.CountDownLatch hold=new java.util.concurrent.CountDownLatch(1);
            MainActivity.Work task=()->{if(!hold.await(5,java.util.concurrent.TimeUnit.SECONDS))throw new IOException("timeout");};
            Runnable unexpected=()->fail("late completion replaced editor");
            call(a,"runAI",new Class[]{MainActivity.Work.class,Runnable.class,boolean.class,Runnable.class},task,unexpected,true,unexpected);
            assertTrue((Boolean)field(a,"busy"));
            call(a,"edit",new Class[]{Store.Note.class},(Object)null);
            android.widget.EditText e=(android.widget.EditText)field(a,"draftEditor");e.setText("继续写");
            hold.countDown();
            waitForAi(a);
            assertSame(e,field(a,"draftEditor"));assertEquals("继续写",e.getText().toString());
            assertEquals("继续写",drafts.getString("draft_0",""));
        }
    }
    private void waitForAi(MainActivity a)throws Exception{
        for(int i=0;i<200&&(Boolean)field(a,"busy");i++){
            Thread.sleep(5);
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        }
        assertFalse((Boolean)field(a,"busy"));
    }
    @Test public void failureRequiresExplicitRetryAndKeepsQuestion()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();
            context.getSharedPreferences("settings",0).edit().putString("secret","test-only").commit();
            int[] calls={0};
            MainActivity.Work offline=()->{calls[0]++;throw new IOException("模拟离线");};
            Runnable retry=()->{
                try{call(a,"startQueryInsight",new Class[]{String.class,List.class},"今天去了哪里",Collections.emptyList());}
                catch(Exception e){throw new AssertionError(e);}
            };
            call(a,"runAI",new Class[]{MainActivity.Work.class,Runnable.class,boolean.class,Runnable.class},
                    offline,(Runnable)()->fail("failed request completed"),true,retry);
            waitForAi(a);assertEquals(1,calls[0]);
            android.app.AlertDialog dialog=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();
            assertNotNull(dialog);
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            android.app.AlertDialog confirm=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();
            assertNotSame(dialog,confirm);assertTrue(Shadows.shadowOf(confirm).getMessage().toString().contains("今天去了哪里"));
            assertEquals(1,calls[0]);assertFalse((Boolean)field(a,"busy"));
            confirm.dismiss();
        }
    }


    @Test @Config(sdk={26,35}) public void batchedTaxonomyMatchesSingleReadsAcrossChunks(){
        SQLiteDatabase db=source.getWritableDatabase();
        db.execSQL("WITH RECURSIVE seq(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM seq WHERE i<805)"
                +" INSERT INTO notes(id,created,updated,original,body,transcript,polished,audio,duration)"
                +" SELECT i,i,i,'原文','Abc中文'||i,'','','',0 FROM seq");
        db.execSQL("INSERT INTO tags(id,name,color,manual,locked) VALUES(1,'旧标签',3,1,1),(2,'一号X',4,0,0)");
        db.execSQL("INSERT INTO note_tags SELECT id,1,0 FROM notes WHERE id%2=0");
        db.execSQL("INSERT INTO note_tags SELECT id,2,1 FROM notes WHERE id%2=0");
        Knowledge k=new Knowledge(source);
        long book=k.addBook("备忘");
        k.move(400,book);
        List<Store.Note> notes=source.notes(0,"",false,false,0);
        Map<Long,Knowledge.CardInfo> page=k.loadPage(notes);
        assertEquals(805,page.size());
        for(long id:new long[]{1,2,399,400,401,402,800,804,805}){
            Knowledge.CardInfo info=page.get(id);
            assertEquals(k.book(id).id,info.book.id);
            assertEquals(k.book(id).name,info.book.name);
            List<Knowledge.Entry> expected=k.tags(id);
            assertEquals(expected.size(),info.tags.size());
            for(int i=0;i<expected.size();i++){
                Knowledge.Entry actual=info.tags.get(i),tag=expected.get(i);
                assertEquals(tag.id,actual.id);assertEquals(tag.manual,actual.manual);
                assertEquals(tag.name,actual.name);assertEquals(tag.locked,actual.locked);assertEquals(tag.color,actual.color);
            }
        }
        assertTrue(k.loadPage(Collections.emptyList()).isEmpty());
        assertEquals(400,source.notes(0,"ABC 中文400 一号x",false,false,5).get(0).id);
        Store.Note n=source.get(400);
        assertEquals(book,k.liveCard(n).book.id);
        k.move(400,1);assertEquals(1,k.liveCard(n).book.id);
        source.trash(400,true);assertNull(k.liveCard(n));
        assertEquals(2,k.loadPage(Collections.singletonList(n)).get(400L).tags.size());
    }

    @Test public void purgeRollbackProtectsDraftMediaLinksAndEarlierChunks()throws Exception{
        SQLiteDatabase db=source.getWritableDatabase();
        db.execSQL("WITH RECURSIVE seq(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM seq WHERE i<405)"
                +" INSERT INTO notes(id,created,updated,original,body,transcript,polished,audio,duration,deleted)"
                +" SELECT i,i,i,'原文','正文','','','',0,1 FROM seq");
        db.execSQL("INSERT INTO revisions(note,body,created) VALUES(1,?,0)",new Object[]{REF});
        db.execSQL("INSERT INTO weread_sources VALUES('book#1',1)");
        db.execSQL("INSERT INTO tasks(note,text,created) VALUES(1,'任务',1)");
        drafts.edit().putString("draft_1",REF).putString("context_draft_1","{}").commit();
        file(data,"images/"+IMG,new byte[]{1});
        db.execSQL("CREATE TRIGGER refuse BEFORE DELETE ON notes WHEN old.id=405 BEGIN SELECT RAISE(ABORT,'stop'); END");
        List<Long> ids=source.trashSnapshot();Collections.sort(ids);
        assertThrows(RuntimeException.class,()->source.purgeSelected(ids,data));
        assertEquals(405,source.trashSnapshot().size());
        assertEquals(1,source.tasks().size());assertEquals(1,source.readingSources().size());
        assertEquals(REF,source.revisions(1).get(0));
        assertTrue(new File(data,"images/"+IMG).isFile());assertTrue(drafts.contains("draft_1"));
        db.execSQL("DROP TRIGGER refuse");
        long later=source.save(note("之后删除的笔记"));source.trash(later,true);
        source.trash(2,false);
        assertEquals(404,source.purgeSelected(ids,data));
        assertTrue(source.isTrashed(later));assertNotNull(source.get(2));
        assertTrue(source.tasks().isEmpty());assertTrue(source.readingSources().isEmpty());
        assertFalse(new File(data,"images/"+IMG).exists());assertFalse(drafts.contains("draft_1"));
        assertFalse(drafts.contains("context_draft_1"));
    }

    @Test public void sharedHistoryAudioAndOtherTrashSurviveSinglePurge()throws Exception{
        file(data,"images/"+IMG,new byte[]{1});
        file(data,"audio/shared.wav",new byte[]{2});
        Store.Note first=note(REF);first.audio="shared.wav";
        Store.Note second=note("原稿");second.audio="shared.wav";
        long a=source.save(first),b=source.save(second);
        source.editBody(b,REF);source.editBody(b,"手记");
        source.trash(a,true);source.trash(b,true);
        source.purge(a,data);
        assertTrue(new File(data,"images/"+IMG).exists());assertTrue(new File(data,"audio/shared.wav").exists());
        assertEquals(Arrays.asList(REF,"原稿"),source.revisions(b));
        assertEquals(1,source.purgeTrash(data));
        assertFalse(new File(data,"images/"+IMG).exists());assertFalse(new File(data,"audio/shared.wav").exists());
        assertEquals(0,source.purgeTrash(data));
    }

    @Test public void historyOrderAndTrashPreservedThroughBackup()throws Exception{
        long first=source.save(note("甲")),second=source.save(note("乙"));
        source.editBody(first,"甲二");source.editBody(second,"乙二");
        source.editBody(first,"甲三");source.editBody(second,"乙三");
        source.trash(second,true);assertEquals(2,restore(export()));
        long live=target.notes(0,"",false,false,1).get(0).id;
        long trashed=target.notes(0,"",false,true,1).get(0).id;
        assertEquals(Arrays.asList("甲二","甲"),target.revisions(live));
        assertEquals(Arrays.asList("乙二","乙"),target.revisions(trashed));
    }

    @Test public void changesOnlyDispatchAfterSuccessfulOuterCommit(){
        SQLiteDatabase db=source.getWritableDatabase();
        int[] events={0};
        StoreChanges changes=new StoreChanges(()->{assertFalse(db.inTransaction());events[0]++;});
        for(int round=0;round<3;round++){
            try(StoreChanges.Write outer=changes.begin(db)){
                changes.changed();
                try(StoreChanges.Write inner=changes.begin(db)){
                    changes.changed();changes.changed();
                    if(round!=0)inner.success();
                }
                assertEquals(0,events[0]);
                if(round!=1)outer.success();
            }
        }
        assertEquals(1,events[0]);
        try(StoreChanges.Write readOnly=changes.begin(db)){readOnly.success();}
        assertEquals(1,events[0]);changes.changed();assertEquals(2,events[0]);
    }

    @Test public void starringKeepsExpandedHomeCardAndOtherViews()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        context.getSharedPreferences("appearance",0).edit().putBoolean("reduce_motion",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();Store db=(Store)field(a,"store");
            long id=db.save(note("这一段在列表中读完。\n".repeat(35)));
            long other=db.save(note("第二则"));
            call(a,"render",new Class[0]);
            Map<?,?> cards=(Map<?,?>)field(a,"voiceCards");
            Object old=cards.get(id),neighbor=cards.get(other);
            android.view.View card=(android.view.View)field(old,"card");
            assertTrue(findView(card,"展开全文").performClick());
            selectNoteMenu(card,"收藏笔记");
            assertTrue(db.get(id).starred);assertSame(old,cards.get(id));assertSame(neighbor,cards.get(other));
            assertNotNull(findView(card,"收起"));assertNull(findView(card,"打开"));assertNull(field(a,"draftEditor"));
            call(a,"filter",new Class[]{boolean.class,boolean.class},true,false);
            selectNoteMenu((android.view.View)field(cards.get(id),"card"),"取消收藏");
            assertFalse(db.get(id).starred);assertTrue(cards.isEmpty());
        }
    }

    @Test public void appendKeepsExistingCardsAndRechecksMovedBoundary()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        context.getSharedPreferences("appearance",0).edit().putBoolean("reduce_motion",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();Store db=(Store)field(a,"store");
            db.getWritableDatabase().execSQL("WITH RECURSIVE seq(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM seq WHERE i<102)"
                    +" INSERT INTO notes(id,created,updated,original,body,transcript,polished,audio,duration)"
                    +" SELECT i,i,i,'原文','手记'||i,'','','',0 FROM seq");
            call(a,"render",new Class[0]);
            Map<?,?> cards=(Map<?,?>)field(a,"voiceCards");
            android.view.View content=(android.view.View)field(a,"content");
            assertEquals(50,cards.size());
            Object top=cards.get(102L);assertNotNull(top);
            android.view.View more=findView(content,"加载更多");assertTrue(more.performClick());
            assertEquals(100,cards.size());assertSame(top,cards.get(102L));
            more.performClick();assertEquals(100,cards.size());
            long newer=db.save(note("分页前新增"));
            assertTrue(findView(content,"加载更多").performClick());
            assertEquals(103,cards.size());assertEquals(newer,cards.keySet().iterator().next());
            assertTrue(cards.containsKey(1L));assertNull(findView(content,"加载更多"));
        }
    }

    private File previewFile(String name,int w,int h)throws Exception{
        File f=new File(context.getCacheDir(),name);
        android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888);
        try(OutputStream out=new FileOutputStream(f)){
            assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));
        }
        return f;
    }
    @Test @Config(sdk={26,35}) public void imageRequestIgnoresOldFileAndReleasedView()throws Exception{
        NoteImageView.trim();
        try(org.robolectric.android.controller.ActivityController<android.app.Activity> c=Robolectric.buildActivity(android.app.Activity.class).setup()){
            android.app.Activity a=c.get();
            NoteImageView image=new NoteImageView(a);
            image.setAdjustViewBounds(true);
            a.setContentView(image);
            File first=previewFile("a.png",32,16),second=previewFile("b.png",15,30);
            android.graphics.Canvas canvas=new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(96,96,android.graphics.Bitmap.Config.ARGB_8888));
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            image.load(first,96,96);image.layout(0,0,96,96);image.draw(canvas);
            Object stale=field(image,"pending");assertNotNull(stale);
            image.load(second,96,96);image.draw(canvas);
            ((Runnable)stale).run();
            assertTrue((Boolean)field(stale,"cancelled"));
            for(int i=0;i<150&&!(Boolean)field(image,"loaded");i++){
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
                Thread.sleep(5);
            }
            assertTrue((Boolean)field(image,"loaded"));
            android.graphics.Bitmap displayed=((android.graphics.drawable.BitmapDrawable)image.getDrawable()).getBitmap();
            assertEquals(15,displayed.getWidth());assertEquals(30,displayed.getHeight());
            image.load(first,96,96);image.draw(canvas);
            Object pending=field(image,"pending");assertNotNull(pending);
            a.setContentView(new android.view.View(a));
            assertTrue((Boolean)field(pending,"cancelled"));
            assertFalse((Boolean)field(image,"loaded"));
            assertNull(field(image,"pending"));
        }finally{NoteImageView.trim();}
    }

    @Test public void editRetainsUnchangedParagraphGapsAndNormalizesInsertedLines(){
        android.text.SpannableStringBuilder text=new android.text.SpannableStringBuilder("甲\n乙\n丙");
        Class<android.text.style.LineHeightSpan> kind=android.text.style.LineHeightSpan.class;
        NoteParagraphSpacing.apply(text,1f);
        Object first=text.getSpans(1,2,kind)[0];
        text.insert(0,"开头");
        NoteParagraphSpacing.apply(text,1f);
        assertSame(first,text.getSpans(3,4,kind)[0]);
        assertEquals(2,text.getSpans(0,text.length(),kind).length);
        text.delete(4,text.length());NoteParagraphSpacing.apply(text,1f);
        assertEquals(0,text.getSpans(0,text.length(),kind).length);
        text.append("接续");NoteParagraphSpacing.apply(text,1f);
        assertEquals(1,text.getSpans(0,text.length(),kind).length);
    }

    @Test public void pendingPurgeSurvivesRotationAndDoesNotCloseAnotherEditor()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();Store db=(Store)field(a,"store");
            for(int pass=0;pass<2;pass++){
                long id=db.save(note("待删除"));db.trash(id,true);
                call(a,"openTrash",new Class[0]);
                java.util.concurrent.CountDownLatch gate=new java.util.concurrent.CountDownLatch(1);
                ((java.util.concurrent.ExecutorService)field(a,"worker")).execute(()->{
                    try{gate.await(10,java.util.concurrent.TimeUnit.SECONDS);}
                    catch(InterruptedException error){Thread.currentThread().interrupt();}
                });
                try{
                    call(a,"purgeConfirmed",new Class[]{long.class},0L);
                    Object job=field(a,"pendingPurge");assertNotNull(job);
                    if(pass==0){c.recreate();a=c.get();assertSame(job,field(a,"pendingPurge"));}
                    else{
                        a.onBackPressed();
                        call(a,"edit",new Class[]{Store.Note.class},(Object)null);
                        ((android.widget.EditText)field(a,"draftEditor")).setText("正在输入");
                    }
                }finally{gate.countDown();}
                for(int i=0;i<300&&field(a,"pendingPurge")!=null;i++){
                    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();Thread.sleep(5);
                }
                assertNull(field(a,"pendingPurge"));assertNull(db.get(id));
                if(pass==0){
                    assertTrue((Boolean)field(a,"trash"));
                    assertNull(findView((android.view.View)field(a,"content"),"笔记菜单"));
                }else assertEquals("正在输入",((android.widget.EditText)field(a,"draftEditor")).getText().toString());
            }
        }
    }

    @Test public void failedDraftCommitKeepsEditorOpen()throws Exception{
        context.getSharedPreferences("onboarding",0).edit().putBoolean("done",true).commit();
        try(org.robolectric.android.controller.ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
            MainActivity a=c.get();
            call(a,"edit",new Class[]{Store.Note.class},(Object)null);
            android.widget.EditText editor=(android.widget.EditText)field(a,"draftEditor");
            editor.setText("未写入磁盘");
            SharedPreferences failing=(SharedPreferences)java.lang.reflect.Proxy.newProxyInstance(
                    getClass().getClassLoader(),new Class<?>[]{SharedPreferences.class},(object,method,args)->{
                        if(!method.getName().equals("edit"))return method.invoke(drafts,args);
                        SharedPreferences.Editor delegate=drafts.edit();
                        return java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                                new Class<?>[]{SharedPreferences.Editor.class},(proxy,m,values)->{
                                    if(m.getName().equals("commit"))return false;
                                    Object result=m.invoke(delegate,values);
                                    return result==delegate?proxy:result;
                                });
                    });
            set(a,"drafts",failing);a.onBackPressed();
            assertSame(editor,field(a,"draftEditor"));assertEquals("未写入磁盘",editor.getText().toString());
            set(a,"drafts",drafts);a.onBackPressed();assertNull(field(a,"draftEditor"));
            assertEquals("未写入磁盘",drafts.getString("draft_0",""));
        }
    }
}
