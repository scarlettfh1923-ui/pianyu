package com.pianyu.notes;
import android.content.*;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.*;

/** Outbound-only Notion sync: root page -> notebook databases -> note database rows. */
final class NotionSync {
    interface Progress { void update(String message); }
    interface CancelSignal { boolean cancelled(); }
    static final class TitleBody {
        final String title, body;
        TitleBody(String title,String body){this.title=title;this.body=body;}
    }
    static final class SyncReport {
        int updated, skippedAudio, failed;
        boolean cancelled;
        final ArrayList<String> warnings=new ArrayList<>();
        String summary(){
            if(cancelled)return "同步已取消（已完成 "+updated+" 则）";
            StringBuilder sb=new StringBuilder();
            if(updated>0)sb.append("同步完成，更新 ").append(updated).append(" 则笔记");
            else sb.append("所有笔记均已是最新");
            if(skippedAudio>0)sb.append("（").append(skippedAudio).append(" 条录音超限已仅同步文字）");
            if(failed>0)sb.append("（").append(failed).append(" 则失败）");
            return sb.toString();
        }
        String detailLog(){
            StringBuilder sb=new StringBuilder(summary());
            for(String w:warnings)sb.append("\n• ").append(w);
            return sb.toString();
        }
    }
    private static final String API="https://api.notion.com/v1";
    private static final String NOTION_VERSION="2022-06-28";
    private static final long SINGLE_PART_LIMIT=20L*1024*1024;
    private static final int MULTI_PART_CHUNK=10*1024*1024;
    private static final int CONTENT_PROP_CHUNK=1800;
    private static final int CONTENT_PROP_MAX_CHUNKS=10;
    private static final ReentrantLock SYNC_LOCK=new ReentrantLock();
    private static final DateTimeFormatter TITLE_TIME_FMT=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm",Locale.ROOT);
    private static final Pattern UUID_HYPHEN=Pattern.compile("(?i)([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})");
    private static final Pattern HEX_32=Pattern.compile("(?i)([0-9a-f]{32})");
    private static final Pattern MD_HEADING=Pattern.compile("^#{1,6}\\s+(.+)$");
    private static final Pattern IMAGE_LINE=Pattern.compile("^!\\[([^\\]]*)\\]\\(pianyu-image://([a-f0-9-]{36}\\.(?:jpg|png|webp|gif|img))\\)$");
    private static final Pattern INLINE_TOKEN=Pattern.compile("(\\*\\*([^\\n*]+?)\\*\\*)|(\\*([^\\n*]+?)\\*)|(`([^\\n`]+?)`)|(\\[([^\\]\\n]+)\\]\\((https?://[^)\\s]+)\\))");
    private static final Pattern ORDERED_ITEM=Pattern.compile("^\\d+\\.\\s+(.*)$");

    private final Context appContext;
    private final NotionCredentials credentials;
    private final Store store;
    private final Knowledge knowledge;
    private final File audioDirectory;
    private final File imageDirectory;
    private final String revision;
    private CancelSignal cancellation=()->false;
    private boolean automatic;
    private boolean sendingAudio;
    interface Transport { JSONObject exchange(String method,String path,JSONObject body)throws Exception; }
    private final Transport transport;

    private void checkRequest()throws IOException{
        if(cancellation.cancelled()||Thread.currentThread().isInterrupted()
                ||!revision.equals(credentials.revision())||(automatic&&!credentials.autoSync()))
            throw new InterruptedIOException("已停止后续请求");
        if(((automatic&&credentials.autoSyncWifiOnly())||
               (sendingAudio&&credentials.audioSyncMode()==NotionCredentials.AUDIO_WIFI_ONLY))&&!isOnWifi())
            throw new IOException("等待 Wi-Fi 连接");
        if(sendingAudio&&credentials.audioSyncMode()==NotionCredentials.AUDIO_NEVER)
            throw new InterruptedIOException("录音同步已关闭");
    }

    NotionSync(Context context,Store s,Knowledge k){this(context,s,k,null);}
    NotionSync(Context context,Store s,Knowledge k,Transport transport){
        this.transport=transport;
        appContext=context.getApplicationContext();
        credentials=new NotionCredentials(appContext);
        revision=credentials.revision();
        store=s;knowledge=k;
        audioDirectory=new File(appContext.getFilesDir(),"audio");
        imageDirectory=new File(appContext.getFilesDir(),"images");
    }

    /** Extract a canonical 32-hex Notion page ID from a raw ID, UUID, or full Notion URL. */
    static String id(String input){
        if(input==null)return "";
        String s=input.trim();
        if(s.isEmpty())return "";
        int q=s.indexOf('?');if(q>=0)s=s.substring(0,q);
        int h=s.indexOf('#');if(h>=0)s=s.substring(0,h);
        Matcher um=UUID_HYPHEN.matcher(s);
        String found="";
        while(um.find())found=um.group(1).replace("-","");
        if(!found.isEmpty())return found.toLowerCase(Locale.ROOT);
        Matcher hm=HEX_32.matcher(s);
        while(hm.find())found=hm.group(1);
        return found.toLowerCase(Locale.ROOT);
    }

    /** Resolve Notion page title and effective body text according to user mapping preferences. */
    static TitleBody resolveTitleAndBody(Store.Note n,int titleMode,boolean dedupTitle){
        String raw=n==null||n.body==null?"":n.body.replace("\r\n","\n").replace('\r','\n');
        long ts=(n!=null&&n.created>0)?n.created:System.currentTimeMillis();
        String dateTitle=Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(TITLE_TIME_FMT);
        String[] lines=raw.split("\n",-1);
        int firstIdx=-1;
        for(int i=0;i<lines.length;i++){
            if(!lines[i].trim().isEmpty()){firstIdx=i;break;}
        }
        if(firstIdx<0)return new TitleBody(dateTitle,"");
        String firstLine=lines[firstIdx].trim();
        if(titleMode==NotionCredentials.TITLE_DATE_ONLY){
            return new TitleBody(dateTitle,raw.trim());
        }
        if(titleMode==NotionCredentials.TITLE_HEADING_OR_DATE){
            Matcher hm=MD_HEADING.matcher(firstLine);
            if(hm.matches()){
                String heading=hm.group(1).trim();
                if(heading.length()>60)heading=heading.substring(0,60);
                if(heading.isEmpty())heading=dateTitle;
                if(dedupTitle){
                    return new TitleBody(heading,remainingAfterLine(lines,firstIdx));
                }
                return new TitleBody(heading,raw.trim());
            }
            return new TitleBody(dateTitle,raw.trim());
        }
        // TITLE_FIRST_LINE
        String clean=firstLine.replaceFirst("^#{1,6}\\s+","").replaceFirst("^>\\s+","").replaceFirst("^[-*]\\s+(\\[[ xX]\\]\\s+)?","").trim();
        if(clean.isEmpty())clean=raw.replace('\n',' ').trim();
        if(clean.isEmpty())clean=dateTitle;
        if(clean.length()>60)clean=clean.substring(0,60);
        if(dedupTitle){
            String rest=remainingAfterLine(lines,firstIdx);
            return new TitleBody(clean,rest.isEmpty()?raw.trim():rest);
        }
        return new TitleBody(clean,raw.trim());
    }

