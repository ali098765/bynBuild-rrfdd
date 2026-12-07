package com.motarjem.app

import android.app.*
import android.content.*
import android.graphics.PixelFormat
import android.media.*
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import kotlin.concurrent.thread
import kotlin.math.sqrt

class CaptureService: Service(){
    companion object { const val ACTION_TOGGLE="com.motarjem.app.TOGGLE"; const val ACTION_OPACITY="com.motarjem.app.OPACITY"; private const val CHANNEL="motarjem_capture" }
    private var projection:MediaProjection?=null; private var recorder:AudioRecord?=null; @Volatile private var running=false
    private var wm:WindowManager?=null; private var panel:LinearLayout?=null; private var label:TextView?=null; private var params:WindowManager.LayoutParams?=null
    private var visible=false; private var alpha=0.75f; private val receiver=object:BroadcastReceiver(){ override fun onReceive(c:Context?,i:Intent?){ when(i?.action){ ACTION_TOGGLE->toggleOverlay(); ACTION_OPACITY->{ alpha=i.getFloatExtra("opacity",0.75f); panel?.alpha=alpha } } } }
    override fun onCreate(){ super.onCreate(); createChannel(); val filter=IntentFilter().apply{addAction(ACTION_TOGGLE);addAction(ACTION_OPACITY)}; if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED) else registerReceiver(receiver,filter) }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.hasExtra("projectionData")==true){ startForeground(4,notification()); val code=intent.getIntExtra("resultCode",Activity.RESULT_CANCELED); val data=intent.getParcelableExtra<Intent>("projectionData")
            if(data!=null) try { val mgr=getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager; projection=mgr.getMediaProjection(code,data); beginCapture() } catch(e:Exception){ stopSelf() }
        }
        return START_NOT_STICKY
    }
    private fun createChannel(){ if(Build.VERSION.SDK_INT>=26){ val ch=NotificationChannel(CHANNEL,"التقاط صوت الجهاز",NotificationManager.IMPORTANCE_LOW); getSystemService(NotificationManager::class.java).createNotificationChannel(ch) } }
    private fun notification():Notification{ val b=if(Build.VERSION.SDK_INT>=26) Notification.Builder(this,CHANNEL) else Notification.Builder(this); return b.setContentTitle("مترجم يعمل").setContentText("التقاط صوت التطبيقات المسموح بها").setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true).build() }
    private fun beginCapture(){ val p=projection?:return; val cfg=AudioPlaybackCaptureConfiguration.Builder(p).addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME).build(); val fmt=AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build(); val min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT); if(min<=0){ stopSelf(); return }; val size=min.coerceAtLeast(4096)*2
        val ar=AudioRecord.Builder().setAudioFormat(fmt).setBufferSizeInBytes(size).setAudioPlaybackCaptureConfig(cfg).build(); if(ar.state!=AudioRecord.STATE_INITIALIZED){ ar.release(); stopSelf(); return }; recorder=ar; running=true; ar.startRecording(); showOverlay(); thread(name="audio-meter"){ val buf=ShortArray(size/2); while(running){ val n=try{ar.read(buf,0,buf.size)}catch(_:Exception){-1}; if(n>0){ var sum=0.0; for(k in 0 until n){val x=buf[k].toDouble();sum+=x*x}; val rms=sqrt(sum/n).toInt(); val msg=if(rms>90) "يصل صوت من الجهاز • $rms" else "التقاط الصوت يعمل • بانتظار صوت"; Handler(Looper.getMainLooper()).post{label?.text=msg} } else if(n<0) break }; Handler(Looper.getMainLooper()).post{label?.text="توقف التقاط الصوت"} }
    }
    private fun showOverlay(){ if(!Settings.canDrawOverlays(this))return; wm=getSystemService(WINDOW_SERVICE) as WindowManager; val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(14,8,14,4);setBackgroundColor(0xDD101827.toInt())}; label=TextView(this).apply{text="التقاط صوت الجهاز";textSize=15f;setTextColor(-1);gravity=Gravity.CENTER;setPadding(8,8,8,8)}; root.addView(label); val grip=TextView(this).apply{text="━━━━";textSize=15f;setTextColor(0xFFFFFFFF.toInt());gravity=Gravity.CENTER;setPadding(8,0,8,2)};root.addView(grip); val type=if(Build.VERSION.SDK_INT>=26)WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE; val lp=WindowManager.LayoutParams(280,WindowManager.LayoutParams.WRAP_CONTENT,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL;y=180}; params=lp
        var sx=0f;var sy=0f;var sw=0;var sh=0; var resizing=false
        root.setOnTouchListener{_,e-> when(e.action){MotionEvent.ACTION_DOWN->{sx=e.rawX;sy=e.rawY;sw=lp.width;sh=lp.height;resizing=e.y>root.height-38;true};MotionEvent.ACTION_MOVE->{if(resizing){lp.width=(sw+(e.rawX-sx).toInt()).coerceIn(180,700);lp.height=(sh+(e.rawY-sy).toInt()).coerceIn(65,400)}else{lp.x=(lp.x+(e.rawX-sx).toInt());lp.y=(lp.y+(e.rawY-sy).toInt())}; try{wm?.updateViewLayout(root,lp)}catch(_:Exception){};true};else->true} }
        panel=root; root.alpha=alpha; try{wm?.addView(root,lp);visible=true}catch(_:Exception){visible=false}
    }
    private fun toggleOverlay(){ if(visible){try{wm?.removeView(panel)}catch(_:Exception){};panel=null;label=null;visible=false}else showOverlay() }
    override fun onDestroy(){ running=false;try{recorder?.stop()}catch(_:Exception){};recorder?.release();recorder=null;try{projection?.stop()}catch(_:Exception){};projection=null;if(visible)try{wm?.removeView(panel)}catch(_:Exception){};unregisterReceiver(receiver);super.onDestroy() }
    override fun onBind(intent:Intent?):IBinder?=null
}
