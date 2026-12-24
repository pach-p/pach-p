package com.yarismirror

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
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
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

class MirrorService : Service() {
    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "result_data"
        const val ACTION_STOP = "com.yarismirror.STOP"
        const val PORT = 8080
    }

    @Volatile private var latestJpeg: ByteArray? = null
    @Volatile private var running = false
    private var server: ServerSocket? = null
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var imageThread: HandlerThread? = null
    private val stopped = AtomicBoolean(false)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_STICKY
        val notification = makeNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(7, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(7, notification)
        }
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        @Suppress("DEPRECATION")
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                   else intent?.getParcelableExtra(EXTRA_DATA)
        if (resultCode != android.app.Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            startCapture(resultCode, data)
            startHttpServer()
            running = true
        } catch (_: Exception) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startCapture(resultCode: Int, data: Intent) {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, data)
        val metrics = resources.displayMetrics
        val width = 720
        val height = (width * metrics.heightPixels / metrics.widthPixels).coerceAtLeast(960)
        imageThread = HandlerThread("YarisMirrorCapture").also { it.start() }
        val handler = Handler(imageThread!!.looper)
        reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        reader!!.setOnImageAvailableListener({ source ->
            val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                val plane = image.planes[0]
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val paddedWidth = rowStride / pixelStride
                val bitmap = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
                bitmap.copyPixelsFromBuffer(plane.buffer)
                val cropped = Bitmap.createBitmap(bitmap, 0, 0, width, height)
                val out = ByteArrayOutputStream()
                cropped.compress(Bitmap.CompressFormat.JPEG, 55, out)
                latestJpeg = out.toByteArray()
                bitmap.recycle()
                cropped.recycle()
                out.close()
            } catch (_: Exception) {
            } finally {
                image.close()
            }
        }, handler)
        virtualDisplay = projection!!.createVirtualDisplay(
            "YARIS MIRROR", width, height, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, handler
        )
        projection!!.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
        }, handler)
    }

    private fun startHttpServer() {
        Thread({
            try {
                server = ServerSocket(PORT)
                while (!stopped.get()) {
                    val client = server?.accept() ?: break
                    Thread({ handleClient(client) }, "YarisMirrorClient").start()
                }
            } catch (_: Exception) {
            }
        }, "YarisMirrorHttp").start()
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                client.soTimeout = 5000
                val input = BufferedReader(InputStreamReader(client.getInputStream()))
                val request = input.readLine() ?: return
                while (true) { val line = input.readLine() ?: break; if (line.isEmpty()) break }
                val path = request.split(" ").getOrNull(1) ?: "/"
                val output = client.getOutputStream()
                if (path == "/" || path.startsWith("/index")) {
                    val html = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><title>YARIS MIRROR</title><style>html,body{margin:0;background:#050b18;color:#fff;font-family:Arial;height:100%;overflow:hidden}header{height:42px;box-sizing:border-box;padding:10px;color:#69dfff;font-size:14px}img{width:100%;height:calc(100% - 42px);object-fit:contain;background:#000}</style></head><body><header>YARIS MIRROR • LIVE SCREEN</header><img id="screen" src="/snapshot.jpg"><script>const img=document.getElementById('screen');setInterval(()=>{img.src='/snapshot.jpg?t='+Date.now()},500);</script></body></html>"""
                    val bytes = html.toByteArray(Charsets.UTF_8)
                    output.write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    output.write(bytes); output.flush()
                } else if (path.startsWith("/health")) {
                    val body = """{"service":"YARIS MIRROR","status":"running","snapshot":"/snapshot.jpg","stream":"/stream.mjpg"}"""
                    output.write("HTTP/1.1 200 OK\\r\\nContent-Type: application/json; charset=utf-8\\r\\nContent-Length: ${body.toByteArray().size}\\r\\nCache-Control: no-store\\r\\nConnection: close\\r\\n\\r\\n".toByteArray())
                    output.write(body.toByteArray()); output.flush()
                } else if (path.startsWith("/snapshot.jpg")) {
                    val frame = latestJpeg
                    if (frame == null) {
                        output.write("HTTP/1.1 503 Service Unavailable\\r\\nContent-Length: 0\\r\\nConnection: close\\r\\n\\r\\n".toByteArray())
                    } else {
                        output.write("HTTP/1.1 200 OK\\r\\nContent-Type: image/jpeg\\r\\nContent-Length: ${frame.size}\\r\\nCache-Control: no-store\\r\\nConnection: close\\r\\n\\r\\n".toByteArray())
                        output.write(frame)
                    }
                    output.flush()
                } else if (path.startsWith("/stream.mjpg")) {
                    output.write("HTTP/1.1 200 OK\r\nCache-Control: no-cache\r\nConnection: close\r\nContent-Type: multipart/x-mixed-replace; boundary=frame\r\n\r\n".toByteArray())
                    output.flush()
                    var last: ByteArray? = null
                    while (!client.isClosed && !stopped.get()) {
                        val frame = latestJpeg
                        if (frame != null && frame !== last) {
                            output.write("--frame\r\nContent-Type: image/jpeg\r\nContent-Length: ${frame.size}\r\n\r\n".toByteArray())
                            output.write(frame); output.write("\r\n".toByteArray()); output.flush()
                            last = frame
                        }
                        Thread.sleep(100)
                    }
                } else {
                    output.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n".toByteArray())
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun makeNotification(): Notification {
        val channelId = "yaris_mirror_capture"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "YARIS MIRROR", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channelId) else Notification.Builder(this)
        return builder.setContentTitle("YARIS MIRROR กำลังแชร์หน้าจอ")
            .setContentText("เปิดเบราว์เซอร์บนจอรับภาพที่ http://IP-มือถือ:8080")
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setOngoing(true).build()
    }

    override fun onDestroy() {
        stopped.set(true)
        running = false
        try { server?.close() } catch (_: Exception) {}
        virtualDisplay?.release()
        reader?.close()
        projection?.stop()
        imageThread?.quitSafely()
        super.onDestroy()
    }
}
