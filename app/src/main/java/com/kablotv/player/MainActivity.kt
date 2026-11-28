package com.kablotv.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var numberBox: TextView
    private lateinit var channelPanel: View
    private lateinit var categoryTitle: TextView
    private lateinit var channelList: RecyclerView

    private lateinit var osdContainer: LinearLayout
    private lateinit var osdTitleText: TextView
    private lateinit var osdSubText: TextView

    private val allChannels = ChannelRepository.getInitialChannels()
    private val categories = Category.values()
    private var currentCategoryIndex = 0
    private var displayedChannels: List<TvChannel> = emptyList()

    private var currentChannelNumber = 22
    private var currentUrlAttemptIndex = 0
    private var numberBuffer = ""

    private val handler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()

    private val hideOsdRunnable = Runnable {
        osdContainer.visibility = View.GONE
    }

    private val commitNumberRunnable = Runnable {
        val targetNum = numberBuffer.toIntOrNull()
        numberBuffer = ""
        numberBox.visibility = View.GONE
        if (targetNum != null) {
            val found = allChannels.find { it.number == targetNum }
            if (found != null) {
                playChannel(found, 0)
            } else {
                showOsd("Kanal $targetNum", "KabloTV listesinde bulunamadı")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        playerView = findViewById(R.id.playerView)
        numberBox = findViewById(R.id.numberBox)
        channelPanel = findViewById(R.id.channelPanel)
        categoryTitle = findViewById(R.id.categoryTitle)
        channelList = findViewById(R.id.channelList)

        createOsdOverlay()

        // Uyku modundan (standby) uyanma dinleyicisini aktif et
        TvWakeService.start(this)

        val prefs = getSharedPreferences("kablotv_prefs_v3", Context.MODE_PRIVATE)
        currentChannelNumber = prefs.getInt("last_channel", 22)
        if (allChannels.none { it.number == currentChannelNumber }) {
            currentChannelNumber = 22
        }

        // Daha önce arka planda doğrulanmış güncel yedek linkler varsa başa ekle
        allChannels.forEach { ch ->
            val extraUrl = prefs.getString("extra_url_${ch.number}", null)
            if (!extraUrl.isNullOrBlank() && !ch.urls.contains(extraUrl)) {
                ch.urls.add(extraUrl)
            }
        }

        setupChannelList()
        syncStreamUrlsInBackground()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        val channel = allChannels.find { it.number == currentChannelNumber } ?: allChannels.first()
        playChannel(channel, 0)
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    private fun createOsdOverlay() {
        val root = playerView.parent as? ViewGroup ?: return
        osdContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#E60B1120"))
            setPadding(36, 24, 36, 24)
            visibility = View.GONE
        }

        osdTitleText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 24f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        osdSubText = TextView(this).apply {
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 15f
        }

        osdContainer.addView(osdTitleText)
        osdContainer.addView(osdSubText)

        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        ).apply {
            setMargins(40, 0, 40, 36)
        }
        root.addView(osdContainer, params)
    }

    private fun showOsd(title: String, subtitle: String) {
        osdTitleText.text = title
        osdSubText.text = subtitle
        osdContainer.visibility = View.VISIBLE
        handler.removeCallbacks(hideOsdRunnable)
        handler.postDelayed(hideOsdRunnable, 3500L)
    }

    private fun buildPlayerForChannel(channel: TvChannel): ExoPlayer {
        releasePlayer()

        // 2 GB RAM Philips TV için düşük tampon bellek (2.5 sn - 8 sn)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(2500, 8000, 1000, 2000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        // 1000 Mbps internet hızı için 1080p Full HD kalite önceliği (MT5890 donanım sınırı)
        val trackSelector = DefaultTrackSelector(this).apply {
            parameters = TrackSelectionParameters.Builder(this@MainActivity)
                .setMaxVideoSize(1920, 1080)
                .setForceHighestSupportedBitrate(true)
                .build()
        }

        val headers = mapOf(
            "Referer" to channel.referer,
            "Origin" to channel.referer.removeSuffix("/")
        )

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 7.1; Philips 55PUS7101) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .setDefaultRequestProperties(headers)
            .setConnectTimeoutMs(7000)
            .setReadTimeoutMs(7000)
            .setAllowCrossProtocolRedirects(true)

        return ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .also { exo ->
                player = exo
                playerView.player = exo
                exo.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY) {
                            showOsd(
                                "${String.format("%03d", channel.number)} • ${channel.name}",
                                "Canlı Yayın (1080p) • ${channel.category.title}"
                            )
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        // Ana link açılmazsa otomatik olarak 2. veya 3. yedek linke geç
                        val nextAttempt = currentUrlAttemptIndex + 1
                        if (nextAttempt < channel.urls.size) {
                            playChannel(channel, nextAttempt)
                        } else {
                            showOsd(
                                "${String.format("%03d", channel.number)} • ${channel.name}",
                                "Yayın geçici olarak kapalı, başka kanala geçebilirsiniz"
                            )
                        }
                    }
                })
            }
    }

    private fun releasePlayer() {
        player?.release()
        player = null
    }

    private fun playChannel(channel: TvChannel, urlIndex: Int) {
        if (channel.urls.isEmpty()) return
        val safeIndex = urlIndex.coerceIn(0, channel.urls.lastIndex)

        currentChannelNumber = channel.number
        currentUrlAttemptIndex = safeIndex

        getSharedPreferences("kablotv_prefs_v3", Context.MODE_PRIVATE)
            .edit()
            .putInt("last_channel", channel.number)
            .apply()

        val statusSuffix = if (safeIndex == 0) "Bağlanıyor..." else "Yedek sunucuya geçiliyor (${safeIndex + 1})..."
        showOsd("${String.format("%03d", channel.number)} • ${channel.name}", statusSuffix)

        val exo = buildPlayerForChannel(channel)
        exo.setMediaItem(MediaItem.fromUri(channel.urls[safeIndex]))
        exo.prepare()
        exo.playWhenReady = true
    }

    private fun setupChannelList() {
        channelList.layoutManager = LinearLayoutManager(this)
        channelList.setHasFixedSize(true)
        channelList.itemAnimator = null
        applyCategoryFilter()
    }

    private fun applyCategoryFilter() {
        val cat = categories[currentCategoryIndex]
        categoryTitle.text = "KABLOTV • ${cat.title}"
        displayedChannels = if (cat == Category.ALL) {
            allChannels
        } else {
            allChannels.filter { it.category == cat }
        }
        channelList.adapter = ChannelAdapter(displayedChannels) { clicked ->
            togglePanel(false)
            playChannel(clicked, 0)
        }
        val focusIdx = displayedChannels.indexOfFirst { it.number == currentChannelNumber }.coerceAtLeast(0)
        channelList.scrollToPosition(focusIdx)
        channelList.post {
            channelList.findViewHolderForAdapterPosition(focusIdx)?.itemView?.requestFocus()
        }
    }

    private fun togglePanel(show: Boolean) {
        if (show) {
            channelPanel.visibility = View.VISIBLE
            applyCategoryFilter()
        } else {
            channelPanel.visibility = View.GONE
        }
    }

    private fun normalizeTitle(raw: String): String {
        return raw
            .replace(Regex("\\([^)]*\\)"), "")
            .replace(Regex("\\[[^]]*\\]"), "")
            .lowercase()
            .replace("hd", "")
            .replace("fhd", "")
            .trim()
    }

    private fun syncStreamUrlsInBackground() {
        bgExecutor.execute {
            try {
                val url = URL("https://iptv-org.github.io/iptv/countries/tr.m3u")
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 6000
                conn.readTimeout = 6000
                if (conn.responseCode == 200) {
                    val lines = conn.inputStream.bufferedReader().readLines()
                    val editor = getSharedPreferences("kablotv_prefs_v3", Context.MODE_PRIVATE).edit()
                    var cleanTitle = ""
                    for (line in lines) {
                        val trimmed = line.trim()
                        if (trimmed.startsWith("#EXTINF")) {
                            cleanTitle = normalizeTitle(trimmed.substringAfterLast(","))
                        } else if (trimmed.startsWith("http") && trimmed.contains(".m3u8")) {
                            val matched = allChannels.find { ch ->
                                ch.matchKeys.any { key -> cleanTitle == key }
                            }
                            if (matched != null && !matched.urls.contains(trimmed)) {
                                // Ana çalışan linki ezmeden en sona yedek olarak ekle
                                matched.urls.add(trimmed)
                                editor.putString("extra_url_${matched.number}", trimmed)
                            }
                            cleanTitle = ""
                        }
                    }
                    editor.apply()
                }
                conn.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val isPanelOpen = channelPanel.visibility == View.VISIBLE

        if (keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) {
            val digit = (keyCode - KeyEvent.KEYCODE_0).toString()
            if (numberBuffer.length < 3) {
                numberBuffer += digit
                numberBox.text = numberBuffer
                numberBox.visibility = View.VISIBLE
                handler.removeCallbacks(commitNumberRunnable)
                handler.postDelayed(commitNumberRunnable, 1300L)
            }
            return true
        }

        if (isPanelOpen) {
            return when (keyCode) {
                KeyEvent.KEYCODE_BACK -> {
                    togglePanel(false)
                    true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    currentCategoryIndex = (currentCategoryIndex + 1) % categories.size
                    applyCategoryFilter()
                    true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    currentCategoryIndex = if (currentCategoryIndex - 1 < 0) categories.lastIndex else currentCategoryIndex - 1
                    applyCategoryFilter()
                    true
                }
                else -> super.onKeyDown(keyCode, event)
            }
        }

        val currentIdx = allChannels.indexOfFirst { it.number == currentChannelNumber }.coerceAtLeast(0)

        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                val nextIdx = (currentIdx + 1) % allChannels.size
                playChannel(allChannels[nextIdx], 0)
                true
            }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                val prevIdx = if (currentIdx - 1 < 0) allChannels.lastIndex else currentIdx - 1
                playChannel(allChannels[prevIdx], 0)
                true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_LEFT -> {
                togglePanel(true)
                true
            }
            KeyEvent.KEYCODE_INFO -> {
                val ch = allChannels[currentIdx]
                showOsd("${String.format("%03d", ch.number)} • ${ch.name}", "Canlı Yayın • ${ch.category.title}")
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    inner class ChannelAdapter(
        private val items: List<TvChannel>,
        private val onClick: (TvChannel) -> Unit
    ) : RecyclerView.Adapter<ChannelAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val num: TextView = view.findViewById(R.id.itemNumber)
            val name: TextView = view.findViewById(R.id.itemName)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_channel, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val ch = items[position]
            holder.num.text = String.format("%03d", ch.number)
            holder.name.text = ch.name

            holder.itemView.setOnFocusChangeListener { v, hasFocus ->
                v.setBackgroundColor(if (hasFocus) Color.parseColor("#0284C7") else Color.TRANSPARENT)
            }
            holder.itemView.setOnClickListener { onClick(ch) }
        }

        override fun getItemCount() = items.size
    }
}
