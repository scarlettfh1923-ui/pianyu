import com.pianyu.notes.NavigationState;
public final class NavigationStateTest {
    static void check(boolean value,String label){if(!value)throw new AssertionError(label);System.out.println("PASS "+label);}
    public static void main(String[] args){
        NavigationState n=new NavigationState();check(n.offset(0)==0,"Initial navigation offset");
        n.save(0,480);n.save(1,320);check(n.offset(0)==480&&n.offset(1)==320,"Independent tab offsets");
        n.reset(0);check(n.offset(0)==0&&n.offset(1)==320,"Filter resets only current tab");
        n.save(3,-5);n.save(-1,90);check(n.offset(3)==0&&n.offset(-1)==0,"Invalid scroll input guarded");
        int[] snapshot=n.snapshot();snapshot[1]=10;check(n.offset(1)==320,"Snapshot defensive copy");
        NavigationState recreated=new NavigationState();recreated.restore(n.snapshot());check(recreated.offset(1)==320,"Navigation recreation restores offsets");
        recreated.restore(new int[]{-50,9,7,4,55});check(recreated.offset(0)==0&&recreated.offset(3)==4,"Restoration clamps invalid values");
        check(NavigationState.animate(false,true)&&!NavigationState.animate(true,true)&&!NavigationState.animate(false,false),"Reduced motion and system setting respected");
    }
}
