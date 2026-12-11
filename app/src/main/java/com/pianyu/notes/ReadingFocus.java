package com.pianyu.notes;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.util.LinkedHashMap;
import java.util.Map;
/** In-place focus, no screen rebuild, no text mutation or loss of disclosure state. */
final class ReadingFocus {
    private final LinearLayout content,header;
    private final ScrollView scroll;
    private final View article,exit,footer;
    private final boolean keepBack;
    private final Map<View,Integer> hidden=new LinkedHashMap<>();
    private boolean active;
    ReadingFocus(LinearLayout content,LinearLayout header,ScrollView scroll,View article,View exit,boolean keepBack,View footer){this.content=content;this.header=header;this.scroll=scroll;this.article=article;this.exit=exit;this.keepBack=keepBack;this.footer=footer;}
    boolean active(){return active;}
    void toggle(){set(!active);}
    void set(boolean focus){if(active==focus)return;active=focus;int offset=scroll.getScrollY();if(focus){for(int i=0;i<content.getChildCount();i++){View child=content.getChildAt(i);if(child!=article)hide(child);}for(int i=keepBack?1:0;i<header.getChildCount();i++){View child=header.getChildAt(i);if(child!=exit&&child.isClickable())hide(child);}if(footer!=null)hide(footer);}else{for(Map.Entry<View,Integer> e:hidden.entrySet())e.getKey().setVisibility(e.getValue());hidden.clear();}exit.setContentDescription(focus?"退出沉浸阅读":"沉浸阅读");exit.setSelected(focus);if(exit instanceof Glyph)((Glyph)exit).setType(focus?15:14);AppMotion.afterLayout(scroll,()->{if(scroll.isAttachedToWindow())scroll.scrollTo(0,ReadingRules.visibleOffset(offset,content.getHeight()-scroll.getHeight()));});}
    private void hide(View v){hidden.put(v,v.getVisibility());v.setVisibility(View.GONE);}
}