    /** Extract clean plain text for the Notion「内容」rich_text property (strips internal image markers). */
    static String plainTextForProperty(String body){
        if(body==null||body.isEmpty())return "";
        String normalized=body.replace("\r\n","\n").replace('\r','\n');
        StringBuilder sb=new StringBuilder();
        int blankStreak=0;
        for(String rawLine:normalized.split("\n",-1)){
            String trimmed=rawLine.trim();
            if(IMAGE_LINE.matcher(trimmed).matches())continue;
            if(trimmed.isEmpty()){
                if(sb.length()>0&&blankStreak==0){sb.append('\n');blankStreak=1;}
                continue;
            }
            blankStreak=0;
            if(sb.length()>0&&sb.charAt(sb.length()-1)!='\n')sb.append('\n');
            sb.append(rawLine);
        }
        return sb.toString().trim();
    }

    private static JSONArray propertyRichText(String text) throws JSONException {
        JSONArray arr=new JSONArray();
        if(text==null||text.isEmpty())return arr;
        int maxLen=CONTENT_PROP_CHUNK*CONTENT_PROP_MAX_CHUNKS;
        String clipped=text.length()>maxLen?(text.substring(0,maxLen-1)+"…"):text;
        for(int pos=0;pos<clipped.length();pos+=CONTENT_PROP_CHUNK){
            String chunk=clipped.substring(pos,Math.min(pos+CONTENT_PROP_CHUNK,clipped.length()));
            arr.put(rich(chunk));
        }
        return arr;
    }

    private static String remainingAfterLine(String[] lines,int skipIdx){
        StringBuilder sb=new StringBuilder();
        boolean started=false;
        for(int i=skipIdx+1;i<lines.length;i++){
            if(!started&&lines[i].trim().isEmpty())continue;
            if(started)sb.append('\n');
            sb.append(lines[i]);
            started=true;
        }
        return sb.toString().trim();
    }

    private boolean isOnWifi(){
        try{
            ConnectivityManager cm=(ConnectivityManager)appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
            if(cm==null)return false;
            Network active=cm.getActiveNetwork();
            if(active==null)return false;
            NetworkCapabilities caps=cm.getNetworkCapabilities(active);
            return caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        }catch(Exception ignored){return false;}
    }

    /** Verify token and parent page accessibility; returns the Notion page title. */
    String testConnection() throws Exception {
        String token=credentials.token(),root=id(credentials.parent());
        if(token.isEmpty()||root.isEmpty())throw new IOException("请先填写有效的 Notion 集成密钥和父页面链接/ID");
        JSONObject page=request(token,"GET","/pages/"+root,null);
        if(page.optBoolean("archived")||page.optBoolean("in_trash"))throw new IOException("目标父页面在 Notion 中已被归档或删除");
        String title=extractPageTitle(page);
        credentials.parentTitle(title);
        return title;
    }

    private static String extractPageTitle(JSONObject page){
        JSONObject props=page.optJSONObject("properties");
        if(props!=null){
            Iterator<String> keys=props.keys();
            while(keys.hasNext()){
                JSONObject prop=props.optJSONObject(keys.next());
                if(prop!=null&&"title".equals(prop.optString("type"))){
                    JSONArray arr=prop.optJSONArray("title");
                    if(arr!=null){
                        StringBuilder sb=new StringBuilder();
                        for(int i=0;i<arr.length();i++)sb.append(arr.optJSONObject(i)!=null?arr.optJSONObject(i).optString("plain_text",""):"");
                        String t=sb.toString().trim();
                        if(!t.isEmpty())return t;
                    }
                }
            }
        }
        return "已连接的 Notion 页面";
    }

    static boolean isRunning(){return SYNC_LOCK.isLocked();}

    /** Non-blocking sync entry for background JobService; skips if another sync is active. */
    int trySync(Progress progress,CancelSignal cancel) throws Exception {
        if(!SYNC_LOCK.tryLock())return -1;
        try{
            automatic=true;
            SyncReport r=syncLocked(progress,cancel);
            return r.failed==0?r.updated:-1;
        }finally{automatic=false;SYNC_LOCK.unlock();}
    }

    int sync(Progress progress) throws Exception {
        return syncDetailed(progress,()->false).updated;
    }

    SyncReport syncDetailed(Progress progress,CancelSignal cancel) throws Exception {
        SYNC_LOCK.lock();
        try{return syncLocked(progress,cancel==null?()->false:cancel);}
        finally{SYNC_LOCK.unlock();}
    }

