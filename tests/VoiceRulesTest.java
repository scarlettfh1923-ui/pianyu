package com.pianyu.notes;
public final class VoiceRulesTest {
    private static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+m);}
    public static void main(String[] args){
        check(VoiceRules.autoAllowed(true,true),"Configured and explicitly consented auto upload");
        check(!VoiceRules.autoAllowed(true,false),"Old automatic polish preference cannot authorize audio upload");
        check(!VoiceRules.autoAllowed(false,true),"Missing API key does not start upload");
        for(String phase:new String[]{VoiceRules.QUEUED,VoiceRules.TRANSCRIBING,VoiceRules.POLISHING}){
            check(phase.equals(VoiceRules.visibleState(phase,true)),"Active stage remains visible: "+phase);
            check(VoiceRules.INTERRUPTED.equals(VoiceRules.visibleState(phase,false)),"Process interruption is not misreported as running: "+phase);
            check(!VoiceRules.retry(phase,false),"No duplicate retry while active: "+phase);
        }
        check(VoiceRules.retry(VoiceRules.FAILED,false),"Failed ASR can retry");
        check(VoiceRules.retry(VoiceRules.POLISH_FAILED,true),"Failed polish can retry without retranscribing");
        check(VoiceRules.retry(VoiceRules.INTERRUPTED,true),"Interrupted pipeline can resume manually");
        check(VoiceRules.retry("",false)&&!VoiceRules.retry("",true),"Unprocessed voice can start; finished transcript hides retry");
        check(VoiceRules.label("",true).isEmpty(),"Finished transcript hides status");
        check(VoiceRules.label(VoiceRules.POLISH_FAILED,true).contains("转写已保存"),"Polish failure retains transcript status");
        check(VoiceRules.retryLabel(VoiceRules.FAILED).equals("重试转写")&&VoiceRules.retryLabel(VoiceRules.POLISH_FAILED).equals("重试润色"),"Retry labels distinguish failed processing stage");
        check(!VoiceRules.checkpointDue(159998,0,16000),"Checkpoint waits five seconds");
        check(VoiceRules.checkpointDue(160000,0,16000),"Checkpoint due after five seconds");
        check(!VoiceRules.checkpointDue(160002,160000,16000),"Checkpoint resets after sync");
        check(VoiceRules.millis(32000,16000)==1000,"PCM duration based on captured bytes");
        check(VoiceRules.millis(0,16000)==0,"No recorded samples means zero duration");
        check(VoiceRules.millis(-1,16000)==0,"Negative capture count clamped");
        check(DesignTokens.NAV_ICON==20&&DesignTokens.NAV_GLYPH_BOX>DesignTokens.NAV_ICON,"Navigation glyph has breathing room for fine shadow");
        check(DesignTokens.CAPTURE_HEIGHT>=DesignTokens.CONTROL&&DesignTokens.CAPTURE_MIC>=48,"Core voice entrance retains touch size");
        check(DesignTokens.PERIOD_COLS==3&&Core.PERIODS.length==6,"Visible cycle choices form symmetric two rows");
        check(PolishRules.contrast(DesignTokens.WHITE,DesignTokens.ACCENT)>=4.5,"Primary recorder and period button contrast");
    }
}
