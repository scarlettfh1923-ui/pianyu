package com.pianyu.notes;

import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.*;
import static com.pianyu.notes.DesignTokens.*;

/** Private image assets with adaptive single/4-grid/9-grid galleries and swipeable full-screen lightbox viewer. */
@SuppressWarnings("deprecation")
final class NoteImages {
    static final long MAX_BYTES=ArchiveInput.MAX_IMAGE;
    private static final Pattern IMAGE_REF=Pattern.compile("pianyu-image://([a-f0-9-]{36}\\.(?:jpg|png|webp|gif|img))");
    private static final Pattern IMAGE_LINE=Pattern.compile("(?m)^\\s*!\\[[^\\]]*\\]\\(pianyu-image://[a-f0-9-]{36}\\.(?:jpg|png|webp|gif|img)\\)\\s*$");

    static File copyFrom(Context context,Uri uri) throws IOException {
        String mime=context.getContentResolver().getType(uri);
        if(mime==null||!mime.startsWith("image/"))throw new IOException("不是图片文件");
        String suffix=".img";
        if("image/jpeg".equals(mime))suffix=".jpg";
        else if("image/png".equals(mime))suffix=".png";
        else if("image/webp".equals(mime))suffix=".webp";
        else if("image/gif".equals(mime))suffix=".gif";
        File directory=new File(context.getFilesDir(),"images");
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("无法创建图片目录");
        File output=new File(directory,UUID.randomUUID().toString()+suffix);
        boolean ok=false;
        try(InputStream in=context.getContentResolver().openInputStream(uri);
            OutputStream out=new FileOutputStream(output)){
            if(in==null)throw new IOException("无法读取图片");
            byte[] buffer=new byte[8192];long total=0;int count;
            while((count=in.read(buffer))!=-1){total+=count;if(total>MAX_BYTES)throw new IOException("图片超过20MB");out.write(buffer,0,count);}
            if(total==0)throw new IOException("空图片");
            ok=true;
        }finally{if(!ok)output.delete();}
        return output;
    }
    static boolean safeName(String name){return ArchiveInput.imageName(name);}
    static Set<String> referenced(String body){
        if(body==null||!body.contains("pianyu-image://"))return Collections.emptySet();
        Set<String> names=new LinkedHashSet<>();
        Matcher m=IMAGE_REF.matcher(body);
        while(m.find())names.add(m.group(1));
        return names;
    }
    static List<String> orderedReferenced(String body){
        return new ArrayList<>(referenced(body));
    }
    static String stripImageLines(String body){
        if(body==null||!body.contains("pianyu-image://"))return body==null?"":body;
        return IMAGE_LINE.matcher(body).replaceAll("");
    }
    static String attachImages(String text,List<String> imageNames){
        String clean=PlainNoteTypography.display(stripImageLines(text));
        if(imageNames==null||imageNames.isEmpty())return clean;
        StringBuilder out=new StringBuilder(clean);
        for(String name:imageNames){
            if(!safeName(name))continue;
            if(out.length()>0)out.append('\n');
            out.append("![图片](").append(reference(name)).append(')');
        }
        return out.toString();
    }
    static File fileFor(Context context,String name){
        return new File(new File(context.getFilesDir(),"images"),name);
    }
    static boolean validFile(File file,String name){
        return ArchiveInput.validImage(file,name);
    }
    static String reference(String filename){return "pianyu-image://"+filename;}

    private static BitmapFactory.Options sampling(File file,int reqW,int reqH){
        if(file==null||!file.isFile()||reqW<1||reqH<1)return null;
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(file.getAbsolutePath(),opts);
        int w=opts.outWidth,h=opts.outHeight;
        if(w<=0||h<=0)return null;
        int sample=1;
        while((w/sample)>reqW*2L||(h/sample)>reqH*2L)sample*=2;
        opts.inJustDecodeBounds=false;
        opts.inSampleSize=sample;
        return opts;
    }
    static Point sampledSize(File file,int reqW,int reqH){
        try{
            BitmapFactory.Options opts=sampling(file,reqW,reqH);
            if(opts==null)return null;
            return new Point(Math.max(1,opts.outWidth/opts.inSampleSize),Math.max(1,opts.outHeight/opts.inSampleSize));
        }catch(OutOfMemoryError|RuntimeException invalid){return null;}
    }
    static Bitmap decodeSampled(File file,int reqW,int reqH){
        try{
            BitmapFactory.Options opts=sampling(file,reqW,reqH);
            return opts==null?null:BitmapFactory.decodeFile(file.getAbsolutePath(),opts);
        }catch(OutOfMemoryError|RuntimeException invalid){return null;}
    }

