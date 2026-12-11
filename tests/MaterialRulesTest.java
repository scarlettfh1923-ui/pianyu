package com.pianyu.notes;
public class MaterialRulesTest {
    static void check(boolean pass,String name){if(!pass)throw new AssertionError(name);System.out.println("PASS "+name);}
    public static void main(String[] args){
        check(!MaterialRules.expansionVisible(false,3,false),"short card has no expansion affordance");
        check(MaterialRules.expansionVisible(false,6,true),"truncated card shows expand");
        check(!MaterialRules.expansionVisible(false,6,false),"exact six lines does not show expand");
        check(MaterialRules.expansionVisible(true,10,false),"expanded long card shows collapse");
        check(!MaterialRules.expansionVisible(true,5,false),"shortened expanded card hides affordance");
        check(MaterialRules.sampleSize(1080)==270,"quarter-resolution dock width");
        check(MaterialRules.sampleSize(4320)==512,"dock dimension capped");
        check(MaterialRules.sampleSize(0)==1,"zero-size sample guarded");
        check(MaterialRules.bottomInset(true,145,800)==145,"last card scrolls above dock");
        check(MaterialRules.bottomInset(false,145,800)==0,"focus removes dock inset");
        check(MaterialRules.bottomInset(true,900,800)==800,"dock inset bounded by viewport");
        check(MaterialRules.bottomInset(true,-1,800)==0,"negative inset guarded");
    }
}
