package com.motarjem.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {
    private val requestCapture = 501
    private lateinit var status: TextView
    private lateinit var overlayButton: Button
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF101827.toInt()
        window.navigationBarColor = 0xFF101827.toInt()
        val page = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL; setPadding(24,34,24,24); setBackgroundColor(0xFF101827.toInt()) }
        fun label(s:String, size:Float, color:Int=0xFFFFFFFF.toInt()) = TextView(this).apply { text=s; textSize=size; setTextColor(color); gravity=Gravity.CENTER; setPadding(8,12,8,12) }
        page.addView(label("مترجم",32f))
        page.addView(label("التقاط صوت الجهاز مباشرة",17f,0xFF9FB2CC.toInt()))
        status=label("جاهز لبدء الالتقاط",15f,0xFF70D6B2.toInt()); page.addView(status)
        val start=Button(this).apply { text="ابدأ التقاط صوت الجهاز"; setOnClickListener { beginPermissionFlow() } }
        page.addView(start,LinearLayout.LayoutParams(-1,56))
        val stop=Button(this).apply { text="إيقاف الالتقاط"; setOnClickListener { stopService(Intent(this@MainActivity,CaptureService::class.java)); status.text="تم إيقاف الالتقاط" } }
        page.addView(stop,LinearLayout.LayoutParams(-1,52))
        overlayButton=Button(this).apply { text="إظهار / إخفاء النافذة العائمة"; setOnClickListener { if(!Settings.canDrawOverlays(this@MainActivity)){ startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } else { sendBroadcast(Intent(CaptureService.ACTION_TOGGLE)) } } }
        page.addView(overlayButton,LinearLayout.LayoutParams(-1,52))
        page.addView(label("شفافية النافذة",14f,0xFF9FB2CC.toInt()))
        val opacity=SeekBar(this).apply { max=90; progress=25; setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{ override fun onProgressChanged(s:SeekBar?,v:Int,u:Boolean){ sendBroadcast(Intent(CaptureService.ACTION_OPACITY).putExtra("opacity",(100-v)/100f)) }; override fun onStartTrackingTouch(s:SeekBar?){}; override fun onStopTrackingTouch(s:SeekBar?){} }) }
        page.addView(opacity,LinearLayout.LayoutParams(-1,44))
        page.addView(label("اسحب النافذة لتحريكها، واسحب المقبض السفلي لتغيير حجمها. لا يحتاج التطبيق إلى الميكروفون.",14f,0xFFB8C5D9.toInt()))
        page.addView(label("تنبيه: هذه النسخة تنفذ التقاط صوت التطبيقات ومؤشر الصوت والنافذة العائمة فقط. لم يكتمل بعد التعرف على الكلام والترجمة والدبلجة الصوتية؛ لذلك لا تعرض ترجمة أو صوتاً عربياً مزيفاً.",13f,0xFFFFC66D.toInt()))
        setContentView(page)
    }
    private fun beginPermissionFlow(){
        if(!Settings.canDrawOverlays(this)){ status.text="اسمح بالظهور فوق التطبيقات أولاً"; startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))); return }
        val mgr=getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mgr.createScreenCaptureIntent(),requestCapture)
    }
    @Deprecated("Compatibility callback for MediaProjection consent")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){ super.onActivityResult(requestCode,resultCode,data); if(requestCode!=requestCapture)return
        if(resultCode!=RESULT_OK||data==null){ status.text="لم يتم السماح بالتقاط صوت الجهاز"; return }
        val i=Intent(this,CaptureService::class.java).putExtra("resultCode",resultCode).putExtra("projectionData",data)
        if(Build.VERSION.SDK_INT>=26) startForegroundService(i) else startService(i)
        status.text="بدأ التقاط صوت الجهاز — يمكنك الانتقال إلى تطبيق آخر"
    }
}
