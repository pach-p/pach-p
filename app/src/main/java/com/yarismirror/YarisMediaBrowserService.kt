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

    override fun onCreate() {
        super.onCreate()
        session = MediaSessionCompat(this, "YARIS_MIRROR").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                    val index = mediaId?.toIntOrNull() ?: return
                    val item = playlist().optJSONObject(index) ?: return
                    playItem(item)
                }
                override fun onPlay() { player?.start(); updateState(PlaybackStateCompat.STATE_PLAYING) }
                override fun onPause() { player?.pause(); updateState(PlaybackStateCompat.STATE_PAUSED) }
                override fun onStop() { player?.stop(); updateState(PlaybackStateCompat.STATE_STOPPED) }
            })
            setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS)
            setSessionActivity(PendingIntent.getActivity(this@YarisMediaBrowserService, 0,
                Intent(this@YarisMediaBrowserService, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            isActive = true
        }
        setSessionToken(session.sessionToken)
        updateState(PlaybackStateCompat.STATE_NONE)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "com.yarismirror.REFRESH") notifyChildrenChanged(rootId)
        return START_NOT_STICKY
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? = BrowserRoot(rootId, null)

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowserCompat.MediaItem>>) {
        val items = mutableListOf<MediaBrowserCompat.MediaItem>()
        if (parentId == rootId) {
            val list = playlist()
            for (index in 0 until list.length()) {
                val item = list.optJSONObject(index) ?: continue
                val description = MediaDescriptionCompat.Builder()
                    .setMediaId(index.toString()).setTitle(item.optString("title", "สื่อ " + (index + 1)))
                    .setSubtitle("YARIS MIRROR • แตะเพื่อเล่น")
                    .setIconUri(android.net.Uri.parse("android.resource://" + packageName + "/" + R.drawable.ic_yaris_mirror))
                    .build()
                items.add(MediaBrowserCompat.MediaItem(description, MediaBrowserCompat.MediaItem.FLAG_PLAYABLE))
            }
            if (items.isEmpty()) {
                val description = MediaDescriptionCompat.Builder().setMediaId("empty")
                    .setTitle("ยังไม่มีเพลย์ลิสต์").setSubtitle("เปิด YARIS MIRROR บนโทรศัพท์เพื่อนำเข้า M3U").build()
                items.add(MediaBrowserCompat.MediaItem(description, MediaBrowserCompat.MediaItem.FLAG_BROWSABLE))
            }
        }
        result.sendResult(items)
    }

    private fun playlist(): JSONArray {
        val raw = getSharedPreferences("yaris_media", MODE_PRIVATE).getString("playlist_json", "[]") ?: "[]"
        return try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
    }

    private fun playItem(item: JSONObject) {
        val url = item.optString("url")
        if (url.isBlank()) return
        try {
            player?.release()
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(url)
                setOnPreparedListener {
                    it.start()
                    session.setMetadata(MediaMetadataCompat.Builder()
                        .putString(MediaMetadataCompat.METADATA_KEY_TITLE, item.optString("title"))
                        .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "YARIS MIRROR").build())
                    updateState(PlaybackStateCompat.STATE_PLAYING)
                }
                setOnCompletionListener { updateState(PlaybackStateCompat.STATE_STOPPED) }
                setOnErrorListener { _, _, _ -> updateState(PlaybackStateCompat.STATE_ERROR); true }
                prepareAsync()
            }
            updateState(PlaybackStateCompat.STATE_BUFFERING)
        } catch (_: Exception) { updateState(PlaybackStateCompat.STATE_ERROR) }
    }

    private fun updateState(state: Int) {
        val actions = PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_STOP or PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID
        session.setPlaybackState(PlaybackStateCompat.Builder().setActions(actions)
            .setState(state, if (player?.isPlaying == true) player?.currentPosition?.toLong() ?: 0L else 0L, 1f).build())
    }

    override fun onDestroy() {
        player?.release()
        session.release()
        super.onDestroy()
    }
}
