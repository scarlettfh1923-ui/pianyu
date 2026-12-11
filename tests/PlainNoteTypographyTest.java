package com.pianyu.notes;
public final class PlainNoteTypographyTest {
  static void check(String a,String b){if(!a.equals(b))throw new AssertionError("paragraph mismatch: "+a+" vs "+b);}
  public static void main(String[] args){
    check("第一段\n\n第二段",PlainNoteTypography.normalize("第一段\r\n\r\n第二段"));
    check("第一段\n第二段",PlainNoteTypography.normalize("第一段\n第二段"));
    check("文字\n\n",PlainNoteTypography.normalize("文字\n\n"));
    check("**原样保留**",PlainNoteTypography.normalize("**原样保留**"));
    check("",PlainNoteTypography.normalize(null));
    check("第一段\n第二段",PlainNoteTypography.display("第一段\n\n\n第二段"));
    check("1. 第一条\n2. 第二条",PlainNoteTypography.display("1. 第一条\n    \n\n2. 第二条"));
    check("第一段\n第二段",PlainNoteTypography.display("\n第一段\r\n\r\n第二段\n"));
    check("一行",PlainNoteTypography.display("一行\n\n"));
    check("**原样保留**",PlainNoteTypography.display("**原样保留**"));
    check("",PlainNoteTypography.display(null));
    check("第一行\n",PlainNoteTypography.editing("第一行\n"));
    check("第一行\n",PlainNoteTypography.editing("第一行\n\n"));
    check("第一行\n第二行",PlainNoteTypography.editing("第一行\n\n第二行"));
    System.out.println("PASS plain-note single-break display normalization");
  }
}
