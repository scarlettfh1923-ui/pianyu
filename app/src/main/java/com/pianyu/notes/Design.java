package com.pianyu.notes;
import android.content.Context;
import android.content.res.Configuration;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import static com.pianyu.notes.DesignTokens.*;
import android.animation.ValueAnimator;
import android.os.Build;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Single design system: M3 Airy Pure-White & Eye-Friendly Dark Theme. */
@SuppressWarnings("deprecation")
final class Design {
    private final Context c; final ReadingTypeface fonts;Design(Context c){this.c=c;this.fonts=new ReadingTypeface(c);}
    static final String[] READING_NAMES={"紧凑","舒展（默认）","大字"};
    static final String[] THEME_NAMES={"跟随系统","浅色","深色"};
    static final String[] ACCENT_NAMES={"克莱因蓝","森屿翡翠","朱砂陶土","暮光鸢尾","墨韵石墨"};
    static final int[] ACCENT_SWATCH_LIGHT={ACCENT,0xFF0E8A5F,0xFFD94A26,0xFF6B3FE0,0xFF1F2430};
    static final int[] ACCENT_SWATCH_DARK={D_ACCENT,0xFF3CD49F,0xFFFF7B57,0xFFA182FF,0xFFCBD3E3};
    int readingMode(){return Math.max(0,Math.min(2,c.getSharedPreferences("appearance",0).getInt("reading",1)));}
    void readingMode(int mode){c.getSharedPreferences("appearance",0).edit().putInt("reading",mode).apply();}
    int themeMode(){return Math.max(0,Math.min(2,c.getSharedPreferences("appearance",0).getInt("theme_mode",0)));}
    void themeMode(int mode){c.getSharedPreferences("appearance",0).edit().putInt("theme_mode",Math.max(0,Math.min(2,mode))).apply();}
    int accentMode(){return Math.max(0,Math.min(ACCENT_NAMES.length-1,c.getSharedPreferences("appearance",0).getInt("accent_mode",0)));}
    void accentMode(int mode){c.getSharedPreferences("appearance",0).edit().putInt("accent_mode",Math.max(0,Math.min(ACCENT_NAMES.length-1,mode))).apply();}
    boolean isDark(){
        int m=themeMode();
        if(m==1)return false;
        if(m==2)return true;
        return (c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
    }
    // Dynamic M3 color roles resolved for active Light/Dark theme
    int paper(){return isDark()?D_PAPER:PAPER;}
    int cardColor(){return isDark()?D_CARD:CARD;}
    int ink(){return isDark()?D_INK:INK;}
    int second(){return isDark()?D_SECOND:SECOND;}
    int muted(){return isDark()?D_MUTED:MUTED;}
    int line(){return isDark()?D_LINE:LINE;}
    int accent(){int m=accentMode();return isDark()?ACCENT_SWATCH_DARK[m]:ACCENT_SWATCH_LIGHT[m];}
    int tint(){int m=accentMode();int[] l={TINT,0xFFE2F6EE,0xFFFFECE6,0xFFF1EBFF,0xFFEAEDF3};int[] d={D_TINT,0xFF133328,0xFF3D1E18,0xFF281E47,0xFF262C38};return isDark()?d[m]:l[m];}
    int softAccentInk(){int m=accentMode();int[] l={SOFT_ACCENT_INK,0xFF086948,0xFFB53414,0xFF522BC2,0xFF14171F};int[] d={D_SOFT_ACCENT_INK,0xFF7AE8C0,0xFFFFA68C,0xFFC7B3FF,0xFFEBF0F7};return isDark()?d[m]:l[m];}
    int softNeutral(){return isDark()?D_SOFT_NEUTRAL:SOFT_NEUTRAL;}
    int softSurface(){return isDark()?D_SOFT_SURFACE:SOFT_SURFACE;}
    int errorColor(){return isDark()?D_ERROR:ERROR;}
    int errorTint(){return isDark()?D_ERROR_TINT:ERROR_TINT;}
    int rippleColor(){int a=accent();return (a&0x00FFFFFF)|(isDark()?0x26000000:0x18000000);}
    int thumbOff(){return isDark()?D_THUMB_OFF:THUMB_OFF;}
    int trackOn(){int m=accentMode();int[] l={TRACK_ON,0xFF7FD8B7,0xFFFFA68F,0xFFB499FF,0xFF9AA3B5};int[] d={D_TRACK_ON,0xFF1E5C45,0xFF6E3224,0xFF4A3485,0xFF4B5568};return isDark()?d[m]:l[m];}
    int noteBorder(){return isDark()?D_NOTE_BORDER:NOTE_BORDER;}
    int aiTint(){return isDark()?D_AI_TINT:AI_TINT;}
    int aiInk(){return isDark()?D_AI_INK:AI_INK;}
    int warmTint(){return isDark()?D_WARM_TINT:WARM_TINT;}
    int warmInk(){return isDark()?D_WARM_INK:WARM_INK;}
    int amberTint(){return isDark()?D_AMBER_TINT:AMBER_TINT;}
    int amberInk(){return isDark()?D_AMBER_INK:AMBER_INK;}
    int slateTint(){return isDark()?D_SLATE_TINT:SLATE_TINT;}
    int slateInk(){return isDark()?D_SLATE_INK:SLATE_INK;}
    int[] heatColors(){return WidgetArt.heatPalette(c,isDark());}
    int headerTranslucent(){return isDark()?0xEC0E1015:0xECF2F4F8;}
    int readingHeaderTranslucent(){return isDark()?0xEC171B23:0xECFFFFFF;}
    int[] dockScrimColors(){return isDark()?new int[]{0x000E1015,0xDC0E1015,0xFF0E1015}:new int[]{0x00F2F4F8,0xDCF2F4F8,0xFFF2F4F8};}

    /** Apply system bar colors & light/dark icon contrast cleanly. */
    void applySystemBars(Window w){
        boolean dark=isDark();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Build.VERSION.SDK_INT>=30?Color.TRANSPARENT:paper());
        int flags=dark?0:(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT<30)flags|=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        w.getDecorView().setSystemUiVisibility(flags);
        if(Build.VERSION.SDK_INT>=30)w.setDecorFitsSystemWindows(false);
    }

