package com.pianyu.notes;
/** Neutral light/dark surface material aligned with M3 Surface Container roles. */
enum GlassGrade {
    DOCK(18,0,0xEBF5F6F8,0xFFF5F6F8,0xEB111316,0xFF111316),
    COMPOSER(28,3,0xF2FFFFFF,0xFFFFFFFF,0xF21E2229,0xFF1E2229),
    MENU(32,4,0xF5FFFFFF,0xFFFFFFFF,0xF51C2027,0xFF1C2027),
    CAPTURE(40,6,0xF8FFFFFF,0xFFFFFFFF,0xF81C2027,0xFF1C2027);
    final int blur,elevation,tint,solid,darkTint,darkSolid;
    GlassGrade(int blur,int elevation,int tint,int solid,int darkTint,int darkSolid){
        this.blur=blur;this.elevation=elevation;this.tint=tint;this.solid=solid;this.darkTint=darkTint;this.darkSolid=darkSolid;
    }
    int color(boolean dark,boolean translucent){return dark?(translucent?darkTint:darkSolid):(translucent?tint:solid);}
    int opacity(){return tint>>>24;}
}
