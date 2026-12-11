package com.pianyu.notes;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.text.*;
import java.io.*;
import java.util.*;
/** Native A4 PDF, paginates at line boundaries without discarding text. */
final class BookPdf {
    private final PdfDocument doc=new PdfDocument();private PdfDocument.Page page;private int number=0,y;private static final int W=595,H=842,LEFT=52,WIDTH=491,BOTTOM=780;private final TextPaint text=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private void next(){if(page!=null){text.setTextSize(10);text.setColor(DesignTokens.MUTED);page.getCanvas().drawText("片羽 · "+number,LEFT,808,text);doc.finishPage(page);}page=doc.startPage(new PdfDocument.PageInfo.Builder(W,H,++number).create());page.getCanvas().drawColor(0xFFFAF9F5);y=52;}
    private void block(String s,int size,int color){if(s==null||s.isEmpty())return;text.setTextSize(size);text.setColor(color);text.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));StaticLayout layout=StaticLayout.Builder.obtain(s,0,s.length(),text,WIDTH).setIncludePad(false).setLineSpacing(3,1.15f).build();int line=0;while(line<layout.getLineCount()){int start=layout.getLineTop(line),end=line;while(end<layout.getLineCount()&&y+layout.getLineTop(end+1)-start<=BOTTOM)end++;if(end==line){if(y>52){next();text.setTextSize(size);text.setColor(color);continue;}end=line+1;}Canvas c=page.getCanvas();int h=layout.getLineTop(end)-start;c.save();c.clipRect(LEFT,y,LEFT+WIDTH,y+h);c.translate(LEFT,y-start);layout.draw(c);c.restore();y+=h;line=end;if(line<layout.getLineCount()){next();text.setTextSize(size);text.setColor(color);}}y+=12;}
    static void write(OutputStream out,List<Thought.Entry> entries,int year)throws IOException{BookPdf p=new BookPdf();try{p.next();p.block("片羽 · "+(year==0?"全部手记":year+" 思想年鉴"),28,DesignTokens.ACCENT);p.block(entries.size()+" 则记录 · "+Almanac.chars(entries)+" 字",14,DesignTokens.MUTED);p.y+=20;for(Thought.Entry e:entries){if(p.y>710)p.next();p.block(Core.date(e.created)+" · #"+e.id,11,DesignTokens.MUTED);p.block(e.text,14,DesignTokens.INK);p.y+=12;}if(p.page!=null){p.text.setTextSize(10);p.text.setColor(DesignTokens.MUTED);p.page.getCanvas().drawText("片羽 · "+p.number,LEFT,808,p.text);p.doc.finishPage(p.page);p.page=null;}p.doc.writeTo(out);}finally{if(p.page!=null)p.doc.finishPage(p.page);p.doc.close();}}
}