    /** Adaptive single / 4-grid (2 or 4 images) / 9-grid (3 or 5-9 images) gallery with swipeable lightbox. */
    static boolean addGallery(LinearLayout parent,Design d,Context c,String body,boolean compact,Consumer<String> onRemove){
        return addGalleryNames(parent,d,c,orderedReferenced(body),compact,onRemove);
    }

    static boolean addGalleryNames(LinearLayout parent,Design d,Context c,List<String> names,boolean compact,Consumer<String> onRemove){
        if(names==null||names.isEmpty())return false;
        List<String> validNames=new ArrayList<>();
        List<File> validFiles=new ArrayList<>();
        for(String name:names){
            File f=fileFor(c,name);
            if(validFile(f,name)){validNames.add(name);validFiles.add(f);}
        }
        if(validFiles.isEmpty())return false;

        int total=validFiles.size();
        int maxShow=(onRemove!=null)?total:Math.min(9,total);
        int radiusPx=d.dp(total==1?12:10);

        // Single image: crisp wide rounded preview (in editor use square tile if editable)
        if(total==1&&onRemove==null){
            int maxW=Math.min(c.getResources().getDisplayMetrics().widthPixels-d.dp(PAGE*2+NOTE_PAD*2),d.dp(READING_MAX_WIDTH));
            int maxH=d.dp(compact?188:280);
            FrameLayout box=roundedBox(c,d,radiusPx);
            NoteImageView iv=new NoteImageView(c);
            iv.setAdjustViewBounds(true);
            iv.setMaxHeight(maxH);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.load(validFiles.get(0),Math.max(300,maxW),maxH);
            iv.setContentDescription("笔记图片，点击查看大图");
            box.addView(iv,new FrameLayout.LayoutParams(-1,-2));
            box.setOnClickListener(v->showLightbox(c,d,validFiles,0));
            AppMotion.press(box,d::motion);
            d.add(parent,box);
            return true;
        }

        // 2 or 4 images -> 2x2 four-grid; 3 or 5+ images (or editor) -> 3-column nine-grid
        int cols=(onRemove!=null)?3:((maxShow==2||maxShow==4)?2:3);
        int gapPx=d.dp(6);
        int screenW=c.getResources().getDisplayMetrics().widthPixels;
        int availW=Math.min(screenW-d.dp(compact?58:40),d.dp(READING_MAX_WIDTH-32));
        int cellPx=Math.max(d.dp(72),(availW-gapPx*(cols-1))/cols);
        if(cols==2)cellPx=Math.min(cellPx,d.dp(compact?138:170));
        else cellPx=Math.min(cellPx,d.dp(compact?104:120));

        LinearLayout grid=d.col();
        int rows=(maxShow+cols-1)/cols;
        for(int r=0;r<rows;r++){
            LinearLayout row=d.row();
            if(r>0)d.gap(grid,6);
            for(int col=0;col<cols;col++){
                int idx=r*cols+col;
                if(idx>=maxShow){
                    View spacer=new View(c);
                    LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(cellPx,cellPx);
                    if(col>0)slp.leftMargin=gapPx;
                    row.addView(spacer,slp);
                    continue;
                }
                final int tapIdx=idx;
                final String imgName=validNames.get(idx);
                FrameLayout box=roundedBox(c,d,radiusPx);
                NoteImageView iv=new NoteImageView(c);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.load(validFiles.get(idx),cellPx,cellPx);
                iv.setContentDescription("第 "+(idx+1)+" 张图片，点击查看大图");
                box.addView(iv,new FrameLayout.LayoutParams(-1,-1));
                box.setOnClickListener(v->showLightbox(c,d,validFiles,tapIdx));
                AppMotion.press(box,d::motion);

                if(onRemove!=null){
                    TextView del=d.text("×",12,Color.WHITE,true);
                    del.setGravity(Gravity.CENTER);
                    del.setBackground(d.shape(0xB814171F,10f));
                    del.setContentDescription("移除图片");
                    del.setOnClickListener(v->onRemove.accept(imgName));
                    FrameLayout.LayoutParams dlp=new FrameLayout.LayoutParams(d.dp(22),d.dp(22),Gravity.TOP|Gravity.END);
                    dlp.setMargins(0,d.dp(4),d.dp(4),0);
                    box.addView(del,dlp);
                }else if(idx==maxShow-1&&total>maxShow){
                    TextView more=d.text("+"+(total-maxShow),16,Color.WHITE,true);
                    more.setGravity(Gravity.CENTER);
                    more.setBackgroundColor(0x8A14171F);
                    box.addView(more,new FrameLayout.LayoutParams(-1,-1));
                }
                LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(cellPx,cellPx);
                if(col>0)blp.leftMargin=gapPx;
                row.addView(box,blp);
            }
            d.add(grid,row);
        }
        d.add(parent,grid);
        return true;
    }

