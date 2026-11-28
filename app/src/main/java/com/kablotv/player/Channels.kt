package com.kablotv.player

enum class Category(val title: String) {
    ALL("TÜMÜ"),
    NATIONAL("ULUSAL"),
    NEWS("HABER"),
    SPORTS("SPOR"),
    OTHER("BELGESEL & ÇOCUK & MÜZİK")
}

data class TvChannel(
    val number: Int,
    val name: String,
    val category: Category,
    val urls: MutableList<String>,
    val referer: String,
    val matchKeys: List<String>
)

object ChannelRepository {

    fun getInitialChannels(): MutableList<TvChannel> = mutableListOf(
        // --- ULUSAL KANALLAR (22 - 50) ---
        TvChannel(
            22, "TRT 1 HD", Category.NATIONAL,
            mutableListOf(
                "https://tv-trt1.medya.trt.com.tr/master.m3u8",
                "https://tv-trt1.medya.trt.com.tr/master_1080.m3u8"
            ),
            "https://www.tabii.com/",
            listOf("trt 1", "trt1")
        ),
        TvChannel(
            23, "ATV HD", Category.NATIONAL,
            mutableListOf(
                "https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/atv/atv.m3u8",
                "https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/atv/atv_1080p.m3u8",
                "https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/atv/atv_720p.m3u8"
            ),
            "https://www.atv.com.tr/",
            listOf("atv")
        ),
        TvChannel(
            24, "Show TV HD", Category.NATIONAL,
            mutableListOf(
                "https://ciner.daioncdn.net/showtv/showtv.m3u8?app=showtv_web&ce=3",
                "https://ciner-live.daioncdn.net/showtv/showtv.m3u8"
            ),
            "https://www.showtv.com.tr/",
            listOf("show tv", "show")
        ),
        TvChannel(
            25, "Kanal D HD", Category.NATIONAL,
            mutableListOf(
                "https://demiroren.daioncdn.net/kanald/kanald.m3u8?app=kanald_web&ce=3",
                "https://demiroren-live.daioncdn.net/kanald/kanald.m3u8"
            ),
            "https://www.kanald.com.tr/",
            listOf("kanal d", "kanald")
        ),
        TvChannel(
            26, "Star TV HD", Category.NATIONAL,
            mutableListOf(
                "https://dogus.daioncdn.net/startv/startv.m3u8?app=startv_web&ce=3",
                "https://dogus-live.daioncdn.net/startv/startv.m3u8"
            ),
            "https://www.startv.com.tr/",
            listOf("star tv", "startv")
        ),
        TvChannel(
            27, "Kanal 7 HD", Category.NATIONAL,
            mutableListOf(
                "https://kanal7-live.daioncdn.net/kanal7/kanal7.m3u8"
            ),
            "https://www.kanal7.com/",
            listOf("kanal 7", "kanal7")
        ),
        TvChannel(
            28, "NOW HD", Category.NATIONAL,
            mutableListOf(
                "https://uycyyuuzyh.turknet.ercdn.net/nphindgytw/nowtv/nowtv.m3u8",
                "https://nowtv-live.daioncdn.net/nowtv/nowtv.m3u8"
            ),
            "https://www.nowtv.com.tr/",
            listOf("now", "fox")
        ),
        TvChannel(
            29, "TV8 HD", Category.NATIONAL,
            mutableListOf(
                "https://tv8.daioncdn.net/tv8/tv8.m3u8?app=7ddc255a-ef47-4e81-ab14-c0e5f2949788&ce=3",
                "https://tv8-live.daioncdn.net/tv8/tv8.m3u8"
            ),
            "https://www.tv8.com.tr/",
            listOf("tv8", "tv 8")
        ),
        TvChannel(
            30, "Beyaz TV HD", Category.NATIONAL,
            mutableListOf(
                "https://beyaztv-live.daioncdn.net/beyaztv/beyaztv.m3u8"
            ),
            "https://www.beyaztv.com.tr/",
            listOf("beyaz tv", "beyaztv")
        ),
        TvChannel(
            31, "a2 HD", Category.NATIONAL,
            mutableListOf(
                "https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/a2tv/a2tv.m3u8",
                "https://trkvz-live.daioncdn.net/a2tv/a2tv.m3u8"
            ),
            "https://www.a2tv.com.tr/",
            listOf("a2")
        ),
        TvChannel(
            32, "Teve2 HD", Category.NATIONAL,
            mutableListOf(
                "https://demiroren.daioncdn.net/teve2/teve2.m3u8?app=teve2_web&ce=3",
                "https://demiroren-live.daioncdn.net/teve2/teve2.m3u8"
            ),
            "https://www.teve2.com.tr/",
            listOf("teve2", "teve 2")
        ),
        TvChannel(
            33, "360 HD", Category.NATIONAL,
            mutableListOf(
                "https://turkmedya-live.ercdn.net/tv360/tv360.m3u8"
            ),
            "https://www.tv360.com.tr/",
            listOf("360")
        ),
        TvChannel(
            34, "TLC HD", Category.NATIONAL,
            mutableListOf(
                "https://dogus.daioncdn.net/tlc/tlc.m3u8?app=1aca0aa1-06e3-41ff-a8e5-38d7df475469&ce=3",
                "https://dogus.daioncdn.net/tlc/tlc.m3u8?app=tlc_web&ce=3"
            ),
            "https://www.tlctv.com.tr/",
            listOf("tlc")
        ),
        TvChannel(
            35, "DMAX HD", Category.NATIONAL,
            mutableListOf(
                "https://dogus.daioncdn.net/dmax/dmax.m3u8?app=5a02c599-d17e-4982-9b04-090934d51af7&ce=3",
                "https://dogus.daioncdn.net/dmax/dmax.m3u8?app=dmax_web&ce=3"
            ),
            "https://www.dmax.com.tr/",
            listOf("dmax")
        ),
        TvChannel(
            37, "tv100 HD", Category.NATIONAL,
            mutableListOf(
                "https://tv100-live.daioncdn.net/tv100/tv100.m3u8"
            ),
            "https://www.tv100.com/",
            listOf("tv100", "tv 100")
        ),
        TvChannel(
            41, "TV 8,5 HD", Category.NATIONAL,
            mutableListOf(
                "https://tv8.daioncdn.net/tv8bucuk/tv8bucuk.m3u8?app=tv8bucuk_web&ce=3",
                "https://tv8.daioncdn.net/tv8bucuk/tv8bucuk.m3u8"
            ),
            "https://www.tv8bucuk.com/",
            listOf("tv 8,5", "tv8,5", "tv8.5")
        ),
        TvChannel(
            48, "TV4 HD", Category.NATIONAL,
            mutableListOf(
                "https://turkmedya-live.ercdn.net/tv4/tv4.m3u8"
            ),
            "https://www.tv4.com.tr/",
            listOf("tv4", "tv 4")
        ),
        TvChannel(
            50, "TRT 2 HD", Category.NATIONAL,
            mutableListOf(
                "https://tv-trt2.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.tabii.com/",
            listOf("trt 2", "trt2")
        ),

        // --- HABER VE EKONOMİ KANALLARI (55 - 88) ---
        TvChannel(
            55, "TRT Haber HD", Category.NEWS,
            mutableListOf(
                "https://tv-trthaber.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.trthaber.com/",
            listOf("trt haber", "trthaber")
        ),
        TvChannel(
            56, "A Haber HD", Category.NEWS,
            mutableListOf(
                "https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/ahaber/ahaber.m3u8",
                "https://trkvz-live.daioncdn.net/ahaber/ahaber.m3u8"
            ),
            "https://www.ahaber.com.tr/",
            listOf("a haber", "ahaber")
        ),
        TvChannel(
            57, "NTV HD", Category.NEWS,
            mutableListOf(
                "https://dogus.daioncdn.net/ntv/ntv.m3u8?app=ntv_web&ce=3",
                "https://dogus-live.daioncdn.net/ntv/ntv.m3u8"
            ),
            "https://www.ntv.com.tr/",
            listOf("ntv")
        ),
        TvChannel(
            58, "CNN Türk HD", Category.NEWS,
            mutableListOf(
                "https://demiroren.daioncdn.net/cnnturk/cnnturk.m3u8?app=cnnturk_web&ce=3",
                "https://demiroren-live.daioncdn.net/cnnturk/cnnturk.m3u8"
            ),
            "https://www.cnnturk.com/",
            listOf("cnn türk", "cnn turk")
        ),
        TvChannel(
            59, "24 TV HD", Category.NEWS,
            mutableListOf(
                "https://turkmedya-live.ercdn.net/tv24/tv24.m3u8"
            ),
            "https://www.yirmidort.tv/",
            listOf("24 tv", "kanal 24")
        ),
        TvChannel(
            60, "TGRT Haber HD", Category.NEWS,
            mutableListOf(
                "https://canli.tgrthaber.com/tgrt.m3u8"
            ),
            "https://www.tgrthaber.com/",
            listOf("tgrt haber")
        ),
        TvChannel(
            61, "Habertürk TV HD", Category.NEWS,
            mutableListOf(
                "https://ciner.daioncdn.net/haberturktv/haberturktv.m3u8?app=haberturk_web&ce=3",
                "https://ciner-live.daioncdn.net/haberturktv/haberturktv.m3u8"
            ),
            "https://www.haberturk.com/",
            listOf("habertürk", "haberturk")
        ),
        TvChannel(
            62, "Bloomberg HT HD", Category.NEWS,
            mutableListOf(
                "https://ciner.daioncdn.net/bloomberght/bloomberght.m3u8?app=bloomberght_web&ce=3",
                "https://ciner-live.daioncdn.net/bloomberght/bloomberght.m3u8"
            ),
            "https://www.bloomberght.com/",
            listOf("bloomberg ht")
        ),
        TvChannel(
            63, "Ülke TV HD", Category.NEWS,
            mutableListOf(
                "https://ulketv-live.daioncdn.net/ulketv/ulketv.m3u8"
            ),
            "https://www.ulketv.com/",
            listOf("ülke tv", "ulke tv")
        ),
        TvChannel(
            64, "TVNET HD", Category.NEWS,
            mutableListOf(
                "https://mn-nl.mncdn.com/tvnet/tvnet/playlist.m3u8"
            ),
            "https://www.tvnet.com.tr/",
            listOf("tvnet")
        ),
        TvChannel(
            67, "TRT Türk HD", Category.NEWS,
            mutableListOf(
                "https://tv-trtturk.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.tabii.com/",
            listOf("trt türk", "trt turk")
        ),
        TvChannel(
            68, "TRT Avaz HD", Category.NEWS,
            mutableListOf(
                "https://tv-trtavaz.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.tabii.com/",
            listOf("trt avaz")
        ),
        TvChannel(
            69, "TRT 3 Spor / TBMM", Category.NEWS,
            mutableListOf(
                "https://tv-trt3.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.tabii.com/",
            listOf("trt 3", "tbmm")
        ),
        TvChannel(
            70, "TRT Kurdî HD", Category.NEWS,
            mutableListOf(
                "https://tv-trtkurdi.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.tabii.com/",
            listOf("trt kurdi", "trt kurdî")
        ),
        TvChannel(
            71, "Haber Global HD", Category.NEWS,
            mutableListOf(
                "https://ensonhaber-live.ercdn.net/haberglobal/haberglobal.m3u8"
            ),
            "https://haberglobal.com.tr/",
            listOf("haber global")
        ),
        TvChannel(
            74, "Halk TV HD", Category.NEWS,
            mutableListOf(
                "https://halktv-live.daioncdn.net/halktv/halktv.m3u8"
            ),
            "https://halktv.com.tr/",
            listOf("halk tv", "halktv")
        ),
        TvChannel(
            76, "Sözcü TV (SZC)", Category.NEWS,
            mutableListOf(
                "https://sozcu-live.daioncdn.net/sozcutv/sozcutv.m3u8"
            ),
            "https://www.szctv.com.tr/",
            listOf("sözcü", "sozcu", "szc")
        ),
        TvChannel(
            77, "A Para HD", Category.NEWS,
            mutableListOf(
                "https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/apara/apara.m3u8",
                "https://trkvz-live.daioncdn.net/apara/apara.m3u8"
            ),
            "https://www.apara.com.tr/",
            listOf("a para", "apara")
        ),
        TvChannel(
            88, "TRT World HD", Category.NEWS,
            mutableListOf(
                "https://tv-trtworld.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.trtworld.com/",
            listOf("trt world")
        ),

        // --- BELGESEL (111) ---
        TvChannel(
            111, "TRT Belgesel HD", Category.OTHER,
            mutableListOf(
                "https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.tabii.com/",
            listOf("trt belgesel")
        ),

        // --- SPOR KANALLARI (222 - 244) ---
        TvChannel(
            222, "TRT Spor HD", Category.SPORTS,
            mutableListOf(
                "https://tv-trtspor1.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.trtspor.com.tr/",
            listOf("trt spor")
        ),
        TvChannel(
            223, "beIN Sports Haber", Category.SPORTS,
            mutableListOf(
                "https://bein-live.daioncdn.net/beinsportshaber/beinsportshaber.m3u8"
            ),
            "https://beinsports.com.tr/",
            listOf("bein sports haber")
        ),
        TvChannel(
            224, "A Spor HD", Category.SPORTS,
            mutableListOf(
                "https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/aspor/aspor.m3u8",
                "https://trkvz-live.daioncdn.net/aspor/aspor.m3u8"
            ),
            "https://www.aspor.com.tr/",
            listOf("a spor", "aspor")
        ),
        TvChannel(
            227, "HT Spor HD", Category.SPORTS,
            mutableListOf(
                "https://ciner-live.daioncdn.net/htspor/htspor.m3u8"
            ),
            "https://www.htspor.com/",
            listOf("ht spor", "htspor")
        ),
        TvChannel(
            244, "TRT Spor Yıldız", Category.SPORTS,
            mutableListOf(
                "https://tv-trtspor2.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.trtspor.com.tr/",
            listOf("trt spor yıldız", "trt spor 2")
        ),

        // --- ÇOCUK & EĞİTİM & YAŞAM & MÜZİK (444 - 667) ---
        TvChannel(
            444, "TRT Çocuk HD", Category.OTHER,
            mutableListOf(
                "https://tv-trtcocuk.medya.trt.com.tr/master.m3u8"
            ),
            "https://www.trtcocuk.net.tr/",
            listOf("trt çocuk", "trt cocuk")
        ),
        TvChannel(
            465, "TRT EBA İlkokul", Category.OTHER,
            mutableListOf("https://tv-e-okul01.medya.trt.com.tr/master.m3u8"),
            "https://www.eba.gov.tr/",
            listOf("eba ilkokul")
        ),
        TvChannel(
            466, "TRT EBA Ortaokul", Category.OTHER,
            mutableListOf("https://tv-e-okul02.medya.trt.com.tr/master.m3u8"),
            "https://www.eba.gov.tr/",
            listOf("eba ortaokul")
        ),
        TvChannel(
            467, "TRT EBA Lise", Category.OTHER,
            mutableListOf("https://tv-e-okul03.medya.trt.com.tr/master.m3u8"),
            "https://www.eba.gov.tr/",
            listOf("eba lise")
        ),
        TvChannel(
            555, "Diyanet TV HD", Category.OTHER,
            mutableListOf(
                "https://eustr73.mediatriple.net/videoonlylive/mtkgeuihrlfwlive/broadcast_5c9e17f59dc09.smil/playlist.m3u8"
            ),
            "https://www.diyanet.tv/",
            listOf("diyanet tv")
        ),
        TvChannel(
            666, "TRT Müzik HD", Category.OTHER,
            mutableListOf("https://tv-trtmuzik.medya.trt.com.tr/master.m3u8"),
            "https://www.tabii.com/",
            listOf("trt müzik", "trt muzik")
        ),
        TvChannel(
            667, "Dream Türk HD", Category.OTHER,
            mutableListOf(
                "https://demiroren.daioncdn.net/dreamturk/dreamturk.m3u8?app=dreamturk_web&ce=3",
                "https://demiroren-live.daioncdn.net/dreamturk/dreamturk.m3u8"
            ),
            "https://www.dreamturk.com.tr/",
            listOf("dream türk", "dream turk")
        )
    )
}
