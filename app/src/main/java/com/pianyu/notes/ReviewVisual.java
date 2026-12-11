package com.pianyu.notes;

import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;
import java.util.function.Consumer;
import static com.pianyu.notes.DesignTokens.*;

/** Clean single-accent review charts and heatmap on airy pure-white cards. */
final class ReviewVisual {
    static View chart(Design d,ReviewStats s,Consumer<ReviewStats.Bucket> open){
        LinearLayout outer=d.col(),row=d.row();row.setGravity(Gravity.BOTTOM);outer.setClipChildren(false);outer.setClipToPadding(false);row.setClipChildren(false);row.setClipToPadding(false);long max=1;for(ReviewStats.Bucket b:s.chart)max=Math.max(max,b.notes);
        int n=s.chart.size();int stride=n<=8?1:Math.max(1,(n+3)/4);
        for(int i=0;i<n;i++){
            ReviewStats.Bucket b=s.chart.get(i);LinearLayout cell=d.col();cell.setGravity(Gravity.CENTER);cell.setClipChildren(false);cell.setClipToPadding(false);FrameLayout track=new FrameLayout(row.getContext());
            View bar=new View(row.getContext());bar.setBackground(d.shape(b.notes==0?d.line():b.notes==max?(d.isDark()?D_WARM_INK:VERMILION):d.accent(),REVIEW_BAR_RADIUS));int h=b.notes==0?d.dp(2):Math.max(d.dp(4),(int)(d.dp(REVIEW_CHART_HEIGHT)*b.notes/(double)max));track.addView(bar,new FrameLayout.LayoutParams(0,h,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));track.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or,ob)->{int width=Math.max(2,Math.min(d.dp(n>20?6:12),Math.round((r-l)*REVIEW_BAR_FRACTION)));ViewGroup.LayoutParams lp=bar.getLayoutParams();if(lp.width!=width){lp.width=width;bar.setLayoutParams(lp);}});
            AppMotion.grow(bar,d,true,Math.min(i*CHART_STAGGER_MS,CHART_DELAY_MAX));if(n<=8){TextView count=d.text(""+b.notes,10,d.muted(),false);count.setGravity(Gravity.CENTER);count.setSingleLine(true);FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,d.dp(18),Gravity.BOTTOM);cp.bottomMargin=h+d.dp(2);track.addView(count,cp);AppMotion.reveal(count,d,Math.min(i*CHART_STAGGER_MS,CHART_DELAY_MAX)+220);}
            cell.addView(track,new LinearLayout.LayoutParams(-1,d.dp(REVIEW_CHART_HEIGHT+(n<=8?20:0))));
            cell.setContentDescription(b.range()+"，"+b.notes+" 则笔记");cell.setFocusable(b.notes>0);cell.setEnabled(b.notes>0);cell.setOnClickListener(v->d.dialog().setTitle(b.range()).setMessage(b.notes+" 则笔记 · "+b.chars+" 字").setPositiveButton("查看笔记",(dialog,which)->open.accept(b)).setNegativeButton("关闭",null).show());d.weighted(row,cell);
        }
        d.add(outer,row);
        d.gap(outer,XS);
        // Dedicated full-width X-axis tick row so multi-character date labels (e.g. "10/26", "11/16") never clip inside narrow bar cells
        LinearLayout axisRow=d.row();
        List<Integer> tickIndices=new ArrayList<>();
        if(n<=8){for(int i=0;i<n;i++)tickIndices.add(i);}
        else{
            tickIndices.add(0);
            int mid1=n/3, mid2=(n*2)/3;
            if(mid1>0&&mid1<n-1)tickIndices.add(mid1);
            if(mid2>mid1&&mid2<n-1)tickIndices.add(mid2);
            if(n>1)tickIndices.add(n-1);
        }
        for(int k=0;k<tickIndices.size();k++){
            ReviewStats.Bucket b=s.chart.get(tickIndices.get(k));
            String label=s.unit==ReviewStats.Unit.DAY?""+b.from.getDayOfMonth():s.unit==ReviewStats.Unit.MONTH?b.from.getMonthValue()+"月":s.unit==ReviewStats.Unit.YEAR?""+b.from.getYear():b.from.getMonthValue()+"/"+b.from.getDayOfMonth();
            TextView tick=d.text(label,10,d.muted(),false);tick.setSingleLine(true);d.digits(tick);
            tick.setGravity(n<=8?Gravity.CENTER:(k==0?Gravity.START:(k==tickIndices.size()-1?Gravity.END:Gravity.CENTER)));
            d.weighted(axisRow,tick);
        }
        d.add(outer,axisRow);
        return outer;
    }
    static View calendar(Design d,ReviewStats s,Consumer<ReviewStats.Bucket> open){
        LinearLayout grid=d.col(),week=d.row();for(String w:new String[]{"一","二","三","四","五","六","日"}){TextView t=d.label(w);t.setGravity(Gravity.CENTER);d.weighted(week,t);}d.add(grid,week);d.gap(grid,SM);
        LocalDate first=s.from.minusDays(s.from.getDayOfWeek().getValue()-1);Map<LocalDate,ReviewStats.Bucket> byDay=new HashMap<>();for(ReviewStats.Bucket b:s.chart)byDay.put(b.from,b);
        for(LocalDate start=first;start.isBefore(s.to);start=start.plusWeeks(1)){LinearLayout line=d.row();for(int i=0;i<7;i++){LocalDate day=start.plusDays(i);ReviewStats.Bucket b=byDay.get(day);int count=s.daily.getOrDefault(day,0),level=ReviewStats.heat(count);TextView t=d.text(b==null?"":""+day.getDayOfMonth(),META,level==4?(d.isDark()?D_PAPER:WHITE):level>=2?d.softAccentInk():d.second(),level>0);t.setGravity(Gravity.CENTER);t.setMinHeight(d.dp(CONTROL));if(b!=null){int[] colors=d.heatColors();t.setBackground(new android.graphics.drawable.InsetDrawable(d.ripple(colors[level],SMALL_RADIUS),d.dp(3),d.dp(4),d.dp(3),d.dp(4)));t.setContentDescription(day+"，"+count+" 则笔记");t.setFocusable(true);t.setOnClickListener(v->open.accept(b));}else t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);d.weighted(line,t);}d.add(grid,line);}
        LinearLayout legend=d.row();legend.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);d.add(legend,d.label("少"));int[] shades=d.heatColors();for(int shade:shades){d.hgap(legend,XS);View swatch=new View(grid.getContext());swatch.setBackground(d.shape(shade,3));legend.addView(swatch,new LinearLayout.LayoutParams(d.dp(10),d.dp(10)));}d.hgap(legend,XS);d.add(legend,d.label("多"));legend.setContentDescription("记录数量色阶：0、1、2、3、4则及以上");legend.setFocusable(true);legend.setMinimumHeight(d.dp(CONTROL));legend.setOnClickListener(v->d.dialog().setMessage("颜色由浅至深：0、1、2、3、4则及以上").setPositiveButton("关闭",null).show());d.add(grid,legend);return grid;
    }
    static View topic(Design d,String name,int count,int max,int color,Runnable action){LinearLayout row=d.row();row.setMinimumHeight(d.dp(CONTROL));TextView label=d.text(name,ACTION,d.ink(),false);label.setMaxLines(2);row.addView(label,new LinearLayout.LayoutParams(0,-2,2));d.hgap(row,SM);FrameLayout track=new FrameLayout(row.getContext());track.setBackground(d.shape(d.softNeutral(),REVIEW_BAR_RADIUS));View bar=new View(row.getContext());bar.setBackground(d.shape(d.knowledgeInk(color),REVIEW_BAR_RADIUS));track.addView(bar,new FrameLayout.LayoutParams(0,-1));track.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{int width=(int)((r-l)*count/(double)Math.max(1,max));ViewGroup.LayoutParams lp=bar.getLayoutParams();if(lp.width!=width){lp.width=width;bar.setLayoutParams(lp);}});AppMotion.grow(bar,d,false,0);row.addView(track,new LinearLayout.LayoutParams(0,d.dp(5),2));d.hgap(row,SM);TextView number=d.text(""+count,META,d.second(),true);d.digits(number);number.setGravity(Gravity.END);row.addView(number,new LinearLayout.LayoutParams(d.dp(32),-2));row.setBackground(d.ripple(android.graphics.Color.TRANSPARENT,SMALL_RADIUS));row.setContentDescription(name+"，"+count+" 则笔记");row.setFocusable(true);row.setOnClickListener(v->action.run());return row;}
    static View index(Design d,ReviewStats.Bucket b,boolean year,Runnable open){LinearLayout row=d.row();row.setMinimumHeight(d.dp(CONTROL));d.pad(row,0,SM,0,SM);LinearLayout left=d.col();String month=b.from.getYear()+"年"+(b.from.getMonthValue()+"月");d.add(left,d.text(year?b.from.getYear()+"年":month,ACTION,d.ink(),true));d.add(left,d.label(b.from.getMonthValue()+"/"+b.from.getDayOfMonth()+"–"+b.to.minusDays(1).getMonthValue()+"/"+b.to.minusDays(1).getDayOfMonth()));row.addView(left,new LinearLayout.LayoutParams(0,-2,1));d.hgap(row,SM);TextView count=d.label(b.notes+"则 · "+ReviewStats.compact(b.chars)+"字");d.digits(count);row.addView(count);d.hgap(row,XS);row.addView(new Glyph(row.getContext(),11,d.muted()),new LinearLayout.LayoutParams(d.dp(GLYPH_ARROW_BOX),d.dp(GLYPH_ARROW_BOX)));row.setBackground(d.ripple(android.graphics.Color.TRANSPARENT,SMALL_RADIUS));row.setContentDescription(b.range()+"，"+b.notes+"则笔记，"+b.chars+"字");row.setFocusable(true);row.setOnClickListener(v->open.run());return row;}
    static void appear(Design d,View graph){if(d.motion()){graph.setAlpha(0f);graph.animate().alpha(1f).setDuration(TAB_IN).setInterpolator(AppMotion.easing()).start();}}
    private ReviewVisual(){}
}
