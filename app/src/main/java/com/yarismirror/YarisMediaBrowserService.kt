package com.yarismirror

import android.app.PendingIntent
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import androidx.media.MediaBrowserServiceCompat
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import org.json.JSONArray
import org.json.JSONObject

class YarisMediaBrowserService : MediaBrowserServiceCompat() {
    private lateinit var session: MediaSessionCompat
    private var player: MediaPlayer? = null

    private val rootId = "yaris_root"
    private val playlistId = "yaris_playlist"

    private fun recordDiagnostic(event: String, details: String = "") {
        getSharedPreferences("yaris_connection", MODE_PRIVATE).edit()
            .putString("android_auto_last_event", event)
            .putString("android_auto_last_details", details.take(240))
            .putLong("android_auto_last_event_time", System.currentTimeMillis())
            .apply()
    }

    override fun onCreate() {
        super.onCreate()
        recordDiagnostic("SERVICE_CREATED")

        session = MediaSessionCompat(this, "YARIS_MIRROR").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                    val index = mediaId?.toIntOrNull()
                    val item = index?.let { playlist().optJSONObject(it) }
                    if (item == null) {
                        setErrorState("ไม่พบรายการสื่อ กรุณานำเข้าเพลย์ลิสต์ M3U บนโทรศัพท์")
                        return
                    }
                    playItem(item)
                }

                override fun onPlay() {
                    val current = player
                    if (current == null) {
                        setErrorState("กรุณาเลือกสื่อจากเพลย์ลิสต์ก่อน")
                        return
                    }
                    try {
                        current.start()
                        updateState(PlaybackStateCompat.STATE_PLAYING)
                    } catch (_: IllegalStateException) {
                        setErrorState("ไม่สามารถเล่นรายการนี้ได้")
                    }
                }

                override fun onPause() {
                    try {
                        player?.pause()
                        updateState(PlaybackStateCompat.STATE_PAUSED)
                    } catch (_: Exception) {
                        setErrorState("หยุดพักสื่อไม่สำเร็จ")
                    }
                }

