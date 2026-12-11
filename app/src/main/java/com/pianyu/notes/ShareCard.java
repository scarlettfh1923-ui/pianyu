package com.pianyu.notes;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import static com.pianyu.notes.DesignTokens.*;

/** Magazine-grade long-image share card generator with 4 distinct editorial architectures, full Markdown typography, scrollable preview, and full-article / quote-card toggle. */
final class ShareCard {
    static final String[] TEMPLATES={"刊物长文","暗夜画册","画报特刊","宣纸手札"};
    private static final ExecutorService RENDER_POOL=Executors.newSingleThreadExecutor();
    private static final android.os.Handler MAIN=new android.os.Handler(android.os.Looper.getMainLooper());

    /** Note share entry (full text + up to 4 images). */
    static void show(Context c,Design d,String badge,String title,String body,String dateLabel){
        show(c,d,badge,title,"",body,dateLabel,false);
    }

    /** Full-featured share entry: defaults to full article for insights, with optional 1-tap switch to quote-lead card. */
    static void show(Context c,Design d,String badge,String title,String leadSummary,String fullBody,String dateLabel,boolean isArticle){
        final int[] selected={0};
        final boolean hasLeadChoice=isArticle&&leadSummary!=null&&!Core.blank(leadSummary);
        final boolean[] fullMode={true};
        final Bitmap[] current={null};

        AppSheet.custom(c,d,"生成分享图",isArticle?"默认生成全文长图，可上下滑动预览或切换版式":"切换版式预览，支持当前字体与主题色",(container,dismissThen)->{
            // Vertically scrollable preview viewport so long full-article images are readable before saving/sharing
            FrameLayout previewShell=new FrameLayout(c);
            previewShell.setBackground(d.shape(d.softSurface(),16f));
            d.pad(previewShell,SM,SM,SM,SM);
            ScrollView previewScroll=new ScrollView(c){
                @Override protected void onMeasure(int w,int h){
                    int max=d.dp(340);
                    super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(max,View.MeasureSpec.AT_MOST));
                }
            };
            previewScroll.setVerticalScrollBarEnabled(true);
            previewScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
            LinearLayout previewStack=d.col();
            previewScroll.addView(previewStack,new ScrollView.LayoutParams(-1,-2));
            previewShell.addView(previewScroll,new FrameLayout.LayoutParams(-1,-2));
            View bottomFade=new View(c);
            android.graphics.drawable.GradientDrawable fadeGrad=new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000,blendAlpha(d.softSurface(),0xDD)});
            bottomFade.setBackground(fadeGrad);
            bottomFade.setVisibility(View.GONE);
            previewShell.addView(bottomFade,new FrameLayout.LayoutParams(-1,d.dp(28),Gravity.BOTTOM));
            d.add(container,previewShell);

            TextView scrollHint=d.label("长图可上下滑动预览完整排版");
            scrollHint.setGravity(Gravity.CENTER);
            scrollHint.setVisibility(View.GONE);
            d.gap(container,XS);
            d.add(container,scrollHint);
            d.gap(container,SM);

            TextView[] modePills=new TextView[2];
            LinearLayout tabs=d.row();
            TextView[] pills=new TextView[TEMPLATES.length];

