package com.pianyu.notes;
/** UI-only state. Scroll offsets are independent of note storage and tab selection. */
public final class NavigationState {
    private final int[] offsets=new int[4];
    private long homeAnchor;private int homeRelative;
    public void anchor(long id,int relative){homeAnchor=Math.max(0,id);homeRelative=homeAnchor==0?0:relative;}
    public long anchorId(){return homeAnchor;}
    public int anchorRelative(){return homeRelative;}
    public void save(int tab,int y){if(tab>=0&&tab<offsets.length)offsets[tab]=Math.max(0,y);}
    public int offset(int tab){return tab>=0&&tab<offsets.length?offsets[tab]:0;}
    public void reset(int tab){save(tab,0);if(tab==0)anchor(0,0);}
    public int[] snapshot(){return offsets.clone();}
    public void restore(int[] values){if(values!=null)for(int i=0;i<Math.min(values.length,offsets.length);i++)save(i,values[i]);}
    public static boolean animate(boolean reduced,boolean systemEnabled){return !reduced&&systemEnabled;}
}
