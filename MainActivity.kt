package com.example.chessassist

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(b: android.os.Bundle?) {
        super.onCreate(b)
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(48, 48, 48, 48) }
        l.addView(TextView(this).apply {
            textSize = 16f
            text = "1) امنح إذن الظهور فوق التطبيقات\n2) اضغط تشغيل ووافق على تسجيل الشاشة\n3) افتح لعبة الشطرنج وتحكم من الإشعار:\n• تحديد الرقعة (اسحب مربعاً حول الرقعة)\n• معايرة (والقطع في وضع البداية)\n• تحليل (يرسم سهم الحركة)\n• قلب (إذا كنت تلعب بالأسود)"
        })
        l.addView(Button(this).apply { text = "إذن الظهور فوق التطبيقات"; setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } })
        l.addView(Button(this).apply { text = "تشغيل المساعد"; setOnClickListener {
            if (!Settings.canDrawOverlays(this@MainActivity)) return@setOnClickListener
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
            val m = getSystemService(MediaProjectionManager::class.java)
            startActivityForResult(m.createScreenCaptureIntent(), 7) } })
        setContentView(l)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(rq: Int, rc: Int, d: Intent?) {
        super.onActivityResult(rq, rc, d)
        if (rq == 7 && rc == RESULT_OK && d != null) {
            startForegroundService(Intent(this, OverlayService::class.java).putExtra("code", rc).putExtra("data", d))
            finish()
        }
    }
}