    private SyncReport syncLocked(Progress progress,CancelSignal cancel) throws Exception {
        cancellation=cancel;
        SyncReport report=new SyncReport();
        try{
            String token=credentials.token(),root=id(credentials.parent());
            if(token.isEmpty()||root.isEmpty())throw new IOException("请先填写有效的 Notion 集成密钥和父页面链接/ID");
            progress.update("正在验证 Notion 连接…");
            JSONObject rootPage=request(token,"GET","/pages/"+root,null);
            if(rootPage.optBoolean("archived")||rootPage.optBoolean("in_trash"))throw new IOException("目标父页面在 Notion 中已被归档或删除");
            credentials.parentTitle(extractPageTitle(rootPage));
            int titleMode=credentials.titleMode();
            int contentMode=credentials.contentMode();
            boolean dedupTitle=credentials.dedupTitleFromBody();
            boolean includeOrigin=credentials.includeOriginToggle();
            int audioMode=credentials.audioSyncMode();
            boolean allowAudioUpload=(audioMode==NotionCredentials.AUDIO_ALWAYS)||(audioMode==NotionCredentials.AUDIO_WIFI_ONLY&&isOnWifi());
            String configKey=credentials.mappingConfigKey();

            List<Knowledge.Entry> allBooks=knowledge.books();
            List<Knowledge.Entry> books=new ArrayList<>();
            for(Knowledge.Entry book:allBooks){
                if(credentials.isBookSynced(book.id))books.add(book);
            }
            Map<Long,List<Store.Note>> notesByBook=new LinkedHashMap<>();
            int totalNotes=0;
            for(Knowledge.Entry book:books){
                List<Store.Note> list=store.notes(0,"",false,false,0,book.id,0);
                notesByBook.put(book.id,list);
                totalNotes+=list.size();
            }
            int scanned=0, consecutiveNetErrors=0;
            for(Knowledge.Entry book:books){
                if(cancel.cancelled()){report.cancelled=true;break;}
                List<Store.Note> notes=notesByBook.get(book.id);
                if(notes==null)continue;
                progress.update("正在检查 "+book.name+"（"+scanned+" / "+totalNotes+"）");
                String database=ensureDatabase(token,root,book);
                boolean richSchema=credentials.prefs().getBoolean("notion_db_schema_v2_"+database,false);
                boolean hasContentProp=credentials.prefs().getBoolean("notion_db_schema_v3_"+database,false);
                for(Store.Note note:notes){
                    if(cancel.cancelled()){report.cancelled=true;break;}
                    scanned++;
                    String noteKey="notion_row_v1_"+database+"_"+note.id;
                    Knowledge.CardInfo current=knowledge.liveCard(note);
                    if(current==null||current.book.id!=book.id)continue;
                    List<Knowledge.Entry> tags=current.tags;
                    String audioDigest=(!allowAudioUpload||note.audio.isEmpty())?"":fileDigest(new File(audioDirectory,note.audio));
                    String sigAudioToken=audioMode==NotionCredentials.AUDIO_NEVER
                        ?"disabled"
                        :((!allowAudioUpload&&!note.audio.isEmpty())?"deferred:"+note.audio:audioDigest);
                    String signature=signature(configKey,book.id,note,tags,sigAudioToken,includeOrigin,hasContentProp);
                    String page=credentials.prefs().getString(noteKey,"");
                    if(!page.isEmpty()&&signature.equals(credentials.prefs().getString(noteKey+"_signature","")))continue;
                    TitleBody tb=resolveTitleAndBody(note,titleMode,dedupTitle);
                    progress.update("正在同步 "+book.name+"（"+scanned+" / "+totalNotes+"）");
                    try{
                        boolean audioSkipped=syncSingleNote(token,database,noteKey,page,note,tb,tags,audioDigest,allowAudioUpload,audioMode==NotionCredentials.AUDIO_NEVER,includeOrigin,richSchema,hasContentProp,contentMode);
                        SharedPreferences.Editor ed=credentials.prefs().edit()
                            .putString(noteKey+"_signature",signature);
                        if(allowAudioUpload){
                            ed.putString(noteKey+"_audio_hash",audioSkipped?"":audioDigest);
                        }else if(audioMode==NotionCredentials.AUDIO_NEVER){
                            ed.remove(noteKey+"_audio_hash");
                        }
                        if(!ed.commit())throw new IOException("无法保存同步状态");
                        if(!store.isTrashed(note.id)&&knowledge.book(note.id).id==book.id)
                            archiveOtherNotebookRows(token,root,note.id,noteKey);
                        report.updated++;
                        consecutiveNetErrors=0;
                        try{Thread.sleep(180L);}catch(InterruptedException ie){Thread.currentThread().interrupt();report.cancelled=true;break;}
                        if(audioSkipped){
                            report.skippedAudio++;
                            report.warnings.add("笔记「"+tb.title+"」录音超过 Notion 工作区大小限制，已仅同步正文");
                        }
                    }catch(NotionHttpException authOrFatal){
                        if(authOrFatal.status==401||authOrFatal.status==403)throw authOrFatal;
                        report.failed++;
                        report.warnings.add("笔记「"+tb.title+"」同步失败："+authOrFatal.getMessage());
                    }catch(InterruptedIOException stopped){
                        if(cancel.cancelled()||!revision.equals(credentials.revision())){report.cancelled=true;break;}
                        throw stopped;
                    }catch(IOException netEx){
                        report.failed++;
                        consecutiveNetErrors++;
                        report.warnings.add("笔记「"+tb.title+"」同步失败："+friendlyError(netEx));
                        if(consecutiveNetErrors>=3)throw new IOException("连续 3 次连接 Notion 失败，已暂停本次同步（已成功同步 "+report.updated+" 则），请检查网络或 VPN 后重试",netEx);
                    }
                }
            }
            if(!report.cancelled&&credentials.archiveOnTrash())archiveTrashedNotes(token,root);
            if(report.cancelled)credentials.recordFailure("已停止同步",report.detailLog());
            else if(report.failed>0)credentials.recordFailure("部分笔记同步失败（"+report.failed+" 则）",report.detailLog());
            else credentials.recordSuccess(report.updated,report.detailLog());
            return report;
        }catch(Exception ex){
            if(cancel.cancelled()||!revision.equals(credentials.revision())){
                report.cancelled=true;
                return report;
            }
            String msg=friendlyError(ex);
            credentials.recordFailure(msg,msg);
            if(ex instanceof IOException&&msg.equals(ex.getMessage()))throw ex;
            throw new IOException(msg,ex);
        }
    }

    private String ensureDatabase(String token,String root,Knowledge.Entry book) throws Exception {
        String dbKey="notion_db_v1_"+root+"_"+book.id;
        String database=credentials.prefs().getString(dbKey,"");
        if(!database.isEmpty()){
            // Check cached database validity & sync title/schema upgrades (v2: dates/star, v3: 内容 rich_text).
            boolean needV2=!credentials.prefs().getBoolean("notion_db_schema_v2_"+database,false);
            boolean needV3=!credentials.prefs().getBoolean("notion_db_schema_v3_"+database,false);
            String lastName=credentials.prefs().getString("notion_db_name_"+database,"");
            boolean renamed=!book.name.equals(lastName);
            if(needV2||needV3||renamed){
                try{
                    JSONObject patch=new JSONObject();
                    if(renamed)patch.put("title",new JSONArray().put(rich(book.name)));
                    if(needV2||needV3){
                        JSONObject props=new JSONObject();
                        if(needV2){
                            props.put("创建时间",new JSONObject().put("date",new JSONObject()));
                            props.put("更新时间",new JSONObject().put("date",new JSONObject()));
                            props.put("收藏",new JSONObject().put("checkbox",new JSONObject()));
                        }
                        if(needV3){
                            props.put("内容",new JSONObject().put("rich_text",new JSONObject()));
                        }
                        patch.put("properties",props);
                    }
                    request(token,"PATCH","/databases/"+database,patch);
                    SharedPreferences.Editor ed=credentials.prefs().edit().putString("notion_db_name_"+database,book.name);
                    if(needV2)ed.putBoolean("notion_db_schema_v2_"+database,true);
                    if(needV3)ed.putBoolean("notion_db_schema_v3_"+database,true);
                    ed.commit();
                }catch(NotionHttpException e){
                    if(e.isGone()){
                        // Database was manually deleted or archived in Notion; recreate cleanly.
                        clearDatabaseMappings(database,dbKey);
                        database="";
                    }else if(needV2||needV3){
                        // Non-fatal schema upgrade rejection (e.g. user customized column types): probe actual schema safely.
                        probeExistingSchema(token,database);
                    }else throw e;
                }
            }
        }
        if(database.isEmpty()){
            database=createDatabase(token,root,book.name);
            credentials.prefs().edit()
                .putString(dbKey,database)
                .putString("notion_db_name_"+database,book.name)
                .putBoolean("notion_db_schema_v2_"+database,true)
                .putBoolean("notion_db_schema_v3_"+database,true)
                .commit();
        }
        return database;
    }

