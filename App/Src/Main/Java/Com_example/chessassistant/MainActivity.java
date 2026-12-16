package com.example.chessassist

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.util.DisplayMetrics
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.*
import android.widget.Toast
import kotlin.concurrent.thread

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var arrow: ArrowView
    private val main = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vd: VirtualDisplay? = null
    private var rect: RectF? = null
    private var whiteBottom = true
    private var tpl: BoardReader.Templates? = null
    private var sw = 0; private var sh = 0; private var dpi = 0
    private var selectView: View? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics(); @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
        sw = dm.widthPixels; sh = dm.heightPixels; dpi = dm.densityDpi
        arrow = ArrowView(this)
        wm.addView(arrow, params(false))
    }

    private fun params(touch: Boolean): WindowManager.LayoutParams {
        var f = FLAG_NOT_FOCUSABLE or FLAG_LAYOUT_IN_SCREEN or FLAG_LAYOUT_NO_LIMITS
        if (!touch) f = f or FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(sw, sh, TYPE_APPLICATION_OVERLAY, f, PixelFormat.TRANSLUCENT).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun toast(s: String) = main.post { Toast.makeText(this, s, Toast.LENGTH_LONG).show() }

    private fun notif(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("c", "Chess", NotificationManager.IMPORTANCE_LOW))
        val b = Notification.Builder(this, "c").setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("مساعد الشطرنج").setContentText("تحكم من الأزرار أدناه").setOngoing(true)
        for ((a, t) in listOf("SELECT" to "الرقعة", "CALIB" to "معايرة", "GO" to "تحليل", "FLIP" to "قلب", "STOP" to "إيقاف")) {
            val pi = PendingIntent.getService(this, a.hashCode(), Intent(this, OverlayService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE)
            @Suppress("DEPRECATION") b.addAction(android.R.drawable.ic_menu_compass, t, pi)
        }
        return b.build()
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i == null) return START_NOT_STICKY
        if (i.hasExtra("code")) { init(i); return START_NOT_STICKY }
        when (i.action) {
            "SELECT" -> select()
            "CALIB" -> withBoard { bmp, r -> tpl = BoardReader.calibrate(bmp, r, whiteBottom); toast("تمت المعايرة ✓") }
            "GO" -> analyze()
            "FLIP" -> { whiteBottom = !whiteBottom; toast(if (whiteBottom) "الأبيض في الأسفل" else "الأسود في الأسفل") }
            "STOP" -> { arrow.clear(); stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun init(i: Intent) {
        val n = notif()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) else startForeground(1, n)
        @Suppress("DEPRECATION")
        val data = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra("data", Intent::class.java) else i.getParcelableExtra<Intent>("data")
        val p = getSystemService(MediaProjectionManager::class.java).getMediaProjection(i.getIntExtra("code", 0), data!!)
        p.registerCallback(object : MediaProjection.Callback() {}, main)
        projection = p
        reader = ImageReader.newInstance(sw, sh, PixelFormat.RGBA_8888, 2)
        vd = p.createVirtualDisplay("cap", sw, sh, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, null)
        toast("جاهز: حدد الرقعة من الإشعار")
    }

    private fun select() {
        arrow.clear()
        val v = SelectView(this) { r ->
            rect = r; wm.removeView(selectView); selectView = null; toast("تم تحديد الرقعة")
        }
        selectView = v; wm.addView(v, params(true))
    }

    private fun grab(tries: Int, cb: (Bitmap?) -> Unit) {
        val img = try { reader?.acquireLatestImage() } catch (e: Exception) { null }
        if (img == null) { if (tries > 0) main.postDelayed({ grab(tries - 1, cb) }, 150) else cb(null); return }
        val pl = img.planes[0]
        val full = Bitmap.createBitmap(pl.rowStride / pl.pixelStride, sh, Bitmap.Config.ARGB_8888)
        full.copyPixelsFromBuffer(pl.buffer); img.close()
        cb(Bitmap.createBitmap(full, 0, 0, sw, sh))
    }

    private fun withBoard(cb: (Bitmap, RectF) -> Unit) {
        val r = rect ?: return toast("حدد الرقعة أولاً")
        arrow.visibility = View.INVISIBLE
        main.postDelayed({
            grab(10) { bmp ->
                arrow.visibility = View.VISIBLE
                if (bmp == null) toast("تعذر التقاط الشاشة") else thread { try { cb(bmp, r) } catch (e: Exception) { toast("خطأ: ${e.message}") } }
            }
        }, 700)
    }

    private fun analyze() {
        val t = tpl ?: return toast("اعمل معايرة أولاً (القطع في وضع البداية)")
        withBoard { bmp, r ->
            val fen = BoardReader.fen(bmp, r, whiteBottom, t) + (if (whiteBottom) " w" else " b") + " - - 0 1"
            val m = Engine.best(fen)
            if (m == null) toast("لا توجد حركة (تأكد من قراءة الرقعة)")
            else main.post { arrow.show(m.from, m.to, r, whiteBottom); toast("${m.from} → ${m.to}\n${m.text}") }
        }
    }

    override fun onDestroy() {
        vd?.release(); projection?.stop(); reader?.close()
        runCatching { wm.removeView(arrow) }; selectView?.let { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }
      }
