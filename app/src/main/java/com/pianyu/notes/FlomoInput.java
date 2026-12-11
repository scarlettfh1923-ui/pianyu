package com.pianyu.notes;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

/** Reader for flomo HTML exports: preserves text & audio, converts common inline/list HTML cleanly, ignores benign metadata files. */
final class FlomoInput {
 static final class Memo {String time,body,transcript,path,tags;}
 static String field(String s,String regex)throws IOException {Matcher m=Pattern.compile(regex,Pattern.DOTALL).matcher(s);if(!m.find())throw new IOException("浮墨字段缺失");return m.group(1);}
 static String text(String s)throws IOException {
  s=s.replaceAll("(?i)<br\s*/?>","\n")
     .replaceAll("(?i)</p>\s*<p[^>]*>","\n\n")
     .replaceAll("(?i)</?p[^>]*>","")
     .replaceAll("(?i)<li[^>]*>","- ")
     .replaceAll("(?i)</li>","\n")
     .replaceAll("(?i)</?(?:ul|ol|div|span|b|strong|i|em|u|s|del|mark|code|blockquote|a)(?:\s+[^>]*)?>","");
  if(s.matches("(?s).*<[^>]+>.*"))throw new IOException("尚不支持此富文本格式");
  Matcher m=Pattern.compile("&(#x[0-9a-fA-F]+|#[0-9]+|amp|lt|gt|quot|apos|nbsp);").matcher(s);StringBuffer b=new StringBuffer();while(m.find()){String k=m.group(1);String v;switch(k){case "amp":v="&";break;case "lt":v="<";break;case "gt":v=">";break;case "quot":v="\"";break;case "apos":v="'";break;case "nbsp":v="\u00a0";break;default:v=new String(Character.toChars(Integer.parseInt(k.startsWith("#x")?k.substring(2):k.substring(1),k.startsWith("#x")?16:10)));}m.appendReplacement(b,Matcher.quoteReplacement(v));}m.appendTail(b);return b.toString().trim();
 }
 static List<Memo> parse(String html)throws IOException {List<Memo> out=new ArrayList<>();String[] chunks=html.split("<div class=\"memo\"",-1);for(int i=1;i<chunks.length;i++){String s=chunks[i];Memo m=new Memo();m.tags=field(s,"data-tags=\"([^\"]*)\"");m.time=field(s,"<div class=\"time\">(.*?)</div>");m.body=text(field(s,"<div class=\"content\">(.*?)</div>"));Matcher a=Pattern.compile("<audio\\b[^>]*\\bsrc=\"([^\"]+)\"").matcher(s);m.path="";m.transcript="";if(a.find()){m.path=a.group(1);if(a.find())throw new IOException("暂不支持单条多录音");m.transcript=text(field(s,"<div class=\"audio-player__content\">(.*?)</div>"));}out.add(m);}if(out.isEmpty())throw new IOException("未找到浮墨笔记");return out;}
 static Map<String,File> read(InputStream in,File stage)throws IOException {Map<String,File> files=new HashMap<>();long total=0;int count=0;byte[] b=new byte[8192];try(ZipInputStream z=new ZipInputStream(in)){ZipEntry e;while((e=z.getNextEntry())!=null){if(++count>10001)throw new IOException("条目过多");String p=e.getName();if(p.startsWith("/")||p.contains("\\")||Arrays.asList(p.split("/")).contains(".."))throw new IOException("不安全路径");if(e.isDirectory())continue;String lower=p.toLowerCase(Locale.ROOT);if(lower.startsWith("__macosx/")||lower.endsWith("/.ds_store")||lower.equals(".ds_store")||lower.endsWith(".css")||lower.endsWith(".js"))continue;if(!lower.endsWith(".html")&&!lower.endsWith(".m4a"))throw new IOException("不支持的附件类型："+p);File f=new File(stage,"entry-"+count);if(files.put(p,f)!=null)throw new IOException("重复路径");long size=0;try(OutputStream o=new FileOutputStream(f)){int n;while((n=z.read(b))!=-1){size+=n;total+=n;if(size>ArchiveInput.MAX_AUDIO||total>ArchiveInput.MAX_TOTAL)throw new IOException("档案过大");o.write(b,0,n);}}}}return files;}
}