            final int[] renderGen={0};
            Runnable refresh=()->{
                final int gen=++renderGen[0];
                final int tpl=selected[0];
                final boolean useFull=fullMode[0]||!hasLeadChoice;
                final String activeBody=useFull?fullBody:leadSummary;
                final String activeLead=useFull?leadSummary:"";
                for(int i=0;i<pills.length;i++){
                    boolean on=i==selected[0];
                    pills[i].setTextColor(on?((d.isDark()&&d.accentMode()==4)?D_PAPER:WHITE):d.second());
                    pills[i].setBackground(d.ripple(on?d.accent():d.softNeutral(),14f));
                    pills[i].setTypeface(d.fonts.get(on));
                }
                if(hasLeadChoice&&modePills[0]!=null){
                    for(int i=0;i<2;i++){
                        boolean on=(i==0)==fullMode[0];
                        modePills[i].setTextColor(on?d.softAccentInk():d.muted());
                        modePills[i].setBackground(d.ripple(on?d.tint():Color.TRANSPARENT,10f));
                        modePills[i].setTypeface(d.fonts.get(on));
                    }
                }
                RENDER_POOL.execute(()->{
                    Bitmap bmp=render(c,d,tpl,badge,title,activeLead,activeBody,dateLabel,isArticle&&useFull);
                    MAIN.post(()->{
                        if(gen!=renderGen[0])return;
                        previewStack.removeAllViews();
                        current[0]=bmp;
                        if(bmp!=null&&bmp.getWidth()>0&&bmp.getHeight()>0){
                            int tileH=2048;
                            int totalH=bmp.getHeight();
                            for(int y=0;y<totalH;y+=tileH){
                                int sliceH=Math.min(tileH,totalH-y);
                                Bitmap slice=(y==0&&sliceH==totalH)?bmp:Bitmap.createBitmap(bmp,0,y,bmp.getWidth(),sliceH);
                                ImageView tile=new ImageView(c);
                                tile.setAdjustViewBounds(true);
                                tile.setScaleType(ImageView.ScaleType.FIT_XY);
                                tile.setImageBitmap(slice);
                                previewStack.addView(tile,new LinearLayout.LayoutParams(-1,-2));
                            }
                        }
                        previewScroll.scrollTo(0,0);
                        boolean isTall=bmp!=null&&bmp.getHeight()>1450;scrollHint.setVisibility(isTall?View.VISIBLE:View.GONE);bottomFade.setVisibility(isTall?View.VISIBLE:View.GONE);
                        if(d.motion()){previewStack.setAlpha(0.35f);previewStack.animate().alpha(1f).setDuration(180).setInterpolator(AppMotion.easing()).start();}
                    });
                });
            };

            if(hasLeadChoice){
                LinearLayout modeBar=d.row();
                modeBar.setBackground(d.shape(d.softSurface(),12f));
                d.pad(modeBar,4,4,4,4);
                String[] modeLabels={"全文长图","金句导语"};
                for(int i=0;i<2;i++){
                    final boolean pickFull=(i==0);
                    TextView mp=d.text(modeLabels[i],12,d.muted(),false);
                    mp.setGravity(Gravity.CENTER);mp.setMinHeight(d.dp(32));
                    d.pad(mp,8,4,8,4);mp.setFocusable(true);
                    mp.setOnClickListener(v->{if(fullMode[0]!=pickFull){fullMode[0]=pickFull;refresh.run();}});
                    AppMotion.press(mp,d::motion);
                    modePills[i]=mp;
                    d.weighted(modeBar,mp);
                }
                d.add(container,modeBar);
                d.gap(container,SM);
            }

            for(int i=0;i<TEMPLATES.length;i++){
                final int idx=i;
                TextView p=d.text(TEMPLATES[i],12,d.second(),false);
                p.setGravity(Gravity.CENTER);p.setSingleLine(true);
                p.setMinHeight(d.dp(34));
                d.pad(p,8,6,8,6);p.setFocusable(true);
                p.setOnClickListener(v->{if(selected[0]!=idx){selected[0]=idx;refresh.run();}});
                AppMotion.press(p,d::motion);
                pills[i]=p;
                d.weighted(tabs,p);
                if(i+1<TEMPLATES.length)d.hgap(tabs,XS+2);
            }
            d.add(container,tabs);
            d.gap(container,MD);

