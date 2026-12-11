package com.pianyu.notes;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

/** Lightweight Android 14/15-compliant microphone foreground service keeping active recording alive across screen-off or app switches. */
public final class RecordingService extends Service {
    private static final String CHANNEL_ID="recording";
    private static final int NOTIF_ID=1109;
    private static final String EXTRA_DESKTOP="desktop";

    static void start(Context c){
        start(c,false);
    }

    static void start(Context c,boolean desktop){
        try{
            Intent i=new Intent(c.getApplicationContext(),RecordingService.class);
            i.putExtra(EXTRA_DESKTOP,desktop);
            c.getApplicationContext().startForegroundService(i);
        }catch(RuntimeException ignored){}
    }

    static void stop(Context c){
        try{
            c.getApplicationContext().stopService(new Intent(c.getApplicationContext(),RecordingService.class));
        }catch(RuntimeException ignored){}
    }

    @Override public int onStartCommand(Intent intent,int flags,int startId){
        try{
            boolean desktop=intent!=null&&intent.getBooleanExtra(EXTRA_DESKTOP,false);
            NotificationManager nm=getSystemService(NotificationManager.class);
            if(nm!=null){
                NotificationChannel ch=new NotificationChannel(CHANNEL_ID,"正在录音",NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
            Intent open=desktop
                ?new Intent(this,DesktopCapture.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                :new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi=PendingIntent.getActivity(this,NOTIF_ID,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            Notification notif=new Notification.Builder(this,CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("片羽正在录音")
                .setContentText(desktop?"桌面录音进行中，点击返回录音浮窗":"锁屏或切到后台仍会持续录制，点击返回")
                .setOngoing(true)
                .setContentIntent(pi)
                .build();
            if(Build.VERSION.SDK_INT>=29){
                startForeground(NOTIF_ID,notif,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            }else{
                startForeground(NOTIF_ID,notif);
            }
        }catch(RuntimeException ignored){}
        return START_NOT_STICKY;
    }

    @Override public void onDestroy(){
        try{stopForeground(STOP_FOREGROUND_REMOVE);}catch(RuntimeException ignored){}
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent){return null;}
}