    private void probeExistingSchema(String token,String database){
        try{
            JSONObject db=request(token,"GET","/databases/"+database,null);
            JSONObject props=db.optJSONObject("properties");
            if(props==null)return;
            JSONObject contentCol=props.optJSONObject("内容");
            boolean hasContent=contentCol!=null&&"rich_text".equals(contentCol.optString("type"));
            boolean hasV2=props.has("创建时间")&&props.has("更新时间")&&props.has("收藏");
            credentials.prefs().edit()
                .putBoolean("notion_db_schema_v2_"+database,hasV2)
                .putBoolean("notion_db_schema_v3_"+database,hasContent)
                .commit();
        }catch(Exception ignored){}
    }

    private void clearDatabaseMappings(String database,String dbKey){
        SharedPreferences.Editor ed=credentials.prefs().edit()
            .remove(dbKey)
            .remove("notion_db_name_"+database)
            .remove("notion_db_schema_v2_"+database)
            .remove("notion_db_schema_v3_"+database);
        String prefix="notion_row_v1_"+database+"_";
        for(String key:credentials.prefs().getAll().keySet()){
            if(key.startsWith(prefix))ed.remove(key);
        }
        ed.commit();
    }

    boolean syncSingleNote(String token,String database,String noteKey,String existingPage,Store.Note note,TitleBody tb,List<Knowledge.Entry> tags,String audioDigest,boolean allowAudioUpload,boolean stripAudio,boolean includeOrigin,boolean richSchema,boolean hasContentProp,int contentMode) throws Exception {
        boolean writeContentProp=hasContentProp&&contentMode!=NotionCredentials.CONTENT_BODY_ONLY;
        boolean writeBodyText=(contentMode!=NotionCredentials.CONTENT_PROP_ONLY)||!hasContentProp;
        String propText=writeContentProp?plainTextForProperty(tb.body):"";
        JSONObject props=rowProperties(tb.title,propText,tags,note,richSchema,hasContentProp,writeContentProp);
        String page=existingPage;
        String ownedKey=noteKey+"_owned";
        JSONObject owned=readOwned(ownedKey);
        List<ChildBlock> oldBlocks=Collections.emptyList();
        boolean reuseAudio=false;
        if(!page.isEmpty()){
            try{
                request(token,"PATCH","/pages/"+page,new JSONObject().put("properties",props));
                oldBlocks=listChildren(token,page);
                if(!stripAudio){
                    String prevAudioHash=credentials.prefs().getString(noteKey+"_audio_hash","");
                    boolean hashMatches=!audioDigest.isEmpty()&&audioDigest.equals(prevAudioHash);
                    boolean keepDeferredAudio=!allowAudioUpload&&!prevAudioHash.isEmpty();
                    if(hashMatches||keepDeferredAudio){
                        for(ChildBlock b:oldBlocks)if("audio".equals(b.type)&&b.unchanged(owned)){reuseAudio=true;break;}
                    }
                }
            }catch(NotionHttpException e){
                if(e.isGone()){
                    // Remote page was deleted or archived in Notion: recreate it cleanly.
                    credentials.prefs().edit().remove(noteKey).remove(noteKey+"_signature").remove(noteKey+"_audio_hash").commit();
                    page="";oldBlocks=Collections.emptyList();reuseAudio=false;owned=new JSONObject();
                }else throw e;
            }
        }
        String audioUpload="";
        boolean audioSkipped=false;
        if(allowAudioUpload&&!note.audio.isEmpty()&&!reuseAudio){
            try{sendingAudio=true;audioUpload=uploadAudio(token,note.audio);}
            catch(NotionHttpException e){
                if(e.status==413){audioSkipped=true;}
                else throw e;
            }finally{sendingAudio=false;}
        }
        if(page.isEmpty()){
            page=createDatabaseRow(token,database,props);
            owned=new JSONObject();
            if(!credentials.prefs().edit().putString(noteKey,page).remove(ownedKey).commit())
                throw new IOException("无法保存 Notion 页面映射");
        }
        // Persist ownership after each acknowledged batch, before deleting anything.
        // Legacy and manually edited blocks are never inferred from order or content.
        List<JSONObject> newBlocks=buildBlocks(token,note,tb.body,audioUpload,audioSkipped,includeOrigin,writeBodyText);
        appendBlocks(token,page,newBlocks,ownedKey,owned);
        for(ChildBlock old:oldBlocks){
            if(!old.unchanged(owned))continue;
            if(reuseAudio&&"audio".equals(old.type))continue;
            try{request(token,"DELETE","/blocks/"+old.id,null);}
            catch(NotionHttpException ignored){if(!ignored.isGone())throw ignored;}
            owned.remove(old.id);
        }
        saveOwned(ownedKey,owned);
        return audioSkipped;
    }

    private JSONObject readOwned(String key){
        try{return new JSONObject(credentials.prefs().getString(key,"{}"));}
        catch(JSONException invalid){return new JSONObject();}
    }
    private void saveOwned(String key,JSONObject owned)throws IOException{
        if(!credentials.prefs().edit().putString(key,owned.toString()).commit())
            throw new IOException("无法持久化块归属，已停止清理旧内容");
    }

    private static final class ChildBlock {
        final String id,type,edited;
        final boolean nested;
        ChildBlock(JSONObject obj)throws JSONException{
            id=obj.getString("id");type=obj.optString("type","");
            edited=obj.optString("last_edited_time","");
            nested=obj.optBoolean("has_children",true);
        }
        boolean unchanged(JSONObject owned){
            return !nested&&!edited.isEmpty()&&edited.equals(owned.optString(id,""));
        }
    }

    private List<ChildBlock> listChildren(String token,String page) throws Exception {
        ArrayList<ChildBlock> out=new ArrayList<>();
        String cursor="";
        do{
            JSONObject response=request(token,"GET","/blocks/"+page+"/children?page_size=100"+(cursor.isEmpty()?"":"&start_cursor="+URLEncoder.encode(cursor,"UTF-8")),null);
            JSONArray children=response.getJSONArray("results");
            for(int i=0;i<children.length();i++){
                JSONObject item=children.getJSONObject(i);
                out.add(new ChildBlock(item));
            }
            if(!response.optBoolean("has_more"))break;
            String next=response.optString("next_cursor","");
            if(next.isEmpty()||next.equals(cursor))throw new IOException("Notion 分页不完整");
            cursor=next;
        }while(!cursor.isEmpty());
        return out;
    }

    private boolean canArchive(String token,String page,String key)throws Exception{
        if(!credentials.prefs().contains(key+"_owned"))return false;
        JSONObject owned=readOwned(key+"_owned");
        for(ChildBlock block:listChildren(token,page))if(!block.unchanged(owned))return false;
        return true;
    }

