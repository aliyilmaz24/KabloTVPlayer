package com.kablotv.player

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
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
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Suppress("UnsafeOptInUsageError")
class MainActivity : Activity() {

    private var player: ExoPlayer? = null
    private var activePlayerListener: Player.Listener? = null
    private var activeReferer: String = "https://www.tabii.com/"
    private var playSessionId: Long = 0L
    private var networkRetryCount: Int = 0
    private var liveWindowRecoveryCount: Int = 0

    // Yalnizca gercek tampon bosalmasini izleyen bekci degiskenleri
    private var lastObservedPositionMs: Long = -1L
    private var lastObservedBufferedMs: Long = -1L
    private var stallAccumulatedMs: Long = 0L
    private var isWatchdogRunning: Boolean = false

    // Tekil kalici baglanti havuzlu OkHttp istemcisi (her pakette yeniden TLS el sikismasini onler)
    private val sharedOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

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
    private var firstReadyShownForChannel = false

    private val handler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()

    private val hideOsdRunnable = Runnable {
        osdContainer.visibility = View.GONE
    }

    private val retryPlayRunnable = Runnable {
        val channel = allChannels.find { it.number == currentChannelNumber } ?: allChannels.first()
        playChannel(channel, currentUrlAttemptIndex, isRetry = true)
    }

    // Tampon bellek gercekten bosalip 12 saniye boyunca ilerlemezse yedek sunucuya gecer
    private val stallWatchdogRunnable = object : Runnable {
        override fun run() {
            if (!isWatchdogRunning) return
            val exo = player
            if (exo != null && isNetworkAvailable()) {
                val state = exo.playbackState
                val pos = exo.currentPosition
                val buf = exo.bufferedPosition

                val isFrozenWithoutDownload = (state == Player.STATE_BUFFERING && buf <= lastObservedBufferedMs) ||
                    (state == Player.STATE_READY && exo.playWhenReady && pos == lastObservedPositionMs)

                if (isFrozenWithoutDownload) {
                    stallAccumulatedMs += 2000L
                    if (stallAccumulatedMs >= 12000L) {
                        stallAccumulatedMs = 0L
                        val channel = allChannels.find { it.number == currentChannelNumber } ?: allChannels.first()
                        val nextIdx = (currentUrlAttemptIndex + 1) % channel.urls.size
                        playChannel(channel, nextIdx, isRetry = true)
                    }
                } else {
                    lastObservedPositionMs = pos
                    lastObservedBufferedMs = buf
                    stallAccumulatedMs = 0L
                }
            }
            handler.postDelayed(this, 2000L)
        }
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
        TvWakeService.start(this)

        val prefs = getSharedPreferences("kablotv_prefs_v4", Context.MODE_PRIVATE)
        currentChannelNumber = prefs.getInt("last_channel", 22)
        if (allChannels.none { it.number == currentChannelNumber }) {
            currentChannelNumber = 22
        }

        allChannels.forEach { ch ->
            val extraUrl = prefs.getString("extra_url_${ch.number}", null)
            if (!extraUrl.isNullOrBlank() && !ch.urls.contains(extraUrl)) {
                ch.urls.add(extraUrl)
            }
        }

        setupChannelList()
        syncStreamUrlsInBackground()
    }

    override fun onStart() {
        super.onStart()
        getSharedPreferences("kablotv_boot_guard", Context.MODE_PRIVATE)
            .edit()
            .putInt("burst_count", 0)
            .apply()

        startWatchdog()
        val channel = allChannels.find { it.number == currentChannelNumber } ?: allChannels.first()
        playChannel(channel, 0)
    }

    override fun onPause() {
        super.onPause()
        stopWatchdog()
        playSessionId++
        handler.removeCallbacks(retryPlayRunnable)
        handler.removeCallbacks(commitNumberRunnable)
        player?.let { exo ->
            try {
                exo.playWhenReady = false
                exo.stop()
                exo.clearMediaItems()
            } catch (_: Exception) {
            }
        }
    }

    override fun onStop() {
        super.onStop()
        stopWatchdog()
        releasePlayer()
    }