    void bodyStyle(TextView t){int mode=readingMode();t.setTextSize(bodySize(mode));t.setTextColor(ink());t.setTypeface(fonts.get(false));t.setIncludeFontPadding(false);t.setLineSpacing(0,lineSpacing(mode));t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);t.setJustificationMode(android.graphics.text.LineBreaker.JUSTIFICATION_MODE_NONE);t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);t.setLetterSpacing(0.01f);if(Build.VERSION.SDK_INT>=28)t.setFallbackLineSpacing(true);}
    TextView chip(String text,boolean selected,Runnable action){TextView t=text(text,ACTION,selected?(isDark()?D_PAPER:WHITE):second(),selected);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(CONTROL));t.setMinWidth(dp(CONTROL));t.setBackground(new InsetDrawable(ripple(selected?ink():cardColor(),CAPSULE),dp(XS),dp(XS),dp(XS),dp(XS)));t.setSelected(selected);pad(t,LG,XS,LG,XS);t.setFocusable(true);t.setOnClickListener(v->action.run());return t;}
    TextView filterPill(String text,boolean selected,Runnable action){
        TextView t=text(text,13,selected?((isDark()&&accentMode()==4)?D_PAPER:WHITE):second(),selected);
        t.setGravity(Gravity.CENTER);t.setSingleLine(true);
        t.setMinHeight(dp(32));
        t.setBackground(ripple(selected?accent():cardColor(),16f));
        pad(t,14,5,14,5);
        t.setSelected(selected);t.setFocusable(true);
        t.setOnClickListener(v->action.run());
        AppMotion.press(t,this::motion);
        return t;
    }
    /** Aligned on the exact 20dp vertical axis matching text inside cards (16dp page + 4dp pad = 20dp). */
    TextView timelineHeader(String text,boolean first){
        TextView t=text(text,12,muted(),true);
        t.setLetterSpacing(0.04f);
        pad(t,XS,first?SM:MD,0,XS);
        return t;
    }
    TextView headerPillAction(String text,Runnable click){
        TextView t=text(text,13,softAccentInk(),true);
        t.setGravity(Gravity.CENTER);t.setSingleLine(true);
        t.setMinHeight(dp(34));
        t.setBackground(ripple(tint(),18f));
        pad(t,14,6,14,6);
        t.setFocusable(true);
        t.setOnClickListener(v->click.run());
        AppMotion.press(t,this::motion);
        return t;
    }
    float density(){return c.getResources().getDisplayMetrics().density;}
    int dp(float v){return (int)(v*density()+.5f);}
    LinearLayout col(){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout readingColumn(){return new ReadingColumn(c,dp(READING_MAX_WIDTH));}
    LinearLayout toolbar(){return new BalancedToolbar(c,dp(READING_MAX_WIDTH));}
    void centerHeader(LinearLayout bar,LinearLayout words){words.setGravity(Gravity.CENTER);for(int i=0;i<words.getChildCount();i++){View v=words.getChildAt(i);if(v instanceof TextView)((TextView)v).setGravity(Gravity.CENTER);}if(bar instanceof BalancedToolbar)((BalancedToolbar)bar).center(words);}
    LinearLayout row(){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    GradientDrawable shape(int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    GradientDrawable borderedShape(int color,int strokeColor,float strokeDp,float radius){GradientDrawable d=shape(color,radius);d.setStroke(Math.max(1,dp(strokeDp)),strokeColor);return d;}
    RippleDrawable ripple(int color,float radius){return new RippleDrawable(ColorStateList.valueOf(rippleColor()),shape(color,radius),shape(Color.WHITE,radius));}
    void pad(View v,int l,int t,int r,int b){v.setPadding(dp(l),dp(t),dp(r),dp(b));}
    TextView text(String s,int size,int color,boolean medium){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);t.setTypeface(fonts.get(medium));return t;}
    TextView body(String s){TextView t=text(s,BODY,ink(),false);bodyStyle(t);return t;}
    /** Long-form reading body with generous M3 CJK 1.56x line height. */
    TextView readingBody(String s){TextView t=body(s);t.setLineSpacing(0,articleLineSpacing(readingMode()));t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_HIGH_QUALITY);return t;}
    TextView markdown(String raw,boolean article){TextView t=readingBody("");markdownInto(t,raw,article,"");t.setTextIsSelectable(true);return t;}
    void addMarkdown(LinearLayout parent,String raw){MarkdownReading.addArticle(parent,this,raw);}
    void markdownInto(TextView t,String raw,boolean article,String query){MarkdownReading.apply(t,this,raw,article,query);}
    EditText searchField(String query){EditText e=input();e.setSingleLine(true);e.setTextSize(ACTION);e.setMinHeight(dp(SEARCH_HEIGHT));e.setMinimumHeight(dp(SEARCH_HEIGHT));e.setBackground(shape(cardColor(),CAPSULE));pad(e,LG,XS,LG,XS);e.setHint("搜索笔记");e.setText(query);e.setSelection(e.length());e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);return e;}
    TextView label(String s){TextView t=text(s,META,muted(),false);t.setLineSpacing(0,1.3f);return t;}
    TextView title(String s){TextView t=text(s,TITLE,ink(),true);t.setLetterSpacing(-0.01f);return t;}
    TextView settingHeading(String s){TextView t=text(s,META,muted(),true);t.setLetterSpacing(0.04f);pad(t,XS,0,0,0);return t;}
    TextView edgeAction(String s,boolean right,Runnable click){TextView t=button(s,false,click);t.setSingleLine(true);t.setGravity((right?Gravity.END:Gravity.START)|Gravity.CENTER_VERTICAL);pad(t,XS,XS,XS,XS);return t;}
    TextView button(String s,boolean primary,Runnable click){TextView t=text(s,ACTION,primary?softAccentInk():accent(),true);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(CONTROL));t.setMinWidth(dp(CONTROL));t.setFocusable(true);pad(t,MD,XS,MD,XS);t.setBackground(primary?new InsetDrawable(ripple(tint(),SMALL_RADIUS),0,dp(XS),0,dp(XS)):ripple(Color.TRANSPARENT,SMALL_RADIUS));t.setOnClickListener(v->click.run());AppMotion.press(t,this::motion);return t;}
    LinearLayout insightCard(boolean highlighted,Runnable click){LinearLayout l=card();l.setBackground(click==null?shape(cardColor(),RADIUS):ripple(cardColor(),RADIUS));if(click!=null){l.setOnClickListener(v->click.run());l.setFocusable(true);}return l;}
    void indexRow(LinearLayout row,Runnable click){Glyph arrow=new Glyph(c,11,muted());row.addView(arrow,new LinearLayout.LayoutParams(dp(GLYPH_ARROW_BOX),dp(GLYPH_ARROW_BOX)));arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.setBackground(ripple(Color.TRANSPARENT,SMALL_RADIUS));row.setOnClickListener(v->click.run());row.setFocusable(true);}
    TextView homeTitle(String s){TextView t=text(s,HOME_TITLE,ink(),true);t.setLetterSpacing(-0.01f);return t;}
    TextView noteDate(String s){return text(s,NOTE_META,muted(),false);}
    LinearLayout noteSurface(){LinearLayout l=card();l.setBackground(shape(cardColor(),RADIUS));l.setElevation(0f);l.setTranslationZ(0f);return l;}
    TextView noteCardBody(String s){TextView t=body(s);t.setJustificationMode(android.graphics.text.LineBreaker.JUSTIFICATION_MODE_NONE);t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_HIGH_QUALITY);return t;}
    LinearLayout card(){LinearLayout l=col();l.setBackground(shape(cardColor(),RADIUS));pad(l,PAD,PAD,PAD,PAD);l.setElevation(0f);l.setTranslationZ(0f);return l;}
    void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    void addCentered(LinearLayout l,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.gravity=Gravity.CENTER_HORIZONTAL;l.addView(v,p);}
    WrappingRow flow(int horizontal,int vertical){return new WrappingRow(c,dp(horizontal),dp(vertical));}
    void addListCard(LinearLayout l,View v){boolean previous=l.getChildCount()>0&&l.getChildAt(l.getChildCount()-1).getTag() instanceof Long;LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(SpaceRules.gapBeforeCard(previous,NOTE_GAP));l.addView(v,p);}
    void gap(LinearLayout l,int size){View v=new View(c);l.addView(v,new LinearLayout.LayoutParams(1,dp(size)));}
    void weighted(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void hgap(LinearLayout l,int size){l.addView(new View(c),new LinearLayout.LayoutParams(dp(size),1));}
    boolean reducedMotion(){return c.getSharedPreferences("appearance",0).getBoolean("reduce_motion",false);}
    void reducedMotion(boolean value){c.getSharedPreferences("appearance",0).edit().putBoolean("reduce_motion",value).apply();}
    boolean motion(){return NavigationState.animate(reducedMotion(),ValueAnimator.areAnimatorsEnabled());}
    void enter(View v,boolean detail){if(!motion()){AppMotion.reset(v);return;}AppMotion.appear(v,detail?DETAIL_MOTION:MOTION,dp(detail?DETAIL_SHIFT:0),detail?.94f:.96f);}
    void fade(View v){enter(v,false);}
    void updateProcessing(LinearLayout row,String label){
        TextView text=row.findViewWithTag("processing_text");
        if(text!=null)text.setText(label);
    }
    LinearLayout processingLabel(String label){LinearLayout line=row();ProcessingDot dot=new ProcessingDot(c,this);pad(line,0,SM,0,SM);line.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);line.addView(dot,new LinearLayout.LayoutParams(dp(XL),dp(XL)));hgap(line,SM);TextView status=text(label,ACTION,aiInk(),true);status.setTag("processing_text");line.addView(status,new LinearLayout.LayoutParams(0,-2,1));return line;}
    View captureNavigationButton(Runnable onTap,Runnable onHold){
        FrameLayout add=new FrameLayout(c);
        add.setContentDescription("新建文字笔记；长按开始录音");
        add.setBackground(ripple(accent(),28f));
        add.setElevation(dp(6));
        if(Build.VERSION.SDK_INT>=28){add.setOutlineAmbientShadowColor(CARD_SHADOW);add.setOutlineSpotShadowColor(CARD_SHADOW);}
        add.setFocusable(true);add.setClickable(true);add.setLongClickable(true);
        Glyph plus=new Glyph(c,8,(isDark()&&accentMode()==4)?D_PAPER:WHITE,20);
        plus.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add.addView(plus,new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER));
        add.setOnClickListener(v->onTap.run());
        AppMotion.press(add,this::motion);
        add.setOnLongClickListener(v->{haptic(add);onHold.run();return true;});
        return add;
    }
    TextView editorTool(String label,String description,int style,Runnable click){
        TextView tool=new TextView(c);
        tool.setText(label);
        tool.setTextSize(15);
        tool.setTextColor(second());
        tool.setTypeface(fonts.get(style==Typeface.BOLD),style);
        tool.setGravity(Gravity.CENTER);
        tool.setIncludeFontPadding(false);
        tool.setContentDescription(description);
        tool.setMinHeight(dp(44));
        tool.setBackground(ripple(Color.TRANSPARENT,SMALL_RADIUS));
        tool.setOnClickListener(v->click.run());
        AppMotion.press(tool,this::motion);
        return tool;
    }
    LinearLayout dock(){LinearLayout l=col();l.setBackgroundColor(Color.TRANSPARENT);pad(l,0,0,0,0);return l;}
    TextView iconButton(String glyph,String description,Runnable click){TextView t=text(glyph,ICON,second(),false);t.setGravity(Gravity.CENTER);t.setBackground(ripple(Color.TRANSPARENT,CAPSULE));t.setContentDescription(description);t.setMinHeight(dp(CONTROL));t.setMinWidth(dp(CONTROL));t.setOnClickListener(v->click.run());AppMotion.press(t,this::motion);return t;}
    LinearLayout article(){LinearLayout l=col();pad(l,0,SM,0,MD);return l;}
    View icon(int type,String description,Runnable action){Glyph g=new Glyph(c,type,second());g.setBackground(ripple(Color.TRANSPARENT,CAPSULE));g.setContentDescription(description);g.setMinimumWidth(dp(CONTROL));g.setMinimumHeight(dp(CONTROL));g.setFocusable(true);g.setOnClickListener(v->action.run());return g;}
    void toolbarIcon(LinearLayout bar,int type,String description,Runnable action){bar.addView(icon(type,description,action),new LinearLayout.LayoutParams(dp(CONTROL),dp(CONTROL)));}
    void compactIcon(LinearLayout bar,int type,String description,Runnable action){Glyph g=new Glyph(c,type,muted(),16);g.setBackground(ripple(Color.TRANSPARENT,CAPSULE));g.setContentDescription(description);g.setFocusable(true);g.setOnClickListener(v->action.run());bar.addView(g,new LinearLayout.LayoutParams(dp(44),dp(40)));}
    void divider(LinearLayout l){View v=new View(c);v.setBackgroundColor(line());l.addView(v,new LinearLayout.LayoutParams(-1,Math.max(1,dp(.5f))));}
    void verticalDivider(LinearLayout l){View v=new View(c);v.setBackgroundColor(line());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(Math.max(1,dp(.5f)),dp(26));lp.gravity=Gravity.CENTER_VERTICAL;l.addView(v,lp);}
    LinearLayout settingCard(){LinearLayout l=col();l.setBackground(shape(cardColor(),RADIUS));pad(l,PAD,XS,PAD,XS);l.setElevation(0f);l.setTranslationZ(0f);return l;}
    View setting(String title,Runnable click){return settingValue(title,"",false,click);}
    View settingValue(String title,String value,boolean accentVal,Runnable click){
        LinearLayout r=row();r.setMinimumHeight(dp(52));pad(r,0,XS,0,XS);r.setBackground(ripple(Color.TRANSPARENT,SMALL_RADIUS));
        TextView t=text(title,ACTION,ink(),false);r.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        if(value!=null&&!value.isEmpty()){
            hgap(r,SM);
            TextView v=text(value,13,accentVal?aiInk():muted(),accentVal);
            digits(v);v.setMaxLines(1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);
            r.addView(v,new LinearLayout.LayoutParams(-2,-2));
        }
        Glyph arrow=new Glyph(c,11,muted());hgap(r,XS);r.addView(arrow,new LinearLayout.LayoutParams(dp(GLYPH_ARROW_BOX),dp(GLYPH_ARROW_BOX)));arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        r.setContentDescription(value==null||value.isEmpty()?title:title+"，"+value);r.setFocusable(true);r.setOnClickListener(v->click.run());return r;
    }
    void switchStyle(Switch sw){sw.setTextSize(ACTION);sw.setTextColor(ink());sw.setTypeface(fonts.get(false));sw.setMinHeight(dp(52));sw.setMinimumHeight(dp(52));sw.setSwitchPadding(dp(MD));sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent(),thumbOff()}));sw.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{trackOn(),line()}));}
    void updateText(TextView t,String value){if(!android.text.TextUtils.equals(t.getText(),value))t.setText(value);}
    void digits(TextView t){t.setFontFeatureSettings("tnum");}
    void revealOnce(LinearLayout parent,String title,java.util.function.Consumer<LinearLayout> populate){
        View trigger=setting(title,()->{});add(parent,trigger);
        trigger.setOnClickListener(v->{if(v.getParent()!=parent)return;v.setEnabled(false);LinearLayout block=col();populate.accept(block);int index=parent.indexOfChild(v);parent.removeView(v);parent.addView(block,index,new LinearLayout.LayoutParams(-1,-2));if(motion()){block.setAlpha(0f);block.animate().alpha(1f).setDuration(200).setInterpolator(AppMotion.easing()).start();}});
    }
    void disclosure(LinearLayout parent,String title,java.util.function.Consumer<LinearLayout> populate){
        LinearLayout block=col(), heading=row();heading.setMinimumHeight(dp(CONTROL));heading.setBackground(ripple(Color.TRANSPARENT,SMALL_RADIUS));heading.setFocusable(true);
        TextView label=text(title,ACTION,second(),true);heading.addView(label,new LinearLayout.LayoutParams(0,-2,1));Glyph arrow=new Glyph(c,11,muted());heading.addView(arrow,new LinearLayout.LayoutParams(dp(GLYPH_ARROW_BOX),dp(GLYPH_ARROW_BOX)));arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);heading.setContentDescription(title+"，已折叠");add(parent,heading);add(parent,block);block.setVisibility(View.GONE);
        FoldMotion fold=new FoldMotion(block);
        String key=title.contains(" · ")?title.substring(0,title.indexOf(" · ")):title;
        DisclosureEntry entry=new DisclosureEntry(key,fold);heading.setTag(entry);
        Runnable update=()->{boolean open=fold.expanded();heading.setContentDescription(title+(open?"，已展开":"，已折叠"));heading.setSelected(open);arrow.animate().cancel();if(motion())arrow.animate().rotation(open?90:0).setDuration(STATE).setInterpolator(AppMotion.easing()).start();else arrow.setRotation(open?90:0);};
        heading.setOnClickListener(v->{boolean expand=!fold.expanded();if(expand&&block.getChildCount()==0)populate.accept(block);fold.set(expand,motion());update.run();});
        block.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){}public void onViewDetachedFromWindow(View v){fold.detach();arrow.animate().cancel();}});
        Object state=parent.getTag();if(state instanceof java.util.Set&&((java.util.Set<?>)state).contains(key)){populate.accept(block);fold.set(true,false);arrow.setRotation(90);heading.setSelected(true);heading.setContentDescription(title+"，已展开");}
    }
    private static final class DisclosureEntry {final String title;final FoldMotion fold;DisclosureEntry(String title,FoldMotion fold){this.title=title;this.fold=fold;}}
    java.util.Set<String> expandedSections(LinearLayout parent){java.util.Set<String> result=new java.util.HashSet<>();if(parent!=null)for(int i=0;i<parent.getChildCount();i++){Object tag=parent.getChildAt(i).getTag();if(tag instanceof DisclosureEntry){DisclosureEntry e=(DisclosureEntry)tag;if(e.fold.expanded())result.add(e.title);}}return result;}
    void menu(String[] items,java.util.function.IntConsumer action){AppSheet.show(c,this,items,action);}
    void haptic(View v){if(v!=null)v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);}
    void editableTypography(EditText e){bodyStyle(e);e.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);e.setLetterSpacing(0f);}
    void inputStyle(EditText e){editableTypography(e);pad(e,MD,SM,MD,SM);e.setMinHeight(dp(CONTROL));e.setBackground(shape(softNeutral(),SMALL_RADIUS));e.setHintTextColor(muted());}
    TextView subheading(String s){return text(s,SUBTITLE,ink(),true);}
    TextView actionText(String s){return text(s,ACTION,second(),false);}
    TextView metric(String s){TextView t=text(s,METRIC,ink(),true);digits(t);return t;}
    TextView calendarDay(String s,boolean selected){TextView t=text(s,META,selected?accent():muted(),selected);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(CALENDAR_HEIGHT));if(selected)t.setBackground(shape(tint(),SMALL_RADIUS));return t;}
    int knowledgeInk(int color){return new int[]{softAccentInk(),warmInk(),aiInk(),slateInk()}[Math.floorMod(color,4)];}
    int knowledgeTint(int color){return new int[]{tint(),warmTint(),aiTint(),slateTint()}[Math.floorMod(color,4)];}
    TextView knowledgeTag(String title,int color){TextView t=text(title,11,knowledgeInk(color),true);t.setBackground(ripple(knowledgeTint(color),7));pad(t,8,3,8,3);t.setGravity(Gravity.CENTER);return t;}
    TextView addTagPill(Runnable click){TextView t=text("+ 标签",11,muted(),false);t.setBackground(ripple(softNeutral(),7));pad(t,7,3,7,3);t.setGravity(Gravity.CENTER);t.setFocusable(true);t.setOnClickListener(v->click.run());AppMotion.press(t,this::motion);return t;}
    TextView stateTag(String title,boolean ai){TextView t=text(title,11,ai?aiInk():warmInk(),false);t.setGravity(Gravity.CENTER);t.setBackground(shape(ai?aiTint():warmTint(),6));pad(t,8,3,8,3);return t;}
    void captureMark(View v,boolean recording){v.setBackground(new InsetDrawable(ripple(recording?errorColor():accent(),CAPSULE),dp(XS)));if(v instanceof Glyph)((Glyph)v).setColor(WHITE);}
    TextView captureAction(String title,boolean primary,Runnable click){TextView t=text(title,ACTION,primary?((isDark()&&accentMode()==4)?D_PAPER:WHITE):second(),true);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(CONTROL));t.setBackground(ripple(primary?accent():softNeutral(),SMALL_RADIUS));pad(t,XS,SM,XS,SM);t.setOnClickListener(v->click.run());AppMotion.press(t,this::motion);return t;}
    LinearLayout compactPeriods(int selected,boolean animateSelection,java.util.function.IntConsumer choose){
        if(c.getResources().getConfiguration().fontScale>1.15f || c.getResources().getConfiguration().screenWidthDp<320)return periods(selected,animateSelection,choose);
        return periodLine(0,Core.PERIODS.length,selected,animateSelection,choose);
    }
    private LinearLayout periodLine(int start,int end,int selected,boolean animateSelection,java.util.function.IntConsumer choose){LinearLayout line=row();for(int i=start;i<end;i++){final int index=i;boolean active=i==selected;LinearLayout cell=col();cell.setGravity(Gravity.CENTER);cell.setMinimumHeight(dp(44));cell.setBackground(ripple(Color.TRANSPARENT,SMALL_RADIUS));TextView t=text(Core.PERIODS[i],13,active?ink():muted(),active);t.setGravity(Gravity.CENTER);t.setSingleLine(true);add(cell,t);gap(cell,XS+1);View underline=new View(c);underline.setBackground(shape(active?accent():Color.TRANSPARENT,INDICATOR_RADIUS));cell.addView(underline,new LinearLayout.LayoutParams(dp(INDICATOR_WIDTH),dp(INDICATOR_HEIGHT)));cell.setSelected(active);cell.setContentDescription(Core.PERIODS[i]);cell.setFocusable(true);cell.setOnClickListener(v->choose.accept(index));if(active&&animateSelection&&motion()){underline.setScaleX(0.3f);underline.animate().scaleX(1f).setDuration(TAB_IN).setInterpolator(AppMotion.easing()).start();}weighted(line,cell);}return line;}
    LinearLayout periods(int selected,boolean animateSelection,java.util.function.IntConsumer choose){LinearLayout grid=col();for(int start=0;start<Core.PERIODS.length;start+=PERIOD_COLS)add(grid,periodLine(start,Math.min(start+PERIOD_COLS,Core.PERIODS.length),selected,animateSelection,choose));return grid;}
    AudioStrip audioSurface(View play,View seek,View time){AudioStrip l=new AudioStrip(c,dp(34),dp(6),dp(AUDIO_MIN_SEEK),play,seek,time);l.setBackground(shape(softSurface(),10f));pad(l,6,3,10,3);return l;}
    LinearLayout capsule(){LinearLayout l=row();MaterialSurface.apply(l,this,CAPSULE,GlassGrade.COMPOSER,true);l.setMinimumHeight(dp(CAPTURE_HEIGHT));pad(l,XS,XS,XS,XS);return l;}
    LinearLayout navigationItem(int type,String title,boolean selected,boolean animateSelection,Runnable click){
        LinearLayout item=col();item.setGravity(Gravity.CENTER);item.setSelected(selected);
        item.setBackground(ripple(selected?tint():Color.TRANSPARENT,22f));pad(item,XS,XS,XS,XS);item.setMinimumHeight(dp(46));
        Glyph g=new Glyph(c,type,selected?accent():muted(),NAV_ICON);
        LinearLayout.LayoutParams icon=new LinearLayout.LayoutParams(dp(NAV_GLYPH_BOX),dp(NAV_GLYPH_BOX));icon.gravity=Gravity.CENTER;
        item.addView(g,icon);
        TextView t=text(title,NAV_TEXT,selected?accent():muted(),selected);t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams textLp=new LinearLayout.LayoutParams(-1,-2);textLp.topMargin=dp(2);
        item.addView(t,textLp);
        item.setContentDescription(title+(selected?"，当前页面":""));item.setFocusable(true);item.setClickable(true);
        if(android.os.Build.VERSION.SDK_INT>=30)item.setStateDescription(selected?"已选中":"未选中");
        AppMotion.press(item,this::motion);item.setOnClickListener(v->click.run());if(selected&&animateSelection)AppMotion.afterLayout(g,()->AppMotion.pulse(g,motion()));return item;
    }
    void selectNavigation(View v,String title,boolean selected,boolean animateSelection){
        LinearLayout item=(LinearLayout)v;
        Glyph g=(Glyph)item.getChildAt(0);
        TextView t=(TextView)item.getChildAt(1);
        boolean changed=item.isSelected()!=selected;item.setSelected(selected);
        item.setBackground(ripple(selected?tint():Color.TRANSPARENT,22f));
        item.setContentDescription(title+(selected?"，当前页面":""));
        if(android.os.Build.VERSION.SDK_INT>=30)item.setStateDescription(selected?"已选中":"未选中");
        int target=selected?accent():muted();
        Object old=t.getTag();if(old instanceof ValueAnimator)((ValueAnimator)old).cancel();
        t.setTypeface(fonts.get(selected));
        if(changed&&animateSelection&&motion()){ValueAnimator a=ValueAnimator.ofArgb(t.getCurrentTextColor(),target);a.setDuration(NAV_COLOR_MS);a.addUpdateListener(value->{int color=(Integer)value.getAnimatedValue();g.setColor(color);t.setTextColor(color);});t.setTag(a);a.start();if(selected)AppMotion.pulse(g,motion());else AppMotion.reset(g);}else{g.setColor(target);t.setTextColor(target);}
    }
    CheckBox check(String title,boolean checked){CheckBox b=new CheckBox(c);b.setText(title);b.setTextColor(ink());b.setTypeface(fonts.get(false));b.setTextSize(ACTION);b.setMinimumHeight(dp(CONTROL));b.setButtonTintList(ColorStateList.valueOf(accent()));b.setChecked(checked);return b;}
    Switch toggle(String title,boolean checked){Switch sw=new Switch(c);sw.setText(title);switchStyle(sw);sw.setChecked(checked);return sw;}
    EditText input(){EditText e=new EditText(c);inputStyle(e);return e;}
    EditText editor(){EditText e=new EditText(c);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);editableTypography(e);e.setLineSpacing(0,articleLineSpacing(readingMode()));pad(e,0,XS,0,SM);e.setBackgroundColor(Color.TRANSPARENT);e.setGravity(Gravity.TOP|Gravity.START);e.setMinLines(EDITOR_MIN_LINES);e.setHorizontallyScrolling(false);e.setHintTextColor(muted());return e;}
    Glyph playbackButton(){Glyph g=new Glyph(c,12,(isDark()&&accentMode()==4)?D_PAPER:WHITE,12);g.setBackground(new InsetDrawable(ripple(accent(),CAPSULE),dp(3)));g.setFocusable(true);g.setContentDescription("播放原始录音");return g;}
    void playbackState(Glyph g,boolean playing,String description){g.setType(playing?13:12);g.setContentDescription(description);}
    SeekBar seek(){SeekBar s=new SeekBar(c);s.setProgressTintList(ColorStateList.valueOf(accent()));s.setProgressBackgroundTintList(ColorStateList.valueOf(line()));pad(s,4,0,4,0);GradientDrawable thumb=shape(accent(),4f);thumb.setSize(dp(8),dp(8));s.setThumb(thumb);return s;}
    LinearLayout emptyState(String title,String desc){LinearLayout l=article();pad(l,XS,XL,XS,MD);add(l,text(title,SUBTITLE,ink(),true));if(!desc.isEmpty()){gap(l,SM);add(l,label(desc));}return l;}
    TextView status(String s){TextView t=label(s);pad(t,SM,SM,LG,SM);t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);return t;}
    void showFeedback(String s){Toast.makeText(c,s,Toast.LENGTH_SHORT).show();}
    AlertDialog.Builder dialog(){return dialog(false);}
    AlertDialog.Builder dangerDialog(){return dialog(true);}
    private AlertDialog.Builder dialog(boolean danger){return new AlertDialog.Builder(c,R.style.PianyuDialog){
        private boolean compactInput;
        @Override public AlertDialog.Builder setView(View view){if(view instanceof EditText){EditText e=(EditText)view;compactInput=(e.getInputType()&android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE)==0;LinearLayout fields=col();pad(fields,DIALOG_PAD,SM,DIALOG_PAD,SM);add(fields,e);return super.setView(fields);}return super.setView(view);}
        @Override public AlertDialog.Builder setTitle(CharSequence title){TextView t=text(String.valueOf(title),DIALOG_TITLE,ink(),true);t.setGravity(Gravity.CENTER);pad(t,DIALOG_PAD,DIALOG_PAD,DIALOG_PAD,SM);return super.setCustomTitle(t);}
        @Override public AlertDialog show(){AlertDialog a=create();showDialog(a,danger,true,compactInput);return a;}
    };}
    /** Theme-safe single-choice dialog that never suffers from dark-mode native ListView black-on-dark text. */
    void singleChoiceDialog(String title,String[] items,int selected,java.util.function.IntConsumer choose){
        LinearLayout list=col();pad(list,DIALOG_PAD,SM,DIALOG_PAD,SM);
        final AlertDialog[] holder=new AlertDialog[1];
        for(int i=0;i<items.length;i++){
            final int index=i;
            boolean active=i==selected;
            LinearLayout row=row();row.setMinimumHeight(dp(CONTROL));pad(row,MD,SM,MD,SM);
            row.setBackground(ripple(active?tint():Color.TRANSPARENT,SMALL_RADIUS));
            TextView label=text(items[i],ACTION,active?softAccentInk():ink(),active);
            row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
            if(active){TextView check=text("✓",ACTION,accent(),true);row.addView(check);}
            row.setFocusable(true);
            row.setOnClickListener(v->{if(holder[0]!=null)holder[0].dismiss();choose.accept(index);});
            add(list,row);
            if(i+1<items.length)gap(list,XS);
        }
        holder[0]=dialog().setTitle(title).setView(list).setNegativeButton("取消",null).show();
    }
    private int pickerTheme(){return isDark()?android.R.style.Theme_Material_Dialog_Alert:R.style.PianyuDialog;}
    void datePicker(DatePickerDialog.OnDateSetListener listener,int y,int m,int day){showDialog(new DatePickerDialog(c,pickerTheme(),listener,y,m,day),false,false);}
    void timePicker(TimePickerDialog.OnTimeSetListener listener,int hour,int minute){showDialog(new TimePickerDialog(c,pickerTheme(),listener,hour,minute,true),false,false);}
    private void showDialog(AlertDialog a,boolean danger,boolean appOwned){showDialog(a,danger,appOwned,false);}
    private void showDialog(AlertDialog a,boolean danger,boolean appOwned,boolean compactInput){styleDialogWindow(a);if(appOwned&&a.getWindow()!=null)a.getWindow().setWindowAnimations(motion()?R.style.PianyuDialogSpringMotion:0);a.show();Window w=a.getWindow();if(w!=null){int available=c.getResources().getDisplayMetrics().widthPixels-dp(LG*2);int max=appOwned?(compactInput?DIALOG_INPUT_WIDTH:DIALOG_MAX_WIDTH)+XS*2:SHEET_MAX_WIDTH;w.setLayout(Math.min(dp(max),Math.max(1,available)),WindowManager.LayoutParams.WRAP_CONTENT);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);}TextView msg=a.findViewById(android.R.id.message);if(msg!=null){msg.setTypeface(fonts.get(false));msg.setTextSize(ACTION);msg.setTextColor(second());msg.setLineSpacing(0,LINE_COMPACT);if(appOwned&&PolishRules.centerMessage(msg.getText().toString()))msg.setGravity(Gravity.CENTER);}if(appOwned){DialogActions.install(a,this,danger);if(w!=null&&motion()){View panel=w.getDecorView().findViewById(android.R.id.content);if(panel!=null){panel.setAlpha(0);AppMotion.afterLayout(panel,()->{if(a.isShowing())AppMotion.pop(panel,DIALOG_IN,dp(XS),PANEL_START_SCALE,MotionRules.Spring.SOFT);});}}}else styleDialogButtons(a,danger); }
    private void styleDialogWindow(AlertDialog a){Window w=a.getWindow();if(w==null)return;w.setBackgroundDrawable(new InsetDrawable(MaterialSurface.surface(this,DIALOG_RADIUS,GlassGrade.CAPTURE,windowBlur()),dp(XS)));styleOverlay(w,GlassGrade.CAPTURE);w.setWindowAnimations(motion()?R.style.PianyuDialogMotion:0);
    }
    boolean windowBlur(){if(Build.VERSION.SDK_INT<31)return false;WindowManager manager=(WindowManager)c.getSystemService(Context.WINDOW_SERVICE);return manager!=null&&manager.isCrossWindowBlurEnabled();}
    void styleOverlay(Window w,GlassGrade grade){w.setDimAmount(isDark()?.48f:DIM);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        if(Build.VERSION.SDK_INT>=31){WindowManager manager=(WindowManager)c.getSystemService(Context.WINDOW_SERVICE);if(manager!=null&&manager.isCrossWindowBlurEnabled()){WindowManager.LayoutParams attrs=w.getAttributes();attrs.setBlurBehindRadius(dp(grade.blur));w.setAttributes(attrs);w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);}}
    }
    private void styleDialogButtons(AlertDialog a,boolean danger){
        for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){Button b=a.getButton(which);if(b!=null){b.setTextColor(which==AlertDialog.BUTTON_POSITIVE?(danger?errorColor():accent()):second());b.setTextSize(ACTION);b.setTypeface(fonts.get(true));b.setAllCaps(false);b.setMinHeight(dp(CONTROL));b.setBackground(ripple(Color.TRANSPARENT,SMALL_RADIUS));}}
    }
}