    private void archiveOtherNotebookRows(String token,String root,long noteId,String keepKey) throws Exception {
        String suffix="_"+noteId;
        Map<String,?> all=credentials.prefs().getAll();
        for(Map.Entry<String,?> item:all.entrySet()){
            String key=item.getKey();
            if(key.equals(keepKey)||!key.startsWith("notion_row_v1_")||!key.endsWith(suffix))continue;
            String db=key.substring("notion_row_v1_".length(),key.length()-suffix.length());
            if(!databaseBelongsToRoot(all,root,db))continue;
            String page=item.getValue() instanceof String?(String)item.getValue():"";
            if(page.isEmpty())continue;
            try{
                if(!canArchive(token,page,key))continue;
                request(token,"PATCH","/pages/"+page,new JSONObject().put("archived",true));
            }
            catch(NotionHttpException e){if(!e.isGone())throw e;}
            credentials.prefs().edit().remove(key).remove(key+"_signature").remove(key+"_audio_hash").remove(key+"_owned").commit();
        }
    }

    private void archiveTrashedNotes(String token,String root) throws Exception {
        for(Store.Note note:store.notes(0,"",false,true,0)){
            if(credentials.isBookSynced(knowledge.book(note.id).id)&&store.isTrashed(note.id))
                archiveMappedNote(token,root,note.id);
        }
    }

    private void archiveMappedNote(String token,String root,long noteId) throws Exception {
        String suffix="_"+noteId;
        Map<String,?> all=credentials.prefs().getAll();
        for(Map.Entry<String,?> item:all.entrySet()){
            String key=item.getKey();
            if(!key.startsWith("notion_row_v1_")||!key.endsWith(suffix))continue;
            String db=key.substring("notion_row_v1_".length(),key.length()-suffix.length());
            if(!databaseBelongsToRoot(all,root,db))continue;
            String page=item.getValue() instanceof String?(String)item.getValue():"";
            if(page.isEmpty())continue;
            try{
                if(!canArchive(token,page,key))continue;
                request(token,"PATCH","/pages/"+page,new JSONObject().put("archived",true));
            }
            catch(NotionHttpException e){if(!e.isGone())throw e;}
            credentials.prefs().edit().remove(key).remove(key+"_signature").remove(key+"_audio_hash").remove(key+"_owned").commit();
        }
    }

    private boolean databaseBelongsToRoot(Map<String,?> all,String root,String database){
        for(Map.Entry<String,?> item:all.entrySet()){
            if(item.getKey().startsWith("notion_db_v1_"+root+"_")&&database.equals(item.getValue())){
                try{return credentials.isBookSynced(Long.parseLong(item.getKey().substring(item.getKey().lastIndexOf('_')+1)));}
                catch(NumberFormatException invalid){return false;}
            }
        }
        return false;
    }

    private static JSONObject rich(String text) throws JSONException {
        return new JSONObject().put("type","text").put("text",new JSONObject().put("content",text));
    }

    private static JSONObject extraSchemaProperties() throws JSONException {
        return new JSONObject()
            .put("内容",new JSONObject().put("rich_text",new JSONObject()))
            .put("创建时间",new JSONObject().put("date",new JSONObject()))
            .put("更新时间",new JSONObject().put("date",new JSONObject()))
            .put("收藏",new JSONObject().put("checkbox",new JSONObject()));
    }

    private String createDatabase(String token,String parent,String title) throws Exception {
        JSONObject schema=extraSchemaProperties()
            .put("名称",new JSONObject().put("title",new JSONObject()))
            .put("标签",new JSONObject().put("multi_select",new JSONObject()));
        JSONObject body=new JSONObject().put("parent",new JSONObject().put("type","page_id").put("page_id",parent))
            .put("title",new JSONArray().put(rich(title)))
            .put("properties",schema);
        return request(token,"POST","/databases",body).getString("id");
    }

    private static String isoTime(long epochMillis){
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toOffsetDateTime().toString();
    }

    private static JSONObject rowProperties(String title,String contentText,List<Knowledge.Entry> tags,Store.Note note,boolean richSchema,boolean hasContentProp,boolean writeContentProp) throws Exception {
        JSONArray selections=new JSONArray();Set<String> unique=new LinkedHashSet<>();
        for(Knowledge.Entry tag:tags){
            if(tag.name==null)continue;
            // Notion multi_select option names must not contain commas.
            String clean=tag.name.trim().replace(',','，');
            if(!clean.isEmpty())unique.add(clean);
        }
        for(String name:unique)selections.put(new JSONObject().put("name",name));
        JSONObject props=new JSONObject()
            .put("名称",new JSONObject().put("title",new JSONArray().put(rich(title))))
            .put("标签",new JSONObject().put("multi_select",selections));
        if(hasContentProp){
            props.put("内容",new JSONObject().put("rich_text",writeContentProp?propertyRichText(contentText):new JSONArray()));
        }
        if(richSchema){
            if(note.created>0)props.put("创建时间",new JSONObject().put("date",new JSONObject().put("start",isoTime(note.created))));
            if(note.updated>0)props.put("更新时间",new JSONObject().put("date",new JSONObject().put("start",isoTime(note.updated))));
            props.put("收藏",new JSONObject().put("checkbox",note.starred));
        }
        return props;
    }

    private String createDatabaseRow(String token,String database,JSONObject props) throws Exception {
        JSONObject body=new JSONObject().put("parent",new JSONObject().put("type","database_id").put("database_id",database))
            .put("properties",props);
        return request(token,"POST","/pages",body).getString("id");
    }

