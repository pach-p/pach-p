package com.yarismirror

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.media.MediaBrowserServiceCompat
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONArray
import org.json.JSONObject

class YarisMediaBrowserService : MediaBrowserServiceCompat() {
    private lateinit var session: MediaSessionCompat
    private var player: ExoPlayer? = null
    private val rootId = "yaris_root"
    private val playlistId = "yaris_playlist"
    private val allChannelsId = "all_channels"
    private val favoritesId = "favorites"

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
                    val id = mediaId ?: return
                    val index = id.removePrefix("channel:").toIntOrNull()
                    val item = index?.let { playlist().optJSONObject(it) }
                    if (item == null) setErrorState("ไม่พบช่องนี้ กรุณาตรวจสอบเพลย์ลิสต์")
                    else playItem(item, index)
                }

                override fun onPlay() {
                    val current = player
                    if (current == null) setErrorState("กรุณาเลือกช่องจากเพลย์ลิสต์ก่อน")
                    else current.play()
                }

                override fun onPause() { player?.pause() }

                override fun onStop() {
                    player?.stop()
                    updateState(PlaybackStateCompat.STATE_STOPPED)
                }

                override fun onSkipToNext() { playRelative(1) }
                override fun onSkipToPrevious() { playRelative(-1) }
            })
            setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS)
            setSessionActivity(
                PendingIntent.getActivity(
                    this@YarisMediaBrowserService, 0,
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
            notifyChildrenChanged(allChannelsId)
            notifyChildrenChanged(favoritesId)
        }
        return START_NOT_STICKY
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot {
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
        getSharedPreferences("yaris_connection", MODE_PRIVATE).edit().putBoolean("android_auto_connected", false).apply()
        recordDiagnostic("SERVICE_UNBOUND")
        return super.onUnbind(intent)
    }

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowserCompat.MediaItem>>) {
        val items = mutableListOf<MediaBrowserCompat.MediaItem>()
        val list = playlist()
        recordDiagnostic("ON_LOAD_CHILDREN", "parent=$parentId")

        fun folder(id: String, title: String, subtitle: String) {
            val desc = MediaDescriptionCompat.Builder()
                .setMediaId(id).setTitle(title).setSubtitle(subtitle)
                .setIconUri(Uri.parse("android.resource://$packageName/${R.drawable.ic_yaris_mirror}"))
                .build()
            items.add(MediaBrowserCompat.MediaItem(desc, MediaBrowserCompat.MediaItem.FLAG_BROWSABLE))
        }

        fun channel(index: Int, item: JSONObject) {
            val logo = item.optString("logo")
            val icon = if (logo.startsWith("https://") || logo.startsWith("http://")) logo
                else "android.resource://$packageName/${R.drawable.ic_yaris_mirror}"
            val desc = MediaDescriptionCompat.Builder()
                .setMediaId("channel:$index")
                .setTitle(item.optString("title", "ช่อง ${index + 1}"))
                .setSubtitle(item.optString("group", "YARIS MIRROR"))
                .setIconUri(Uri.parse(icon))
                .build()
            items.add(MediaBrowserCompat.MediaItem(desc, MediaBrowserCompat.MediaItem.FLAG_PLAYABLE))
        }

        when (parentId) {
            rootId -> folder(playlistId, "เพลย์ลิสต์ IPTV", "เลือกกลุ่มช่องและรายการ")
            playlistId -> {
                folder(allChannelsId, "ทุกช่อง", "${list.length()} ช่อง")
                folder(favoritesId, "รายการโปรด", "ช่องที่ทำเครื่องหมายโปรด")
                val groups = linkedSetOf<String>()
                for (i in 0 until list.length()) {
                    val item = list.optJSONObject(i) ?: continue
                    groups.add(item.optString("group", "ไม่จัดกลุ่ม").ifBlank { "ไม่จัดกลุ่ม" })
                }
                groups.sorted().forEach { folder(M3uParser.groupId(it), it, "กลุ่มช่อง") }
                recordDiagnostic("GROUPS_SENT", "groups=${groups.size} channels=${list.length()}")
            }
            allChannelsId -> {
                for (i in 0 until list.length()) list.optJSONObject(i)?.let { channel(i, it) }
            }
            favoritesId -> {
                for (i in 0 until list.length()) {
                    val item = list.optJSONObject(i) ?: continue
                    if (item.optBoolean("favorite", false)) channel(i, item)
                }
            }
            else -> {
                val group = M3uParser.decodeGroupId(parentId)
                if (group != null) {
                    for (i in 0 until list.length()) {
                        val item = list.optJSONObject(i) ?: continue
                        if (item.optString("group", "ไม่จัดกลุ่ม").ifBlank { "ไม่จัดกลุ่ม" } == group) channel(i, item)
                    }
                }
            }
        }
        result.sendResult(items)
    }

    private fun playlist(): JSONArray {
        val raw = getSharedPreferences("yaris_media", MODE_PRIVATE).getString("playlist_json", "[]") ?: "[]"
        return try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
    }

    private fun playRelative(delta: Int) {
        val list = playlist()
        if (list.length() == 0) return
        val currentId = session.controller.metadata?.getString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID)
        val currentIndex = currentId?.removePrefix("channel:")?.toIntOrNull() ?: -1
        val nextIndex = (currentIndex + delta + list.length()) % list.length()
        list.optJSONObject(nextIndex)?.let { playItem(it, nextIndex) }
    }

    private fun playItem(item: JSONObject, indexHint: Int? = null) {
        val url = item.optString("url").trim()
        if (url.isBlank()) {
            setErrorState("ลิงก์ช่องว่างเปล่า")
            return
        }
        val index = indexHint ?: findIndex(url)
        try {
            if (player == null) {
                player = ExoPlayer.Builder(this).build().apply {
                    // Request audio focus and route playback through the active Android Auto audio output.
                    setAudioAttributes(AudioAttributes.DEFAULT, true)
                    volume = 1.0f
                    trackSelectionParameters = trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                        .build()
                    addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            val state = when (playbackState) {
                                Player.STATE_BUFFERING -> PlaybackStateCompat.STATE_BUFFERING
                                Player.STATE_READY -> if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
                                Player.STATE_ENDED -> PlaybackStateCompat.STATE_STOPPED
                                else -> PlaybackStateCompat.STATE_PAUSED
                            }
                            updateState(state)
                        }

                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            updateState(if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED)
                        }

                        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                            recordDiagnostic("PLAYER_ERROR", "${error.errorCodeName}: ${error.message ?: "no detail"}")
                            setErrorState("เล่นสตรีมไม่ได้: ${error.errorCodeName}")
                        }
                    })
                }
            }
            player?.apply {
                setMediaItem(MediaItem.fromUri(url))
                prepare()
                play()
            }
            session.setMetadata(
                MediaMetadataCompat.Builder()
                    .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, "channel:$index")
                    .putString(MediaMetadataCompat.METADATA_KEY_TITLE, item.optString("title", "YARIS MIRROR"))
                    .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, item.optString("group", "IPTV"))
                    .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "YARIS MIRROR IPTV")
                    .putString(MediaMetadataCompat.METADATA_KEY_ALBUM_ART_URI, item.optString("logo"))
                    .build()
            )
        } catch (_: Exception) {
            setErrorState("เปิดช่องไม่สำเร็จ ตรวจสอบ URL และรูปแบบสตรีม")
        }
    }

    private fun findIndex(url: String): Int {
        val list = playlist()
        for (i in 0 until list.length()) if (list.optJSONObject(i)?.optString("url") == url) return i
        return -1
    }

    private fun setErrorState(message: String) {
        session.setPlaybackState(
            PlaybackStateCompat.Builder().setActions(actions())
                .setErrorMessage(PlaybackStateCompat.ERROR_CODE_APP_ERROR, message)
                .setState(PlaybackStateCompat.STATE_ERROR, 0L, 0f).build()
        )
    }

    private fun actions(): Long =
        PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_STOP or
            PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS

    private fun updateState(state: Int) {
        val position = player?.currentPosition ?: 0L
        session.setPlaybackState(
            PlaybackStateCompat.Builder().setActions(actions())
                .setState(state, position, if (state == PlaybackStateCompat.STATE_PLAYING) 1f else 0f)
                .build()
        )
    }

    override fun onDestroy() {
        try { player?.release() } catch (_: Exception) {}
        player = null
        recordDiagnostic("SERVICE_DESTROYED")
        getSharedPreferences("yaris_connection", MODE_PRIVATE).edit().putBoolean("android_auto_connected", false).apply()
        if (::session.isInitialized) {
            session.isActive = false
            session.release()
        }
        super.onDestroy()
    }
}