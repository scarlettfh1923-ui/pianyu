package com.pianyu.notes;
import android.media.*;
import java.io.*;

final class Recorder {
    private final android.content.Context context;
    Recorder(android.content.Context context){this.context=context;}
    interface Listener {void finished(File f,long duration,Exception error);}
    private volatile boolean running,paused; private volatile int capturedBytes; private volatile float level; float level(){return paused?0:level;} long duration(){return VoiceRules.millis(capturedBytes,Core.SAMPLE_RATE);} boolean paused(){return paused;} void pause(boolean value){paused=value;level=0;} private volatile AudioRecord active; private Thread thread;
    synchronized boolean isRunning(){return thread!=null;}
    synchronized void start(File file,Listener listener){if(thread!=null)throw new IllegalStateException("正在录音");RecordingRecovery.begin(file);level=0;capturedBytes=0;paused=false;running=true;thread=new Thread(()->capture(file,listener),"pianyu-recorder");
        try{thread.start();}catch(RuntimeException e){running=false;thread=null;RecordingRecovery.finish(file,true);throw e;}}
    void stop(){running=false;AudioRecord a=active;if(a!=null)try{a.stop();}catch(Exception ignored){}}
    private void capture(File file,Listener listener){int bytes=0,checkpoint=0;Exception error=null;AudioRecord a=null;try{int min=AudioRecord.getMinBufferSize(Core.SAMPLE_RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);if(min<=0)throw new IOException("录音设备不可用");if(context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            throw new IOException("录音权限已被关闭");
        a=new AudioRecord(MediaRecorder.AudioSource.MIC,Core.SAMPLE_RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,8192));active=a;if(a.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("录音初始化失败");try(RandomAccessFile out=new RandomAccessFile(file,"rw")){out.setLength(0);Core.wavHeader(out,0);try{if(running)a.startRecording();short[] samples=new short[2048];byte[] pcm=new byte[samples.length*2];int cap=Core.SAMPLE_RATE*LongAudio.RECORD_SECONDS*2;while(running&&bytes<cap){if(paused){if(a.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)try{a.stop();}catch(IllegalStateException ex){if(running)throw ex;}while(running&&paused)Thread.sleep(40);if(!running)break;a.startRecording();continue;}int n=a.read(samples,0,Math.min(samples.length,(cap-bytes)/2));if(n<0){if(!running)break;throw new IOException("录音读取失败 "+n);}if(n==0||paused)continue;level=QuietMotion.level(samples,n);for(int i=0;i<n;i++){pcm[2*i]=(byte)samples[i];pcm[2*i+1]=(byte)(samples[i]>>8);}out.write(pcm,0,n*2);bytes+=n*2;capturedBytes=bytes;if(VoiceRules.checkpointDue(bytes,checkpoint,Core.SAMPLE_RATE)){Core.wavHeader(out,bytes);out.getFD().sync();out.seek(44L+bytes);checkpoint=bytes;}}}finally{Core.wavHeader(out,bytes);out.getFD().sync();}}}catch(Exception e){error=e;}finally{running=false;level=0;active=null;if(a!=null){try{a.stop();}catch(Exception ignored){}a.release();}synchronized(this){thread=null;}if(bytes<3200){file.delete();if(error==null)error=new IOException("录音过短");}listener.finished(file,bytes*1000L/(Core.SAMPLE_RATE*2),error);}}
}