    private String fileDigest(File file) throws Exception {
        if(file==null||!file.isFile()||!file.canRead())return "";
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(file)){
            byte[] buf=new byte[16384];int n;
            while((n=in.read(buf))!=-1)digest.update(buf,0,n);
        }
        return file.length()+":"+hex(digest.digest());
    }

    private String signature(String configKey,long bookId,Store.Note note,List<Knowledge.Entry> tags,String sigAudioToken,boolean includeOrigin,boolean hasContentProp) throws Exception {
        StringBuilder data=new StringBuilder()
            .append("v4\n").append(configKey).append('|').append(hasContentProp?1:0).append('\n').append(bookId).append('\n')
            .append(note.created).append('\n').append(note.updated).append('\n')
            .append(note.starred).append('\n')
            .append(note.body).append('\n')
            .append(note.audio).append('|').append(sigAudioToken).append('\n');
        if(includeOrigin){
            data.append("orig:").append(note.original==null?"":note.original).append('\n')
                .append("tr:").append(note.transcript==null?"":note.transcript).append('\n');
        }
        ArrayList<String> tagTokens=new ArrayList<>();
        for(Knowledge.Entry tag:tags)tagTokens.add(tag.id+":"+tag.name);
        Collections.sort(tagTokens);
        for(String t:tagTokens)data.append(t).append('\n');
        List<String> images=new ArrayList<>(NoteImages.referenced(note.body));
        Collections.sort(images);
        for(String img:images){
            File f=new File(imageDirectory,img);
            data.append("img:").append(img).append('|').append(fileDigest(f)).append('\n');
        }
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        return hex(digest.digest(data.toString().getBytes(StandardCharsets.UTF_8)));
    }

    private static String hex(byte[] bytes){
        StringBuilder out=new StringBuilder(bytes.length*2);
        for(byte value:bytes)out.append(String.format(Locale.ROOT,"%02x",value&255));
        return out.toString();
    }

    /** Convert Markdown note text + inline images + audio + optional original toggle into native Notion block objects. */
    private List<JSONObject> buildBlocks(String token,Store.Note note,String effectiveBody,String audioUpload,boolean audioSkipped,boolean includeOrigin,boolean writeBodyText) throws Exception {
        String body=effectiveBody==null?"":effectiveBody.replace("\r\n","\n").replace('\r','\n');
        ArrayList<JSONObject> blocks=new ArrayList<>();
        if(!audioUpload.isEmpty()){
            blocks.add(new JSONObject().put("object","block").put("type","audio")
                .put("audio",new JSONObject().put("type","file_upload").put("file_upload",new JSONObject().put("id",audioUpload))));
        }
        String[] lines=body.split("\n",-1);
        boolean inCode=false;
        String codeLang="plain text";
        StringBuilder codeBuf=new StringBuilder();
        for(String rawLine:lines){
            String trimmed=rawLine.trim();
            if(writeBodyText&&trimmed.startsWith("```")){
                if(!inCode){
                    inCode=true;
                    codeLang=normalizeCodeLang(trimmed.substring(3).trim());
                    codeBuf.setLength(0);
                }else{
                    inCode=false;
                    addCodeBlocks(blocks,codeBuf.toString(),codeLang);
                }
                continue;
            }
            if(inCode){
                if(codeBuf.length()>0)codeBuf.append('\n');
                codeBuf.append(rawLine);
                continue;
            }
            if(trimmed.isEmpty()){
                continue;
            }
            Matcher imgMatcher=IMAGE_LINE.matcher(trimmed);
            if(imgMatcher.matches()){
                String imgName=imgMatcher.group(2);
                File imgFile=new File(imageDirectory,imgName);
                if(NoteImages.validFile(imgFile,imgName)){
                    try{
                        String uploadId=uploadImage(token,imgFile,imgName);
                        blocks.add(new JSONObject().put("object","block").put("type","image")
                            .put("image",new JSONObject().put("type","file_upload").put("file_upload",new JSONObject().put("id",uploadId))));
                        continue;
                    }catch(NotionHttpException imgHttp){
                        if(imgHttp.status==413)throw new IOException("图片超过 Notion 单文件大小限制："+imgName,imgHttp);
                        throw imgHttp;
                    }
                }
            }
            if(!writeBodyText)continue;
            if(trimmed.equals("---")||trimmed.equals("***")||trimmed.equals("___")){
                blocks.add(new JSONObject().put("object","block").put("type","divider").put("divider",new JSONObject()));
            }else if(rawLine.startsWith("### ")){
                addRichBlocks(blocks,"heading_3",rawLine.substring(4),null);
            }else if(rawLine.startsWith("## ")){
                addRichBlocks(blocks,"heading_2",rawLine.substring(3),null);
            }else if(rawLine.startsWith("# ")){
                addRichBlocks(blocks,"heading_1",rawLine.substring(2),null);
            }else if(rawLine.startsWith("- [x] ")||rawLine.startsWith("- [X] ")){
                addRichBlocks(blocks,"to_do",rawLine.substring(6),Boolean.TRUE);
            }else if(rawLine.startsWith("- [ ] ")){
                addRichBlocks(blocks,"to_do",rawLine.substring(6),Boolean.FALSE);
            }else if(rawLine.startsWith("- ")||rawLine.startsWith("* ")){
                addRichBlocks(blocks,"bulleted_list_item",rawLine.substring(2),null);
            }else if(rawLine.startsWith("> ")){
                addRichBlocks(blocks,"quote",rawLine.substring(2),null);
            }else{
                Matcher om=ORDERED_ITEM.matcher(rawLine);
                if(om.matches())addRichBlocks(blocks,"numbered_list_item",om.group(1),null);
                else addRichBlocks(blocks,"paragraph",rawLine,null);
            }
        }
        if(writeBodyText&&inCode&&codeBuf.length()>0)addCodeBlocks(blocks,codeBuf.toString(),codeLang);
        if(includeOrigin){
            String fullBody=note.body==null?"":note.body.trim();
            String tr=note.transcript==null?"":note.transcript.trim();
            String orig=note.original==null?"":note.original.trim();
            if(!tr.isEmpty()&&!tr.equals(fullBody)){
                addOriginToggle(blocks,"原始语音转写",tr);
            }else if(!orig.isEmpty()&&!orig.equals(fullBody)){
                addOriginToggle(blocks,"润色前原文",orig);
            }
        }
        if(audioSkipped){
            addRichBlocks(blocks,"paragraph","*（原始录音超过 Notion 工作区单文件大小限制，已仅同步文字内容）*",null);
        }
        return blocks;
    }

    private static void addOriginToggle(List<JSONObject> out,String heading,String text) throws JSONException {
        ArrayList<JSONObject> children=new ArrayList<>();
        String normalized=text.replace("\r\n","\n").replace('\r','\n');
        for(String line:normalized.split("\n")){
            if(line.trim().isEmpty())continue;
            addRichBlocks(children,"paragraph",line,null);
            if(children.size()>=90)break;
        }
        if(children.isEmpty())return;
        JSONArray childArr=new JSONArray();
        for(JSONObject c:children)childArr.put(c);
        JSONObject toggle=new JSONObject()
            .put("rich_text",new JSONArray().put(rich(heading)))
            .put("children",childArr);
        out.add(new JSONObject().put("object","block").put("type","divider").put("divider",new JSONObject()));
        out.add(new JSONObject().put("object","block").put("type","toggle").put("toggle",toggle));
    }

    private static String normalizeCodeLang(String lang){
        if(lang==null||lang.isEmpty())return "plain text";
        String l=lang.toLowerCase(Locale.ROOT);
        switch(l){
            case "java":case "kotlin":case "python":case "javascript":case "typescript":case "json":
            case "xml":case "html":case "css":case "bash":case "shell":case "sql":case "markdown":
            case "yaml":case "go":case "rust":case "swift":case "c":case "c++":case "c#":return l;
            case "js":return "javascript";
            case "ts":return "typescript";
            case "py":return "python";
            case "sh":return "bash";
            case "md":return "markdown";
            case "yml":return "yaml";
            default:return "plain text";
        }
    }

    private static void addCodeBlocks(List<JSONObject> out,String content,String lang) throws JSONException {
        if(content.isEmpty())content=" ";
        for(int pos=0;pos<content.length();pos+=1800){
            String chunk=content.substring(pos,Math.min(pos+1800,content.length()));
            out.add(new JSONObject().put("object","block").put("type","code")
                .put("code",new JSONObject().put("rich_text",new JSONArray().put(rich(chunk))).put("language",lang)));
        }
    }

    private static void addRichBlocks(List<JSONObject> out,String type,String text,Boolean checked) throws JSONException {
        List<JSONObject> items=parseInlineRichText(text);
        if(items.isEmpty())items.add(rich(" "));
        for(int i=0;i<items.size();i+=90){
            JSONArray batch=new JSONArray();
            for(int j=i;j<Math.min(i+90,items.size());j++)batch.put(items.get(j));
            JSONObject payload=new JSONObject().put("rich_text",batch);
            if(checked!=null)payload.put("checked",checked.booleanValue());
            out.add(new JSONObject().put("object","block").put("type",type).put(type,payload));
        }
    }

    private static List<JSONObject> parseInlineRichText(String text) throws JSONException {
        ArrayList<JSONObject> out=new ArrayList<>();
        if(text==null||text.isEmpty())return out;
        Matcher m=INLINE_TOKEN.matcher(text);
        int cursor=0;
        while(m.find()){
            if(m.start()>cursor)appendChunkedRich(out,text.substring(cursor,m.start()),false,false,false,null);
            if(m.group(2)!=null)appendChunkedRich(out,m.group(2),true,false,false,null);
            else if(m.group(4)!=null)appendChunkedRich(out,m.group(4),false,true,false,null);
            else if(m.group(6)!=null)appendChunkedRich(out,m.group(6),false,false,true,null);
            else if(m.group(8)!=null)appendChunkedRich(out,m.group(8),false,false,false,m.group(9));
            cursor=m.end();
        }
        if(cursor<text.length())appendChunkedRich(out,text.substring(cursor),false,false,false,null);
        return out;
    }

    private static void appendChunkedRich(List<JSONObject> out,String text,boolean bold,boolean italic,boolean code,String link) throws JSONException {
        for(int pos=0;pos<text.length();pos+=1800){
            String chunk=text.substring(pos,Math.min(pos+1800,text.length()));
            JSONObject textObj=new JSONObject().put("content",chunk);
            if(link!=null&&!link.isEmpty())textObj.put("link",new JSONObject().put("url",link));
            JSONObject item=new JSONObject().put("type","text").put("text",textObj);
            if(bold||italic||code){
                JSONObject ann=new JSONObject();
                if(bold)ann.put("bold",true);
                if(italic)ann.put("italic",true);
                if(code)ann.put("code",true);
                item.put("annotations",ann);
            }
            out.add(item);
        }
    }

    private void appendBlocks(String token,String page,List<JSONObject> blocks,String ownedKey,JSONObject owned) throws Exception {
        for(int pos=0;pos<blocks.size();pos+=80){
            JSONArray batch=new JSONArray();
            for(int i=pos;i<Math.min(pos+80,blocks.size());i++)batch.put(blocks.get(i));
            JSONObject result=request(token,"PATCH","/blocks/"+page+"/children",new JSONObject().put("children",batch));
            JSONArray saved=result.getJSONArray("results");
            if(saved.length()!=batch.length())throw new IOException("部分内容未获 Notion 确认，已保留旧内容");
            for(int i=0;i<saved.length();i++){
                ChildBlock block=new ChildBlock(saved.getJSONObject(i));
                if(!block.edited.isEmpty()&&!block.nested)owned.put(block.id,block.edited);
            }
            saveOwned(ownedKey,owned);
        }
    }

    private String uploadAudio(String token,String filename) throws Exception {
        if(filename.contains("/")||filename.contains("\\")||filename.equals(".")||filename.equals(".."))throw new IOException("录音文件名无效");
        File file=new File(audioDirectory,filename);
        if(!file.isFile()||!file.canRead()||file.length()==0)throw new IOException("录音文件不存在或无法读取："+filename);
        String ext=filename.toLowerCase(Locale.ROOT);
        String mime=ext.endsWith(".wav")?"audio/wav":ext.endsWith(".m4a")?"audio/mp4":ext.endsWith(".mp3")?"audio/mpeg":ext.endsWith(".ogg")?"audio/ogg":ext.endsWith(".aac")?"audio/aac":"";
        if(mime.isEmpty())throw new IOException("Notion 音频格式未适配："+filename);
        return uploadFile(token,file,filename,mime);
    }

    private String uploadImage(String token,File file,String filename) throws Exception {
        String ext=filename.toLowerCase(Locale.ROOT);
        String mime=ext.endsWith(".jpg")||ext.endsWith(".jpeg")?"image/jpeg":ext.endsWith(".png")?"image/png":ext.endsWith(".webp")?"image/webp":ext.endsWith(".gif")?"image/gif":"image/jpeg";
        return uploadFile(token,file,filename,mime);
    }

    /** Notion direct-upload flow: single_part (<=20MB) and multi_part (>20MB, 10MB parts). */
    private String uploadFile(String token,File file,String filename,String mime) throws Exception {
        long size=file.length();
        if(size<=SINGLE_PART_LIMIT){
            JSONObject created=request(token,"POST","/file_uploads",new JSONObject()
                .put("mode","single_part")
                .put("filename",filename)
                .put("content_type",mime));
            String uploadId=created.getString("id");
            sendFilePart(token,uploadId,file,filename,mime,0,size,0);
            return uploadId;
        }
        int parts=(int)((size+MULTI_PART_CHUNK-1)/MULTI_PART_CHUNK);
        JSONObject created=request(token,"POST","/file_uploads",new JSONObject()
            .put("mode","multi_part")
            .put("number_of_parts",parts)
            .put("filename",filename)
            .put("content_type",mime));
        String uploadId=created.getString("id");
        for(int p=0;p<parts;p++){
            long offset=(long)p*MULTI_PART_CHUNK;
            long len=Math.min(MULTI_PART_CHUNK,size-offset);
            sendFilePart(token,uploadId,file,filename,mime,offset,len,p+1);
        }
        JSONObject completed=request(token,"POST","/file_uploads/"+uploadId+"/complete",new JSONObject());
        if(!"uploaded".equals(completed.optString("status")))throw new IOException("Notion 未确认大文件分片上传完成");
        return uploadId;
    }

    private void sendFilePart(String token,String uploadId,File file,String filename,String mime,long offset,long length,int partNumber) throws Exception {
        for(int attempt=0;attempt<3;attempt++){
            checkRequest();
            String boundary="Pianyu"+UUID.randomUUID().toString().replace("-","");
            HttpURLConnection conn=(HttpURLConnection)new URL(API+"/file_uploads/"+uploadId+"/send").openConnection();
            try{
                conn.setInstanceFollowRedirects(false);conn.setRequestMethod("POST");conn.setConnectTimeout(25000);conn.setReadTimeout(120000);
                conn.setRequestProperty("Authorization","Bearer "+token);
                conn.setRequestProperty("Notion-Version",NOTION_VERSION);
                conn.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);
                conn.setRequestProperty("Connection","close");
                conn.setDoOutput(true);conn.setChunkedStreamingMode(65536);
                try(OutputStream out=conn.getOutputStream();RandomAccessFile raf=new RandomAccessFile(file,"r")){
                    if(partNumber>0){
                        String partField="--"+boundary+"\r\nContent-Disposition: form-data; name=\"part_number\"\r\n\r\n"+partNumber+"\r\n";
                        out.write(partField.getBytes(StandardCharsets.UTF_8));
                    }
                    String head="--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\""+filename.replace("\"","_")+"\"\r\nContent-Type: "+mime+"\r\n\r\n";
                    out.write(head.getBytes(StandardCharsets.UTF_8));
                    raf.seek(offset);
                    byte[] buffer=new byte[65536];
                    long remaining=length;
                    while(remaining>0){
                        checkRequest();
                        int read=raf.read(buffer,0,(int)Math.min(buffer.length,remaining));
                        if(read==-1)throw new EOFException("附件内容不完整");
                        out.write(buffer,0,read);
                        remaining-=read;
                    }
                    out.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));
                }
                int status=conn.getResponseCode();
                if((status==429||status==500||status==502||status==503||status==504)&&attempt<2){
                    Thread.sleep(1500L*(attempt+1));continue;
                }
                String resp=readStream(status>=200&&status<300?conn.getInputStream():conn.getErrorStream(),8192);
                if(status<200||status>=300)throw new NotionHttpException(status,resp);
                if(partNumber==0){
                    JSONObject result=new JSONObject(resp);
                    if(!"uploaded".equals(result.optString("status")))throw new IOException("Notion 未确认附件上传完成");
                }
                return;
            }catch(SocketTimeoutException|javax.net.ssl.SSLException|EOFException|SocketException net){
                if(attempt<2){Thread.sleep(1500L*(attempt+1));continue;}
                throw new IOException("上传附件超时，请检查网络或 VPN 后重试",net);
            }finally{conn.disconnect();}
        }
    }

    private static String readStream(InputStream stream,int maxBytes) throws IOException {
        if(stream==null)return "";
        try(InputStream in=stream;ByteArrayOutputStream buffer=new ByteArrayOutputStream()){
            byte[] chunk=new byte[4096];int n;
            while((n=in.read(chunk))!=-1){
                if(maxBytes>0&&buffer.size()+n>maxBytes){buffer.write(chunk,0,Math.max(0,maxBytes-buffer.size()));break;}
                buffer.write(chunk,0,n);
            }
            return buffer.toString("UTF-8");
        }
    }

    private static final class NotionHttpException extends IOException {
        final int status;
        final String code;
        NotionHttpException(int status,String raw){
            super(friendlyError(status,raw));
            this.status=status;
            this.code=extractCode(raw);
        }
        boolean isGone(){
            return status==404||"object_not_found".equals(code)||"validation_error".equals(code)&&getMessage()!=null&&getMessage().contains("archived");
        }
        private static String extractCode(String raw){
            try{return new JSONObject(raw).optString("code","");}catch(Exception ignored){return "";}
        }
        private static String friendlyError(int status,String raw){
            String msg="";
            try{JSONObject j=new JSONObject(raw);msg=j.optString("message","");}catch(Exception ignored){}
            if(status==401)return "Notion 集成密钥无效或已失效，请检查后重新保存";
            if(status==403)return "集成缺少权限，请在 Notion 页面右上角「··· → Connections」添加此集成";
            if(status==404)return "找不到目标 Notion 页面或数据库，请确认 ID 正确且已向集成授权";
            if(status==413)return "附件超过 Notion 当前工作区的单文件大小限制";
            String detail=msg.isEmpty()?(raw.length()>160?raw.substring(0,160):raw):msg;
            return "Notion 接口异常（HTTP "+status+"）："+detail;
        }
    }

    private static String friendlyError(Throwable e){
        if(e==null)return "未知网络错误";
        String m=e.getMessage();
        if(e instanceof SocketTimeoutException||(m!=null&&m.toLowerCase(Locale.ROOT).contains("timeout")))return "连接 Notion 超时，请检查网络或 VPN 后重试";
        if(e instanceof UnknownHostException)return "无法解析 Notion 服务器地址，请检查网络连接";
        if(e instanceof ConnectException||e instanceof javax.net.ssl.SSLException||e instanceof EOFException||e instanceof SocketException)return "网络连接中断或不稳定，请稍后重试";
        return (m==null||m.trim().isEmpty())?"同步遇到网络异常，请稍后重试":m;
    }

    private JSONObject request(String token,String method,String path,JSONObject body) throws Exception {
        for(int attempt=0;attempt<4;attempt++){
            checkRequest();
            if(transport!=null)return transport.exchange(method,path,body);
            HttpURLConnection conn=(HttpURLConnection)new URL(API+path).openConnection();
            try{
                conn.setInstanceFollowRedirects(false);conn.setRequestMethod(method);conn.setConnectTimeout(20000);conn.setReadTimeout(45000);
                conn.setRequestProperty("Authorization","Bearer "+token);
                conn.setRequestProperty("Notion-Version",NOTION_VERSION);
                conn.setRequestProperty("Content-Type","application/json");
                conn.setRequestProperty("Connection","close");
                if(body!=null){conn.setDoOutput(true);try(OutputStream out=conn.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
                int status=conn.getResponseCode();
                if((status==429||("GET".equals(method)&&(status==500||status==502||status==503||status==504)))&&attempt<3){
                    long delay=1500L*(attempt+1);
                    String retry=conn.getHeaderField("Retry-After");
                    if(retry!=null)try{delay=Math.min(12000,Math.max(500,Long.parseLong(retry.trim())*1000));}catch(Exception ignored){}
                    Thread.sleep(delay);continue;
                }
                String response=readStream(status>=200&&status<300?conn.getInputStream():conn.getErrorStream(),0);
                if(status<200||status>=300)throw new NotionHttpException(status,response);
                return response.isEmpty()?new JSONObject():new JSONObject(response);
            }catch(SocketTimeoutException|javax.net.ssl.SSLException|EOFException|SocketException transientNet){
                if(attempt<3&&"GET".equals(method)){Thread.sleep(1500L*(attempt+1));continue;}
                throw new IOException(friendlyError(transientNet),transientNet);
            }finally{conn.disconnect();}
        }
        throw new IOException("Notion 请求频率受限或服务繁忙，请稍后重试");
    }
}
