package com.alpha.overlay

import android.app.*
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlin.math.hypot

class OverlayService : Service() {
    private var projection: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(1, createNotification())
        val code = intent?.getIntExtra("code", 0) ?: return START_NOT_STICKY
        val data = intent.getParcelableExtra<Intent>("data") ?: return START_NOT_STICKY

        val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mpm.getMediaProjection(code, data)
        startCapture()
        return START_STICKY
    }

    private fun startCapture() {
        val w = 1280; val h = 720
        
        TouchAccessibilityService.stickX = w * 0.85f
        TouchAccessibilityService.stickY = h * 0.85f

        reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        vd = projection?.createVirtualDisplay("Cap", w, h, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader?.surface, null, null)

        thread = HandlerThread("Aim").also { it.start() }
        handler = Handler(thread!!.looper)

        reader?.setOnImageAvailableListener({ r ->
            val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            val planes = img.planes
            val buffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * w

            val bmp = Bitmap.createBitmap(w + rowPadding / pixelStride, h, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(buffer)

            processImage(bmp, w, h)
            bmp.recycle()
            img.close()
        }, handler)
    }

    private fun processImage(bmp: Bitmap, w: Int, h: Int) {
        val cx = w / 2
        val cy = h / 2
        var bestX = -1
        var bestY = -1
        var minDist = 9999f

        for (y in 0 until h step 4) {
            for (x in 0 until w step 4) {
                val p = bmp.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF

                if (r > 150 && g < 80 && b < 80) {
                    val dist = hypot((x - cx).toFloat(), (y - cy).toFloat())
                    if (dist < minDist && dist < 300f) { 
                        minDist = dist
                        bestX = x
                        bestY = y
                    }
                }
            }
        }

        if (bestX != -1) {
            val ex = (bestX - cx) / (w / 2f)
            val ey = (bestY - cy) / (h / 2f)
            TouchAccessibilityService.instance?.moveStick(ex, ey)
        }
    }

    private fun createNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel("aim", "Aim", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        return NotificationCompat.Builder(this, "aim")
            .setContentTitle("AlphaOverlay يعمل")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .build()
    }

    override fun onDestroy() {
        vd?.release(); reader?.close(); thread?.quitSafely()
        super.onDestroy()
    }
}
