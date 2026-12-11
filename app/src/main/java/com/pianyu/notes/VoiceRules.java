package com.pianyu.notes;
/** Pure state/consent policy shared by the voice pipeline and tests. */
final class VoiceRules {
    static final String QUEUED="queued", TRANSCRIBING="transcribing", POLISHING="polishing", FAILED="failed", POLISH_FAILED="polish_failed", INTERRUPTED="interrupted";
    static boolean inFlight(String s){return QUEUED.equals(s)||TRANSCRIBING.equals(s)||POLISHING.equals(s);}
    static String visibleState(String stored,boolean active){return !active&&inFlight(stored)?INTERRUPTED:stored;}
    static String label(String phase,boolean hasText){switch(phase){case QUEUED:return hasText?"等待润色…":"等待转写…";case TRANSCRIBING:return "正在转写录音…";case POLISHING:return "正在润色文字…";case FAILED:return "转写未完成 · 录音已保存";case POLISH_FAILED:return "润色未完成 · 转写已保存";case INTERRUPTED:return hasText?"处理已中断 · 转写已保存":"处理已中断 · 录音已保存";default:return hasText?"":"录音已保存 · 待转写";}}
    static boolean retry(String phase,boolean hasText){return !inFlight(phase)&&(!hasText||FAILED.equals(phase)||POLISH_FAILED.equals(phase)||INTERRUPTED.equals(phase));}
    static String retryLabel(String phase){if(POLISH_FAILED.equals(phase))return "重试润色";if(FAILED.equals(phase))return "重试转写";if(INTERRUPTED.equals(phase))return "继续处理";return "转写录音";}
    static boolean checkpointDue(int bytes,int previous,int rate){return (long)bytes-previous>=rate*2L*5;}
    static long millis(int bytes,int sampleRate){return Math.max(0,bytes)*1000L/(sampleRate*2L);}
    static boolean autoAllowed(boolean configured,boolean consent){return configured&&consent;}
    static float nextSpeed(float speed){return speed==1f?1.25f:speed==1.25f?1.5f:speed==1.5f?2f:1f;}
    static String speedName(float speed){return speed==1.25f?"1.25×":speed==1.5f?"1.5×":speed==2f?"2×":"1×";}
    private VoiceRules(){}
}
