package com.pianyu.notes;

import android.content.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Zero-dependency client for the official Tencent WeRead Agent API Gateway (POST https://i.weread.qq.com/api/agent/gateway). */
final class WeReadSync {
    static final String GATEWAY="https://i.weread.qq.com/api/agent/gateway";
    static final String SKILL_VERSION="1.0.6";
    private static volatile boolean running=false;

    static final class BookSummary {
        final String bookId, title, author;
        final int noteCount, reviewCount, bookmarkCount;
        final long sort;
        BookSummary(String bookId,String title,String author,int noteCount,int reviewCount,int bookmarkCount,long sort){
            this.bookId=bookId;this.title=title;this.author=author;
            this.noteCount=noteCount;this.reviewCount=reviewCount;this.bookmarkCount=bookmarkCount;this.sort=sort;
        }
        int totalExportable(){return noteCount+reviewCount;}
    }

    static final class SyncReport {
        final int booksProcessed, importedThoughts, importedHighlights, skippedExisting, repairedTimes;
        SyncReport(int booksProcessed,int importedThoughts,int importedHighlights,int skippedExisting,int repairedTimes){
            this.booksProcessed=booksProcessed;this.importedThoughts=importedThoughts;
            this.importedHighlights=importedHighlights;this.skippedExisting=skippedExisting;
            this.repairedTimes=repairedTimes;
        }
        int totalImported(){return importedThoughts+importedHighlights;}
    }

    interface Progress { void onStep(String message); }

    private final Context context;
    private final Store store;
    private final Knowledge knowledge;
    private final WeReadCredentials creds;
    private final SharedPreferences prefs;

    interface Gateway { JSONObject fetch(String api,JSONObject params) throws Exception; }
    private final Gateway gateway;

    WeReadSync(Context c,Store store,Knowledge knowledge){
        this(c,store,knowledge,null);
    }
    WeReadSync(Context c,Store store,Knowledge knowledge,Gateway gateway){
        this.gateway=gateway;
        this.context=c.getApplicationContext();
        this.store=store;
        this.knowledge=knowledge;
        this.creds=new WeReadCredentials(this.context);
        this.prefs=this.context.getSharedPreferences("weread_sync",Context.MODE_PRIVATE);
    }

    static boolean isRunning(){return running;}

    /** Returns the set of WeRead-imported note IDs to exclude from Review stats when the toggle is OFF. */
    static Set<Long> excludedReviewNoteIds(Context c){
        if(c==null)return Collections.emptySet();
        SharedPreferences p=c.getSharedPreferences("weread_sync",Context.MODE_PRIVATE);
        if(p.getBoolean("include_in_review",false))return Collections.emptySet();
        return allImportedNoteIds(c);
    }

    static Set<Long> allImportedNoteIds(Context c){
        if(c==null)return Collections.emptySet();
        SharedPreferences p=c.getSharedPreferences("weread_sync",Context.MODE_PRIVATE);
        Set<String> raw=p.getStringSet("note_ids",Collections.emptySet());
        if(raw==null||raw.isEmpty())return Collections.emptySet();
        Set<Long> out=new LinkedHashSet<>();
        for(String s:raw){try{long id=Long.parseLong(s);if(id>0)out.add(id);}catch(Exception ignored){}}
        return out;
    }

    static boolean hasImportedNotes(Context c){return !allImportedNoteIds(c).isEmpty();}

    static void recordImportedNoteIds(Context c,Collection<Long> ids){
        if(c==null||ids==null||ids.isEmpty())return;
        SharedPreferences p=c.getSharedPreferences("weread_sync",Context.MODE_PRIVATE);
        Set<String> cur=new LinkedHashSet<>(p.getStringSet("note_ids",Collections.emptySet()));
        for(Long id:ids)if(id!=null&&id>0)cur.add(String.valueOf(id));
        p.edit().putStringSet("note_ids",cur).apply();
    }

    private JSONObject callGateway(String apiName,JSONObject body) throws Exception {
        if(gateway!=null)return gateway.fetch(apiName,body);
        String token=creds.apiKey();
        if(token.isEmpty())throw new IOException("请先填写微信读书 Skill 密钥（wrk-...）");
        body.put("api_name",apiName);
        body.put("skill_version",SKILL_VERSION);
        byte[] payload=body.toString().getBytes(StandardCharsets.UTF_8);
        for(int attempt=0;attempt<3;attempt++){
            HttpURLConnection conn=(HttpURLConnection)new URL(GATEWAY).openConnection();
            try{
                conn.setInstanceFollowRedirects(false);conn.setRequestMethod("POST");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Authorization","Bearer "+token);
                conn.setRequestProperty("Content-Type","application/json; charset=UTF-8");
                try(OutputStream out=conn.getOutputStream()){out.write(payload);}
                int code=conn.getResponseCode();
                if((code==429||code>=500)&&attempt<2){Thread.sleep(1000L*(attempt+1));continue;}
                InputStream stream=code>=200&&code<300?conn.getInputStream():conn.getErrorStream();
                String resp=stream==null?"":readAll(stream);
                if(code==401||code==403)throw new IOException("密钥无效或已失效，请检查 wrk- 密钥");
                if(code<200||code>=300)throw new IOException("微信读书网关返回错误（HTTP "+code+"）");
                JSONObject json=new JSONObject(resp);
                int err=json.optInt("errcode",0);
                if(err!=0){
                    String msg=json.optString("errmsg",json.optString("errMsg","接口返回错误 ("+err+")"));
                    throw new IOException(msg);
                }
                return json;
            }catch(SocketTimeoutException|javax.net.ssl.SSLException|EOFException|SocketException net){
                if(attempt<2){Thread.sleep(1000L*(attempt+1));continue;}
                throw new IOException("连接微信读书超时或网络不稳定，请稍后重试",net);
            }finally{conn.disconnect();}
        }
        throw new IOException("微信读书服务繁忙，请稍后重试");
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[4096];int n;
        while((n=in.read(buf))!=-1)out.write(buf,0,n);
        return out.toString(StandardCharsets.UTF_8.name());
    }

    /** Verifies API key and returns total books / total notes overview. */
    String testConnection() throws Exception {
        JSONObject res=callGateway("/user/notebooks",new JSONObject().put("count",1));
        int totalBooks=res.optInt("totalBookCount",0);
        int totalNotes=res.optInt("totalNoteCount",0);
        return "连接成功：共 "+totalBooks+" 本书，约 "+totalNotes+" 条笔记";
    }

    /** Paginates /user/notebooks with top-level count + lastSort cursor until hasMore=0. */
    List<BookSummary> listNotebooks() throws Exception {
        List<BookSummary> out=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        long lastSort=0;
        for(int page=0;page<40;page++){
            JSONObject req=new JSONObject().put("count",50);
            if(lastSort>0)req.put("lastSort",lastSort);
            JSONObject res=callGateway("/user/notebooks",req);
            JSONArray books=res.optJSONArray("books");
            if(books==null||books.length()==0)break;
            long pageLastSort=0;
            for(int i=0;i<books.length();i++){
                JSONObject item=books.optJSONObject(i);if(item==null)continue;
                String bid=item.optString("bookId","");
                if(bid.isEmpty()||!seen.add(bid))continue;
                JSONObject bk=item.optJSONObject("book");
                String title=bk!=null?bk.optString("title","未命名书籍"):"未命名书籍";
                String author=bk!=null?bk.optString("author",""):"";
                int noteCount=item.optInt("noteCount",0);
                int reviewCount=item.optInt("reviewCount",0);
                int bookmarkCount=item.optInt("bookmarkCount",0);
                long sort=item.optLong("sort",0);
                if(sort>0)pageLastSort=sort;
                if(noteCount>0||reviewCount>0){
                    out.add(new BookSummary(bid,title,author,noteCount,reviewCount,bookmarkCount,sort));
                }
            }
            if(res.optInt("hasMore",0)==0||pageLastSort==0||pageLastSort==lastSort)break;
            lastSort=pageLastSort;
        }
        return out;
    }

    /** Ensures a default "微信读书" notebook exists when user hasn't picked another notebook. */
    long ensureDefaultBookId(){
        long saved=creds.targetBookId();
        if(saved>0){
            for(Knowledge.Entry e:knowledge.books())if(e.id==saved)return saved;
        }
        for(Knowledge.Entry e:knowledge.books())if("微信读书".equals(e.name)){creds.targetBookId(e.id);return e.id;}
        long created=knowledge.addBook("微信读书");
        creds.targetBookId(created);
        return created;
    }

    private long findReadingTagId(){
        for(Knowledge.Entry t:knowledge.tags())if("阅读".equals(t.name))return t.id;
        return 0;
    }

    /** Synchronizes selected books incrementally according to syncMode (0=All, 1=HighlightsOnly, 2=ThoughtsOnly, 3=HighlightedThoughtsOnly) and auto-repairs legacy timestamps. */
    SyncReport syncBooks(Set<String> selectedBookIds,int syncMode,long targetBookId,Progress cb) throws Exception {
        synchronized(WeReadSync.class){
            if(running)throw new IOException("微信读书同步正在进行中");
            running=true;
        }
        try{
            if(cb!=null)cb.onStep("正在拉取微信读书书单…");
            List<BookSummary> allBooks=listNotebooks();
            List<BookSummary> queue=new ArrayList<>();
            for(BookSummary b:allBooks){
                if(selectedBookIds==null||selectedBookIds.isEmpty()||selectedBookIds.contains(b.bookId))queue.add(b);
            }
            long bookIdForPianyu=targetBookId>0?targetBookId:ensureDefaultBookId();
            long readingTagId=findReadingTagId();

            Set<String> syncedKeys=new HashSet<>(prefs.getStringSet("synced_keys",Collections.emptySet()));
            Set<String> noteIds=new LinkedHashSet<>(prefs.getStringSet("note_ids",Collections.emptySet()));

            Map<String,Long> byKey=store.readingSources();
            Set<Long> known=new HashSet<>(byKey.values());
            for(long id:known)noteIds.add(String.valueOf(id));
            syncedKeys.addAll(byKey.keySet());
            // Legacy archives carry local IDs only. Match only a unique, exact original.
            Map<String,Store.Note> legacy=new HashMap<>();
            Set<String> ambiguous=new HashSet<>();
            for(String id:noteIds){
                long nid;
                try{nid=Long.parseLong(id);}catch(NumberFormatException invalid){continue;}
                if(known.contains(nid))continue;
                Store.Note old=store.get(nid);
                if(old==null)continue;
                String original=PlainNoteTypography.display(old.original).trim();
                if(legacy.put(original,old)!=null)ambiguous.add(original);
            }
            for(String duplicate:ambiguous)legacy.remove(duplicate);

            boolean wantThoughts=(syncMode==WeReadCredentials.MODE_ALL||syncMode==WeReadCredentials.MODE_THOUGHTS_ONLY||syncMode==WeReadCredentials.MODE_HIGHLIGHTED_THOUGHTS);
            boolean requireAbstract=(syncMode==WeReadCredentials.MODE_HIGHLIGHTED_THOUGHTS);
            boolean wantHighlights=(syncMode==WeReadCredentials.MODE_ALL||syncMode==WeReadCredentials.MODE_HIGHLIGHTS_ONLY);

            int importedThoughts=0, importedHighlights=0, skipped=0, repaired=0;
            for(int bi=0;bi<queue.size();bi++){
                BookSummary bk=queue.get(bi);
                if(cb!=null)cb.onStep("正在同步 ("+(bi+1)+"/"+queue.size()+")：《"+bk.title+"》");

                // 1. Fetch chapter names & highlights via /book/bookmarklist
                Map<Integer,String> chapterTitles=new HashMap<>();
                List<JSONObject> bookmarks=new ArrayList<>();
                if(bk.noteCount>0||wantHighlights){
                    try{
                        JSONObject bmRes=callGateway("/book/bookmarklist",new JSONObject().put("bookId",bk.bookId));
                        JSONArray chs=bmRes.optJSONArray("chapters");
                        if(chs!=null){
                            for(int i=0;i<chs.length();i++){
                                JSONObject ch=chs.optJSONObject(i);
                                if(ch!=null)chapterTitles.put(ch.optInt("chapterUid",0),ch.optString("title","").trim());
                            }
                        }
                        JSONArray upd=bmRes.optJSONArray("updated");
                        if(upd!=null){
                            for(int i=0;i<upd.length();i++){
                                JSONObject u=upd.optJSONObject(i);
                                if(u!=null&&!u.optString("markText","").trim().isEmpty())bookmarks.add(u);
                            }
                        }
                    }catch(Exception failure){if(wantHighlights)throw failure;}
                }

                // 2. Fetch personal thoughts/reviews via /review/list/mine (note lowercase "bookid" per official spec)
                Set<String> coveredRanges=new HashSet<>();
                if(wantThoughts&&bk.reviewCount>0){
                    int synckey=0;
                    for(int page=0;page<30;page++){
                        JSONObject req=new JSONObject().put("bookid",bk.bookId).put("synckey",synckey).put("count",50);
                        JSONObject rvRes=callGateway("/review/list/mine",req);
                        JSONArray revs=rvRes.optJSONArray("reviews");
                        if(revs==null||revs.length()==0)break;
                        for(int i=0;i<revs.length();i++){
                            JSONObject wrap=revs.optJSONObject(i);if(wrap==null)continue;
                            JSONObject rv=wrap.optJSONObject("review");if(rv==null)rv=wrap;
                            String rid=rv.optString("reviewId","");
                            String content=rv.optString("content","").trim();
                            String abs=rv.optString("abstract","").trim();
                            int chUid=rv.optInt("chapterUid",0);
                            String range=rv.optString("range","").trim();
                            if(!range.isEmpty())coveredRanges.add(chUid+":"+range);
                            if(content.isEmpty()&&abs.isEmpty())continue;
                            if(requireAbstract&&abs.isEmpty())continue;

                            String chName=rv.optString("chapterName","").trim();
                            if(chName.isEmpty()&&chUid!=0)chName=chapterTitles.getOrDefault(chUid,"");
                            String body=formatThoughtCard(content,abs,bk.title,chName);
                            long createdMs=normalizeTs(rv.optLong("createTime",0));
                            String dedupKey="rv_"+bk.bookId+"_"+(rid.isEmpty()?(chUid+"_"+range+"_"+content.hashCode()):rid);

                            String canonical=PlainNoteTypography.display(body).trim();
                            Long existing=byKey.get(dedupKey);
                            Store.Note prev=existing!=null?store.get(existing):legacy.get(canonical);
                            if(existing==null&&prev!=null&&(syncedKeys.contains(dedupKey)||prev.created==createdMs)){
                                // Upgrade a 5.9.3 key, or reconstruct a unique exact match after archive restore.
                                store.importReading(dedupKey,prev,bookIdForPianyu);
                                legacy.remove(canonical);
                                byKey.put(dedupKey,prev.id);
                                syncedKeys.add(dedupKey);
                            }
                            if(syncedKeys.contains(dedupKey)){
                                if(prev!=null&&createdMs>0&&Math.abs(prev.created-createdMs)>60_000L){
                                    store.updateCreated(prev.id,createdMs);
                                    repaired++;
                                }
                                skipped++;
                                continue;
                            }
                            long nid=insertNote(dedupKey,body,createdMs,bookIdForPianyu,readingTagId);
                            byKey.put(dedupKey,nid);
                            syncedKeys.add(dedupKey);
                            noteIds.add(String.valueOf(nid));
                            importedThoughts++;
                        }
                        int nextSync=rvRes.optInt("synckey",0);
                        if(rvRes.optInt("hasMore",0)==0||nextSync==synckey)break;
                        synckey=nextSync;
                    }
                }

                // 3. Import standalone highlights (when mode is All, skip ranges already merged into a thought)
                if(wantHighlights){
                    for(JSONObject bm:bookmarks){
                        String bmid=bm.optString("bookmarkId","");
                        String mark=bm.optString("markText","").trim();
                        if(mark.isEmpty())continue;
                        int chUid=bm.optInt("chapterUid",0);
                        String range=bm.optString("range","").trim();
                        if(syncMode==WeReadCredentials.MODE_ALL&&!range.isEmpty()&&coveredRanges.contains(chUid+":"+range))continue;

                        String chName=chapterTitles.getOrDefault(chUid,"");
                        String body=formatHighlightCard(mark,bk.title,chName);
                        long createdMs=normalizeTs(bm.optLong("createTime",0));
                        String dedupKey="bm_"+bk.bookId+"_"+(bmid.isEmpty()?(chUid+"_"+range+"_"+mark.hashCode()):bmid);

                        String canonical=PlainNoteTypography.display(body).trim();
                        Long existing=byKey.get(dedupKey);
                        Store.Note prev=existing!=null?store.get(existing):legacy.get(canonical);
                        if(existing==null&&prev!=null&&(syncedKeys.contains(dedupKey)||prev.created==createdMs)){
                            // Upgrade a 5.9.3 key, or reconstruct a unique exact match after archive restore.
                            store.importReading(dedupKey,prev,bookIdForPianyu);
                            legacy.remove(canonical);
                            byKey.put(dedupKey,prev.id);
                            syncedKeys.add(dedupKey);
                        }
                        if(syncedKeys.contains(dedupKey)){
                            if(prev!=null&&createdMs>0&&Math.abs(prev.created-createdMs)>60_000L){
                                store.updateCreated(prev.id,createdMs);
                                repaired++;
                            }
                            skipped++;
                            continue;
                        }
                        long nid=insertNote(dedupKey,body,createdMs,bookIdForPianyu,readingTagId);
                        byKey.put(dedupKey,nid);
                        syncedKeys.add(dedupKey);
                        noteIds.add(String.valueOf(nid));
                        importedHighlights++;
                    }
                }
            }

            prefs.edit()
                .putStringSet("synced_keys",syncedKeys)
                .putStringSet("note_ids",noteIds)
                .putLong("last_sync_time",System.currentTimeMillis())
                .apply();
            return new SyncReport(queue.size(),importedThoughts,importedHighlights,skipped,repaired);
        }finally{
            try{
                recordImportedNoteIds(context,store.readingSources().values());
            }finally{running=false;}
        }
    }

    private static long normalizeTs(long secOrMs){
        if(secOrMs<=0)return System.currentTimeMillis();
        return secOrMs<100_000_000_000L?secOrMs*1000L:secOrMs;
    }

    private static String quoteBlock(String text){
        String[] lines=text.replace("\r\n","\n").split("\n");
        StringBuilder sb=new StringBuilder();
        for(int i=0;i<lines.length;i++){
            String ln=lines[i].trim();
            if(ln.isEmpty())continue;
            if(sb.length()>0)sb.append('\n');
            sb.append("> ").append(ln);
        }
        return sb.toString();
    }

    private static String attribution(String bookTitle,String chapter){
        String b=bookTitle==null?"":bookTitle.trim();
        String ch=chapter==null?"":chapter.trim();
        if(b.isEmpty())return "";
        return ch.isEmpty()?("——《"+b+"》"):("——《"+b+"》· "+ch);
    }

    private static String formatThoughtCard(String thought,String abs,String bookTitle,String chapter){
        StringBuilder sb=new StringBuilder();
        if(!thought.isEmpty())sb.append(thought);
        if(!abs.isEmpty()){
            if(sb.length()>0)sb.append("\n\n");
            sb.append(quoteBlock(abs));
        }
        String attr=attribution(bookTitle,chapter);
        if(!attr.isEmpty()){
            if(sb.length()>0)sb.append("\n\n");
            sb.append(attr);
        }
        return sb.toString();
    }

    private static String formatHighlightCard(String mark,String bookTitle,String chapter){
        StringBuilder sb=new StringBuilder(quoteBlock(mark));
        String attr=attribution(bookTitle,chapter);
        if(!attr.isEmpty())sb.append("\n\n").append(attr);
        return sb.toString();
    }

    private long insertNote(String source,String body,long createdMs,long bookId,long readingTagId){
        Store.Note n=new Store.Note();
        n.created=createdMs;
        n.updated=createdMs;
        n.original=body;
        n.body=body;
        long id=store.importReading(source,n,bookId);
        if(readingTagId>0)knowledge.attach(id,readingTagId,true);
        return id;
    }
}