    override fun onDestroy() {
        stopWatchdog()
        handler.removeCallbacksAndMessages(null)
        releasePlayer()
        super.onDestroy()
    }

    private fun startWatchdog() {
        if (!isWatchdogRunning) {
            isWatchdogRunning = true
            stallAccumulatedMs = 0L
            lastObservedPositionMs = -1L
            lastObservedBufferedMs = -1L
            handler.removeCallbacks(stallWatchdogRunnable)
            handler.postDelayed(stallWatchdogRunnable, 4000L)
        }
    }

    private fun stopWatchdog() {
        isWatchdogRunning = false
        handler.removeCallbacks(stallWatchdogRunnable)
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(net) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } else {
                @Suppress("DEPRECATION")
                cm.activeNetworkInfo?.isConnected == true
            }
        } catch (_: Exception) {
            true
        }
    }

    private fun formatChannelNumber(num: Int): String {
        return num.toString().padStart(3, '0')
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
            typeface = Typeface.DEFAULT_BOLD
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

    private fun createHlsMediaSource(streamUrl: String): HlsMediaSource {
        val currentRef = activeReferer
        val okHttpFactory = OkHttpDataSource.Factory(sharedOkHttpClient)
            .setUserAgent("Mozilla/5.0 (Linux; Android 7.1; Philips 55PUS7101) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to currentRef,
                    "Origin" to currentRef.removeSuffix("/")
                )
            )

        // 10 saniyelik Turk HLS paketlerinde tamponun hic kurumamasi icin 20 sn canli pencere gecikmesi
        val mediaItem = MediaItem.Builder()
            .setUri(streamUrl)
            .setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setTargetOffsetMs(20000L)
                    .setMinOffsetMs(12000L)
                    .setMaxOffsetMs(45000L)
                    .build()
            )
            .build()

        return HlsMediaSource.Factory(okHttpFactory)
            .setAllowChunklessPreparation(false)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(4))
            .createMediaSource(mediaItem)
    }

    private fun getOrCreatePlayer(): ExoPlayer {
        player?.let { return it }

        // Hafizada her an 3-4 tam video paketi tutar (15 sn - 35 sn), paket arasi takilmayi bitirir
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15000, 35000, 2500, 4000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        // MT5890 donanim cozucusunu yoran sik kalite ziplayislarini engeller
        val adaptiveFactory = AdaptiveTrackSelection.Factory(
            60000, // Kalite yukseltmek icin 60 sn stabil hiz bekle
            5000,  // Yavaslama olursa 5 sn icinde dusur
            25000,
            0.85f
        )

        val trackSelector = DefaultTrackSelector(this, adaptiveFactory).apply {
            setParameters(
                buildUponParameters()
                    .setMaxVideoSize(1920, 1080)
                    .setMaxVideoBitrate(8_000_000)
            )
        }

        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)

        return ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .also { exo ->
                player = exo
                playerView.player = exo
            }
    }

    private fun releasePlayer() {
        try {
            activePlayerListener?.let { listener ->
                player?.removeListener(listener)
            }
            activePlayerListener = null
            playerView.player = null
            player?.stop()
            player?.clearMediaItems()
            player?.release()
        } catch (_: Exception) {
        } finally {
            player = null
        }
    }

    private fun playChannel(channel: TvChannel, urlIndex: Int, isRetry: Boolean = false) {
        if (channel.urls.isEmpty()) return

        playSessionId++
        val session = playSessionId
        handler.removeCallbacks(retryPlayRunnable)

        val safeIndex = urlIndex.coerceIn(0, channel.urls.lastIndex)
        currentChannelNumber = channel.number
        currentUrlAttemptIndex = safeIndex
        activeReferer = channel.referer

        stallAccumulatedMs = 0L
        lastObservedPositionMs = -1L
        lastObservedBufferedMs = -1L

        if (!isRetry) {
            networkRetryCount = 0
            liveWindowRecoveryCount = 0
            firstReadyShownForChannel = false
        }

        getSharedPreferences("kablotv_prefs_v4", Context.MODE_PRIVATE)
            .edit()
            .putInt("last_channel", channel.number)
            .apply()

        try {
            player?.let { exo ->
                activePlayerListener?.let { exo.removeListener(it) }
                activePlayerListener = null
                exo.stop()
                exo.clearMediaItems()
            }
        } catch (_: Exception) {
        }

        if (!isNetworkAvailable()) {
            showOsd(
                "${formatChannelNumber(channel.number)} • ${channel.name}",
                "Wi-Fi bağlantısı bekleniyor..."
            )
            if (networkRetryCount < 15) {
                networkRetryCount++
                handler.postDelayed(retryPlayRunnable, 2000L)
            }
            return
        }

        val statusSuffix = if (safeIndex == 0) {
            "Bağlanıyor..."
        } else {
            "Alternatif akışa geçiliyor (${safeIndex + 1})..."
        }
        showOsd("${formatChannelNumber(channel.number)} • ${channel.name}", statusSuffix)

        try {
            val exo = getOrCreatePlayer()
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (session != playSessionId) return
                    if (state == Player.STATE_READY) {
                        networkRetryCount = 0
                        liveWindowRecoveryCount = 0
                        stallAccumulatedMs = 0L
                        lastObservedPositionMs = exo.currentPosition
                        lastObservedBufferedMs = exo.bufferedPosition
                        if (!firstReadyShownForChannel) {
                            firstReadyShownForChannel = true
                            showOsd(
                                "${formatChannelNumber(channel.number)} • ${channel.name}",
                                "Canlı Yayın • ${channel.category.title}"
                            )
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (session != playSessionId) return

                    if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && liveWindowRecoveryCount < 15) {
                        liveWindowRecoveryCount++
                        try {
                            exo.seekToDefaultPosition()
                            exo.prepare()
                            exo.playWhenReady = true
                            return
                        } catch (_: Exception) {
                        }
                    }

                    if (!isNetworkAvailable() && networkRetryCount < 6) {
                        networkRetryCount++
                        handler.postDelayed(retryPlayRunnable, 1500L)
                        return
                    }

                    val nextAttempt = currentUrlAttemptIndex + 1
                    if (nextAttempt < channel.urls.size) {
                        networkRetryCount = 0
                        playChannel(channel, nextAttempt)
                    } else if (networkRetryCount < 3) {
                        networkRetryCount++
                        showOsd(
                            "${formatChannelNumber(channel.number)} • ${channel.name}",
                            "Yayın yeniden kuruluyor (${networkRetryCount}/3)..."
                        )
                        handler.postDelayed({
                            if (session == playSessionId) {
                                playChannel(channel, 0, isRetry = true)
                            }
                        }, 1500L)
                    } else {
                        showOsd(
                            "${formatChannelNumber(channel.number)} • ${channel.name}",
                            "Yayın sunucusu yanıt vermiyor, başka kanala geçebilirsiniz"
                        )
                    }
                }
            }

            activePlayerListener = listener
            exo.addListener(listener)
            exo.setMediaSource(createHlsMediaSource(channel.urls[safeIndex]))
            exo.prepare()
            exo.playWhenReady = true
        } catch (_: Exception) {
            releasePlayer()
            if (networkRetryCount < 3) {
                networkRetryCount++
                handler.postDelayed(retryPlayRunnable, 1500L)
            }
        }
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
                    val editor = getSharedPreferences("kablotv_prefs_v4", Context.MODE_PRIVATE).edit()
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
                showOsd("${formatChannelNumber(ch.number)} • ${ch.name}", "Canlı Yayın • ${ch.category.title}")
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
            holder.num.text = formatChannelNumber(ch.number)
            holder.name.text = ch.name

            holder.itemView.setOnFocusChangeListener { v, hasFocus ->
                v.setBackgroundColor(if (hasFocus) Color.parseColor("#0284C7") else Color.TRANSPARENT)
            }
            holder.itemView.setOnClickListener { onClick(ch) }
        }

        override fun getItemCount() = items.size
    }
}