            LinearLayout btns=d.row();
            TextView saveBtn=d.captureAction("保存到相册",false,()->{
                Bitmap bmp=current[0];if(bmp==null)return;
                Uri uri=saveToGallery(c,bmp);
                d.showFeedback(uri!=null?"已保存到相册 Pictures/Pianyu":"保存失败，请重试");
            });
            TextView shareBtn=d.captureAction("分享图片",true,()->{
                Bitmap bmp=current[0];if(bmp==null)return;
                Uri uri=saveToGallery(c,bmp);
                if(uri==null){d.showFeedback("生成分享图片失败");return;}
                dismissThen.accept(()->{
                    Intent send=new Intent(Intent.ACTION_SEND);
                    send.setType("image/png");
                    send.putExtra(Intent.EXTRA_STREAM,uri);
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    c.startActivity(Intent.createChooser(send,"分享片羽卡片"));
                });
            });
            d.weighted(btns,saveBtn);d.hgap(btns,SM);d.weighted(btns,shareBtn);
            d.add(container,btns);
            if(!isArticle&&fullBody!=null&&!fullBody.trim().isEmpty()){
                d.gap(container,SM);
                TextView plainShare=d.text("仅分享纯文字",13,d.muted(),false);
                plainShare.setGravity(Gravity.CENTER);plainShare.setMinHeight(d.dp(34));
                plainShare.setBackground(d.ripple(Color.TRANSPARENT,10f));
                plainShare.setOnClickListener(v->dismissThen.accept(()->{
                    Intent send=new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_TEXT,fullBody);
                    c.startActivity(Intent.createChooser(send,"分享笔记"));
                }));
                d.add(container,plainShare);
            }
            refresh.run();
        });
    }

    private static final class DrawnBlock {
        final int kind; // 0=text, 1=h2, 2=quote, 3=bullet, 4=rule
        final StaticLayout layout;
        final int topGap, bottomGap, height;
        DrawnBlock(int kind,StaticLayout layout,int topGap,int bottomGap,int height){
            this.kind=kind;this.layout=layout;this.topGap=topGap;this.bottomGap=bottomGap;this.height=height;
        }
    }

    private static SpannableStringBuilder styledInline(String text,int accentColor,int codeBg){
        SpannableStringBuilder sb=new SpannableStringBuilder();
        for(MarkdownRules.Part part:MarkdownRules.inline(text==null?"":text)){
            int st=sb.length();
            sb.append(part.text());
            int en=sb.length();
            if(part.style()==MarkdownRules.Style.BOLD){
                sb.setSpan(new StyleSpan(Typeface.BOLD),st,en,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }else if(part.style()==MarkdownRules.Style.ITALIC){
                sb.setSpan(new StyleSpan(Typeface.ITALIC),st,en,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }else if(part.style()==MarkdownRules.Style.CODE){
                sb.setSpan(new TypefaceSpan("monospace"),st,en,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new BackgroundColorSpan(codeBg),st,en,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }else if(part.style()==MarkdownRules.Style.LINK){
                sb.setSpan(new ForegroundColorSpan(accentColor),st,en,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return sb;
    }

    private static int blendAlpha(int color,int alpha){return (color&0x00FFFFFF)|(alpha<<24);}

    static Bitmap render(Context c,Design d,int template,String badge,String title,String leadSummary,String rawBody,String dateLabel,boolean isArticle){
        int W=1080;
        int accent=Design.ACCENT_SWATCH_LIGHT[d.accentMode()];
        int accentDark=Design.ACCENT_SWATCH_DARK[d.accentMode()];
        boolean dark=(template==1);

        int bgColor=switch(template){
            case 1->0xFF0E1117; // Obsidian Gallery outer canvas
            case 2->0xFFF0F2F7; // Bold Poster outer canvas
            case 3->0xFFF5EFE4; // Letterpress Stationery warm rice paper
            default->0xFFFAF8F4; // Editorial Magazine warm ivory
        };
        int cardBg=switch(template){
            case 1->0xFF161B25;
            case 2->0xFFFFFFFF;
            case 3->0xFFF5EFE4;
            default->0xFFFAF8F4;
        };
        int ink=dark?0xFFEEF2F8:(template==3?0xFF28221C:0xFF171A21);
        int bodyInk=dark?0xFFC9D2E2:(template==3?0xFF332B23:0xFF232730);
        int second=dark?0xFF8F9BAE:(template==3?0xFF706356:0xFF565E6F);
        int muted=dark?0xFF667185:(template==3?0xFF968777:0xFF8B93A4);
        int ruleColor=dark?0xFF252D3D:(template==3?0xFFDDD1BF:0xFFE3E0D8);
        int cardAccent=dark?accentDark:accent;
        int quoteBg=dark?0xFF1E2534:(template==3?0xFFEFE6D6:0xFFF2EFE8);
        int codeBg=dark?0xFF232B3A:0xFFECE9E2;

        // Decode up to 4 attached images for notes
        List<String> imgNames=NoteImages.orderedReferenced(rawBody==null?"":rawBody);
        List<Bitmap> photos=new ArrayList<>();
        for(int i=0;i<Math.min(4,imgNames.size());i++){
            File f=NoteImages.fileFor(c,imgNames.get(i));
            if(NoteImages.validFile(f,imgNames.get(i))){
                Bitmap bm=NoteImages.decodeSampled(f,900,560);
                if(bm!=null)photos.add(bm);
            }
        }

        String cleanTitle=(title==null?"":title.trim());
        String cleanBadge=(badge==null?"":badge.trim());
        String cleanDate=(dateLabel==null?"":dateLabel.trim());
        String cleanLead=(leadSummary==null?"":leadSummary.trim());

        // Strip image lines; if article starts with duplicate # Title, remove that first H1 line
        String strippedBody=NoteImages.stripImageLines(rawBody==null?"":rawBody).trim();
        if(!cleanTitle.isEmpty()&&strippedBody.startsWith("# ")){
            int nl=strippedBody.indexOf('\n');
            strippedBody=(nl>=0?strippedBody.substring(nl+1):"").trim();
        }
        int charCount=Core.count(strippedBody)+(cleanLead.isEmpty()?0:Core.count(cleanLead));

        int padX=switch(template){
            case 1->92;
            case 2->96;
            case 3->114;
            default->100;
        };
        int textW=W-padX*2;

        // Typography paints tailored per template
        Typeface tfRegular=d.fonts.get(false);
        Typeface tfBold=d.fonts.get(true);
        if(template==3&&!d.fonts.custom()){tfRegular=Typeface.SERIF;tfBold=Typeface.create(Typeface.SERIF,Typeface.BOLD);}

        TextPaint titlePaint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setTypeface(tfBold);
        titlePaint.setTextSize(template==2?58f:(template==3?52f:54f));
        titlePaint.setColor(template==2?0xFFFFFFFF:ink);

        TextPaint leadPaint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        leadPaint.setTypeface(tfRegular);
        leadPaint.setTextSize(34f);
        leadPaint.setColor(second);

        TextPaint h2Paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        h2Paint.setTypeface(tfBold);
        h2Paint.setTextSize(42f);
        h2Paint.setColor(template==2?cardAccent:ink);

        TextPaint bodyPaint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setTypeface(tfRegular);
        bodyPaint.setTextSize(template==3?37f:38f);
        bodyPaint.setColor(bodyInk);

        TextPaint quotePaint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        quotePaint.setTypeface(tfRegular);
        quotePaint.setTextSize(35f);
        quotePaint.setColor(second);

        Layout.Alignment titleAlign=(template==3)?Layout.Alignment.ALIGN_CENTER:Layout.Alignment.ALIGN_NORMAL;
        StaticLayout titleLayout=cleanTitle.isEmpty()?null:StaticLayout.Builder.obtain(cleanTitle,0,cleanTitle.length(),titlePaint,textW)
            .setAlignment(titleAlign).setLineSpacing(14f,1.0f).build();

        StaticLayout leadLayout=cleanLead.isEmpty()?null:StaticLayout.Builder.obtain(cleanLead,0,cleanLead.length(),leadPaint,textW-44)
            .setLineSpacing(18f,1.0f).build();

        // Build structured Markdown blocks (supports full long articles with zero 900-char chop!)
        List<DrawnBlock> blocks=new ArrayList<>();
        if(!strippedBody.isEmpty()){
            List<MarkdownRules.Block> parsed=MarkdownRules.blocks(strippedBody,isArticle);
            boolean firstBlock=true;
            for(MarkdownRules.Block b:parsed){
                if(MarkdownRules.blankParagraph(b))continue;
                if(b.kind()==MarkdownRules.Kind.H1){
                    SpannableStringBuilder sb=styledInline(b.text(),cardAccent,codeBg);
                    StaticLayout sl=StaticLayout.Builder.obtain(sb,0,sb.length(),h2Paint,textW).setLineSpacing(14f,1.0f).build();
                    blocks.add(new DrawnBlock(1,sl,firstBlock?10:44,18,sl.getHeight()));
                }else if(b.kind()==MarkdownRules.Kind.H2||b.kind()==MarkdownRules.Kind.H3){
                    SpannableStringBuilder sb=styledInline(b.text(),cardAccent,codeBg);
                    StaticLayout sl=StaticLayout.Builder.obtain(sb,0,sb.length(),h2Paint,textW-24).setLineSpacing(12f,1.0f).build();
                    blocks.add(new DrawnBlock(1,sl,firstBlock?12:46,16,sl.getHeight()));
                }else if(b.kind()==MarkdownRules.Kind.QUOTE){
                    SpannableStringBuilder sb=styledInline(b.text(),cardAccent,codeBg);
                    StaticLayout sl=StaticLayout.Builder.obtain(sb,0,sb.length(),quotePaint,textW-64).setLineSpacing(18f,1.0f).build();
                    blocks.add(new DrawnBlock(2,sl,22,22,sl.getHeight()+44));
                }else if(b.kind()==MarkdownRules.Kind.BULLET||b.kind()==MarkdownRules.Kind.NUMBER){
                    SpannableStringBuilder sb=styledInline(b.text(),cardAccent,codeBg);
                    StaticLayout sl=StaticLayout.Builder.obtain(sb,0,sb.length(),bodyPaint,textW-16).setLineSpacing(20f,1.0f).build();
                    blocks.add(new DrawnBlock(3,sl,12,12,sl.getHeight()));
                }else if(b.kind()==MarkdownRules.Kind.RULE){
                    blocks.add(new DrawnBlock(4,null,26,26,2));
                }else{
                    String t=(b.kind()==MarkdownRules.Kind.TABLE)?MarkdownRules.tablePreview(b.text()):b.text();
                    SpannableStringBuilder sb=styledInline(t,cardAccent,codeBg);
                    StaticLayout sl=StaticLayout.Builder.obtain(sb,0,sb.length(),bodyPaint,textW).setLineSpacing(22f,1.0f).build();
                    blocks.add(new DrawnBlock(0,sl,firstBlock?0:24,4,sl.getHeight()));
                }
                firstBlock=false;
            }
        }

        // Photo gallery height calculation (1 wide photo or 2x2 grid)
        int photoBlockH=0;
        if(photos.size()==1){
            Bitmap bm=photos.get(0);
            photoBlockH=Math.min(540,Math.max(300,Math.round((float)textW*bm.getHeight()/Math.max(1,bm.getWidth()))));
        }else if(photos.size()>=2){
            int gap=16;
            int cell=(textW-gap)/2;
            int rows=(photos.size()+1)/2;
            photoBlockH=rows*cell+(rows-1)*gap;
        }

        // Compute dynamic total height (with safe 14000px cap against OOM)
        int topSectionH;
        if(template==2){
            // Bold Poster: hero banner holds badge + title + date
            topSectionH=170+(titleLayout!=null?titleLayout.getHeight()+30:40)+76;
        }else if(template==3){
            // Letterpress Stationery: centered emblem + title + ornament
            topSectionH=184+(titleLayout!=null?titleLayout.getHeight()+56:36);
        }else if(template==1){
            // Obsidian Gallery: outer frame + top badge + title
            topSectionH=178+(titleLayout!=null?titleLayout.getHeight()+36:18);
        }else{
            // Editorial Magazine: double masthead rule + badge/date + title
            topSectionH=176+(titleLayout!=null?titleLayout.getHeight()+36:18);
        }

        int leadH=leadLayout==null?0:(leadLayout.getHeight()+44+32);
        int contentH=0;
        for(DrawnBlock db:blocks)contentH+=db.topGap+db.height+db.bottomGap;
        int footerH=template==3?196:182;
        int startPad=(template==2?56:28);
        int rawH=topSectionH+startPad+leadH+(photoBlockH>0?photoBlockH+38:0)+contentH+footerH+72;
        int H=Math.max(820,Math.min(16000,rawH));

        Bitmap bmp=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bmp);
        canvas.drawColor(bgColor);

        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint tp=new Paint(Paint.ANTI_ALIAS_FLAG);

        // =====================================================================
        // Template-specific architectural framing & header craft
        // =====================================================================
        int curY;
        if(template==0){
            // 1. 刊物长文 (Editorial Magazine — double masthead rule)
            p.setStyle(Paint.Style.FILL);p.setColor(ink);
            canvas.drawRect(padX,74,W-padX,78,p);
            p.setColor(ruleColor);
            canvas.drawRect(padX,84,W-padX,86,p);

            tp.setTypeface(tfBold);tp.setTextSize(24f);tp.setColor(cardAccent);tp.setLetterSpacing(0.08f);
            String mastLeft="PIANYU · "+(cleanBadge.isEmpty()?"片羽":cleanBadge);
            canvas.drawText(mastLeft,padX,124,tp);
            tp.setTypeface(tfRegular);tp.setTextSize(24f);tp.setColor(muted);tp.setLetterSpacing(0.02f);
            if(!cleanDate.isEmpty()){
                float dw=tp.measureText(cleanDate);
                canvas.drawText(cleanDate,W-padX-dw,124,tp);
            }
            tp.setLetterSpacing(0f);

            curY=166;
            if(titleLayout!=null){
                canvas.save();canvas.translate(padX,curY);titleLayout.draw(canvas);canvas.restore();
                curY+=titleLayout.getHeight()+36;
            }
        }else if(template==1){
            // 2. 暗夜画册 (Obsidian Gallery — elevated dark glass frame + radial spotlight)
            RadialGradient glow=new RadialGradient(W*0.82f,120f,460f,
                new int[]{blendAlpha(cardAccent,0x38),blendAlpha(cardAccent,0x0A),0x00000000},
                new float[]{0f,0.55f,1f},Shader.TileMode.CLAMP);
            p.setStyle(Paint.Style.FILL);p.setShader(glow);
            canvas.drawRect(0,0,W,620,p);
            p.setShader(null);

            // Inner elevated dark card
            p.setColor(cardBg);
            canvas.drawRoundRect(36,36,W-36,H-36,34,34,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2f);p.setColor(0xFF283142);
            canvas.drawRoundRect(36,36,W-36,H-36,34,34,p);
            p.setStyle(Paint.Style.FILL);

            // Glowing accent badge pill
            String pillText=cleanBadge.isEmpty()?"片羽":cleanBadge;
            tp.setTypeface(tfBold);tp.setTextSize(24f);
            float pw=tp.measureText(pillText)+40;
            p.setColor(blendAlpha(cardAccent,0x2C));
            canvas.drawRoundRect(padX,96,padX+pw,142,23,23,p);
            tp.setColor(cardAccent);
            canvas.drawText(pillText,padX+20,127,tp);

            if(!cleanDate.isEmpty()){
                tp.setTypeface(tfRegular);tp.setTextSize(24f);tp.setColor(muted);
                float dw=tp.measureText(cleanDate);
                canvas.drawText(cleanDate,W-padX-dw,127,tp);
            }

            curY=178;
            if(titleLayout!=null){
                canvas.save();canvas.translate(padX,curY);titleLayout.draw(canvas);canvas.restore();
                curY+=titleLayout.getHeight()+36;
            }
        }else if(template==2){
            // 3. 画报特刊 (Bold Poster — full-bleed color-block hero cover with white display title inside)
            int heroH=topSectionH-24;
            p.setStyle(Paint.Style.FILL);p.setColor(accent);
            canvas.drawRect(0,0,W,heroH+48,p);
            // Subtle geometric arc watermark in top-right of hero banner
            p.setColor(0x18FFFFFF);
            canvas.drawCircle(W-40,40,260,p);
            p.setColor(0x10FFFFFF);
            canvas.drawCircle(W-120,heroH-20,190,p);

            // Translucent white badge pill inside hero
            String pillText=cleanBadge.isEmpty()?"片羽特刊":cleanBadge;
            tp.setTypeface(tfBold);tp.setTextSize(25f);
            float pw=tp.measureText(pillText)+40;
            p.setColor(0x33FFFFFF);
            canvas.drawRoundRect(padX,86,padX+pw,134,24,24,p);
            tp.setColor(0xFFFFFFFF);
            canvas.drawText(pillText,padX+20,118,tp);

            // White display title inside hero
            int heroY=166;
            if(titleLayout!=null){
                canvas.save();canvas.translate(padX,heroY);titleLayout.draw(canvas);canvas.restore();
                heroY+=titleLayout.getHeight()+26;
            }
            tp.setTypeface(tfRegular);tp.setTextSize(25f);tp.setColor(0xCCFFFFFF);
            String metaLine=(cleanDate.isEmpty()?"":cleanDate+"  ·  ")+(charCount>0?charCount+" 字":"片羽记录");
            canvas.drawText(metaLine,padX,heroY+14,tp);

            // Crisp pure-white rounded article sheet overlapping bottom of hero
            p.setColor(cardBg);
            canvas.drawRoundRect(42,heroH,W-42,H-42,36,36,p);
            curY=heroH+54;
        }else{
            // 4. 宣纸手札 (Letterpress Stationery — double vintage frame + centered literary masthead)
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f);p.setColor(0xFFCBBBA3);
            canvas.drawRect(44,44,W-44,H-44,p);
            p.setStrokeWidth(1.2f);p.setColor(0xFFDCD0BE);
            canvas.drawRect(56,56,W-56,H-56,p);
            p.setStyle(Paint.Style.FILL);

            // Centered subtle category caption & opening quote ornament
            tp.setTypeface(tfRegular);tp.setTextSize(24f);tp.setColor(muted);tp.setLetterSpacing(0.14f);
            String topCap=(cleanBadge.isEmpty()?"片羽手札":cleanBadge);
            float cw=tp.measureText(topCap);
            canvas.drawText(topCap,(W-cw)/2f,116,tp);
            tp.setLetterSpacing(0f);

            // Small decorative dot ornament
            p.setColor(cardAccent);
            canvas.drawCircle(W/2f,146,4.5f,p);

            curY=180;
            if(titleLayout!=null){
                canvas.save();canvas.translate(padX,curY);titleLayout.draw(canvas);canvas.restore();
                curY+=titleLayout.getHeight()+26;
                // Centered ornamental divider
                p.setColor(ruleColor);
                canvas.drawRect(W/2f-90,curY,W/2f-18,curY+2,p);
                canvas.drawRect(W/2f+18,curY,W/2f+90,curY+2,p);
                tp.setTextSize(20f);tp.setColor(cardAccent);
                float sw=tp.measureText("✦");
                canvas.drawText("✦",(W-sw)/2f,curY+7,tp);
                curY+=38;
            }
        }

        // =====================================================================
        // Lead-in summary deck (when full-article insight has a lead summary)
        // =====================================================================
        if(leadLayout!=null){
            int boxH=leadLayout.getHeight()+44;
            p.setStyle(Paint.Style.FILL);p.setColor(quoteBg);
            canvas.drawRoundRect(padX,curY,W-padX,curY+boxH,18,18,p);
            p.setColor(cardAccent);
            canvas.drawRoundRect(padX+18,curY+20,padX+24,curY+boxH-20,3,3,p);
            canvas.save();canvas.translate(padX+38,curY+22);leadLayout.draw(canvas);canvas.restore();
            curY+=boxH+32;
        }

        // =====================================================================
        // Embedded note photos (1 wide or 2x2 grid)
        // =====================================================================
        if(!photos.isEmpty()&&photoBlockH>0){
            if(photos.size()==1){
                drawRoundedBitmap(canvas,photos.get(0),new RectF(padX,curY,padX+textW,curY+photoBlockH),22f);
            }else{
                int gap=16;
                int cell=(textW-gap)/2;
                for(int i=0;i<photos.size();i++){
                    int r=i/2, col=i%2;
                    float x=padX+col*(cell+gap), y=curY+r*(cell+gap);
                    drawRoundedBitmap(canvas,photos.get(i),new RectF(x,y,x+cell,y+cell),18f);
                }
            }
            curY+=photoBlockH+38;
        }

        // =====================================================================
        // Rich Markdown body blocks
        // =====================================================================
        int maxContentY=H-footerH-12;
        canvas.save();
        canvas.clipRect(0,0,W,maxContentY);
        for(DrawnBlock db:blocks){
            if(curY>=maxContentY)break;
            curY+=db.topGap;
            if(db.kind==1){
                // H2 subheading with subtle accent marker
                p.setStyle(Paint.Style.FILL);p.setColor(cardAccent);
                if(template==3){
                    canvas.drawCircle(padX+6,curY+26,5f,p);
                }else{
                    canvas.drawRoundRect(padX,curY+10,padX+8,curY+44,4,4,p);
                }
                canvas.save();canvas.translate(padX+24,curY);db.layout.draw(canvas);canvas.restore();
            }else if(db.kind==2){
                // Blockquote card
                p.setStyle(Paint.Style.FILL);p.setColor(quoteBg);
                canvas.drawRoundRect(padX,curY,W-padX,curY+db.height,16,16,p);
                p.setColor(cardAccent);
                canvas.drawRoundRect(padX+18,curY+18,padX+24,curY+db.height-18,3,3,p);
                canvas.save();canvas.translate(padX+42,curY+22);db.layout.draw(canvas);canvas.restore();
            }else if(db.kind==3){
                canvas.save();canvas.translate(padX+12,curY);db.layout.draw(canvas);canvas.restore();
            }else if(db.kind==4){
                p.setStyle(Paint.Style.FILL);p.setColor(ruleColor);
                canvas.drawRect(padX,curY,W-padX,curY+2,p);
            }else{
                canvas.save();canvas.translate(padX,curY);db.layout.draw(canvas);canvas.restore();
            }
            curY+=db.height+db.bottomGap;
        }
        canvas.restore();

        // =====================================================================
        // Template-specific editorial colophon footer
        // =====================================================================
        int footY=H-(template==1?106:(template==3?112:102));
        p.setStyle(Paint.Style.FILL);p.setColor(ruleColor);
        canvas.drawRect(padX,footY-48,W-padX,footY-46,p);

        if(template==3){
            // Letterpress Stationery: left date/word count + right vermilion seal stamp 「片羽」
            tp.setTypeface(tfRegular);tp.setTextSize(25f);tp.setColor(muted);
            String leftInfo=(cleanDate.isEmpty()?"吉光片羽":cleanDate)+(charCount>0?"  ·  "+charCount+" 字":"");
            canvas.drawText(leftInfo,padX,footY+6,tp);

            // Red vermilion seal stamp
            float sealSize=58f;
            float sx=W-padX-sealSize, sy=footY-32f;
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3f);p.setColor(0xFFC23B2B);
            canvas.drawRoundRect(sx,sy,sx+sealSize,sy+sealSize,8,8,p);
            p.setStyle(Paint.Style.FILL);p.setColor(0x16C23B2B);
            canvas.drawRoundRect(sx,sy,sx+sealSize,sy+sealSize,8,8,p);
            tp.setTypeface(tfBold);tp.setTextSize(22f);tp.setColor(0xFFC23B2B);
            float tw=tp.measureText("片羽");
            canvas.drawText("片羽",sx+(sealSize-tw)/2f,sy+37f,tp);
        }else{
            // Minimalist custom-drawn feather mark + brand + right colophon metadata
            drawFeatherMark(canvas,padX+14,footY-4,cardAccent);
            tp.setTypeface(tfBold);tp.setTextSize(29f);tp.setColor(ink);
            canvas.drawText("片羽",padX+38,footY+6,tp);
            tp.setTypeface(tfRegular);tp.setTextSize(24f);tp.setColor(muted);
            String rightFoot=(charCount>0?charCount+" 字  ·  ":"")+"吉光片羽";
            float rw=tp.measureText(rightFoot);
            canvas.drawText(rightFoot,W-padX-rw,footY+5,tp);
        }
        return bmp;
    }

    private static void drawRoundedBitmap(Canvas canvas,Bitmap bm,RectF dst,float radius){
        Path clip=new Path();clip.addRoundRect(dst,radius,radius,Path.Direction.CW);
        canvas.save();canvas.clipPath(clip);
        float scale=Math.max(dst.width()/Math.max(1,bm.getWidth()),dst.height()/Math.max(1,bm.getHeight()));
        float sw=bm.getWidth()*scale, sh=bm.getHeight()*scale;
        RectF scaled=new RectF(dst.centerX()-sw/2f,dst.centerY()-sh/2f,dst.centerX()+sw/2f,dst.centerY()+sh/2f);
        canvas.drawBitmap(bm,null,scaled,new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG));
        canvas.restore();
    }

    private static void drawFeatherMark(Canvas canvas,float cx,float cy,int color){
        Paint fp=new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setStyle(Paint.Style.FILL);fp.setColor(color);
        Path leaf=new Path();
        leaf.moveTo(cx+11,cy-14);
        leaf.quadTo(cx-8,cy-10,cx-9,cy+11);
        leaf.quadTo(cx+10,cy+9,cx+11,cy-14);
        leaf.close();
        canvas.drawPath(leaf,fp);
        fp.setStyle(Paint.Style.STROKE);fp.setStrokeWidth(2.2f);fp.setColor(0x66FFFFFF);
        canvas.drawLine(cx-8,cy+10,cx+8,cy-10,fp);
    }

    private static Uri saveToGallery(Context c,Bitmap bmp){
        String name="Pianyu_"+new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.ROOT).format(new Date())+".png";
        ContentValues v=new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME,name);
        v.put(MediaStore.Images.Media.MIME_TYPE,"image/png");
        if(Build.VERSION.SDK_INT>=29){
            v.put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/Pianyu");
            v.put(MediaStore.Images.Media.IS_PENDING,1);
        }
        ContentResolver cr=c.getContentResolver();
        Uri uri=cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);
        if(uri==null)return null;
        try(OutputStream out=cr.openOutputStream(uri)){
            if(out==null)return null;
            bmp.compress(Bitmap.CompressFormat.PNG,100,out);
            out.flush();
        }catch(IOException e){
            cr.delete(uri,null,null);
            return null;
        }
        if(Build.VERSION.SDK_INT>=29){
            ContentValues done=new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING,0);
            cr.update(uri,done,null,null);
        }
        return uri;
    }

    private ShareCard(){}
}