    private static FrameLayout roundedBox(Context c,Design d,int radiusPx){
        FrameLayout box=new FrameLayout(c);
        box.setClipToOutline(true);
        box.setOutlineProvider(new ViewOutlineProvider(){@Override public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),radiusPx);}});
        box.setBackground(d.shape(d.softSurface(),10f));
        return box;
    }

    static void showLightbox(Context c,Design d,File file){
        if(file==null||!file.isFile())return;
        showLightbox(c,d,Collections.singletonList(file),0);
    }

    /** Swipeable full-screen multi-image lightbox viewer (zero AndroidX dependency). */
    static void showLightbox(Context c,Design d,List<File> files,int startIndex){
        if(files==null||files.isEmpty())return;
        final int[] cur={Math.max(0,Math.min(files.size()-1,startIndex))};
        Dialog dlg=new Dialog(c,android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout root=new FrameLayout(c);
        root.setBackgroundColor(0xF20B0D12);

        NoteImageView iv=new NoteImageView(c);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(iv,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));

        int sw=c.getResources().getDisplayMetrics().widthPixels;
        int sh=c.getResources().getDisplayMetrics().heightPixels;

        TextView counter=d.text("",ACTION,Color.WHITE,true);
        d.digits(counter);
        counter.setBackground(d.shape(0x55FFFFFF,16f));
        d.pad(counter,12,6,12,6);
        counter.setVisibility(files.size()>1?View.VISIBLE:View.GONE);
        FrameLayout.LayoutParams cntLp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);
        cntLp.setMargins(d.dp(LG),d.dp(44),0,0);
        root.addView(counter,cntLp);

        TextView close=d.text("关闭",ACTION,Color.WHITE,true);
        close.setBackground(d.shape(0x55FFFFFF,16f));
        d.pad(close,14,6,14,6);
        close.setOnClickListener(v->dlg.dismiss());
        FrameLayout.LayoutParams clp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);
        clp.setMargins(0,d.dp(44),d.dp(LG),0);
        root.addView(close,clp);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            int top=android.os.Build.VERSION.SDK_INT>=30?insets.getInsets(WindowInsets.Type.statusBars()|WindowInsets.Type.displayCutout()).top:insets.getSystemWindowInsetTop();
            int safeTop=Math.max(d.dp(20),top+d.dp(12));
            cntLp.topMargin=safeTop;clp.topMargin=safeTop;
            counter.setLayoutParams(cntLp);close.setLayoutParams(clp);
            return insets;
        });

        Runnable[] showAt={null};
        showAt[0]=()->{
            iv.load(files.get(cur[0]),Math.max(720,sw),Math.max(720,sh));
            if(files.size()>1)counter.setText((cur[0]+1)+" / "+files.size());
        };
        showAt[0].run();

        // Smooth horizontal swipe gesture to browse next/previous photo, tap to dismiss
        final float[] downX={0}, downY={0};
        final int swipeThreshold=d.dp(48);
        root.setOnTouchListener((v,e)->{
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    downX[0]=e.getRawX();downY[0]=e.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if(files.size()>1){
                        float dx=e.getRawX()-downX[0];
                        iv.setTranslationX(dx*0.35f);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    float dx=e.getRawX()-downX[0], dy=e.getRawY()-downY[0];
                    if(files.size()>1&&Math.abs(dx)>swipeThreshold&&Math.abs(dx)>Math.abs(dy)){
                        int next=dx<0?cur[0]+1:cur[0]-1;
                        if(next>=0&&next<files.size()){
                            cur[0]=next;
                            showAt[0].run();
                            if(d.motion()){
                                iv.setTranslationX(dx<0?d.dp(42):-d.dp(42));
                                iv.setAlpha(0.55f);
                                iv.animate().translationX(0f).alpha(1f).setDuration(MOTION).setInterpolator(AppMotion.easing()).start();
                            }else iv.setTranslationX(0f);
                            return true;
                        }
                    }
                    iv.animate().translationX(0f).setDuration(140).setInterpolator(AppMotion.easing()).start();
                    if(Math.abs(dx)<d.dp(12)&&Math.abs(dy)<d.dp(12))dlg.dismiss();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    iv.animate().translationX(0f).setDuration(140).start();
                    return true;
            }
            return false;
        });

        dlg.setContentView(root);
        dlg.show();
        if(d.motion()){
            iv.setAlpha(0f);iv.setScaleX(0.95f);iv.setScaleY(0.95f);
            iv.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(MOTION).setInterpolator(AppMotion.easing()).start();
        }
    }
    private NoteImages(){}
}