                override fun onStop() {
                    try {
                        player?.stop()
                        updateState(PlaybackStateCompat.STATE_STOPPED)
                    } catch (_: Exception) {
                        updateState(PlaybackStateCompat.STATE_STOPPED)
                    }
                }
            })

            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setSessionActivity(
                PendingIntent.getActivity(
                    this@YarisMediaBrowserService,
                    0,
                    Intent(this@YarisMediaBrowserService, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            isActive = true
        }

        setSessionToken(session.sessionToken)
        updateState(PlaybackStateCompat.STATE_NONE)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "com.yarismirror.REFRESH") {
            notifyChildrenChanged(rootId)
            notifyChildrenChanged(playlistId)
        }
        return START_NOT_STICKY
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?
    ): BrowserRoot {
        // Mark a real Android Auto MediaBrowser client connection.
        getSharedPreferences("yaris_connection", MODE_PRIVATE).edit()
            .putBoolean("android_auto_connected", true)
            .putLong("android_auto_last_seen", System.currentTimeMillis())
            .putString("android_auto_client", clientPackageName)
            .putInt("android_auto_client_uid", clientUid)
            .apply()
        recordDiagnostic("ON_GET_ROOT", "client=$clientPackageName uid=$clientUid root=$rootId")
        return BrowserRoot(rootId, null)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        getSharedPreferences("yaris_connection", MODE_PRIVATE).edit()
            .putBoolean("android_auto_connected", false)
            .apply()
        recordDiagnostic("SERVICE_UNBOUND")
        return super.onUnbind(intent)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>
    ) {
        val items = mutableListOf<MediaBrowserCompat.MediaItem>()
        recordDiagnostic("ON_LOAD_CHILDREN", "parent=$parentId")

        when (parentId) {
            rootId -> {
                val folder = MediaDescriptionCompat.Builder()
                    .setMediaId(playlistId)
                    .setTitle("เพลย์ลิสต์ของฉัน")
                    .setSubtitle("รายการเสียงที่นำเข้าจากโทรศัพท์")
                    .setIconUri(
                        android.net.Uri.parse(
                            "android.resource://$packageName/${R.drawable.ic_yaris_mirror}"
                        )
                    )
                    .build()
                items.add(
                    MediaBrowserCompat.MediaItem(
                        folder,
                        MediaBrowserCompat.MediaItem.FLAG_BROWSABLE
                    )
                )
                recordDiagnostic("ROOT_ITEMS_SENT", "count=${items.size}")
                result.sendResult(items)
            }

            playlistId -> {
                val list = playlist()
                if (list.length() == 0) {
                    // An empty browse result is valid; do not fail the Android Auto browse request.
                    recordDiagnostic("PLAYLIST_EMPTY", "No M3U entries imported")
                    result.sendResult(items)
                    return
                }

                for (index in 0 until list.length()) {
                    val item = list.optJSONObject(index) ?: continue
                    val url = item.optString("url").trim()
                    if (url.isBlank()) continue

                    val description = MediaDescriptionCompat.Builder()
                        .setMediaId(index.toString())
                        .setTitle(item.optString("title", "สื่อ ${index + 1}"))
                        .setSubtitle("YARIS MIRROR • แตะเพื่อเล่นเสียง")
                        .setIconUri(
                            android.net.Uri.parse(
                                "android.resource://$packageName/${R.drawable.ic_yaris_mirror}"
                            )
                        )
                        .build()

                    items.add(
                        MediaBrowserCompat.MediaItem(
                            description,
                            MediaBrowserCompat.MediaItem.FLAG_PLAYABLE
                        )
                    )
                }

                // Always complete the browse request with a list, even when no playable
                // entries remain after validation.
                recordDiagnostic("PLAYLIST_ITEMS_SENT", "count=${items.size} sourceCount=${list.length()}")
                result.sendResult(items)
            }

            else -> {
                recordDiagnostic("UNKNOWN_PARENT", "parent=$parentId")
                result.sendResult(items)
            }
        }
    }

    private fun playlist(): JSONArray {
        val raw = getSharedPreferences("yaris_media", MODE_PRIVATE)
            .getString("playlist_json", "[]") ?: "[]"
        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun playItem(item: JSONObject) {
        val url = item.optString("url").trim()
        if (url.isBlank()) {
            setErrorState("ลิงก์สื่อว่างเปล่า")
            return
        }

        try {
            player?.release()
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setOnPreparedListener { mediaPlayer ->
                    mediaPlayer.start()
                    session.setMetadata(
                        MediaMetadataCompat.Builder()
                            .putString(
                                MediaMetadataCompat.METADATA_KEY_TITLE,
                                item.optString("title", "YARIS MIRROR")
                            )
                            .putString(
                                MediaMetadataCompat.METADATA_KEY_ARTIST,
                                "YARIS MIRROR"
                            )
                            .build()
                    )
                    updateState(PlaybackStateCompat.STATE_PLAYING)
                }
                setOnCompletionListener {
                    updateState(PlaybackStateCompat.STATE_STOPPED)
                }
                setOnErrorListener { _, _, _ ->
                    setErrorState("เล่นสื่อไม่ได้ ตรวจสอบลิงก์และการเชื่อมต่ออินเทอร์เน็ต")
                    true
                }
                setDataSource(url)
                prepareAsync()
            }
            updateState(PlaybackStateCompat.STATE_BUFFERING)
        } catch (_: Exception) {
            setErrorState("เปิดสื่อไม่สำเร็จ ตรวจสอบรูปแบบ URL ในไฟล์ M3U")
        }
    }

    private fun setErrorState(message: String) {
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID
                )
                .setErrorMessage(PlaybackStateCompat.ERROR_CODE_APP_ERROR, message)
                .setState(PlaybackStateCompat.STATE_ERROR, 0L, 0f)
                .build()
        )
    }

    private fun updateState(state: Int) {
        val actions =
            PlaybackStateCompat.ACTION_PLAY or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_PLAY_PAUSE or
                PlaybackStateCompat.ACTION_STOP or
                PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID

        val position = try {
            if (player?.isPlaying == true) player?.currentPosition?.toLong() ?: 0L else 0L
        } catch (_: Exception) {
            0L
        }

        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(state, position, if (state == PlaybackStateCompat.STATE_PLAYING) 1f else 0f)
                .build()
        )
    }

    override fun onDestroy() {
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        recordDiagnostic("SERVICE_DESTROYED")
        getSharedPreferences("yaris_connection", MODE_PRIVATE).edit()
            .putBoolean("android_auto_connected", false)
            .apply()
        if (::session.isInitialized) {
            session.isActive = false
            session.release()
        }
        super.onDestroy()
    }
}
