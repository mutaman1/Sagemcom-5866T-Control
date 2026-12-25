package com.sagemcom.control

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private data class DeviceDiscoveryResult(val devices: MutableList<JSONObject>, val associationReadSucceeded: Boolean, val sourceNote: String)

class MainActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val cookieStore = mutableListOf<Cookie>()
    private lateinit var content: LinearLayout
    private lateinit var pageTitle: TextView
    private lateinit var statusText: TextView
    private var routerStatusTag: TextView? = null
    private lateinit var host: EditText
    private lateinit var username: EditText
    private lateinit var password: EditText
    private var currentPage = "الرئيسية"
    @Volatile private var routerSessionReady = false
    private val loginInProgress = AtomicBoolean(false)
    private var connectionResult: TextView? = null
    private var pendingAclMac: String? = null
    private var pendingAclDeviceName: String? = null

    private val navy = Color.rgb(8, 25, 52)
    private val blue = Color.rgb(0, 132, 224)
    private val pale = Color.rgb(242, 247, 253)
    private val ink = Color.rgb(29, 43, 61)
    private val muted = Color.rgb(105, 123, 145)

    private val client = OkHttpClient.Builder().cookieJar(object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(cookieStore) {
                cookieStore.removeAll { it.expiresAt <= System.currentTimeMillis() }
                cookies.forEach { cookie ->
                    // Keep cookies isolated by name, domain and path; routers may issue
                    // same-named cookies for different API paths or virtual hosts.
                    cookieStore.removeAll {
                        it.name == cookie.name &&
                            it.domain == cookie.domain &&
                            it.path == cookie.path
                    }
                    if (cookie.expiresAt > System.currentTimeMillis()) {
                        cookieStore.add(cookie)
                    }
                }
            }
        }
        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            synchronized(cookieStore) {
                cookieStore.removeAll { it.expiresAt <= System.currentTimeMillis() }
                cookieStore.filter { it.matches(url) }
            }
    }).connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        // Router API proxy must never follow a redirect to a different host.
        // This keeps router cookies/session traffic confined to the configured LAN endpoint.
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private lateinit var routerProxy: RouterApiProxy

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = navy
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        routerProxy = RouterApiProxy(client) { base() }
        buildShell()
        showPage("الرئيسية")
    }

    private fun buildShell() {
        val root = FrameLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(pale)
        }
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(8))
            setBackgroundColor(pale)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(5), 0, dp(14))
        }
        val menuButton = TextView(this).apply {
            text = "☰"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = shape(navy, 15)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) }
        }
        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pageTitle = TextView(this).apply {
            text = "الرئيسية"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(navy)
        }
        titleBox.addView(pageTitle)
        titleBox.addView(TextView(this).apply {
            text = "SAGEMCOM  •  5G CONTROL"
            textSize = 10f
            setTextColor(muted)
            setPadding(0, dp(3), 0, 0)
            letterSpacing = 0.08f
        })
        header.addView(menuButton)
        header.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        val liveTag = TextView(this).apply {
            text = "●  غير مسجل"
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            setTextColor(muted)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = shape(Color.rgb(235, 240, 246), 18)
        }
        routerStatusTag = liveTag
        header.addView(liveTag)
        main.addView(header)

        val scroller = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            clipToPadding = false
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(18))
        }
        scroller.addView(content)
        main.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(7), dp(5), dp(5))
            background = shape(Color.WHITE, 18)
            elevation = dp(5).toFloat()
        }
        fun nav(icon: String, label: String, page: String?) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setPadding(dp(3), dp(4), dp(3), dp(4))
                val glyph = TextView(this@MainActivity).apply {
                    text = icon
                    textSize = 19f
                    gravity = Gravity.CENTER
                    setTextColor(blue)
                }
                val caption = TextView(this@MainActivity).apply {
                    text = label
                    textSize = 10f
                    gravity = Gravity.CENTER
                    setTextColor(muted)
                    setPadding(0, dp(2), 0, 0)
                }
                addView(glyph)
                addView(caption)
                setOnClickListener {
                    if (page != null) showPage(page) else menuButton.performClick()
                }
            }
            bottom.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        nav("⌂", "الرئيسية", "الرئيسية")
        nav("◉", "Wi-Fi", "Wi-Fi")
        nav("▦", "الأجهزة", "الأجهزة")
        nav("5G", "الشبكة", "4G / 5G")
        nav("☰", "المزيد", null)
        main.addView(bottom, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        root.addView(main, FrameLayout.LayoutParams(-1, -1))

        val dim = View(this).apply {
            setBackgroundColor(0x7708172B.toInt())
            visibility = View.GONE
            isClickable = true
        }
        val drawerScroll = ScrollView(this).apply {
            setBackgroundColor(navy)
            visibility = View.GONE
            elevation = dp(16).toFloat()
        }
        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(20))
        }
        drawer.addView(TextView(this).apply {
            text = "SAGEMCOM CONTROL"
            textSize = 16f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(12), 0, dp(7))
        })
        drawer.addView(TextView(this).apply {
            text = "إدارة الشبكة والراوتر"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(174, 202, 230))
            setPadding(0, 0, 0, dp(22))
        })
        val items = listOf(
            "⌂" to "الرئيسية", "⇄" to "الاتصال", "◉" to "Wi-Fi",
            "▦" to "الأجهزة", "5G" to "4G / 5G", "◎" to "الإنترنت",
            "↯" to "اختبار السرعة", "◇" to "الأمان", "⚙" to "النظام", "⌘" to "أوامر المودم"
        )
        items.forEach { (icon, item) ->
            val entry = TextView(this).apply {
                text = "$icon      $item"
                textSize = 15f
                gravity = Gravity.CENTER_VERTICAL
                setTextColor(Color.WHITE)
                setPadding(dp(16), dp(15), dp(16), dp(15))
                background = shape(Color.TRANSPARENT, 13)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    drawerScroll.visibility = View.GONE
                    dim.visibility = View.GONE
                    showPage(item)
                }
            }
            drawer.addView(entry)
        }
        drawerScroll.addView(drawer)
        dim.setOnClickListener {
            drawerScroll.visibility = View.GONE
            dim.visibility = View.GONE
        }
        menuButton.setOnClickListener {
            val opening = drawerScroll.visibility != View.VISIBLE
            drawerScroll.visibility = if (opening) View.VISIBLE else View.GONE
            dim.visibility = if (opening) View.VISIBLE else View.GONE
        }
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))
        root.addView(drawerScroll, FrameLayout.LayoutParams(dp(285), -1, Gravity.RIGHT))
        setContentView(root)
    }

    private fun showPage(page: String) {
        currentPage = page
        pageTitle.text = page
        content.removeAllViews()
        when (page) {
            "الرئيسية" -> homePage()
            "الاتصال" -> connectionPage()
            "Wi-Fi" -> wifiPage()
            "الأجهزة" -> hostsPage()
            "4G / 5G" -> cellularPage()
            "الإنترنت" -> internetPage()
            "الأمان" -> securityPage()
            "النظام" -> systemPage()
            "اختبار السرعة" -> speedTestPage()
            "أوامر المودم" -> modemCommandLabPage()
        }
    }

    private fun homePage() {
        val hero = card().apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(7, 28, 61), Color.rgb(13, 85, 151), Color.rgb(0, 154, 210))
            ).apply { cornerRadius = dp(24).toFloat() }
            setPadding(dp(20), dp(22), dp(20), dp(22))
        }
        hero.addView(TextView(this).apply {
            text = "SAGEMCOM  •  5G"
            textSize = 11f
            letterSpacing = 0.12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(161, 225, 255))
        })
        hero.addView(TextView(this).apply {
            text = "تحكّم بشبكتك"
            textSize = 25f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(8), 0, dp(4))
        })
        hero.addView(TextView(this).apply {
            text = "مراقبة الراوتر وإدارة الاتصال والأجهزة من مكان واحد"
            textSize = 12f
            setTextColor(Color.rgb(225, 240, 255))
        })
        content.addView(hero)

        val status = card()
        status.addView(sectionTitle("حالة الراوتر"))
        statusText = TextView(this).apply {
            text = "لم يتم فحص الاتصال بعد"
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(9), 0, dp(10))
        }
        status.addView(statusText)
        status.addView(action("فحص الاتصال الآن") { checkConnection() })
        status.addView(action("قياس زمن الاستجابة  •  Ping") { measureRouterLatency() })
        content.addView(status)

        content.addView(sectionTitle("الأقسام الرئيسية"))
        val groups = listOf(
            Triple("◉", "Wi-Fi", "إدارة شبكتي 2.4 و5 GHz"),
            Triple("▦", "الأجهزة", "الأجهزة المتصلة وعناوين MAC"),
            Triple("5G", "4G / 5G", "قوة الإشارة ونطاقات LTE/5G"),
            Triple("◎", "الإنترنت", "DNS وملفات APN واختبارات الشبكة"),
            Triple("◇", "الأمان", "قواعد حظر الأجهزة والحماية"),
            Triple("⚙", "النظام", "معلومات الراوتر والصيانة")
        )
        groups.forEach { entry ->
            val tile = card()
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(TextView(this).apply {
                text = entry.first
                textSize = 20f
                gravity = Gravity.CENTER
                setTextColor(blue)
                background = shape(Color.rgb(231, 243, 255), 14)
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) }
            })
            val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            labels.addView(TextView(this).apply {
                text = entry.second
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(navy)
            })
            labels.addView(TextView(this).apply {
                text = entry.third
                textSize = 11f
                setTextColor(muted)
                setPadding(0, dp(4), 0, 0)
            })
            row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(TextView(this).apply {
                text = "‹"
                textSize = 24f
                setTextColor(blue)
            })
            tile.addView(row)
            tile.isClickable = true
            tile.isFocusable = true
            tile.setOnClickListener { showPage(entry.second) }
            content.addView(tile)
        }
        content.addView(TextView(this).apply {
            text = "ملاحظة: تظهر نطاقات مثل B1 أو B3 فقط عندما يرسل الراوتر معلومة موثوقة تسمح بتحديدها."
            textSize = 11f
            setTextColor(muted)
            setPadding(dp(4), dp(6), dp(4), dp(12))
        })
    }

    // Internet speed test runs directly from the phone over its current network.
    // It deliberately uses a separate client: router cookies are never sent to the test provider.
    private fun speedTestPage() {
        val panel = card()
        panel.addView(sectionTitle("اختبار سرعة الإنترنت"))
        panel.addView(TextView(this).apply {
            text = "قياس مباشر من الهاتف عبر Cloudflare. النتائج تتأثر بخادم الاختبار ومسار آسياسيل، ولا تغيّر إعدادات الراوتر."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(7), 0, dp(10))
        })
        val download = TextView(this).apply { text = "التنزيل: —"; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(navy); setPadding(0, dp(5), 0, dp(5)) }
        val upload = TextView(this).apply { text = "الرفع: —"; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(navy); setPadding(0, dp(5), 0, dp(5)) }
        val latency = TextView(this).apply { text = "زمن استجابة HTTP: —"; textSize = 14f; setTextColor(ink); setPadding(0, dp(5), 0, dp(5)) }
        val detail = TextView(this).apply { text = "جاهز للاختبار"; textSize = 11f; setTextColor(muted); setPadding(0, dp(8), 0, dp(4)) }
        panel.addView(download); panel.addView(upload); panel.addView(latency); panel.addView(detail)
        val historyPanel = card()
        addSpeedTestHistory(historyPanel)
        val runButton = action("ابدأ اختبار السرعة") {
            runButtonSafe(download, upload, latency, detail, historyPanel)
        }
        panel.addView(runButton)
        content.addView(panel)
        content.addView(TextView(this).apply {
            text = "ملاحظة: الاختبار يستهلك نحو 6 MB في كل جولة. زمن الاستجابة هنا HTTP وليس ICMP Ping. القياس من الهاتف ولا يتجاوز حدود الباقة."
            textSize = 11f
            setTextColor(muted)
            setPadding(dp(4), dp(2), dp(4), dp(12))
        })
        content.addView(historyPanel)
    }

    private fun saveSpeedTest(downloadMbps: Double, uploadMbps: Double, latencyMs: Long) {
        val prefs = getSharedPreferences("speed_test_history", MODE_PRIVATE)
        val history = runCatching { JSONArray(prefs.getString("records", "[]")) }.getOrElse { JSONArray() }
        history.put(JSONObject().apply {
            put("timestamp", System.currentTimeMillis())
            put("downloadMbps", downloadMbps)
            put("uploadMbps", uploadMbps)
            put("httpLatencyMs", latencyMs)
        })
        val trimmed = JSONArray()
        val start = (history.length() - 20).coerceAtLeast(0)
        for (i in start until history.length()) trimmed.put(history.getJSONObject(i))
        prefs.edit().putString("records", trimmed.toString()).apply()
    }

    private fun addSpeedTestHistory(target: LinearLayout) {
        val prefs = getSharedPreferences("speed_test_history", MODE_PRIVATE)
        val history = runCatching { JSONArray(prefs.getString("records", "[]")) }.getOrElse { JSONArray() }
        target.addView(sectionTitle("ملخص وسجل اختبارات السرعة"))
        if (history.length() == 0) {
            target.addView(TextView(this).apply {
                text = "لا توجد نتائج محفوظة بعد."
                textSize = 12f
                setTextColor(muted)
                setPadding(0, dp(6), 0, dp(8))
            })
            return
        }

        val records = (0 until history.length()).mapNotNull { index ->
            history.optJSONObject(index)?.let { item ->
                Triple(
                    item.optLong("timestamp"),
                    item.optDouble("downloadMbps", Double.NaN),
                    item.optDouble("uploadMbps", Double.NaN)
                )
            }
        }.filter { it.second.isFinite() && it.third.isFinite() && it.first > 0L }

        if (records.isNotEmpty()) {
            val chartRecords = records.takeLast(10)
            val chartMax = chartRecords.flatMap { listOf(it.second, it.third) }.maxOrNull()?.coerceAtLeast(0.01) ?: 0.01
            target.addView(TextView(this).apply {
                text = "مخطط آخر ${chartRecords.size} اختبارات (Mbps)"
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(navy)
                setPadding(0, dp(4), 0, dp(6))
            })
            chartRecords.forEachIndexed { index, record ->
                val dateLabel = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
                    .format(java.util.Date(record.first))
                target.addView(TextView(this).apply {
                    text = "اختبار ${index + 1} • $dateLabel"
                    textSize = 10f
                    setTextColor(muted)
                    setPadding(0, dp(5), 0, dp(2))
                })
                fun addSpeedBar(label: String, speed: Double) {
                    val line = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    line.addView(TextView(this@MainActivity).apply {
                        text = label
                        textSize = 10f
                        setTextColor(ink)
                    }, LinearLayout.LayoutParams(dp(48), -2))
                    val bar = ProgressBar(this@MainActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                        max = 1000
                        progress = ((speed.coerceAtLeast(0.0) / chartMax) * 1000).toInt().coerceIn(0, 1000)
                        isIndeterminate = false
                    }
                    line.addView(bar, LinearLayout.LayoutParams(0, dp(8), 1f).apply {
                        marginStart = dp(6)
                        marginEnd = dp(8)
                    })
                    line.addView(TextView(this@MainActivity).apply {
                        text = "%.1f".format(speed)
                        textSize = 10f
                        setTextColor(ink)
                    })
                    target.addView(line)
                }
                addSpeedBar("تنزيل", record.second)
                addSpeedBar("رفع", record.third)
            }
            target.addView(View(this).apply {
                setBackgroundColor(Color.rgb(232, 238, 245))
                layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply {
                    topMargin = dp(10)
                    bottomMargin = dp(10)
                }
            })

            val averageDownload = records.map { it.second }.average()
            val averageUpload = records.map { it.third }.average()
            val bestDownload = records.maxOf { it.second }
            val bestUpload = records.maxOf { it.third }
            target.addView(TextView(this).apply {
                text = "متوسط آخر ${records.size} اختبار: تنزيل %.2f Mbps • رفع %.2f Mbps\nأفضل نتيجة: تنزيل %.2f Mbps • رفع %.2f Mbps".format(
                    averageDownload, averageUpload, bestDownload, bestUpload
                )
                textSize = 12f
                setTextColor(ink)
                setPadding(0, dp(8), 0, dp(10))
            })

            val calendar = java.util.Calendar.getInstance()
            val morning = records.filter {
                calendar.timeInMillis = it.first
                calendar.get(java.util.Calendar.HOUR_OF_DAY) in 5..11
            }
            val evening = records.filter {
                calendar.timeInMillis = it.first
                calendar.get(java.util.Calendar.HOUR_OF_DAY) in 17..23
            }
            fun averageText(values: List<Triple<Long, Double, Double>>, selector: (Triple<Long, Double, Double>) -> Double): String =
                if (values.isEmpty()) "لا توجد قياسات" else "%.2f Mbps".format(values.map(selector).average())

            target.addView(TextView(this).apply {
                text = "مقارنة أوقات القياس (حسب النتائج المحفوظة)\nالصباح 05:00–11:59 — تنزيل: ${averageText(morning) { it.second }}، رفع: ${averageText(morning) { it.third }}\nالمساء 17:00–23:59 — تنزيل: ${averageText(evening) { it.second }}، رفع: ${averageText(evening) { it.third }}"
                textSize = 11f
                setTextColor(muted)
                setPadding(0, 0, 0, dp(10))
            })
        }

        for (i in history.length() - 1 downTo 0) {
            val item = history.optJSONObject(i) ?: continue
            val date = java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.SHORT, java.text.DateFormat.SHORT
            ).format(java.util.Date(item.optLong("timestamp")))
            target.addView(TextView(this).apply {
                text = "${date} | ↓ %.2f Mbps | ↑ %.2f Mbps | HTTP %d ms".format(
                    item.optDouble("downloadMbps"), item.optDouble("uploadMbps"), item.optLong("httpLatencyMs")
                )
                textSize = 12f
                setTextColor(ink)
                setPadding(0, dp(8), 0, dp(8))
            })
        }
    }

    private val speedTestRunning = AtomicBoolean(false)

    private fun runButtonSafe(download: TextView, upload: TextView, latency: TextView, detail: TextView, historyPanel: LinearLayout) {
        if (!speedTestRunning.compareAndSet(false, true)) return
        download.text = "التنزيل: جارٍ القياس…"
        upload.text = "الرفع: جارٍ القياس…"
        latency.text = "زمن استجابة HTTP: جارٍ القياس…"
        detail.text = "الاتصال بخادم القياس"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val testClient = OkHttpClient.Builder()
                        .connectTimeout(12, TimeUnit.SECONDS)
                        .readTimeout(30, TimeUnit.SECONDS)
                        .writeTimeout(30, TimeUnit.SECONDS)
                        .followRedirects(false)
                        .followSslRedirects(false)
                        .build()

                    fun request(url: String, body: RequestBody? = null): Pair<Long, Long> {
                        val builder = Request.Builder().url(url)
                            .header("Cache-Control", "no-cache, no-store")
                            .header("Pragma", "no-cache")
                            .header("User-Agent", "SagemcomControl-SpeedTest/1.0")
                        if (body == null) builder.get() else builder.post(body)
                        val started = System.nanoTime()
                        testClient.newCall(builder.build()).execute().use { response ->
                            if (!response.isSuccessful) error("خادم القياس أعاد HTTP ${response.code}")
                            val stream = response.body?.byteStream() ?: error("استجابة القياس فارغة")
                            val buffer = ByteArray(16 * 1024)
                            var total = 0L
                            while (true) {
                                val n = stream.read(buffer)
                                if (n < 0) break
                                total += n
                            }
                            val elapsed = (System.nanoTime() - started).coerceAtLeast(1L)
                            // For uploads, measure bytes sent (request body), not the tiny response body.
                            val transferred = if (body != null && body.contentLength() >= 0L) body.contentLength() else total
                            return transferred to elapsed
                        }
                    }

                    val pingSamples = mutableListOf<Long>()
                    repeat(5) {
                        val (_, elapsed) = request("https://speed.cloudflare.com/__down?bytes=1000")
                        pingSamples += elapsed / 1_000_000L
                    }
                    val ping = pingSamples.average().toLong()
                    val downloadResult = request("https://speed.cloudflare.com/__down?bytes=5000000")
                    val downloadMbps = downloadResult.first * 8.0 / (downloadResult.second / 1_000_000_000.0) / 1_000_000.0

                    val uploadBytes = ByteArray(1_000_000)
                    val uploadBody = uploadBytes.toRequestBody("application/octet-stream".toMediaType())
                    val uploadResult = request("https://speed.cloudflare.com/__up", uploadBody)
                    val uploadMbps = uploadResult.first * 8.0 / (uploadResult.second / 1_000_000_000.0) / 1_000_000.0
                    Triple(downloadMbps, uploadMbps, ping)
                }
            }
            result.onSuccess { values ->
                download.text = "التنزيل: %.2f Mbps".format(values.first)
                upload.text = "الرفع: %.2f Mbps".format(values.second)
                latency.text = "متوسط استجابة HTTP: ${values.third} ms"
                detail.text = "اكتمل الاختبار عبر Cloudflare. أعده مرتين أو ثلاثاً للمقارنة."
                saveSpeedTest(values.first, values.second, values.third)
                historyPanel.removeAllViews()
                addSpeedTestHistory(historyPanel)
            }.onFailure { error ->
                download.text = "التنزيل: —"
                upload.text = "الرفع: —"
                latency.text = "زمن استجابة HTTP: —"
                detail.text = "تعذر الاختبار: ${error.message ?: "خطأ اتصال"}"
            }
            speedTestRunning.set(false)
        }
    }

    private fun hostsPage() {
        val panel = card()
        panel.addView(sectionTitle("الأجهزة المتصلة"))
        panel.addView(TextView(this).apply {
            text = "اعرض الأجهزة المتصلة حالياً، مع تمييز الأجهزة النشطة ونوع اتصالها عند توفر البيانات."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(10))
        })
        val result = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(action("تحديث قائمة الأجهزة") { loadHosts(result) })
        content.addView(panel)
        content.addView(result)
        loadHosts(result)
    }

    private fun loadHosts(target: LinearLayout) {
        target.removeAllViews()
        target.addView(TextView(this).apply {
            text = "جارٍ قراءة الأجهزة من قوائم الراوتر..."
            textSize = 13f
            setTextColor(ink)
            setPadding(dp(8), dp(12), dp(8), dp(12))
        })
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    fun collectMacEntries(value: Any?, out: MutableList<JSONObject>) {
                        when (value) {
                            is JSONArray -> {
                                for (i in 0 until value.length()) collectMacEntries(value.opt(i), out)
                            }
                            is JSONObject -> {
                                val mac = sequenceOf("macaddress", "mac", "MACAddress", "MacAddress", "PhysAddress", "physicalAddress")
                                    .map { value.optString(it).trim() }
                                    .firstOrNull { Regex("^[0-9A-Fa-f]{2}([:-][0-9A-Fa-f]{2}){5}$").matches(it) }
                                if (mac != null) out.add(JSONObject(value.toString()))
                                val keys = value.keys()
                                while (keys.hasNext()) collectMacEntries(value.opt(keys.next()), out)
                            }
                        }
                    }

                    fun normalizeDevice(device: JSONObject) {
                        val mac = sequenceOf("macaddress", "mac", "MACAddress", "MacAddress", "PhysAddress", "physicalAddress")
                            .map { device.optString(it).trim().uppercase().replace('-', ':') }
                            .firstOrNull { Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$").matches(it) }.orEmpty()
                        if (mac.isNotBlank()) device.put("macaddress", mac)
                        if (device.optString("hostname").isBlank()) {
                            val name = sequenceOf("hostname", "host_name", "name", "deviceName")
                                .map { device.optString(it).trim() }.firstOrNull { it.isNotBlank() }
                            if (name != null) device.put("hostname", name)
                        }
                        if (device.optString("ipaddress").isBlank()) {
                            val ip = sequenceOf("ipaddress", "ip", "ip_address", "IPv4Address")
                                .map { device.optString(it).trim() }.firstOrNull { it.isNotBlank() }
                            if (ip != null) device.put("ipaddress", ip)
                        }
                    }

                    val devicesByMac = linkedMapOf<String, JSONObject>()
                    var hostsStatus = "لم تُقرأ قائمة hosts"
                    runCatching {
                        val (code, body) = get("/api/v1/hosts")
                        if (code !in 200..299) error("HTTP $code")
                        val root = JSONTokener(body).nextValue()
                        val first = if (root is JSONArray) root.optJSONObject(0) else root as? JSONObject
                        val hostList = first?.optJSONObject("hosts")?.optJSONArray("list")
                            ?: error("استجابة hosts لا تحتوي على hosts.list")
                        for (i in 0 until hostList.length()) {
                            hostList.optJSONObject(i)?.let { device ->
                                normalizeDevice(device)
                                val mac = device.optString("macaddress")
                                if (mac.isNotBlank()) devicesByMac[mac] = JSONObject(device.toString())
                            }
                        }
                        hostsStatus = "قائمة hosts: HTTP 200"
                    }.onFailure { hostsStatus = "قائمة hosts غير متاحة: ${it.message.orEmpty()}" }

                    val bandByMac = mutableMapOf<String, String>()
                    val associationNotes = mutableListOf<String>()
                    var associationReadSucceeded = false
                    listOf(
                        "/api/v1/wireless/assoclist24" to "2.4 GHz",
                        "/api/v1/wireless/assoclist5" to "5 GHz"
                    ).forEach { (path, label) ->
                        runCatching {
                            val (code, body) = get(path)
                            if (code !in 200..299) error("HTTP $code")
                            val root = JSONTokener(body).nextValue()
                            val entries = mutableListOf<JSONObject>()
                            collectMacEntries(root, entries)
                            associationReadSucceeded = true
                            entries.forEach { entry ->
                                normalizeDevice(entry)
                                val mac = entry.optString("macaddress")
                                if (mac.isNotBlank()) {
                                    bandByMac[mac] = label
                                    val merged = devicesByMac[mac] ?: JSONObject()
                                    val keys = entry.keys()
                                    while (keys.hasNext()) {
                                        val key = keys.next()
                                        if (!merged.has(key) || merged.optString(key).isBlank()) merged.put(key, entry.opt(key))
                                    }
                                    normalizeDevice(merged)
                                    merged.put("_associatedNow", true)
                                    merged.put("_verifiedWifiBand", label)
                                    devicesByMac[mac] = merged
                                }
                            }
                            associationNotes.add("$label: HTTP 200، عُثر على ${entries.size} سجل")
                        }.onFailure { associationNotes.add("$label: ${it.message.orEmpty()}") }
                    }

                    val devices = devicesByMac.values.toMutableList()
                    devices.forEach { device ->
                        val mac = device.optString("macaddress").trim().uppercase()
                        val band = bandByMac[mac]
                        device.put("_verifiedWifiBand", band ?: "")
                        device.put("_associatedNow", band != null)
                    }
                    devices.sortWith(compareByDescending<JSONObject> {
                        associationReadSucceeded && it.optBoolean("_associatedNow")
                    }.thenBy { it.optString("hostname").lowercase() })
                    DeviceDiscoveryResult(devices, associationReadSucceeded, (listOf(hostsStatus) + associationNotes).joinToString(" • "))
                }
            }
            if (currentPage != "الأجهزة") return@launch
            target.removeAllViews()
            outcome.onSuccess { discovery ->
                val devices = discovery.devices
                val associationReadSucceeded = discovery.associationReadSucceeded
                val sourceNote = discovery.sourceNote
                val liveDevices = devices.filter {
                    associationReadSucceeded && it.optBoolean("_associatedNow")
                }
                val oldDevices = devices.filterNot { liveDevices.contains(it) }
                val summary = card()
                summary.addView(TextView(this@MainActivity).apply {
                    text = "الأجهزة المكتشفة: ${devices.size}    " +
                        if (associationReadSucceeded) "متصلة عبر Wi-Fi الآن: ${liveDevices.size}" else "حالة الاتصال عبر Wi-Fi: غير متاحة"
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(navy)
                })
                summary.addView(TextView(this@MainActivity).apply {
                    text = sourceNote
                    textSize = 11f
                    setTextColor(muted)
                    setPadding(0, dp(5), 0, 0)
                })
                target.addView(summary)

                fun renderDevice(device: JSONObject, currentlyAssociated: Boolean) {
                    val name = device.optString("hostname").ifBlank { "جهاز بدون اسم" }
                    val ip = device.optString("ipaddress").ifBlank { "غير متاح" }
                    val mac = device.optString("macaddress").ifBlank { "غير متاح" }
                    val link = device.optString("link").ifBlank { "غير معروف" }
                    val band = device.optString("_verifiedWifiBand", "")
                    val item = card()
                    item.addView(TextView(this@MainActivity).apply {
                        text = name
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(navy)
                    })
                    item.addView(TextView(this@MainActivity).apply {
                        val connectionLabel = when {
                            currentlyAssociated -> "● متصل الآن"
                            associationReadSucceeded -> "○ غير مرتبط الآن"
                            else -> "○ حالة الاتصال غير مؤكدة"
                        }
                        text = connectionLabel + "    •    $link" +
                            if (band.isNotBlank()) "    •    Wi-Fi $band" else ""
                        textSize = 12f
                        setTextColor(if (currentlyAssociated) Color.rgb(24, 130, 80) else muted)
                        setPadding(0, dp(5), 0, dp(7))
                    })
                    item.addView(TextView(this@MainActivity).apply {
                        text = "IP: $ip\nMAC: $mac"
                        textSize = 12f
                        setTextColor(ink)
                    })
                    val normalizedMac = MacAddress.normalizeUnicast(mac)
                    // A missing Wi-Fi band label must not hide the block action.
                    // Only offer the shortcut for devices confirmed associated now.
                    if (currentlyAssociated && normalizedMac != null) {
                        item.addView(action("حظر هذا الجهاز عبر Wi-Fi") {
                            pendingAclMac = normalizedMac
                            pendingAclDeviceName = name
                            showPage("الأمان")
                        })
                    }
                    target.addView(item)
                }

                if (liveDevices.isNotEmpty()) {
                    target.addView(sectionTitle("الأجهزة المتصلة الآن"))
                    liveDevices.forEach { renderDevice(it, true) }
                } else {
                    target.addView(TextView(this@MainActivity).apply {
                        text = if (devices.isEmpty())
                            "لم يتمكن الراوتر من إرجاع أجهزة من واجهات hosts وWi-Fi. لم يتم تغيير أي إعداد."
                        else if (associationReadSucceeded) "لم تظهر أجهزة مرتبطة الآن؛ عُرضت السجلات غير المؤكدة أدناه."
                        else "تعذر تأكيد الأجهزة المتصلة؛ عُرضت السجلات دون تصنيفها كمتصلة."
                        textSize = 12f
                        setTextColor(muted)
                        setPadding(dp(8), dp(10), dp(8), dp(10))
                    })
                }
                if (oldDevices.isNotEmpty()) {
                    target.addView(sectionTitle("أجهزة محفوظة سابقاً — غير متصلة"))
                    oldDevices.forEach { renderDevice(it, false) }
                }
                if (!associationReadSucceeded) {
                    target.addView(TextView(this@MainActivity).apply {
                        text = "لم تُرجع واجهات ارتباط Wi-Fi بيانات قابلة للتحقق. لذلك لن يصنّف التطبيق أي جهاز على أنه متصل الآن، حتى لو ظهر في قائمة hosts. جرّب التحديث لاحقاً أو استخدم صفحة الأجهزة في واجهة الراوتر."
                        textSize = 11f
                        setTextColor(muted)
                        setPadding(dp(4), dp(4), dp(8), dp(12))
                    })
                }
                target.addView(TextView(this@MainActivity).apply {
                    text = "ملاحظة: ظهور قاعدة ACL لا يثبت وحده انقطاع الإنترنت عن الجهاز؛ يجب التحقق من انقطاع Wi-Fi فعلياً بعد الحظر."
                    textSize = 11f
                    setTextColor(muted)
                    setPadding(dp(4), dp(4), dp(4), dp(12))
                })
            }.onFailure { error ->
                target.addView(TextView(this@MainActivity).apply {
                    text = "تعذر تحميل قوائم الأجهزة: ${error.message.orEmpty()}\nلم يتم تغيير أي إعداد. أعد المحاولة بعد التأكد من تسجيل الدخول."
                    textSize = 13f
                    setTextColor(Color.rgb(170, 55, 55))
                    setPadding(dp(8), dp(12), dp(8), dp(12))
                })
            }
        }
    }

    private fun cellularPage() {
        val intro = card()
        intro.addView(sectionTitle("شبكة الهاتف 4G / 5G"))
        intro.addView(TextView(this).apply {
            text = "تابع اتصال 4G وقوة الإشارة والنطاق ودمج الترددات. حدّث البيانات لعرض آخر قراءة متاحة من الراوتر."
            textSize = 13f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(10))
        })
        val result = TextView(this).apply {
            text = "لم يتم جلب بيانات الشبكة بعد."
            textSize = 14f
            setTextColor(ink)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = shape(pale, 14)
        }
        var lastNetworkDetails = ""
        var showingNetworkDetails = false
        lateinit var detailsButton: Button
        detailsButton = action("عرض التفاصيل") {
            if (lastNetworkDetails.isBlank()) return@action
            showingNetworkDetails = !showingNetworkDetails
            result.text = if (showingNetworkDetails) lastNetworkDetails else friendlyNetworkSummary(lastNetworkDetails)
            detailsButton.text = if (showingNetworkDetails) "إخفاء التفاصيل" else "عرض التفاصيل"
        }
        detailsButton.isEnabled = false
        intro.addView(action("تحديث بيانات 4G / 5G") {
            if (!routerSessionReady) {
                result.text = "سجّل الدخول إلى الراوتر أولاً من قسم الاتصال؛ لم تُرسل أي طلبات قراءة محمية."
                return@action
            }
            result.text = "جارٍ الاتصال بالراوتر وقراءة بيانات الشبكة..."
            scope.launch {
                val responses = withContext(Dispatchers.IO) {
                    val paths = listOf(
                        "/api/v1/device/features",
                        "/api/v1/cellular/network_type",
                        "/api/v1/cellular/interface",
                        "/api/v1/cellular/interface_5g",
                        "/api/v1/cellular/interface/network_mode",
                        "/api/v1/cellular/interface/network_search_mode",
                        "/api/v1/cellular/interface/rssi",
                        "/api/v1/cellular/interface_5g/rssi",
                        "/api/v1/cellular/provider",
                        "/api/v1/cellular/session"
                    )
                    linkedMapOf<String, Pair<Int, String>>().apply {
                        paths.forEach { path ->
                            put(path, runCatching { this@MainActivity.get(path) }.getOrElse { -1 to (it.message ?: "تعذر الاتصال") })
                        }
                    }
                }
                if (currentPage == "4G / 5G") {
                    lastNetworkDetails = summarizeNetwork(responses)
                    showingNetworkDetails = false
                    result.text = friendlyNetworkSummary(lastNetworkDetails)
                    detailsButton.isEnabled = true
                    detailsButton.text = if (showingNetworkDetails) "إخفاء التفاصيل" else "عرض التفاصيل"
                }
            }
        })
        intro.addView(result)
        intro.addView(detailsButton)

        intro.addView(TextView(this).apply {
            text = "واجهة XMO القديمة غير متاحة على هذا البرنامج الثابت: سبق أن أعاد المسار /cgi/json-req استجابة HTTP 404. لذلك لا يرسل التطبيق طلبات XMO ولا يحاول تنفيذ أوامر كتابة قديمة؛ يستخدم فقط واجهات REST المحلية الموثقة."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(8), 0, dp(4))
        })
        content.addView(intro)

        val modemCard = card()
        modemCard.addView(sectionTitle("وحدة المودم الداخلية"))
        modemCard.addView(statusLine("طراز المودم", "Quectel RG501Q — حسب تأكيد المستخدم", true))
        modemCard.addView(TextView(this).apply {
            text = "هذا تعريف زوّدتنا به أنت، وليس قراءة تلقائية من الراوتر. فحص ملفات واجهة Sagemcom المتاحة لم يُظهر قناة AT موثقة أو واجهة لتمرير أوامر المودم؛ لذلك تبقى أوامر قفل B3/B41 ونطاقات NR والتحكم اليدوي في CA غير مفعّلة. تستمر قراءة بيانات LTE/5G عبر REST عندما يتيحها الراوتر."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(7), 0, dp(4))
        })
        content.addView(modemCard)

        val modeCard = card()
        modeCard.addView(sectionTitle("وضع الاتصال بالشبكة"))
        modeCard.addView(TextView(this).apply {
            text = "هذه الخيارات تغيّر وضع الاتصال العام فقط، ولا تقفل نطاق LTE بعينه ولا تضمن تشغيل 5G أو CA."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(8))
        })
        val networkModeOptions = arrayOf("Auto", "Disable 5G/4G", "4G only")
        val searchModeOptions = arrayOf("Auto", "Manual")
        var loadedNetworkMode: String? = null
        modeCard.addView(fieldLabel("وضع الشبكة"))
        val networkModeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, networkModeOptions)
        }
        modeCard.addView(networkModeSpinner)
        modeCard.addView(fieldLabel("طريقة البحث عن الشبكة"))
        val searchModeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, searchModeOptions)
        }
        searchModeSpinner.isEnabled = false
        modeCard.addView(searchModeSpinner)
        modeCard.addView(TextView(this).apply {
            text = "اختيار البحث اليدوي معطّل في إعدادات Firmware لهذا الجهاز؛ التطبيق يقرأ القيمة فقط ولا يرسل تغييراً لها."
            textSize = 11f
            setTextColor(muted)
            setPadding(0, dp(4), 0, dp(4))
        })
        val modeStatus = TextView(this).apply {
            text = "اضغط قراءة الإعدادات بعد تسجيل الدخول."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        }
        modeCard.addView(action("قراءة أوضاع الشبكة الحالية") {
            if (!routerSessionReady) {
                loadedNetworkMode = null
                modeStatus.text = "سجّل الدخول إلى الراوتر أولاً."
            } else {
                // Never treat a missing or unfamiliar router value as Auto.
                // A fresh, validated read is required before the save action can run.
                loadedNetworkMode = null
                modeStatus.text = "جارٍ قراءة الإعدادات..."
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val (modeCode, modeBody) = get("/api/v1/cellular/interface/network_mode")
                            val (searchCode, searchBody) = get("/api/v1/cellular/interface/network_search_mode")
                            if (modeCode !in 200..299 || searchCode !in 200..299) {
                                error("فشل القراءة: network_mode HTTP $modeCode؛ network_search_mode HTTP $searchCode")
                            }
                            val modeRoot = JSONTokener(modeBody).nextValue()
                            val searchRoot = JSONTokener(searchBody).nextValue()
                            val modeRaw = when (modeRoot) {
                                is JSONObject -> modeRoot.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_mode")
                                is JSONArray -> modeRoot.optJSONObject(0)?.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_mode")
                                else -> null
                            }?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
                                ?: error("استجابة الراوتر لا تحتوي على network_mode صريح.")
                            val searchRaw = when (searchRoot) {
                                is JSONObject -> searchRoot.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_search_mode")
                                is JSONArray -> searchRoot.optJSONObject(0)?.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_search_mode")
                                else -> null
                            }?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
                                ?: error("استجابة الراوتر لا تحتوي على network_search_mode صريح.")
                            val mode = modeRaw.takeIf { it in networkModeOptions }
                                ?: error("قيمة network_mode غير معروفة لهذا التطبيق: $modeRaw")
                            val search = searchRaw.takeIf { it in searchModeOptions }
                                ?: error("قيمة network_search_mode غير معروفة لهذا التطبيق: $searchRaw")
                            mode to search
                        }
                    }
                    if (currentPage == "4G / 5G") {
                        result.onSuccess { (mode, search) ->
                            loadedNetworkMode = mode
                            networkModeSpinner.setSelection(networkModeOptions.indexOf(mode))
                            searchModeSpinner.setSelection(searchModeOptions.indexOf(search))
                            modeStatus.text = "القيم المقروءة والمؤكدة: network_mode=$mode | network_search_mode=$search (قراءة)"
                        }.onFailure {
                            loadedNetworkMode = null
                            modeStatus.text = "تعذر تأكيد الإعدادات؛ الحفظ متوقف: ${it.message}"
                        }
                    }
                }
            }
        })
        modeCard.addView(action("حفظ وضع الشبكة") {
            if (!routerSessionReady) {
                modeStatus.text = "سجّل الدخول إلى الراوتر أولاً."
            } else {
                val previousMode = loadedNetworkMode
                val selectedMode = networkModeOptions[networkModeSpinner.selectedItemPosition]
                if (previousMode == null) {
                    modeStatus.text = "اقرأ إعدادات الشبكة أولاً قبل الحفظ."
                } else if (previousMode == selectedMode) {
                    modeStatus.text = "لم يتغير وضع الشبكة؛ لم يُرسل أي أمر."
                } else {
                    android.app.AlertDialog.Builder(this)
                        .setTitle("تأكيد تغيير وضع الشبكة")
                        .setMessage("سيتم تغيير network_mode من $previousMode إلى $selectedMode. قد ينقطع اتصال الهاتف مؤقتاً. لن يتم تغيير network_search_mode.")
                        .setNegativeButton("إلغاء", null)
                        .setPositiveButton("تطبيق") { _, _ ->
                            modeStatus.text = "جارٍ تطبيق وضع الشبكة..."
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val (code, body) = putForm(
                                            "/api/v1/cellular/interface/network_mode",
                                            mapOf("mode" to selectedMode)
                                        )
                                        if (code !in 200..299) error("رفض الراوتر التغيير: HTTP $code - ${formatDiagnosticResponse(body).take(250)}")
                                        val (verifyCode, verifyBody) = get("/api/v1/cellular/interface/network_mode")
                                        if (verifyCode !in 200..299) error("أُرسل الأمر لكن تعذرت قراءة التحقق: HTTP $verifyCode")
                                        val root = JSONTokener(verifyBody).nextValue()
                                        val actual = when (root) {
                                            is JSONObject -> root.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_mode")
                                            is JSONArray -> root.optJSONObject(0)?.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_mode")
                                            else -> null
                                        }
                                        if (actual != selectedMode) error("الراوتر لم يؤكد القيمة المطلوبة؛ القيمة المقروءة: ${actual ?: "غير معروفة"}")
                                        selectedMode
                                    }
                                }
                                if (currentPage == "4G / 5G") {
                                    result.onSuccess {
                                        loadedNetworkMode = it
                                        modeStatus.text = "تم التحقق من وضع الشبكة: $it"
                                    }.onFailure {
                                        modeStatus.text = "لم يكتمل التحقق: ${it.message}"
                                    }
                                }
                            }
                        }.show()
                }
            }
        })
        modeCard.addView(modeStatus)
        content.addView(modeCard)

        val bands = card()
        bands.addView(sectionTitle("دليل جميع نطاقات الشبكة الخلوية"))
        bands.addView(TextView(this).apply {
            text = "القائمة التالية تجمع نطاقات 3G و4G LTE و5G NR المنشورة لبعض إصدارات F@st 5866T. اختلاف نسخة العتاد والمودم وFirmware ومشغّل الشبكة قد يعني أن بعض النطاقات غير متاحة في جهازك."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(7), 0, dp(10))
        })
        fun bandGroup(title: String, values: String) {
            val group = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = shape(pale, 13)
            }
            group.addView(TextView(this).apply {
                text = title
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(navy)
            })
            group.addView(TextView(this).apply {
                text = values
                textSize = 13f
                setTextColor(ink)
                setLineSpacing(dp(3).toFloat(), 1f)
                setPadding(0, dp(5), 0, 0)
            })
            bands.addView(group)
            bands.addView(Space(this).apply {
                layoutParams = LinearLayout.LayoutParams(1, dp(7))
            })
        }
        bandGroup("3G • UMTS", "B1 — 2100 MHz\nB5 — 850 MHz\nB8 — 900 MHz")
        bandGroup("4G • LTE FDD", "B1 — 2100 MHz\nB3 — 1800 MHz\nB5 — 850 MHz\nB7 — 2600 MHz\nB8 — 900 MHz\nB20 — 800 MHz\nB28 — 700 MHz\nB32 — 1500 MHz (SDL، استقبال فقط)")
        bandGroup("4G • LTE TDD", "B38 — 2600 MHz\nB40 — 2300 MHz\nB41 — 2500 MHz\nB42 — 3500 MHz\nB43 — 3700 MHz")
        bandGroup("5G • NR NSA", "n1 — 2100 MHz\nn3 — 1800 MHz\nn5 — 850 MHz\nn7 — 2600 MHz\nn8 — 900 MHz\nn20 — 800 MHz\nn28 — 700 MHz\nn38 — 2600 MHz\nn40 — 2300 MHz\nn41 — 2500 MHz\nn77 — 3300–4200 MHz\nn78 — 3300–3800 MHz (بحسب إصدار المودم والملف التشغيلي)")
        bandGroup("5G • NR SA", "n1 / n3 / n5 / n7 / n8 / n20 / n28 / n38 / n40 / n41 / n77 / n78 (3500 MHz)")
        bands.addView(TextView(this).apply {
            text = "مهم: هذه قائمة مرجعية وليست نتيجة فحص مباشرة لجهازك، ولا تعني أن شبكة آسياسيل تبث كل هذه النطاقات في منطقتك. في هذا الراوتر فقط، فسّرنا BandInfo=1750 على أنه B3 وBandInfo=40540 على أنه B41 وفق القيم التي زودتنا بها؛ لا تُعمّم هذه التحويلات على أجهزة أو إصدارات Firmware أخرى."
            textSize = 12f
            setTextColor(Color.rgb(170, 90, 30))
            setPadding(0, dp(4), 0, dp(8))
        })
        bands.addView(TextView(this).apply {
            text = "حالة التحكم: عرض النطاقات فقط. لم نعثر في Firmware SGJy100058 على واجهة REST موثقة لتحديد نطاق LTE/NR أو قفله؛ لذلك لا توجد مربعات اختيار أو زر تطبيق وهمي. اختيار Auto أو 4G only يغيّر نوع الشبكة ولا يقفل B3 أو B7 مثلاً."
            textSize = 12f
            setTextColor(Color.rgb(170, 90, 30))
            setPadding(0, dp(4), 0, dp(6))
        })
        content.addView(bands)

        // Multi-select is a local planning control only. No router write is issued
        // until a supported Sagemcom-to-modem command transport is verified.
        val bandLockCard = card()
        bandLockCard.addView(sectionTitle("اختيار نطاقات LTE المطلوبة"))
        bandLockCard.addView(TextView(this).apply {
            text = "يمكنك تحديد نطاق واحد أو أكثر لتجهيز اختيارك. هذه العلامات لا تُرسل إلى الراوتر ولا تغيّر الاتصال حالياً."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(8))
        })
        val selectedBandLabels = mutableListOf<String>()
        val bandSelectionStatus = TextView(this).apply {
            text = "لم يتم اختيار نطاق."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(7), 0, dp(5))
        }
        val bandOptions = listOf(
            "B1 — LTE 2100 MHz (BandInfo الخام 300)" to "B1",
            "B3 — LTE 1800 MHz (BandInfo الخام 1750)" to "B3",
            "B41 — LTE 2500 MHz TDD (BandInfo الخام 40540)" to "B41"
        )
        bandOptions.forEach { (label, band) ->
            bandLockCard.addView(CheckBox(this).apply {
                text = label
                textSize = 13f
                setTextColor(ink)
                setPadding(0, dp(5), 0, dp(5))
                setOnCheckedChangeListener { _, checked ->
                    if (checked && band !in selectedBandLabels) selectedBandLabels.add(band)
                    if (!checked) selectedBandLabels.remove(band)
                    bandSelectionStatus.text = if (selectedBandLabels.isEmpty()) {
                        "لم يتم اختيار نطاق."
                    } else {
                        "اختيارك المحلي: " + selectedBandLabels.joinToString(" + ")
                    }
                }
            })
        }
        bandLockCard.addView(bandSelectionStatus)
        bandLockCard.addView(action("تطبيق قفل الترددات") {
            bandSelectionStatus.text = "التطبيق متوقف: عُثر على BandRequested كمسار XPATH قديم، لكن ميزات Backup3gLTE وnetworkSettings معطلة في لقطة Firmware، ولم يثبت أنه يعمل على هذا الراوتر."
        }.apply {
            isEnabled = false
            alpha = 0.55f
        })
        bandLockCard.addView(TextView(this).apply {
            text = "ترميز BandInfo لهذه الوحدة وفق تأكيدك: 300=B1 و1750=B3 و40540=B41. هذه قيم قراءة فقط وليست معاملات أوامر Quectel. عُثر في scripts.js على XPATH قديم باسم Device/Cellular/Interfaces/Interface[@uid=1]/BandRequested بخيارات أحادية 800/1800/2600/700/2100MHz ضمن مسار Backup3gLTE، لكن config.js يعطل backup3gLTE وenableBackup3gLTE وnetworkSettings. لا يوجد إثبات أنه متاح في Firmware الحالي، كما أن 2600MHz لا يعني B41."
            textSize = 11f
            setTextColor(muted)
            setPadding(0, dp(4), 0, dp(2))
        })
        content.addView(bandLockCard)

        content.addView(infoCard(
            "نتيجة تدقيق واجهة قفل النطاق",
            "عُثر على BandRequested كمسار XPATH قديم في scripts.js ضمن وحدة Backup3gLTE، لكن ميزات backup3gLTE وenableBackup3gLTE وnetworkSettings معطلة في config.js. هذا ليس endpoint REST مثبتاً للراوتر الحالي ولا يدعم اختيار B1/B3/B41 المتعدد؛ network_mode وnetwork_search_mode إعدادان مختلفان. يبقى زر التطبيق معطلاً حتى يثبت مسار كتابة حيّ وقراءة رجوع."
        ))


        val ca = card()
        ca.addView(sectionTitle("مركز تجميع الترددات LTE-A (CA)"))
        ca.addView(TextView(this).apply {
            text = "يعرض هذا المركز حالة التجميع الفعلية: التردد الأساسي PCC والخلايا الثانوية SCC1 وSCC2 وعروض النطاق، متى كشفها الراوتر. لا يُعد ظهور 4G أو 5G وحده دليلاً على عمل CA."
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        })
        val caStatusView = statusLine("حالة CA", "غير محددة — بانتظار قراءة الراوتر", false)
        ca.addView(caStatusView)
        ca.addView(action("قراءة وضع الشبكة والبحث (قراءة فقط)") {
            probeRouterApis(
                "نتائج network_mode و network_search_mode",
                listOf(
                    "/api/v1/cellular/interface/network_mode",
                    "/api/v1/cellular/interface/network_search_mode"
                )
            )
        })
        ca.addView(TextView(this).apply {
            text = "هذا الفحص يعرض الاستجابتين ورمز HTTP فقط، ولا يغيّر وضع الشبكة أو إعدادات الراوتر."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(4), 0, dp(8))
        })
        ca.addView(action("فحص تجميع الترددات والخلايا الثانوية") {
            probeRouterApis(
                "نتائج فحص CA وPCC وSCC",
                listOf(
                    "/api/v1/device/features",
                    "/api/v1/cellular/network_type",
                    "/api/v1/cellular/interface",
                    "/api/v1/cellular/interface/rssi",
                    "/api/v1/cellular/interface_5g",
                    "/api/v1/cellular/interface_5g/rssi",
                    "/api/v1/cellular/interface/network_mode",
                    "/api/v1/cellular/interface/network_search_mode",
                    "/api/v1/cellular/provider",
                    "/api/v1/cellular/session"
                )
            ) { responses ->
                val summary = summarizeNetwork(responses)
                val caLine = summary.lineSequence()
                    .firstOrNull { it.startsWith("حالة دمج الترددات:") }
                caStatusView.text = caLine ?: "حالة CA غير متاحة في الاستجابات الحالية"
                caStatusView.setTextColor(
                    if (caLine?.substringAfter(": ")?.startsWith("نشط (أكد الراوتر)") == true) Color.rgb(24, 130, 80)
                    else Color.rgb(170, 90, 30)
                )
            }
        })
        ca.addView(TextView(this).apply {
            text = "تنبيه: أضفت مراقبة CA وقراءة الخلايا الثانوية. أما فرض دمج نطاقات محددة أو تشغيل CA يدوياً فلم أفعّله؛ لم يظهر في ملفات هذا البرنامج الثابت أمر REST موثق للكتابة في CaActive أو CAInfo. إرسال أمر تخميني قد يقطع اتصال الراوتر أو يغيّر إعداداته بلا نتيجة."
            textSize = 12f
            setTextColor(Color.rgb(170, 90, 30))
            setPadding(0, dp(8), 0, 0)
        })
        content.addView(ca)

        val simDiagnostics = card()
        simDiagnostics.addView(sectionTitle("تشخيص الشريحة ومشغّل الشبكة"))
        simDiagnostics.addView(TextView(this).apply {
            text = "قراءة معلومات المشغّل وحالة الشريحة من واجهات Sagemcom المتاحة. لا تتم قراءة IMEI أو IMSI ولا يتم تغيير أي إعداد."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(8))
        })
        simDiagnostics.addView(action("فحص المشغّل وحالة الشريحة") {
            probeRouterApis("نتائج تشخيص الشريحة والمشغّل", listOf(
                "/api/v1/cellular/provider",
                "/api/v1/cellular/interface/usim/status",
                "/api/v1/cellular/interface/usim/brand",
                "/api/v1/cellular/session"
            ))
        })
        content.addView(simDiagnostics)
    }

    private fun wifiPage() {
        content.addView(TextView(this).apply {
            text = "إدارة الشبكة اللاسلكية"
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(navy)
            setPadding(dp(2), dp(4), dp(2), dp(10))
        })
        content.addView(infoCard("مركز Wi-Fi", "قراءة مباشرة من واجهتي 2.4 و5 GHz. تعرض الصفحة حالة كل نطاق والقناة وعرضها والمعيار والتشفير. لا يتم إرسال أي تغيير غير موثق إلى الراوتر."))

        fun renderBand(title: String, band: String, path: String) {
            val panel = card()
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            top.addView(sectionTitle(title), LinearLayout.LayoutParams(0, -2, 1f))
            val state = TextView(this).apply { text = "لم تتم القراءة"; textSize = 11f; setTextColor(muted); setPadding(dp(8), dp(5), dp(8), dp(5)); background = shape(pale, 18) }
            top.addView(state)
            panel.addView(top)
            val name = TextView(this).apply { text = "اسم الشبكة: —"; textSize = 16f; setTypeface(null, Typeface.BOLD); setTextColor(ink); setPadding(0, dp(12), 0, dp(5)) }
            panel.addView(name)
            val details = TextView(this).apply { text = "اضغط تحديث لقراءة الإعدادات."; textSize = 13f; setTextColor(muted); setLineSpacing(dp(3).toFloat(), 1f); setPadding(0, dp(5), 0, dp(10)) }
            panel.addView(details)
            panel.addView(action("تحديث " + band) {
                if (!routerSessionReady) { details.text = "سجّل الدخول أولاً من قسم الاتصال."; return@action }
                state.text = "جارٍ القراءة"
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching {
                        val pair = get(path)
                        if (pair.first !in 200..299) error("HTTP " + pair.first + ": " + formatDiagnosticResponse(pair.second).take(300))
                        val root = JSONTokener(pair.second).nextValue()
                        val wireless = if (root is JSONArray) root.optJSONObject(0)?.optJSONObject("wireless") else (root as? JSONObject)?.optJSONObject("wireless")
                        if (wireless == null) error("استجابة الراوتر لا تحتوي على wireless")
                        val radio = wireless.optJSONObject("radio") ?: JSONObject()
                        val ssid = wireless.optJSONObject("ssid")?.optJSONObject(band) ?: JSONObject()
                        val sec = ssid.optJSONObject("security") ?: JSONObject()
                        val active = ssid.optBoolean("enable", false) && radio.optBoolean("enable", false) && ssid.optString("ssid_status") == "UP"
                        val channel = radio.optString("channel", "—")
                        val auto = radio.optBoolean("auto_channel_enable", false)
                        val width = radio.optString("curr_oper_chan_bw", "—")
                        val standard = radio.optString("standard", "—")
                        val protocol = sec.optString("protocol", "—")
                        val channels = radio.optString("possible_channels", "غير معروضة")
                        val networkName = ssid.optString("ssid").ifBlank { "اسم الشبكة غير متاح في هذه الاستجابة" }
                        val hidden = ssid.optBoolean("hidden", false)
                        val passwordPresent = sec.optString("passphrase").isNotBlank()
                        val report = "الحالة: " + (if (active) "مفعّلة" else "متوقفة / غير مؤكدة") + "\n" +
                            "القناة: " + channel + (if (auto) " (تلقائي)" else " (يدوي)") + "\n" +
                            "عرض القناة: " + width + "\n" + "المعيار: " + standard + "\n" +
                            "التشفير: " + protocol + "\n" + "إخفاء اسم الشبكة: " + (if (hidden) "نعم" else "لا") + "\n" +
                            "كلمة المرور: " + (if (passwordPresent) "موجودة ومخفية" else "غير متاحة") + "\n" + "القنوات المدعومة: " + channels
                        Triple(networkName, report, active)
                    } }
                    if (currentPage == "Wi-Fi") {
                        result.onSuccess { value -> name.text = "اسم الشبكة: " + value.first; details.text = value.second; state.text = if (value.third) "مفعّلة" else "تحقق مطلوب"; state.setTextColor(if (value.third) Color.rgb(24,130,80) else Color.rgb(170,90,30)) }
                            .onFailure { err -> state.text = "فشل"; details.text = "تعذرت القراءة: " + (err.message ?: "خطأ غير معروف") }
                    }
                }
            })
            content.addView(panel)
        }

        renderBand("شبكة 2.4 GHz", "24", "/api/v1/wireless/24")
        renderBand("شبكة 5 GHz", "5", "/api/v1/wireless/5")

        val statsPanel = card()
        statsPanel.addView(sectionTitle("إحصاءات Wi-Fi"))
        statsPanel.addView(TextView(this).apply {
            text = "قراءة عدادات الواجهتين من الراوتر. تُخفى عناوين MAC وبيانات التعريف الحساسة من النتائج."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(4), 0, dp(8))
        })
        val statsResult = TextView(this).apply {
            text = "لم تتم قراءة الإحصاءات بعد."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        }
        statsPanel.addView(action("قراءة إحصاءات 2.4 و5 GHz") {
            if (!routerSessionReady) { statsResult.text = "سجّل الدخول أولاً."; return@action }
            statsResult.text = "جارٍ قراءة الإحصاءات..."
            scope.launch {
                val report = withContext(Dispatchers.IO) {
                    listOf(
                        "2.4 GHz" to "/api/v1/wireless/24/stats",
                        "5 GHz" to "/api/v1/wireless/5/stats"
                    ).joinToString("\n\n") { (label, endpoint) ->
                        runCatching {
                            val (code, body) = get(endpoint)
                            if (code !in 200..299) error("HTTP $code")
                            "$label\n${formatDiagnosticResponse(body)}"
                        }.getOrElse { "$label\nتعذرت القراءة: ${it.message ?: "خطأ غير معروف"}" }
                    }
                }
                if (currentPage == "Wi-Fi") statsResult.text = report
            }
        })
        statsPanel.addView(statsResult)
        content.addView(statsPanel)

        // This is Wi-Fi client band steering (2.4/5 GHz), not LTE carrier aggregation.
        val steeringPanel = card()
        steeringPanel.addView(sectionTitle("توجيه أجهزة Wi-Fi بين 2.4 و5 GHz"))
        steeringPanel.addView(TextView(this).apply {
            text = "هذه الخاصية تساعد الراوتر على توجيه أجهزة Wi-Fi بين شبكتي 2.4 و5 GHz. لا تفعّل دمج ترددات LTE/5G ولا تغيّر نطاقات شبكة الهاتف."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(4), 0, dp(8))
        })
        var steeringEnabled: Boolean? = null
        val steeringStatus = TextView(this).apply {
            text = "لم تتم قراءة حالة توجيه Wi-Fi بعد."
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        }
        fun parseSteering(body: String): Boolean {
            val root = JSONTokener(body).nextValue()
            val item = if (root is JSONArray) root.optJSONObject(0) else root as? JSONObject
            val raw = item?.opt("BandSteeringEnable")?.toString()
                ?: error("الراوتر لم يُرجع BandSteeringEnable")
            return when (raw.trim().lowercase()) {
                "1", "true" -> true
                "0", "false" -> false
                else -> error("قيمة BandSteeringEnable غير معروفة: $raw")
            }
        }
        steeringPanel.addView(action("قراءة حالة توجيه Wi-Fi") {
            if (!routerSessionReady) { steeringStatus.text = "سجّل الدخول أولاً."; return@action }
            steeringStatus.text = "جارٍ قراءة الحالة..."
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching {
                    val (code, body) = get("/api/v1/wireless/bandsteering")
                    if (code !in 200..299) error("HTTP $code: ${formatDiagnosticResponse(body).take(250)}")
                    parseSteering(body)
                } }
                if (currentPage != "Wi-Fi") return@launch
                result.onSuccess { enabled ->
                    steeringEnabled = enabled
                    steeringStatus.text = "توجيه نطاقات Wi-Fi: " + if (enabled) "مفعّل" else "معطّل"
                }.onFailure { steeringStatus.text = "تعذرت القراءة: ${it.message}" }
            }
        })
        steeringPanel.addView(action("تغيير حالة توجيه Wi-Fi") {
            if (!routerSessionReady) { steeringStatus.text = "سجّل الدخول أولاً."; return@action }
            val old = steeringEnabled
            if (old == null) { steeringStatus.text = "اقرأ الحالة الحالية أولاً."; return@action }
            val desired = !old
            android.app.AlertDialog.Builder(this)
                .setTitle("تأكيد تغيير توجيه Wi-Fi")
                .setMessage(if (desired) "سيتم تفعيل توجيه أجهزة Wi-Fi بين 2.4 و5 GHz." else "سيتم تعطيل توجيه أجهزة Wi-Fi بين 2.4 و5 GHz.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("تأكيد") { _, _ ->
                    steeringStatus.text = "جارٍ إرسال التغيير والتحقق..."
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching {
                            val (code, body) = putForm(
                                "/api/v1/wireless/bandsteering",
                                mapOf("enable" to desired.toString())
                            )
                            if (code !in 200..299) error("رفض الراوتر التغيير: HTTP $code: ${formatDiagnosticResponse(body).take(250)}")
                            val (verifyCode, verifyBody) = get("/api/v1/wireless/bandsteering")
                            if (verifyCode !in 200..299) error("تعذرت قراءة التحقق: HTTP $verifyCode")
                            val actual = parseSteering(verifyBody)
                            if (actual != desired) error("الراوتر لم يؤكد الحالة المطلوبة؛ الحالة المقروءة: ${if (actual) "مفعّل" else "معطّل"}")
                            actual
                        } }
                        if (currentPage != "Wi-Fi") return@launch
                        result.onSuccess { actual ->
                            steeringEnabled = actual
                            steeringStatus.text = "تم التحقق: توجيه Wi-Fi " + if (actual) "مفعّل" else "معطّل"
                        }.onFailure { steeringStatus.text = "لم يكتمل التغيير: ${it.message}" }
                    }
                }.show()
        })
        steeringPanel.addView(steeringStatus)
        content.addView(steeringPanel)
        content.addView(infoCard("لماذا لا يوجد زر حفظ؟", "ملفات الواجهة تشير إلى حفظ بعض إعدادات Wi-Fi عبر XPath القديم، وليس عبر REST الذي تستخدمه هذه النسخة. لن نفعّل تغيير SSID أو كلمة المرور أو القناة حتى نثبت واجهة الكتابة الفعلية لتجنب فقدان الاتصال."))
        content.addView(infoCard("شبكة الضيوف وWPS", "المسارات موجودة في ملفات الواجهة، لكن لم يتم التحقق من استجابة هذه الوظائف على الراوتر؛ ستضاف بعد اختبارها."))
    }
    private fun internetPage() {
        content.addView(sectionTitle("إعدادات الإنترنت"))
        // APN profile operations use the router's documented Cellular5G REST service.
        // Adding a profile does not silently activate it.
        val apn = card()
        apn.addView(sectionTitle("ملفات APN"))
        apn.addView(TextView(this).apply {
            text = "قراءة ملفات نقطة الوصول وإضافة ملف جديد. الإضافة لا تغيّر الملف النشط تلقائياً."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(8))
        })
        apn.addView(fieldLabel("اسم APN"))
        val apnName = input("مثال: internet", "")
        apn.addView(apnName)
        apn.addView(fieldLabel("اسم المستخدم (اختياري)"))
        val apnUser = input("اسم المستخدم", "")
        apn.addView(apnUser)
        apn.addView(fieldLabel("كلمة المرور (اختياري)"))
        val apnPass = input("كلمة المرور", "", true)
        apn.addView(apnPass)
        apn.addView(fieldLabel("Proxy (اختياري)"))
        val apnProxy = input("عنوان Proxy", "")
        apn.addView(apnProxy)
        apn.addView(fieldLabel("منفذ Proxy (اختياري)"))
        val apnProxyPort = input("Port", "").apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER }
        apn.addView(apnProxyPort)
        val apnEnable = Switch(this).apply {
            text = "تفعيل ملف APN بعد الإضافة"
            isChecked = false
            textSize = 13f
            setTextColor(ink)
        }
        apn.addView(apnEnable)
        val apnResult = TextView(this).apply {
            text = "لم تتم قراءة ملفات APN بعد."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(8), 0, dp(6))
        }
        apn.addView(action("قراءة ملفات APN") {
            if (!routerSessionReady) { apnResult.text = "سجّل الدخول أولاً."; return@action }
            apnResult.text = "جارٍ قراءة ملفات APN..."
            scope.launch {
                val report = withContext(Dispatchers.IO) { runCatching {
                    val (code, body) = get("/api/v1/cellular/access_point")
                    if (code !in 200..299) error("HTTP $code: ${formatDiagnosticResponse(body).take(400)}")
                    val root = JSONTokener(body).nextValue()
                    val first = if (root is JSONArray) root.optJSONObject(0) else root as? JSONObject
                    val cellular = first?.optJSONObject("cellular") ?: first
                        ?: error("استجابة APN غير معروفة")
                    val profiles = cellular.optJSONArray("access_points")
                        ?: error("لم تُرجع الواجهة قائمة access_points")
                    if (profiles.length() == 0) "لا توجد ملفات APN في القائمة."
                    else buildString {
                        append("ملفات APN المقروءة: ${profiles.length()}\n")
                        for (i in 0 until profiles.length()) {
                            val profile = profiles.optJSONObject(i) ?: continue
                            val label = profile.optString("apn").ifBlank { "APN بدون اسم" }
                            val enabledRaw = profile.opt("enable")?.toString()?.lowercase().orEmpty()
                            val enabled = enabledRaw in setOf("1", "true", "enabled", "active")
                            val id = profile.optString("id").takeIf { it.isNotBlank() }
                            append("• ").append(label)
                            append(if (enabled) " — مفعّل" else " — غير مفعّل/غير محدد")
                            if (id != null) append(" — ID: ").append(id)
                            append('\n')
                        }
                        append("تم إخفاء اسم المستخدم وكلمة المرور وأي بيانات اعتماد من العرض.")
                    }
                } }
                if (currentPage == "الإنترنت") apnResult.text =
                    report.getOrElse { "تعذرت قراءة APN: ${it.message}" }
            }
        })
        apn.addView(action("إضافة ملف APN") {
            if (!routerSessionReady) { apnResult.text = "سجّل الدخول أولاً."; return@action }
            val nameValue = apnName.text.toString().trim()
            val userValue = apnUser.text.toString()
            val passValue = apnPass.text.toString()
            val proxyValue = apnProxy.text.toString().trim()
            val portValue = apnProxyPort.text.toString().trim().toIntOrNull() ?: 0
            val desiredApnEnabled = apnEnable.isChecked
            if (nameValue.isBlank()) { apnResult.text = "أدخل اسم APN."; return@action }
            if (apnProxyPort.text.isNotBlank() && portValue !in 1..65535) {
                apnResult.text = "منفذ Proxy يجب أن يكون بين 1 و65535."; return@action
            }
            android.app.AlertDialog.Builder(this)
                .setTitle("تأكيد إضافة APN")
                .setMessage("سيتم إضافة ملف APN باسم $nameValue بحالة ${if (desiredApnEnabled) "مفعّل" else "غير مفعّل"}.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("إضافة") { _, _ ->
                    apnResult.text = "جارٍ إضافة ملف APN..."
                    scope.launch {
                        val message = withContext(Dispatchers.IO) { runCatching {
                            val (code, body) = postForm(
                                "/api/v1/cellular/access_point",
                                mapOf(
                                    "enable" to desiredApnEnabled.toString(),
                                    "apn" to nameValue,
                                    "username" to userValue,
                                    "password" to passValue,
                                    "proxy" to proxyValue,
                                    "proxyPort" to portValue.toString()
                                )
                            )
                            if (code !in 200..299) error("HTTP $code: ${formatDiagnosticResponse(body).take(400)}")
                            val (verifyCode, verifyBody) = get("/api/v1/cellular/access_point")
                            if (verifyCode !in 200..299) error("قبل الراوتر الطلب لكن تعذرت قراءة التحقق: HTTP $verifyCode")
                            val verifyRoot = JSONTokener(verifyBody).nextValue()
                            val verifyFirst = if (verifyRoot is JSONArray) verifyRoot.optJSONObject(0) else verifyRoot as? JSONObject
                            val accessPoints = verifyFirst?.optJSONObject("cellular")?.optJSONArray("access_points")
                                ?: error("تعذرت قراءة قائمة access_points بعد الإضافة")
                            val savedProfile = (0 until accessPoints.length()).mapNotNull { index ->
                                accessPoints.optJSONObject(index)
                            }.firstOrNull { it.optString("apn", "").equals(nameValue, true) }
                                ?: error("قبل الراوتر طلب الإضافة لكنه لم يُظهر ملف APN المطلوب عند إعادة القراءة.")
                            val enabledRaw = savedProfile.opt("enable")?.toString()?.lowercase().orEmpty()
                            val enabledNow = enabledRaw in setOf("1", "true", "enabled", "active")
                            if (enabledNow != desiredApnEnabled) {
                                error("ظهر ملف APN لكن حالة التفعيل المقروءة لا تطابق الاختيار. الحالة الخام: $enabledRaw")
                            }
                            "تمت إضافة ملف APN والتحقق من ظهوره وحالة تفعيله: ${if (enabledNow) "مفعّل" else "غير مفعّل"}."
                        }.getOrElse { "فشلت إضافة APN: ${it.message}" } }
                        if (currentPage == "الإنترنت") apnResult.text = message
                    }
                }.show()
        })
        apn.addView(apnResult)
        content.addView(apn)

        val dns = card()
        dns.addView(sectionTitle("خوادم DNS — IPv4"))
        dns.addView(TextView(this).apply { text = "اقرأ إعداد DNS أولاً. لن يسمح التطبيق بمحاولة الحفظ قبل نجاح قراءة البنية الحالية من الراوتر، وسيعيد قراءتها للتحقق بعد الحفظ."; textSize = 12f; setTextColor(muted); setPadding(0, dp(6), 0, dp(8)) })
        val dnsEnabled = Switch(this).apply { text = "استخدام DNS يدوي"; setTextColor(ink); textSize = 14f }
        dns.addView(dnsEnabled)
        dns.addView(fieldLabel("DNS الأساسي IPv4"))
        val primaryDns = input("مثال: 1.1.1.1", "")
        dns.addView(primaryDns)
        dns.addView(fieldLabel("DNS الثانوي IPv4"))
        val secondaryDns = input("مثال: 8.8.8.8", "")
        dns.addView(secondaryDns)
        var dnsReadVerified = false
        val dnsResult = TextView(this).apply { text = "لم تتم قراءة الإعدادات بعد."; textSize = 12f; setTextColor(muted); setPadding(0, dp(8), 0, dp(6)) }
        dns.addView(action("قراءة DNS الحالي") {
            if (!routerSessionReady) { dnsResult.text = "سجّل الدخول أولاً من قسم الاتصال."; return@action }
            dnsResult.text = "جارٍ قراءة DNS..."
            scope.launch {
                val outcome = withContext(Dispatchers.IO) { runCatching {
                    val pair = get("/api/v1/dns/ipv4")
                    if (pair.first !in 200..299) error("HTTP " + pair.first + ": " + formatDiagnosticResponse(pair.second).take(300))
                    val root = JSONTokener(pair.second).nextValue()
                    val first = if (root is JSONArray) root.optJSONObject(0) else root as? JSONObject
                    val staticDns = first?.optJSONObject("DNS")?.optJSONArray("static")?.optJSONObject(0) ?: error("DNS.static غير موجود")
                    val enabled = staticDns.optString("enable").equals("true", true) || staticDns.optString("enable") == "1"
                    Triple(enabled, staticDns.optString("primary", ""), staticDns.optString("secondary", ""))
                } }
                if (currentPage == "الإنترنت") outcome.onSuccess { v -> dnsReadVerified = true; dnsEnabled.isChecked = v.first; primaryDns.setText(v.second); secondaryDns.setText(v.third); dnsResult.text = if (v.first) "تمت قراءة DNS. الإعداد اليدوي مفعّل." else "تمت قراءة DNS. الإعداد اليدوي متوقف؛ الراوتر يستخدم DNS المزود." }
                    .onFailure { e -> dnsReadVerified = false; dnsResult.text = "فشلت قراءة DNS؛ لم نتحقق من واجهة هذا الإصدار: " + (e.message ?: "خطأ") }
            }
        })
        dns.addView(action("حفظ DNS") {
            if (!routerSessionReady) { dnsResult.text = "سجّل الدخول أولاً."; return@action }
            if (!dnsReadVerified) { dnsResult.text = "اقرأ إعداد DNS الحالي بنجاح أولاً. لن نرسل طلب حفظ قبل التحقق من واجهة الراوتر."; return@action }
            val p4 = primaryDns.text.toString().trim()
            val s4 = secondaryDns.text.toString().trim()
            val desiredEnabled = dnsEnabled.isChecked
            fun validIpv4(v: String): Boolean {
                val parts = v.split(".")
                return parts.size == 4 && parts.all { part -> val n = part.toIntOrNull(); n != null && n in 0..255 && part.isNotEmpty() && (part.length == 1 || !part.startsWith("0")) }
            }
            if (desiredEnabled && (!validIpv4(p4) || !validIpv4(s4))) { dnsResult.text = "أدخل عنواني IPv4 صحيحين."; return@action }
            android.app.AlertDialog.Builder(this).setTitle("تأكيد تغيير DNS")
                .setMessage(if (desiredEnabled) "سيتم تطبيق DNS الأساسي $p4 والثانوي $s4. قد يؤدي إدخال عناوين خاطئة إلى تعذر فتح المواقع." else "سيتم إيقاف DNS اليدوي والعودة إلى DNS المزود.")
                .setNegativeButton("إلغاء", null).setPositiveButton("تأكيد") { _, _ ->
                    dnsResult.text = "جارٍ حفظ الإعداد..."
                    scope.launch {
                        val message = withContext(Dispatchers.IO) { runCatching {
                            val payload = linkedMapOf("enable" to if (desiredEnabled) "1" else "0")
                            if (desiredEnabled) {
                                payload["primary"] = p4
                                payload["secondary"] = s4
                            }
                            val pair = putForm("/api/v1/dns/ipv4", payload)
                            if (pair.first !in 200..299) error("رفض الراوتر الحفظ: HTTP " + pair.first + ": " + formatDiagnosticResponse(pair.second).take(300))
                            val (verifyCode, verifyBody) = get("/api/v1/dns/ipv4")
                            if (verifyCode !in 200..299) error("قبل الراوتر الطلب لكن تعذرت قراءة التحقق: HTTP " + verifyCode)
                            val root = JSONTokener(verifyBody).nextValue()
                            val first = if (root is JSONArray) root.optJSONObject(0) else root as? JSONObject
                            val saved = first?.optJSONObject("DNS")?.optJSONArray("static")?.optJSONObject(0)
                                ?: error("تعذرت قراءة DNS.static بعد الحفظ")
                            val enabledNow = saved.optString("enable").equals("true", true) || saved.optString("enable") == "1"
                            if (enabledNow != desiredEnabled) error("الراوتر لم يؤكد حالة DNS المطلوبة.")
                            if (desiredEnabled && (saved.optString("primary") != p4 || saved.optString("secondary") != s4)) {
                                error("الراوتر أعاد عناوين DNS مختلفة عن القيم المطلوبة.")
                            }
                            "تم حفظ DNS والتحقق منه بنجاح (HTTP " + pair.first + ")."
                        }.getOrElse { "فشل حفظ DNS أو التحقق منه: " + (it.message ?: "خطأ غير معروف") } }
                        if (currentPage == "الإنترنت") dnsResult.text = message
                    }
                }.show()
        })
        dns.addView(dnsResult)
        content.addView(dns)

        val dns6 = card()
        dns6.addView(sectionTitle("خوادم DNS — IPv6"))
        dns6.addView(TextView(this).apply {
            text = "واجهة IPv6 مسجلة في ملفات Sagemcom وتدعم GET وPUT في الواجهة الأصلية. أضيفت القراءة الآمنة أولاً؛ لم نفعّل الكتابة حتى نثبت بنية الحقول الخاصة بهذا البرنامج الثابت."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(8))
        })
        val dns6Result = TextView(this).apply {
            text = "لم تتم قراءة DNS IPv6 بعد."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(6))
        }
        dns6.addView(action("قراءة DNS IPv6") {
            if (!routerSessionReady) { dns6Result.text = "سجّل الدخول أولاً."; return@action }
            dns6Result.text = "جارٍ قراءة DNS IPv6..."
            scope.launch {
                val report = withContext(Dispatchers.IO) { runCatching {
                    val (code, body) = get("/api/v1/dns/ipv6")
                    if (code !in 200..299) error("HTTP $code: ${formatDiagnosticResponse(body).take(250)}")
                    formatDiagnosticResponse(body)
                } }
                if (currentPage == "الإنترنت") dns6Result.text =
                    report.getOrElse { "تعذرت قراءة DNS IPv6: ${it.message ?: "خطأ غير معروف"}" }
            }
        })
        dns6.addView(dns6Result)
        content.addView(dns6)

        val test = card()
        test.addView(sectionTitle("اختبار Ping للإنترنت"))
        test.addView(TextView(this).apply {
            text = "اختبار Ping الأصلي الموجود في Firmware الراوتر. يتطلب تسجيل الدخول، ويرسل عدد المحاولات المحدد إلى الوجهة عبر واجهة WAN."
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        })
        test.addView(fieldLabel("عنوان الوجهة (IP أو Domain)"))
        val pingHost = input("مثال: 1.1.1.1 أو google.com", "1.1.1.1")
        test.addView(pingHost)
        test.addView(fieldLabel("عدد المحاولات (1 إلى 10)"))
        val pingCount = input("عدد المحاولات", "4").apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        test.addView(pingCount)
        val pingResult = TextView(this).apply {
            text = "لم يبدأ الاختبار بعد."
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(10), 0, dp(8))
        }
        test.addView(action("بدء اختبار Ping") {
            runInternetPing(pingHost.text.toString(), pingCount.text.toString(), pingResult)
        })
        test.addView(pingResult)

        test.addView(fieldLabel("عدد قفزات Traceroute (1 إلى 30)"))
        val traceHops = input("عدد القفزات", "10").apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        test.addView(traceHops)
        val traceResult = TextView(this).apply {
            text = "لم يبدأ Traceroute بعد."
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(10), 0, dp(8))
        }
        test.addView(action("بدء Traceroute") {
            runInternetTraceroute(pingHost.text.toString(), traceHops.text.toString(), traceResult)
        })
        test.addView(traceResult)
        test.addView(action("قياس استجابة الراوتر (HTTP)") { measureRouterLatency() })
        test.addView(statusLine("اختبار سرعة التنزيل والرفع", "غير متاح: لا يوجد خادم اختبار مدمج", false))
        content.addView(test)
    }

    private data class AclSnapshot(val mode: Int, val rules: JSONArray)

    private fun readAclSnapshot(): AclSnapshot {
        val (code, body) = get("/api/v1/wireless/acl")
        if (code !in 200..299) error("تعذرت قراءة ACL: HTTP $code: ${formatDiagnosticResponse(body).take(300)}")
        val root = JSONTokener(body).nextValue()
        val first = when (root) { is JSONArray -> root.optJSONObject(0); is JSONObject -> root; else -> null }
        val aclObject = first?.optJSONObject("acl") ?: error("استجابة ACL لا تحتوي على كائن acl")
        val mode = aclObject.optString("enable", "0").toIntOrNull()
            ?: error("قيمة ACL غير معروفة: " + aclObject.optString("enable"))
        return AclSnapshot(mode, aclObject.optJSONArray("rules") ?: JSONArray())
    }

    private fun blockMacOnRouter(macInput: String, deviceName: String): String {
        val mac = MacAddress.normalizeUnicast(macInput)
            ?: error("عنوان MAC غير صالح أو ليس عنوان جهاز unicast. أدخل عنواناً بصيغة AA:BB:CC:DD:EE:FF.")
        val before = readAclSnapshot()
        if (before.mode == 1) error("فلترة MAC تعمل حالياً بوضع WHITELIST (السماح للقائمة فقط). لم أغيّر الوضع حتى لا أعكس سياسة الوصول. غيّر الوضع يدوياً إلى DISABLED من لوحة الراوتر ثم أعد المحاولة.")
        if (before.mode != 0 && before.mode != -1) error("وضع ACL غير معروف (" + before.mode + ")؛ أوقفت العملية دون تغيير.")
        val existing = (0 until before.rules.length()).mapNotNull { before.rules.optJSONObject(it) }
            .firstOrNull { it.optString("macaddress").equals(mac, ignoreCase = true) }
        if (existing == null) {
            val (addCode, addBody) = postForm("/api/v1/wireless/acl/rules", mapOf("enable" to "1", "device" to deviceName, "macaddress" to mac))
            if (addCode !in 200..299) error("رفض الراوتر إضافة قاعدة MAC: HTTP $addCode: ${formatDiagnosticResponse(addBody).take(350)}")
        }
        // Same BLACKLIST mapping used by the supplied router GUI.
        if (before.mode != -1) {
            val (modeCode, modeBody) = putForm("/api/v1/wireless/acl", mapOf("enable" to "-1"))
            if (modeCode !in 200..299) error("تعذر تفعيل وضع الحظر: HTTP $modeCode: ${formatDiagnosticResponse(modeBody).take(300)}")
        }
        val after = readAclSnapshot()
        val verified = (0 until after.rules.length()).mapNotNull { after.rules.optJSONObject(it) }
            .any { it.optString("macaddress").equals(mac, ignoreCase = true) }
        if (!verified || after.mode != -1) error("لم يؤكد الراوتر قاعدة الحظر ووضع BLACKLIST عند إعادة القراءة. الوضع=${after.mode}، وجود MAC=$verified")

        // Verify the live Wi-Fi association tables after applying the rule.
        // A missing entry is not proof that all Internet traffic is blocked.
        fun containsMac(value: Any?, depth: Int = 0): Boolean {
            if (depth > 7) return false
            when (value) {
                is JSONObject -> {
                    val keys = value.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val child = value.opt(key)
                        val normalizedKey = key.lowercase().replace(Regex("[^a-z0-9]"), "")
                        if (normalizedKey in setOf("mac", "macaddress", "physaddress", "physicaladdress")) {
                            val candidate = MacAddress.normalizeUnicast(child?.toString().orEmpty())
                            if (candidate == mac) return true
                        }
                        if (containsMac(child, depth + 1)) return true
                    }
                }
                is JSONArray -> for (i in 0 until value.length()) {
                    if (containsMac(value.opt(i), depth + 1)) return true
                }
            }
            return false
        }
        var associationReads = 0
        var stillAssociated = false
        for (attempt in 0 until 3) {
            listOf("/api/v1/wireless/assoclist24", "/api/v1/wireless/assoclist5").forEach { endpoint ->
                runCatching {
                    val (associationCode, associationBody) = get(endpoint)
                    if (associationCode !in 200..299) error("HTTP $associationCode")
                    associationReads++
                    val payload = JSONTokener(associationBody).nextValue()
                    if (containsMac(payload)) stillAssociated = true
                }
            }
            if (stillAssociated || associationReads > 0) break
            if (attempt < 2) Thread.sleep(500)
        }
        val liveCheck = when {
            stillAssociated -> "تحذير: الجهاز ما زال ظاهراً في قائمة ارتباط Wi-Fi بعد تطبيق الحظر."
            associationReads > 0 -> "لم يظهر MAC في قوائم ارتباط Wi-Fi التي أمكن قراءتها بعد الحظر."
            else -> "تعذر التحقق من قوائم الارتباط الحية بعد الحظر."
        }
        return "تم حفظ قاعدة ACL والتحقق من وجودها وتفعيل BLACKLIST للجهاز $mac. $liveCheck هذا لا يثبت وحده منع مرور الإنترنت؛ اختبر اتصال الجهاز فعلياً."
    }

    private fun removeMacRuleOnRouter(ruleId: String, mac: String): String {
        val before = readAclSnapshot()
        val encodedId = java.net.URLEncoder.encode(ruleId, "UTF-8")
        val (deleteCode, deleteBody) = deleteRequest("/api/v1/wireless/acl/rules/$encodedId")
        if (deleteCode !in 200..299) error("رفض الراوتر حذف القاعدة: HTTP $deleteCode: ${formatDiagnosticResponse(deleteBody).take(300)}")
        var after = readAclSnapshot()
        val remains = (0 until after.rules.length()).mapNotNull { after.rules.optJSONObject(it) }.any { it.optString("id") == ruleId || it.optString("macaddress").equals(mac, ignoreCase = true) }
        if (remains) error("أعاد الراوتر نجاح الحذف لكن القاعدة ما زالت ظاهرة عند إعادة القراءة.")
        // Avoid leaving an empty BLACKLIST active, which could disconnect every Wi-Fi client.
        if ((before.mode == -1 || before.mode == 1) && after.rules.length() == 0) {
            val (modeCode, modeBody) = putForm("/api/v1/wireless/acl", mapOf("enable" to "0"))
            if (modeCode !in 200..299) error("حُذفت آخر قاعدة، لكن تعذر تعطيل ACL الفارغة: HTTP $modeCode: ${formatDiagnosticResponse(modeBody).take(250)}")
            after = readAclSnapshot()
            if (after.mode != 0) error("حُذفت آخر قاعدة، لكن الراوتر لم يؤكد تعطيل ACL الفارغة.")
            return "تم حذف $mac وتعطيل فلترة MAC لأن القائمة أصبحت فارغة، لتجنب منع جميع أجهزة Wi-Fi."
        }
        return "تم حذف قاعدة $mac والتحقق من اختفائها من القائمة."
    }
    private fun securityPage() {
        content.addView(sectionTitle("الأمان وإدارة الوصول"))
        // The GUI defines POST/PUT/DELETE for ACL. Verify every mutation with GET /acl.
        val acl = card()
        acl.addView(sectionTitle("حظر الأجهزة عبر عنوان MAC"))
        acl.addView(TextView(this).apply {
            text = "تستخدم هذه الصفحة أوامر MAC filter المحددة في واجهة الراوتر الأصلية، وتتحقق من حفظ القاعدة ووضع ACL بإعادة القراءة. هذا تحقق من الإعداد فقط وليس دليلاً على منع مرور الإنترنت؛ يجب التأكد من انقطاع Wi-Fi على الجهاز المختبر."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(8))
        })
        acl.addView(fieldLabel("اسم الجهاز (اختياري)"))
        val aclDevice = input("مثال: هاتف", "")
        acl.addView(aclDevice)
        acl.addView(fieldLabel("عنوان MAC"))
        val aclMac = input("AA:BB:CC:DD:EE:FF", "")
        pendingAclMac?.let { aclMac.setText(it) }
        pendingAclDeviceName?.let { aclDevice.setText(it) }
        pendingAclMac = null
        pendingAclDeviceName = null
        acl.addView(aclMac)
        val aclStatus = TextView(this).apply {
            text = "لم تتم قراءة قائمة الحظر بعد."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(6))
        }
        val aclList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var refreshAclRules: (() -> Unit)? = null
        val readAclButton = action("قراءة قواعد الحظر") {
            if (!routerSessionReady) { aclStatus.text = "سجّل الدخول أولاً."; return@action }
            aclStatus.text = "جارٍ قراءة قواعد ACL..."
            scope.launch {
                val outcome = withContext(Dispatchers.IO) { runCatching {
                    val (code, body) = get("/api/v1/wireless/acl")
                    if (code !in 200..299) error("HTTP $code: ${formatDiagnosticResponse(body).take(400)}")
                    val root = JSONTokener(body).nextValue()
                    val first = if (root is JSONArray) root.optJSONObject(0) else root as? JSONObject
                    val aclObject = first?.optJSONObject("acl") ?: error("الاستجابة لا تحتوي على acl")
                    val mode = aclObject.optString("enable", "0").toIntOrNull() ?: 0
                    val rules = aclObject.optJSONArray("rules") ?: JSONArray()
                    mode to rules
                } }
                if (currentPage != "الأمان") return@launch
                aclList.removeAllViews()
                outcome.onSuccess { (mode, rules) ->
                    val modeLabel = when (mode) {
                        -1 -> "BLACKLIST — حظر القائمة"
                        1 -> "WHITELIST — السماح للقائمة فقط"
                        else -> "DISABLED — معطّل"
                    }
                    aclStatus.text = "وضع ACL الحالي: $modeLabel\nعدد القواعد: ${rules.length()}"
                    for (i in 0 until rules.length()) {
                        val rule = rules.optJSONObject(i) ?: continue
                        val id = rule.optString("id")
                        val name = rule.optString("name").ifBlank { rule.optString("device").ifBlank { "جهاز" } }
                        val mac = rule.optString("macaddress")
                        val row = card()
                        row.addView(TextView(this@MainActivity).apply {
                            text = "$name\n$mac"
                            textSize = 13f
                            setTextColor(ink)
                        })
                        row.addView(action("حذف القاعدة") {
                            if (!routerSessionReady) { aclStatus.text = "سجّل الدخول أولاً."; return@action }
                            if (id.isBlank()) { aclStatus.text = "لم يرسل الراوتر معرّف القاعدة."; return@action }
                            android.app.AlertDialog.Builder(this@MainActivity)
                                .setTitle("حذف قاعدة MAC")
                                .setMessage("هل تريد حذف قاعدة $mac؟ إذا كانت آخر قاعدة في وضع BLACKLIST أو WHITELIST فسيُعطّل التطبيق فلترة MAC تلقائياً حتى لا تُمنع جميع أجهزة Wi-Fi.")
                                .setNegativeButton("إلغاء", null)
                                .setPositiveButton("حذف") { _, _ ->
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { runCatching {
                                            removeMacRuleOnRouter(id, mac)
                                        }.getOrElse { "فشل الحذف: ${it.message}" } }
                                        if (currentPage == "الأمان") {
                                            aclStatus.text = result
                                            if (result.startsWith("تم حذف")) refreshAclRules?.invoke()
                                        }
                                    }
                                }.show()
                        })
                        aclList.addView(row)
                    }
                }.onFailure { aclStatus.text = "تعذرت قراءة ACL: ${it.message}" }
            }
        }
        acl.addView(readAclButton)
        refreshAclRules = { readAclButton.performClick() }
        acl.addView(action("حظر عنوان MAC") {
            if (!routerSessionReady) { aclStatus.text = "سجّل الدخول أولاً."; return@action }
            val mac = aclMac.text.toString().trim().uppercase()
            val name = aclDevice.text.toString().trim().ifBlank { mac }
            val validMac = Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$").matches(mac)
            if (!validMac) { aclStatus.text = "أدخل MAC صحيحاً بصيغة AA:BB:CC:DD:EE:FF."; return@action }
            android.app.AlertDialog.Builder(this)
                .setTitle("تأكيد حظر الجهاز")
                .setMessage("سيضيف التطبيق $mac إلى قواعد الحظر ثم يفعّل BLACKLIST. قد ينقطع اتصال هذا الجهاز بالراوتر.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("تأكيد الحظر") { _, _ ->
                    aclStatus.text = "جارٍ إضافة قاعدة الحظر..."
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching {
                            blockMacOnRouter(mac, name)
                        }.getOrElse { "تعذر إكمال الحظر: ${it.message}" } }
                        if (currentPage == "الأمان") {
                            aclStatus.text = result
                            if (result.startsWith("تم حفظ قاعدة ACL")) refreshAclRules?.invoke()
                        }
                    }
                }.show()
        })
        acl.addView(aclStatus)
        acl.addView(aclList)
        content.addView(acl)

        val access = card()
        access.addView(sectionTitle("حماية لوحة الإدارة"))
        access.addView(TextView(this).apply {
            text = "تغيير اسم المستخدم أو كلمة مرور الإدارة غير مفعّل في هذا الإصدار؛ لم نثبت مسار REST آمنًا ومدعومًا لتحديث بيانات الحساب والتحقق منها. أزلنا حقول الإدخال الشكلية حتى لا توحي بأنها تحفظ التغيير."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(8), 0, dp(6))
        })
        access.addView(statusLine("تغيير بيانات الإدارة", "غير متاح — استخدم لوحة الراوتر الرسمية", false))
        content.addView(access)

        val firewall = card()
        firewall.addView(sectionTitle("خيارات الحماية"))
        firewall.addView(statusLine("جدار الحماية", "حالة الراوتر غير مقروءة بعد", false))
        firewall.addView(statusLine("قائمة حظر MAC", "متاحة في قسم حظر الأجهزة", true))
        firewall.addView(statusLine("WPS", "تحتاج API موثقاً", false))
        firewall.addView(statusLine("العزل بين الأجهزة", "تحتاج API موثقاً", false))
        content.addView(firewall)
    }

    private fun modemCommandLabPage() {
        content.addView(sectionTitle("مختبر أوامر Quectel RG501Q"))
        val warning = card()
        warning.addView(TextView(this).apply {
            text = "وضع تجريبي آمن — هذه أمثلة للمراجعة والنسخ فقط. التطبيق لا يرسل أوامر AT إلى الراوتر، لأن مسار AT بين مودم RG501Q ومعالج Sagemcom لم يُثبت بعد."
            textSize = 13f
            setTextColor(Color.rgb(145, 74, 18))
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = shape(Color.rgb(255, 244, 224), 14)
        })
        warning.addView(statusLine("واجهة AT", "غير مثبتة على هذا البرنامج الثابت", false))
        warning.addView(statusLine("إرسال الأوامر", "معطّل — لا يوجد اتصال AT موثوق", false))
        content.addView(warning)

        fun commandCard(title: String, command: String, note: String, copyAllowed: Boolean) {
            val panel = card()
            panel.addView(sectionTitle(title))
            panel.addView(TextView(this).apply {
                text = command
                textSize = 14f
                typeface = Typeface.MONOSPACE
                setTextColor(ink)
                setPadding(dp(10), dp(10), dp(10), dp(10))
                background = shape(pale, 10)
            })
            panel.addView(TextView(this).apply {
                text = note
                textSize = 12f
                setTextColor(muted)
                setPadding(0, dp(7), 0, dp(5))
            })
            val copy = action(if (copyAllowed) "نسخ المثال" else "غير قابل للنسخ — أمر تغييري") {
                if (!copyAllowed) return@action
                val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Quectel AT example", command))
            }
            copy.isEnabled = copyAllowed
            panel.addView(copy)
            content.addView(panel)
        }

        content.addView(sectionTitle("أمثلة قراءة — غير منفّذة"))
        commandCard("اختبار استجابة AT", "AT", "أمر أساسي شائع، لكنه لن يعمل ما لم نحدد منفذ AT الصحيح أولاً.", true)
        commandCard("معلومات المودم", "ATI", "يعرض هوية الوحدة إذا كان الأمر مدعوماً في إصدار Firmware والمنفذ المختار.", true)
        commandCard("إصدار البرنامج الثابت", "AT+CGMR", "قراءة إصدار المودم؛ لا يثبت وحده نوع واجهة الاتصال.", true)
        commandCard("إصدار Firmware من Quectel", "AT+QGMR", "استعلام Quectel موثق في دليل سلسلة RG50xQ؛ دعم نسخة SAGM الخاصة بهذا الراوتر يحتاج تحققاً فعلياً.", true)
        content.addView(sectionTitle("أوامر قياسية شائعة — قراءة فقط"))
        commandCard("الشركة المصنّعة", "AT+CGMI", "استعلام هوية قياسي شائع ضمن مجموعة أوامر AT؛ يلزم منفذ AT صحيح وقد لا يدعمه هذا المسار.", true)
        commandCard("طراز الوحدة", "AT+CGMM", "استعلام قياسي شائع عن طراز المودم؛ لا يُعد تأكيداً مستقلاً لهوية الوحدة إذا لم يرد الجهاز.", true)
        commandCard("قوة الإشارة العامة", "AT+CSQ", "استعلام قياسي عن RSSI/BER بصيغة عامة؛ لا يعادل RSRP أو RSRQ أو SINR الخاصة بقياسات LTE/NR.", true)
        commandCard("حالة التسجيل بالشبكة", "AT+CREG?", "استعلام حالة تسجيل شبكة الخلايا؛ لا يغيّر إعدادات التسجيل.", true)
        commandCard("المشغل الحالي", "AT+COPS?", "استعلام عن المشغل وتقنية الوصول إن أعادها الجهاز؛ لا ينفّذ بحثاً أو تغييراً للمشغل.", true)
        commandCard("ملفات سياق البيانات", "AT+CGDCONT?", "قراءة تعريفات PDP/APN فقط؛ تجنّب مشاركة الاستجابة علناً لأنها قد تكشف إعدادات اتصال خاصة.", true)
        commandCard("معلومات الشبكة", "AT+QNWINFO", "أمر Quectel شائع لقراءة تقنية الراديو والنطاق؛ دعم الصيغة يعتمد على Firmware.", true)
        commandCard("قراءة RSRP", "AT+QRSRP", "استعلام Quectel لقياس RSRP موثق في دليل RG50xQ/RM5xxQ؛ قد تختلف الاستجابة حسب وضع الشبكة والبرنامج الثابت.", true)
        commandCard("قراءة RSRQ", "AT+QRSRQ", "استعلام Quectel لقياس RSRQ؛ قراءة فقط، والدعم الفعلي على Firmware الراوتر غير مختبر.", true)
        commandCard("قراءة SINR", "AT+QSINR", "استعلام Quectel لقياس SINR؛ قراءة فقط، وقد تتوفر حقول مختلفة بحسب تقنية الاتصال.", true)
        commandCard("حالة 5G EN-DC", "AT+QENDC", "استعلام عن حالة EN-DC/NSA؛ لا يثبت وحده وجود جلسة بيانات 5G نشطة.", true)
        commandCard("سياسة النطاقات الحالية", "AT+QNWPREFCFG=\"policy_band\"", "استعلام قراءة عن نطاقات سياسة المشغل LTE وNR؛ لا يغير الإعدادات.", true)
        commandCard("قدرات النطاقات", "AT+QNWPREFCFG=\"ue_capability_band\"", "استعلام قراءة عن النطاقات التي يعلن المودم قدرته عليها؛ لا يعني أن الشبكة توفرها.", true)
        commandCard("خلية الخدمة", "AT+QENG=\"servingcell\"", "قد يعرض معلومات LTE/NR والخلية؛ صيغة الاستجابة والحقول تختلف حسب إصدار المودم.", true)
        commandCard("معلومات تجميع الحوامل", "AT+QCAINFO", "للقراءة فقط عند دعمه؛ لا نعتبره دليلاً على CA إلا إذا أعاد بيانات حوامل ثانوية فعلية.", true)

        content.addView(sectionTitle("أوامر تغيير النطاق — محجوبة"))
        commandCard("تغيير نطاقات LTE — محجوب", "AT+QNWPREFCFG=\"lte_band\",<B1:B2:...>", "تمت مطابقة اسم الأمر مع دليل Quectel: QNWPREFCFG. هذا أمر كتابة يطبق الإعداد فوراً ويحفظه تلقائياً؛ بقي محجوباً حتى إثبات منفذ AT ونسخة SAGM والقيم المدعومة وخطة استرجاع.", false)
        commandCard("تغيير نطاقات 5G NSA — محجوب", "AT+QNWPREFCFG=\"nsa_nr5g_band\",<Nxx:...>", "خاص بنطاقات NR في وضع NSA. أمر تغييري فوري وفق الدليل، ولا يمكن تنفيذه بأمان قبل التحقق من Firmware والاتصال الفعلي.", false)
        commandCard("تغيير نطاقات 5G SA — محجوب", "AT+QNWPREFCFG=\"nr5g_band\",<Nxx:...>", "خاص بنطاقات NR في وضع SA. أمر تغييري فوري وفق الدليل، ولا يمكن تنفيذه بأمان قبل التحقق من Firmware والاتصال الفعلي.", false)

        val footer = card()
        footer.addView(sectionTitle("ما يلزم قبل تفعيل التنفيذ"))
        listOf(
            "تحديد منفذ AT الذي يمرره الراوتر فعلياً إلى المعالج.",
            "قراءة إصدار Firmware الدقيق وتأكيد مجموعة الأوامر المدعومة.",
            "اختبار أوامر القراءة فقط وتسجيل استجاباتها دون أسرار.",
            "توثيق القيم الحالية والنسخ الاحتياطي وخطة استرجاع قبل أي تغيير."
        ).forEachIndexed { index, item ->
            footer.addView(TextView(this).apply {
                text = "${index + 1}. $item"
                textSize = 12f
                setTextColor(ink)
                setPadding(0, dp(5), 0, dp(5))
            })
        }
        content.addView(footer)
    }

    private fun systemPage() {
        content.addView(sectionTitle("النظام وصيانة الراوتر"))
        val about = card()
        about.addView(sectionTitle("معلومات الجهاز"))
        about.addView(statusLine("الطراز", "Sagemcom F@st 5866T 5G", true))
        about.addView(statusLine("Firmware", "SGJy100058 (المعلومة المتوفرة سابقاً)", true))
        about.addView(statusLine("إصدار الواجهة", "5.37.5 (المعلومة المتوفرة سابقاً)", true))
        about.addView(statusLine("عنوان الإدارة", "http://192.168.1.1", true))
        about.addView(statusLine("اتصال التطبيق", "استخدم فحص الاتصال في الرئيسية", false))
        val liveInfo = TextView(this).apply {
            text = "لم تتم قراءة معلومات الجهاز الحية بعد."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(6))
        }
        about.addView(action("قراءة معلومات الجهاز من الراوتر") {
            if (!routerSessionReady) { liveInfo.text = "سجّل الدخول إلى الراوتر أولاً."; return@action }
            liveInfo.text = "جارٍ قراءة معلومات الجهاز..."
            scope.launch {
                val report = withContext(Dispatchers.IO) { runCatching {
                    val (code, body) = get("/api/v1/device")
                    if (code !in 200..299) error("مسار معلومات الجهاز أعاد HTTP $code: ${formatDiagnosticResponse(body).take(250)}")
                    val parsed = JSONTokener(body).nextValue()
                    val safeKeys = setOf("manufacturer", "manufactureroui", "modelname", "model_name", "productclass", "product_class", "hardwareversion", "hardware_version", "softwareversion", "software_version", "firmwareversion", "firmware_version", "guiversion", "gui_version", "bootloaderversion", "bootloader_version", "uptime")
                    val blocked = listOf("serial", "imei", "imsi", "iccid", "mac", "password", "token", "secret", "key", "ssid", "phone", "number", "address")
                    val rows = mutableListOf<String>()
                    fun walk(value: Any?, depth: Int) {
                        if (depth > 4 || rows.size >= 18) return
                        when (value) {
                            is JSONObject -> {
                                val keys = value.keys()
                                while (keys.hasNext() && rows.size < 18) {
                                    val key = keys.next()
                                    val normalized = key.lowercase().replace(Regex("[^a-z0-9]"), "")
                                    if (blocked.any { normalized.contains(it) }) continue
                                    val child = value.opt(key)
                                    if (safeKeys.any { normalized == it.replace("_", "") }) {
                                        if (child != null && child != JSONObject.NULL && child !is JSONObject && child !is JSONArray) {
                                            val v = child.toString().trim()
                                            if (v.isNotEmpty() && v.length <= 100) rows.add("$key: $v")
                                        }
                                    } else if (child is JSONObject || child is JSONArray) walk(child, depth + 1)
                                }
                            }
                            is JSONArray -> for (i in 0 until minOf(value.length(), 4)) walk(value.opt(i), depth + 1)
                        }
                    }
                    walk(parsed, 0)
                    if (rows.isEmpty()) "وصلت استجابة الجهاز، لكن لم تتضمن حقول تعريف آمنة معروفة. لم يتم عرض البيانات الخام لحماية الرقم التسلسلي ومعرّفات الجهاز." else rows.distinct().joinToString("\n")
                } }
                if (currentPage == "النظام") liveInfo.text = report.getOrElse { "تعذرت قراءة معلومات الجهاز: ${it.message}" }
            }
        })
        about.addView(liveInfo)
        content.addView(about)

        val maintenance = card()
        maintenance.addView(sectionTitle("الصيانة"))
        maintenance.addView(TextView(this).apply {
            text = "إعادة التشغيل عبر REST POST /api/v1/device/reboot بعد تسجيل الدخول."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(7), 0, dp(7))
        })
        maintenance.addView(action("إعادة تشغيل الراوتر") { confirmRouterReboot() })
        maintenance.addView(statusLine("إعادة ضبط المصنع", "غير مفعّل: لا يوجد أمر موثق لهذا الإصدار", false))
        maintenance.addView(statusLine("تحديث Firmware", "لا يوجد ملف Firmware موثوق ومطابق للتحقق", false))
        maintenance.addView(statusLine("نسخ احتياطي للإعدادات", "يتطلب endpoint وصيغة ملف موثّقين", false))
        maintenance.addView(statusLine("استعادة نسخة احتياطية", "غير مفعّل", false))
        content.addView(maintenance)

        content.addView(infoCard("تنبيه مهم", "لا تثبّت Firmware غير مخصص تماماً للطراز ومراجعة العتاد والمنطقة. ملف خاطئ قد يعطّل الراوتر نهائياً."))
    }
    private fun connectionPage() {
        val settings = card()
        settings.addView(sectionTitle("الاتصال بالراوتر"))
        settings.addView(TextView(this).apply {
            text = "أدخل عنوان الراوتر وبيانات الحساب. لن تُرسل كلمة المرور حتى يتم التحقق من آلية المصادقة الخاصة بهذا الإصدار."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(10))
        })
        // Remember only the router address. Never persist the username, password,
        // authentication cookies, or other router credentials.
        val rememberedHost = getSharedPreferences("router_connection", MODE_PRIVATE)
            .getString("host", "http://192.168.1.1").orEmpty()
        val savedHost = if (::host.isInitialized) host.text.toString() else rememberedHost
        val savedUsername = if (::username.isInitialized) username.text.toString() else "admin"
        val savedPassword = if (::password.isInitialized) password.text.toString() else ""
        host = input("عنوان الراوتر", savedHost)
        host.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: android.text.Editable?) {
                getSharedPreferences("router_connection", MODE_PRIVATE).edit()
                    .putString("host", s?.toString()?.trim().orEmpty()).apply()
            }
        })
        username = input("اسم المستخدم", savedUsername)
        password = input("كلمة المرور", savedPassword, true)
        settings.addView(host)
        settings.addView(username)
        settings.addView(password)
        settings.addView(action("فحص اتصال الراوتر") { checkConnection() })
        settings.addView(action("تسجيل الدخول إلى الراوتر") { loginToRouter() })
        connectionResult = TextView(this).apply {
            text = "لم يتم فحص الاتصال بعد"
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(10), 0, dp(4))
        }
        settings.addView(connectionResult)
        content.addView(settings)
        val warning = card()
        warning.addView(sectionTitle("حالة تسجيل الدخول"))
        warning.addView(TextView(this).apply {
            text = "فحص الاتصال لا يسجل الدخول. اضغط تسجيل الدخول يدوياً مرة واحدة فقط؛ إذا ظهر HTTP 429 فتوقف وانتظر انتهاء الحظر قبل أي محاولة أخرى."
            textSize = 13f
            setTextColor(ink)
        })
        content.addView(warning)
    }

    private fun loginToRouter() {
        if (!::host.isInitialized || !::username.isInitialized || !::password.isInitialized) return
        val user = username.text.toString().trim()
        val pass = password.text.toString()
        if (user.isBlank() || pass.isBlank()) {
            connectionResult?.text = "أدخل اسم المستخدم وكلمة المرور."
            return
        }
        // Persist only the cooldown timestamp (never credentials or session cookies).
        // A 429 lockout survives app restarts so reopening the app cannot bypass it.
        val blockedUntil = getSharedPreferences("router_safety", MODE_PRIVATE)
            .getLong("login_blocked_until", 0L)
        val remainingMs = blockedUntil - System.currentTimeMillis()
        if (remainingMs > 0L) {
            val minutes = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
            connectionResult?.text = "الراوتر رفض محاولة سابقة (HTTP 429). أوقف التطبيق محاولات الدخول لمدة الحماية المتبقية: $minutes دقيقة تقريباً. لا تحاول تجاوز الانتظار."
            return
        }
        // Prevent rapid repeated submissions, which can trigger the router's HTTP 429 lockout.
        if (!loginInProgress.compareAndSet(false, true)) {
            connectionResult?.text = "تسجيل الدخول جارٍ بالفعل؛ انتظر انتهاء المحاولة الحالية."
            return
        }
        connectionResult?.text = "جارٍ تسجيل الدخول..."
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val (code, body) = postForm("/api/v1/login", mapOf("login" to user, "password" to pass))
                        if (code == 429) {
                            routerSessionReady = false
                            // Conservative local safety pause; it does not claim to know
                            // the router's actual lockout duration or bypass its policy.
                            getSharedPreferences("router_safety", MODE_PRIVATE).edit()
                                .putLong("login_blocked_until", System.currentTimeMillis() + 15L * 60L * 1000L)
                                .apply()
                            "رفض الراوتر المحاولة مؤقتاً (HTTP 429). أوقف التطبيق محاولات الدخول لمدة 15 دقيقة على الأقل؛ قد يفرض الراوتر انتظاراً أطول."
                        } else if (code in 200..299) {
                            // A successful login POST alone is not proof that the router
                            // accepted and retained an authenticated session. Verify it
                            // using the router's observed read-only authentication endpoint.
                            val (authCode, authBody) = get("/api/v1/authenticated")
                            val authRejected = (authBody.contains("\"code\"") && authBody.contains("\"401\"")) ||
                                authBody.contains("requires authentication", ignoreCase = true)
                            routerSessionReady = authCode in 200..299 && !authRejected
                            if (routerSessionReady) {
                                "تم تسجيل الدخول والتحقق من الجلسة بنجاح (HTTP $code / المصادقة HTTP $authCode)."
                            } else {
                                "استجاب طلب الدخول (HTTP $code)، لكن لم تثبت جلسة المصادقة (HTTP $authCode). لن تُرسل أوامر الإدارة."
                            }
                        } else {
                            routerSessionReady = false
                            "فشل تسجيل الدخول: HTTP $code - " + formatDiagnosticResponse(body).take(300)
                        }
                    }.getOrElse {
                        routerSessionReady = false
                        "تعذر تسجيل الدخول: " + it.message
                    }
                }
            } finally {
                loginInProgress.set(false)
            }
            if (currentPage == "الاتصال") connectionResult?.text = result
            updateRouterStatusTag()
            statusTextSafe(result)
        }
    }

    private fun confirmRouterReboot() {
        if (!routerSessionReady) {
            android.app.AlertDialog.Builder(this).setTitle("تسجيل الدخول مطلوب")
                .setMessage("افتح قسم الاتصال وسجّل الدخول أولاً.")
                .setPositiveButton("حسناً", null).show()
            return
        }
        android.app.AlertDialog.Builder(this).setTitle("تأكيد إعادة التشغيل")
            .setMessage("ستنقطع شبكة Wi-Fi والإنترنت مؤقتاً. هل تريد المتابعة؟")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("إعادة التشغيل") { _, _ -> rebootRouter() }.show()
    }

    private fun rebootRouter() {
        statusTextSafe("جارٍ إرسال أمر إعادة التشغيل...")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (code, body) = postEmpty("/api/v1/device/reboot")
                    if (code in 200..299) {
                        routerSessionReady = false
                        "قبل الراوتر أمر إعادة التشغيل (HTTP $code). انتظر عودة الشبكة."
                    } else "رفض الراوتر الأمر: HTTP $code - " + formatDiagnosticResponse(body).take(300)
                }.getOrElse { "تعذر إرسال الأمر: " + it.message }
            }
            statusTextSafe(result)
        }
    }

    private fun checkConnection() {
        statusTextSafe("جارٍ فحص الاتصال...")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // The authentication endpoint is used only as a reachability/auth
                    // signal. Never print its raw response into the UI or diagnostic log.
                    val (code, _) = get("/api/v1/authenticated")
                    when (code) {
                        in 200..299 -> if (routerSessionReady) {
                            "الراوتر متصل. جلسة الإدارة موثقة حالياً (HTTP $code)."
                        } else {
                            "الراوتر يستجيب (HTTP $code)، لكن التطبيق لم يثبت جلسة إدارة. سجّل الدخول يدوياً قبل استخدام أوامر الإدارة."
                        }
                        401 -> "الراوتر متصل، لكن الجلسة غير مصادق عليها (HTTP 401). سجّل الدخول من قسم الاتصال."
                        429 -> "الراوتر متصل، لكنه يقيّد الطلبات مؤقتاً (HTTP 429). أوقف المحاولات وانتظر."
                        else -> "وصل التطبيق إلى الراوتر، لكن فحص المصادقة أعاد HTTP $code."
                    }
                }.getOrElse { "تعذر الاتصال بالراوتر: " + (it.message ?: "خطأ شبكة غير معروف") }
            }
            updateRouterStatusTag()
            statusTextSafe(result)
            if (currentPage == "الرئيسية" && ::statusText.isInitialized) statusText.text = result
            if (currentPage == "الاتصال") connectionResult?.text = result
        }
    }


    private fun runInternetPing(destination: String, countText: String, output: TextView) {
        val target = destination.trim()
        val count = countText.trim().toIntOrNull()
        if (target.isBlank()) {
            output.text = "أدخل عنوان IP أو اسم نطاق."
            return
        }
        if (count == null || count !in 1..10) {
            output.text = "عدد المحاولات يجب أن يكون بين 1 و10."
            return
        }
        if (!routerSessionReady) {
            output.text = "سجّل الدخول إلى الراوتر أولاً من قسم الاتصال."
            return
        }
        output.text = "جارٍ إعداد اختبار Ping وإرساله إلى $target ..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val config = mapOf(
                        "host" to target,
                        "numberOfRepetitions" to count.toString(),
                        "interface" to "WAN"
                    )
                    val (configCode, configBody) = putForm("/api/v1/internet_utilities/ping_config", config)
                    if (configCode == 404) {
                        throw IllegalStateException("ميزة Ping غير متاحة عبر واجهة هذا الـFirmware (HTTP 404). لم يبدأ الاختبار ولم يغيّر التطبيق إعدادات.")
                    }
                    if (configCode !in 200..299) {
                        throw IllegalStateException("رفض إعداد Ping: HTTP $configCode - " + formatDiagnosticResponse(configBody).take(400))
                    }
                    val (startCode, startBody) = putForm(
                        "/api/v1/internet_utilities/ping",
                        mapOf("requested" to "true")
                    )
                    if (startCode !in 200..299) {
                        throw IllegalStateException("تعذر بدء Ping: HTTP $startCode - " + formatDiagnosticResponse(startBody).take(400))
                    }
                    var lastBody = ""
                    repeat(60) {
                        val (readCode, body) = get("/api/v1/internet_utilities/ping")
                        lastBody = body
                        if (readCode !in 200..299) {
                            throw IllegalStateException("تعذر قراءة نتيجة Ping: HTTP $readCode - " + formatDiagnosticResponse(body).take(300))
                        }
                        val root = JSONTokener(body).nextValue()
                        val first = when (root) {
                            is JSONArray -> root.optJSONObject(0)
                            is JSONObject -> root
                            else -> null
                        }
                        val state = first?.optString("diagnosticsState", "").orEmpty()
                        if (state.equals("completed", true) || state.equals("complete", true)) {
                            val successCount = first?.optInt("successCount", -1) ?: -1
                            val failureCount = first?.optInt("failureCount", -1) ?: -1
                            val total = successCount + failureCount
                            val loss = if (successCount >= 0 && failureCount >= 0 && total > 0) {
                                "%.1f".format(failureCount * 100.0 / total)
                            } else null
                            fun metric(name: String): String? =
                                first?.opt(name)?.toString()?.takeIf {
                                    it.isNotBlank() && it != "null" && it != "0.0/0.0"
                                }
                            val lines = mutableListOf("نتيجة Ping إلى $target")
                            if (successCount >= 0) lines += "الردود الناجحة: $successCount"
                            if (failureCount >= 0) lines += "الردود الفاشلة: $failureCount"
                            if (loss != null) lines += "فقدان الحزم: $loss%"
                            metric("minimumResponseTime")?.let { lines += "أقل زمن استجابة: $it ms" }
                            metric("averageResponseTime")?.let { lines += "متوسط زمن الاستجابة: $it ms" }
                            metric("maximumResponseTime")?.let { lines += "أعلى زمن استجابة: $it ms" }
                            if (lines.size == 1) lines += formatResponse(body)
                            return@runCatching lines.joinToString("\n")
                        }
                        if (state.contains("error", true) || state.contains("cancel", true)) {
                            throw IllegalStateException("انتهى اختبار Ping بحالة $state: " + formatResponse(body).take(700))
                        }
                        Thread.sleep(1000)
                    }
                    throw IllegalStateException("انتهت مهلة انتظار نتيجة Ping. آخر استجابة:\n" + formatResponse(lastBody).take(900))
                }.getOrElse { "فشل اختبار Ping: " + (it.message ?: "خطأ غير معروف") }
            }
            if (currentPage == "الإنترنت") output.text = result
        }
    }

    private fun runInternetTraceroute(destination: String, hopsText: String, output: TextView) {
        val target = destination.trim()
        val hops = hopsText.trim().toIntOrNull()
        if (target.isBlank()) {
            output.text = "أدخل عنوان IP أو اسم نطاق."
            return
        }
        if (hops == null || hops !in 1..30) {
            output.text = "عدد القفزات يجب أن يكون بين 1 و30."
            return
        }
        if (!routerSessionReady) {
            output.text = "سجّل الدخول إلى الراوتر أولاً من قسم الاتصال."
            return
        }
        output.text = "جارٍ إعداد Traceroute إلى $target ..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val config = mapOf(
                        "host" to target,
                        "maxHopCount" to hops.toString(),
                        "interface" to "WAN"
                    )
                    val (configCode, configBody) = putForm("/api/v1/internet_utilities/traceroute_config", config)
                    if (configCode == 404) {
                        throw IllegalStateException("ميزة Traceroute غير متاحة عبر واجهة هذا الـFirmware (HTTP 404). لم يبدأ الاختبار ولم يغيّر التطبيق إعدادات.")
                    }
                    if (configCode !in 200..299) {
                        throw IllegalStateException("رفض إعداد Traceroute: HTTP $configCode - " + formatDiagnosticResponse(configBody).take(400))
                    }
                    val (startCode, startBody) = putForm(
                        "/api/v1/internet_utilities/traceroute",
                        mapOf("requested" to "true")
                    )
                    if (startCode !in 200..299) {
                        throw IllegalStateException("تعذر بدء Traceroute: HTTP $startCode - " + formatDiagnosticResponse(startBody).take(400))
                    }
                    var lastBody = ""
                    repeat(60) {
                        val (readCode, body) = get("/api/v1/internet_utilities/traceroute")
                        lastBody = body
                        if (readCode !in 200..299) {
                            throw IllegalStateException("تعذر قراءة نتيجة Traceroute: HTTP $readCode - " + formatDiagnosticResponse(body).take(300))
                        }
                        val root = JSONTokener(body).nextValue()
                        val first = when (root) {
                            is JSONArray -> root.optJSONObject(0)
                            is JSONObject -> root
                            else -> null
                        }
                        val state = first?.optString("diagnosticsState", "").orEmpty()
                        if (state.equals("completed", true) || state.equals("complete", true)) {
                            val hopsArray = first?.optJSONArray("routeHops")
                            val lines = mutableListOf("Traceroute إلى $target — الحد الأقصى $hops قفزات")
                            if (hopsArray != null) {
                                for (i in 0 until hopsArray.length()) {
                                    val hop = hopsArray.optJSONObject(i) ?: continue
                                    val hostName = hop.optString("host", "*")
                                    val address = hop.optString("hostAddress", "*")
                                    val rtt = hop.opt("RTTimes")?.toString()?.takeIf { it.isNotBlank() } ?: "*"
                                    lines.add("${i + 1}. $hostName  [$address]  RTT: $rtt")
                                }
                            }
                            if (lines.size == 1) lines.add("اكتمل الاختبار، لكن الراوتر لم يُرجع تفاصيل القفزات.")
                            return@runCatching lines.joinToString("\n")
                        }
                        if (state.contains("error", true) || state.contains("cancel", true)) {
                            throw IllegalStateException("انتهى Traceroute بحالة $state: " + formatResponse(body).take(700))
                        }
                        Thread.sleep(1000)
                    }
                    throw IllegalStateException("انتهت مهلة انتظار Traceroute. آخر استجابة:\n" + formatResponse(lastBody).take(900))
                }.getOrElse { "فشل Traceroute: " + (it.message ?: "خطأ غير معروف") }
            }
            if (currentPage == "الإنترنت") output.text = result
        }
    }

    private fun measureRouterLatency() {
        statusTextSafe("جارٍ قياس زمن استجابة الراوتر...")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val samples = mutableListOf<Long>()
                val errors = mutableListOf<String>()
                repeat(4) {
                    try {
                        val start = System.nanoTime()
                        val (code, _) = get("/api/v1/authenticated")
                        val elapsed = (System.nanoTime() - start) / 1_000_000
                        if (code !in 200..299) {
                            errors.add("HTTP $code")
                        } else {
                            samples.add(elapsed)
                        }
                    } catch (e: Exception) {
                        errors.add(e.message ?: "تعذر الاتصال")
                    }
                }
                if (samples.isEmpty()) {
                    "فشل قياس الاستجابة.\n" + errors.distinct().joinToString("\n")
                } else {
                    val avg = samples.average().toLong()
                    "زمن استجابة واجهة الراوتر (HTTP)\n" +
                        "المتوسط: ${avg} ms\n" +
                        "أقل زمن: ${samples.minOrNull()} ms\n" +
                        "أعلى زمن: ${samples.maxOrNull()} ms\n" +
                        "الطلبات الناجحة: ${samples.size} من 4\n" +
                        if (errors.isEmpty()) "ملاحظة: هذا قياس HTTP وليس اختبار Ping عبر ICMP."
                        else "\nتعذر إكمال بعض الطلبات: ${errors.distinct().joinToString("، ")}"
                }
            }
            statusTextSafe(result)
        }
    }

    // Safe, read-only endpoint checks. These requests never modify router settings.
    private fun probeRouterApis(
        title: String,
        paths: List<String>,
        onComplete: ((Map<String, Pair<Int, String>>) -> Unit)? = null
    ) {
        if (!routerSessionReady) {
            val notice = infoCard(title, "سجّل الدخول إلى الراوتر أولاً من قسم الاتصال. لم تُرسل أي طلبات إلى الواجهات المحمية.")
            content.addView(notice)
            return
        }
        val output = TextView(this).apply {
            textSize = 11f
            setTextColor(muted)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            visibility = View.GONE
        }
        val detailsButton = Button(this).apply {
            text = "عرض التفاصيل التقنية"
            isAllCaps = false
            visibility = View.GONE
        }
        val summary = TextView(this).apply {
            text = "جارٍ فحص الراوتر..."
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        }
        detailsButton.setOnClickListener {
            val show = output.visibility != View.VISIBLE
            output.visibility = if (show) View.VISIBLE else View.GONE
            detailsButton.text = if (show) "إخفاء التفاصيل التقنية" else "عرض التفاصيل التقنية"
        }
        val panel = card().apply {
            addView(sectionTitle(title))
            addView(summary)
            addView(detailsButton)
            addView(output)
        }
        content.addView(panel)
        scope.launch {
            val results = withContext(Dispatchers.IO) {
                paths.map { path ->
                    path to runCatching { get(path) }
                }
            }
            val report = buildString {
                results.forEach { (path, result) ->
                    append("\n--- ").append(path).append(" ---\n")
                    result.onSuccess { (code, body) ->
                        append("HTTP ").append(code).append("\n")
                        append(formatDiagnosticResponse(body).take(1400)).append("\n")
                    }.onFailure { error ->
                        append("خطأ اتصال: ").append(error.message ?: "غير معروف").append("\n")
                    }
                }
            }
            val responseMap = linkedMapOf<String, Pair<Int, String>>().apply {
                results.forEach { (path, result) ->
                    put(path, result.getOrElse { -1 to (it.message ?: "تعذر الاتصال") })
                }
            }
            onComplete?.invoke(responseMap)
            val successful = results.count { (_, result) -> result.getOrNull()?.first in 200..299 }
            summary.text = if (successful == results.size) {
                "اكتمل الفحص بنجاح."
            } else if (successful > 0) {
                "اكتمل الفحص جزئياً. بعض المعلومات غير متاحة حالياً."
            } else {
                "تعذر الحصول على البيانات. تحقق من اتصال الراوتر."
            }
            output.text = report
            detailsButton.visibility = View.VISIBLE
        }
    }

    private fun readNetwork() {
        val resultView = TextView(this).apply {
            text = "جارٍ قراءة بيانات الشبكة..."
            textSize = 13f
            setTextColor(ink)
            setPadding(dp(10), dp(12), dp(10), dp(12))
        }
        content.addView(resultView)
        scope.launch {
            val responses = withContext(Dispatchers.IO) {
                val paths = listOf(
                    "/api/v1/device/features",
                    "/api/v1/cellular/network_type",
                    "/api/v1/cellular/interface",
                    "/api/v1/cellular/interface_5g",
                    "/api/v1/cellular/interface/network_mode",
                    "/api/v1/cellular/interface/network_search_mode",
                    "/api/v1/cellular/interface/rssi",
                    "/api/v1/cellular/interface_5g/rssi",
                        "/api/v1/cellular/provider",
                        "/api/v1/cellular/session"
                )
                linkedMapOf<String, Pair<Int, String>>().apply {
                    paths.forEach { path ->
                        put(path, runCatching { this@MainActivity.get(path) }
                            .getOrElse { -1 to (it.message ?: "تعذر الاتصال") })
                    }
                }
            }
            resultView.text = summarizeNetwork(responses)
        }
    }

    // Diagnostic output may contain modem/SIM identifiers or credentials.
    // Redact sensitive fields before showing endpoint responses in the UI.
    private fun formatDiagnosticResponse(raw: String): String {
        return try {
            val value = JSONTokener(raw).nextValue()
            val lines = mutableListOf<String>()
            val sensitive = listOf(
                "imei", "imsi", "iccid", "msisdn", "serial", "password",
                "passphrase", "token", "secret", "privatekey", "private_key",
                "authorization", "cookie", "csrf", "sessionid", "session_id",
                "wifi_key", "wifikey", "adminpassword", "admin_password",
                "mac", "macaddress", "hwaddr", "bssid", "ssid",
                "stationmac", "hostmac", "clientmac", "deviceid", "clientid",
                "uuid", "subscriberid", "phonenumber", "username",
                "pin", "puk"
            )
            fun walk(item: Any?, prefix: String, depth: Int) {
                if (depth > 5 || lines.size >= 70) return
                when (item) {
                    is JSONObject -> {
                        val keys = item.keys()
                        while (keys.hasNext() && lines.size < 70) {
                            val key = keys.next()
                            val path = if (prefix.isBlank()) key else "$prefix.$key"
                            val normalized = key.lowercase().replace(Regex("[^a-z0-9]"), "")
                            if (sensitive.any { normalized.contains(it) }) {
                                lines.add("$path: [محجوب]")
                            } else {
                                walk(item.opt(key), path, depth + 1)
                            }
                        }
                    }
                    is JSONArray -> {
                        for (i in 0 until minOf(item.length(), 20)) {
                            walk(item.opt(i), "$prefix[$i]", depth + 1)
                        }
                    }
                    JSONObject.NULL, null -> lines.add("$prefix: —")
                    else -> lines.add("$prefix: $item")
                }
            }
            if (value !is JSONObject && value !is JSONArray) {
                return "استجابة JSON ليست كائناً أو قائمة؛ تم إخفاء المحتوى احتياطياً."
            }
            walk(value, "", 0)
            if (lines.isEmpty()) "استجابة فارغة." else lines.joinToString("\n")
        } catch (_: Exception) {
            "استجابة غير JSON؛ تم إخفاء المحتوى الخام احتياطياً."
        }
    }

    // All diagnostic formatting goes through the redacting formatter.
    private fun formatResponse(raw: String): String = formatDiagnosticResponse(raw)


    private fun lteBandFromEarfcn(channel: Int): String? {
        // 3GPP LTE EARFCN ranges. Decode only an explicit EARFCN field;
        // never infer a band from vendor-specific BandInfo values.
        val ranges = listOf(
            (0..599) to "B1", (600..1199) to "B2", (1200..1949) to "B3",
            (1950..2399) to "B4", (2400..2649) to "B5", (2650..2749) to "B6",
            (2750..3449) to "B7", (3450..3799) to "B8", (3800..4149) to "B9",
            (4150..4749) to "B10", (4750..4949) to "B11",
            (5010..5179) to "B12", (5180..5279) to "B13", (5280..5379) to "B14",
            (5730..5849) to "B17", (5850..5999) to "B18", (6000..6149) to "B19",
            (6150..6449) to "B20", (6450..6599) to "B21", (6600..7399) to "B22",
            (7500..7699) to "B23", (7700..8039) to "B24", (8040..8689) to "B25",
            (8690..9039) to "B26", (9040..9209) to "B27", (9210..9659) to "B28",
            (9660..9769) to "B29", (9770..9869) to "B30", (9870..9919) to "B31",
            (9920..10359) to "B32", (36000..36199) to "B33", (36200..36349) to "B34",
            (36350..36949) to "B35", (36950..37549) to "B36", (37550..37749) to "B37",
            (37750..38249) to "B38", (38250..38649) to "B39", (38650..39649) to "B40",
            (39650..41589) to "B41", (41590..43589) to "B42", (43590..45589) to "B43",
            (45590..46589) to "B44", (46590..46789) to "B45", (46790..54539) to "B46",
            (54540..55239) to "B47", (55240..56739) to "B48", (56740..58239) to "B49",
            (58240..59089) to "B50", (59090..59139) to "B51", (59140..60139) to "B52",
            (60140..60254) to "B53", (65536..66435) to "B65", (66436..67335) to "B66",
            (67336..67535) to "B67", (67536..67835) to "B68", (67836..68335) to "B69",
            (68336..68585) to "B70", (68586..68935) to "B71", (68936..68985) to "B72",
            (68986..69035) to "B73", (69036..69465) to "B74", (69466..70315) to "B75",
            (70316..70365) to "B76", (70366..70545) to "B85", (70546..70595) to "B87",
            (70596..70645) to "B88", (70646..70655) to "B103", (70656..70705) to "B106"
        )
        return ranges.firstOrNull { channel in it.first }?.second
    }

    private fun friendlyNetworkSummary(details: String): String {
        val lines = details.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        fun value(prefix: String): String? = lines.firstOrNull { it.startsWith("$prefix:") }
            ?.substringAfter(":")?.trim()?.takeIf { it.isNotBlank() }
        val output = mutableListOf<String>()
        output += "تم تحديث قراءة الشبكة من الراوتر."
        value("نوع الشبكة")?.let { output += "نوع الاتصال: $it" }
        value("النطاق وفق ترميز هذا الراوتر المؤكد")?.let { output += "النطاق الحالي: $it" }
        value("RSRP")?.let { output += "قوة الإشارة: $it" }
        value("RSRQ")?.let { output += "جودة الإشارة: $it" }
        value("SINR")?.let { output += "وضوح الإشارة: $it" }
        value("تقييم تقريبي لجودة LTE")?.let { output += it }
        value("حالة دمج الترددات")?.let { output += "دمج الترددات: $it" }
        if (value("حالة دمج الترددات") == null) {
            output += "دمج الترددات: لم يحدد الراوتر حالتها في هذه القراءة."
        }
        if (lines.any { it.contains("لم تُرجع واجهة NR / 5G") || it.contains("لم تُرجع اتصال NR / 5G فعالاً") }) {
            output += "5G: لا توجد قراءة اتصال فعّال حالياً."
        }
        if (output.size == 1) output += "لا تتوفر قراءات كافية حالياً؛ حدّث البيانات بعد التأكد من تسجيل الدخول."
        return output.joinToString("\n")
    }

    private fun summarizeNetwork(responses: Map<String, Pair<Int, String>>): String {
        fun json(path: String): Any? = responses[path]?.second?.let {
            runCatching { JSONTokener(it).nextValue() }.getOrNull()
        }
        fun firstInterface(value: Any?): JSONObject? {
            val root = when (value) {
                is JSONArray -> value.optJSONObject(0)
                is JSONObject -> value
                else -> null
            } ?: return null
            val cellular = root.optJSONObject("cellular") ?: root
            return cellular.optJSONArray("interfaces")?.optJSONObject(0)
                ?: cellular.optJSONObject("interface") ?: cellular
        }
        fun clean(obj: JSONObject?, key: String): String? {
            if (obj == null || !obj.has(key) || obj.isNull(key)) return null
            return obj.optString(key).trim().takeIf {
                it.isNotEmpty() && it.lowercase() !in setOf("null", "unknown", "n/a", "—")
            }
        }
        fun add(out: StringBuilder, label: String, value: String?, unit: String = "") {
            if (value != null) out.append(label).append(": ").append(value).append(unit).append('\n')
        }

        fun firstObject(value: Any?): JSONObject? = when (value) {
            is JSONArray -> value.optJSONObject(0)
            is JSONObject -> value
            else -> null
        }
        fun normalizedKey(value: String): String =
            value.lowercase().replace(Regex("[^a-z0-9]"), "")
        fun findScalar(value: Any?, aliases: Set<String>, depth: Int = 0): String? {
            if (depth > 6) return null
            when (value) {
                is JSONObject -> {
                    val keys = value.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val child = value.opt(key)
                        if (normalizedKey(key) in aliases && child != null &&
                            child != JSONObject.NULL && child !is JSONObject && child !is JSONArray) {
                            val candidate = child.toString().trim()
                            if (candidate.isNotEmpty() && candidate.lowercase() !in setOf("null", "unknown", "n/a", "—")) return candidate
                        }
                        findScalar(child, aliases, depth + 1)?.let { return it }
                    }
                }
                is JSONArray -> for (i in 0 until minOf(value.length(), 12)) {
                    findScalar(value.opt(i), aliases, depth + 1)?.let { return it }
                }
            }
            return null
        }
        fun findCaInfo(value: Any?, depth: Int = 0): Any? {
            if (depth > 6) return null
            when (value) {
                is JSONObject -> {
                    val keys = value.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val child = value.opt(key)
                        if (normalizedKey(key) == "cainfo") return child
                        findCaInfo(child, depth + 1)?.let { return it }
                    }
                }
                is JSONArray -> for (i in 0 until minOf(value.length(), 12)) {
                    findCaInfo(value.opt(i), depth + 1)?.let { return it }
                }
            }
            return null
        }
        val lte = firstInterface(json("/api/v1/cellular/interface"))
        val lteInfo = lte?.optJSONObject("connect_info")
        fun caSecondary(index: Int, field: String): String? {
            val caInfo = findCaInfo(lte) ?: return null
            fun scan(value: Any?, depth: Int = 0): String? {
                if (depth > 5) return null
                when (value) {
                    is JSONObject -> {
                        if (value.opt("uid")?.toString() == index.toString()) {
                            return findScalar(value, setOf(normalizedKey(field)))
                        }
                        val keys = value.keys()
                        while (keys.hasNext()) scan(value.opt(keys.next()), depth + 1)?.let { return it }
                    }
                    is JSONArray -> for (i in 0 until minOf(value.length(), 8)) {
                        scan(value.opt(i), depth + 1)?.let { return it }
                    }
                }
                return null
            }
            return scan(caInfo)
        }

        val out = StringBuilder("معلومات الشبكة المقروءة من الراوتر\n")
        val networkContainer = firstObject(json("/api/v1/cellular/network_type"))
        val network = networkContainer?.optJSONObject("cellular") ?: networkContainer
        add(out, "نوع الشبكة", clean(network, "network_type"))

        val providerContainer = firstObject(json("/api/v1/cellular/provider"))
        val providerRoot = providerContainer?.optJSONObject("cellular") ?: providerContainer
        // Keep the SIM provider confirmed by the owner separate from the raw
        // operator label returned by the router; the latter may be a network
        // database/roaming label and must not silently overwrite the SIM provider.
        add(out, "شركة الشريحة (حسب تأكيد المستخدم)", "Asiacell")
        add(out, "اسم مشغّل الشبكة كما أعاده الراوتر", clean(providerRoot, "provider"))

        // Read only explicit network identifiers when this firmware exposes them.
        // Do not infer MCC/MNC from the operator display name or from cell IDs.
        val networkIdentitySources = listOf(providerRoot, network, lteInfo, lte)
        fun firstNetworkIdentity(aliases: Set<String>): String? =
            networkIdentitySources.firstNotNullOfOrNull { source ->
                findScalar(source, aliases)
            }
        val mcc = firstNetworkIdentity(setOf("mcc", "mobilecountrycode"))
        val mnc = firstNetworkIdentity(setOf("mnc", "mobilenetworkcode"))
        val plmn = firstNetworkIdentity(setOf(
            "plmn", "registeredplmn", "servingplmn", "operatorplmn",
            "networkplmn", "operatornumeric", "networknumeric"
        ))
        add(out, "MCC الخام", mcc)
        add(out, "MNC الخام", mnc)
        add(out, "PLMN / رقم الشبكة الخام", plmn)
        if (mcc == null && mnc == null && plmn == null) {
            out.append("لم تُرجع الواجهات المقروءة MCC أو MNC أو PLMN؛ لا يمكن حسم سبب ظهور اسم Vodafone من هذه البيانات وحدها.\n")
        }


        // Identify the registered network from the explicit MCC/MNC pair only.
        // 418-05 is assigned to Asiacell in Iraq; keep the raw provider label separate.
        val normalizedMnc = mnc?.filter { it.isDigit() }?.padStart(2, '0')
        val registeredNetwork = when {
            mcc?.filter { it.isDigit() } == "418" && normalizedMnc == "05" -> "Asiacell (العراق)"
            else -> null
        }
        add(out, "الشبكة المطابقة لرمز MCC/MNC", registeredNetwork)
        val rawProvider = clean(providerRoot, "provider")
        if (registeredNetwork != null && !rawProvider.isNullOrBlank() &&
            !rawProvider.contains("asia", ignoreCase = true) &&
            !rawProvider.contains("آسيا", ignoreCase = true)) {
            out.append("تنبيه: اسم المشغّل النصي (").append(rawProvider)
                .append(") لا يطابق تعريف MCC/MNC 418-05؛ اعتمد الرمز الصريح لتعريف الشبكة، واعتبر الاسم النصي حقلاً منفصلاً قد يكون تسمية Firmware أو قاعدة أسماء.\n")
        }

        // Some firmware builds expose the cellular module identity in nested
        // interface metadata. Show only non-sensitive identification fields;
        // never dump the raw response because it may contain subscriber IDs.
        val interfacePayload = json("/api/v1/cellular/interface")
        val moduleFields = listOf(
            "modulemodel" to "موديل وحدة المودم",
            "modemmodel" to "طراز المودم",
            "modulemanufacturer" to "شركة وحدة المودم",
            "modemmanufacturer" to "شركة المودم",
            "modemfirmwareversion" to "Firmware المودم",
            "modulefirmwareversion" to "إصدار Firmware الوحدة",
            "modemrevision" to "مراجعة المودم"
        )
        val moduleLines = moduleFields.mapNotNull { (key, label) ->
            findScalar(interfacePayload, setOf(key))?.let { "$label: $it" }
        }.distinct()
        if (moduleLines.isNotEmpty()) {
            out.append("\nتعريف وحدة الاتصال الخلوي (إذا كان Firmware يكشفها)\n")
            moduleLines.forEach { out.append(it).append('\n') }
        }

        val sessionContainer = firstObject(json("/api/v1/cellular/session"))
        val sessionRoot = sessionContainer?.optJSONObject("cellular") ?: sessionContainer
        if (sessionRoot != null) {
            out.append("\nمعلومات جلسة الاتصال (حسب الحقول التي يعيدها الراوتر)\n")
            val sensitiveKeys = setOf("imei", "imsi", "iccid", "pin", "puk", "password", "token", "secret", "key")
            var shownSessionFields = 0
            fun appendSessionFields(value: Any?, prefix: String, depth: Int) {
                if (depth > 4 || shownSessionFields >= 20) return
                when (value) {
                    is JSONObject -> {
                        val keys = value.keys()
                        while (keys.hasNext() && shownSessionFields < 20) {
                            val key = keys.next()
                            if (sensitiveKeys.any { key.contains(it, ignoreCase = true) }) continue
                            appendSessionFields(value.opt(key), if (prefix.isEmpty()) key else "$prefix.$key", depth + 1)
                        }
                    }
                    is JSONArray -> {
                        for (i in 0 until minOf(value.length(), 5)) {
                            appendSessionFields(value.opt(i), "$prefix[$i]", depth + 1)
                        }
                    }
                    null, JSONObject.NULL -> Unit
                    else -> {
                        val textValue = value.toString().trim()
                        if (textValue.isNotEmpty() && textValue.length <= 120) {
                            add(out, prefix, textValue)
                            shownSessionFields++
                        }
                    }
                }
            }
            appendSessionFields(sessionRoot, "", 0)
            if (shownSessionFields == 0) out.append("لم تُرجع الواجهة حقول جلسة قابلة للعرض.\n")
            // Add readable usage only when an explicit data object exposes byte counters.
            // Raw values remain above so the report preserves the router's original data.
            fun findDataObject(value: Any?, depth: Int = 0): JSONObject? {
                if (depth > 5) return null
                when (value) {
                    is JSONObject -> {
                        val keys = value.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val child = value.opt(key)
                            if (normalizedKey(key) == "data" && child is JSONObject &&
                                (child.has("received") || child.has("sent"))) return child
                            findDataObject(child, depth + 1)?.let { return it }
                        }
                    }
                    is JSONArray -> for (i in 0 until minOf(value.length(), 8)) {
                        findDataObject(value.opt(i), depth + 1)?.let { return it }
                    }
                }
                return null
            }
            fun appendGigabytes(label: String, raw: Any?) {
                val bytes = raw?.toString()?.trim()?.toLongOrNull()
                if (bytes != null && bytes >= 0L) {
                    val gigabytes = bytes.toDouble() / 1_000_000_000.0
                    out.append(label).append(": ")
                        .append(String.format(java.util.Locale.US, "%.2f GB", gigabytes))
                        .append(" (محسوبة من عداد البايت)\n")
                }
            }
            findDataObject(sessionRoot)?.let { data ->
                appendGigabytes("البيانات المستلمة تقريباً", data.opt("received"))
                appendGigabytes("البيانات المرسلة تقريباً", data.opt("sent"))
            }
            val durationSeconds = findScalar(sessionRoot, setOf("duration", "sessionduration"))
                ?.toLongOrNull()?.takeIf { it >= 0L }
            if (durationSeconds != null) {
                val days = durationSeconds / 86400
                val hours = (durationSeconds % 86400) / 3600
                val minutes = (durationSeconds % 3600) / 60
                out.append("مدة الجلسة المقروءة: ")
                    .append(days).append(" يوم، ")
                    .append(hours).append(" ساعة، ")
                    .append(minutes).append(" دقيقة\n")
            }
        }

        out.append("\nبيانات LTE / 4G\n")
        val lteStatus = clean(lte, "status")
        val lteEnabled = clean(lte, "enable")
        add(out, "حالة الواجهة", lteStatus)
        add(out, "تفعيل الواجهة كما أرسله الراوتر", lteEnabled)
        if (lteStatus.equals("Up", ignoreCase = true) &&
            lteEnabled.equals("false", ignoreCase = true)) {
            out.append("ملاحظة: الراوتر يعرض الحالة Up وحقل enable=false معاً؛ التطبيق يعرض القيمتين كما وردتا ولا يفسر enable=false وحده على أنه انقطاع، لأن دلالة الحقل تعتمد على Firmware.\n")
        }
        // The dedicated RSSI resources may return either an object or the
        // common one-element REST array wrapper. Search both shapes safely.
        val lteRssi = clean(lte, "rssi")
            ?: findScalar(json("/api/v1/cellular/interface/rssi"), setOf("rssi"))
        val lteRsrp = clean(lte, "rsrp")
        val lteRsrq = clean(lte, "rsrq")
        val lteSinr = clean(lteInfo, "sinr")
        add(out, "RSSI", lteRssi, " dBm")
        add(out, "RSRP", lteRsrp, " dBm")
        add(out, "RSRQ", lteRsrq, " dB")
        add(out, "SINR", lteSinr, " dB")
        add(out, "PCI", clean(lteInfo, "pci"))
        val reportedEarfcn = findScalar(lte, setOf("earfcn", "dlearfcn", "downlinkearfcn", "lteearfcn"))?.toIntOrNull()
        if (reportedEarfcn != null) {
            add(out, "EARFCN كما أرسله الراوتر", reportedEarfcn.toString())
            add(out, "نطاق LTE المحسوب من EARFCN الصريح", lteBandFromEarfcn(reportedEarfcn) ?: "خارج جدول النطاقات المضمّن")
        }
        add(out, "BandInfo الخام (غير مفكك)", clean(lteInfo, "bandinfo") ?: clean(lte, "bandinfo"))
        val rawBandInfo = clean(lteInfo, "bandinfo") ?: clean(lte, "bandinfo")
        // Unit-specific mapping confirmed by this router's owner; do not generalize
        // this raw firmware encoding to other Sagemcom models or firmware builds.
        CellularDiagnosticRules.localBandInfo(rawBandInfo)?.let {
            add(out, "النطاق وفق ترميز هذا الراوتر", it)
        }
        add(out, "عرض الرفع الخام (الوحدة غير مؤكدة)", clean(lteInfo, "ui_bandwidth"))
        add(out, "عرض التنزيل الخام (الوحدة غير مؤكدة)", clean(lteInfo, "di_bandwidth"))
        add(out, "معرّف الخلية", clean(lteInfo, "gci"))
        val rsrpValue = lteRsrp?.toDoubleOrNull()
        val sinrValue = lteSinr?.toDoubleOrNull()
        val rsrqValue = lteRsrq?.toDoubleOrNull()
        if (rsrpValue != null || sinrValue != null) {
            val quality = when {
                rsrqValue != null && rsrqValue <= -15 && sinrValue != null && sinrValue >= 13 &&
                    (rsrpValue == null || rsrpValue >= -100) ->
                    "قوة الإشارة وSINR جيدان، لكن جودة القناة متأثرة نسبياً (RSRQ منخفض)"
                sinrValue != null && sinrValue >= 20 && (rsrpValue == null || rsrpValue >= -90) -> "ممتازة"
                sinrValue != null && sinrValue >= 13 && (rsrpValue == null || rsrpValue >= -100) -> "جيدة جداً"
                sinrValue != null && sinrValue >= 5 -> "جيدة"
                rsrpValue != null && rsrpValue < -110 -> "ضعيفة"
                else -> "متوسطة / تحتاج إلى تقييم حسب ظروف الشبكة"
            }
            out.append("تقييم تقريبي لجودة LTE: ").append(quality)
                .append(" (استناداً إلى القياسات، وليس اختبار سرعة).\n")
        }
        if (lte == null) out.append("لم تصل بيانات واجهة LTE بنجاح.\n")

        val nr = firstInterface(json("/api/v1/cellular/interface_5g"))
        val nrInfo = nr?.optJSONObject("connect_info")
        out.append("\nبيانات NR / 5G\n")
        if (nr == null) {
            out.append("لم تصل بيانات واجهة 5G بنجاح.\n")
        } else {
            val nrBand = clean(nrInfo, "bandinfo") ?: clean(nr, "bandinfo")
            val nrPci = clean(nrInfo, "pci")
            val nrRsrp = clean(nr, "rsrp")
            val nrActive = !nrBand.isNullOrBlank() ||
                (nrPci != null && nrPci != "0") ||
                (nrRsrp != null && nrRsrp != "-140")
            if (!nrActive) {
                out.append("لم تُرجع الواجهة اتصال NR / 5G فعالاً في هذه القراءة. القيم الافتراضية مثل -140 dBm لا تثبت وجود تغطية أو عطل؛ قد تكون الخدمة غير متاحة في المنطقة حالياً.\n")
            } else {
                val nrRssi = clean(nr, "rssi")
                    ?: findScalar(json("/api/v1/cellular/interface_5g/rssi"), setOf("rssi"))
                add(out, "حالة واجهة NR كما أعادها الراوتر", clean(nr, "status"))
                add(out, "تفعيل واجهة NR كما أعاده الراوتر", clean(nr, "enable"))
                add(out, "RSSI", nrRssi, " dBm")
                add(out, "RSRP", nrRsrp, " dBm")
                add(out, "RSRQ", clean(nr, "rsrq"), " dB")
                add(out, "SINR", clean(nrInfo, "sinr"), " dB")
                add(out, "PCI", nrPci)
                add(out, "NR-ARFCN الخام", findScalar(nr, setOf("nrarfcn", "arfcn", "downlinkarfcn")))
                add(out, "NR Cell ID الخام", findScalar(nr, setOf("nci", "nrcellid", "cellid", "gci")))
                add(out, "NR TAC الخام", findScalar(nr, setOf("tac", "trackingareacode")))
                add(out, "BandInfo الخام", nrBand)
            }
        }

        out.append("\nدمج الترددات CA\n")
        val ca = findScalar(lte, setOf("caactive", "ltecamode"))
            ?: clean(lte, "CaActive") ?: clean(lte, "ca_active") ?: clean(lte, "lteCAMode")
        val scc1 = clean(lte, "SCC1BandInfo") ?: caSecondary(1, "BandInfo")
        val scc2 = clean(lte, "SCC2BandInfo") ?: caSecondary(2, "BandInfo")
        val scc1Width = caSecondary(1, "BandWidth")
        val scc2Width = caSecondary(2, "BandWidth")

        // Only explicit modem values can confirm the CA state.
        // SCC details alone are evidence, but do not replace CaActive.
        val caState = CellularDiagnosticRules.caState(ca, scc1, scc2)
        add(out, "حالة دمج الترددات", caState)
        add(out, "قيمة CaActive الخام", ca)
        add(out, "الحامل الثانوي SCC1", scc1)
        add(out, "عرض SCC1", scc1Width)
        add(out, "الحامل الثانوي SCC2", scc2)
        add(out, "عرض SCC2", scc2Width)
        if (ca == null && scc1 == null && scc2 == null) {
            out.append("لا تتوفر حالياً حقول CaActive أو SCC في استجابة REST؛ لا يمكن تأكيد تشغيل CA أو إيقافه، ولا يجوز استنتاجه من دعم 5G أو BandInfo الأساسي.\n")
        }

        val discoveredCaFields = responses.entries
            .filter { it.key.startsWith("/api/v1/cellular/") && it.value.first in 200..299 }
            .flatMap { (path, pair) ->
                runCatching {
                    CellularDiagnosticRules.caEvidenceLines(JSONTokener(pair.second).nextValue(), path)
                }.getOrDefault(emptyList())
            }
            .distinct()
            .take(30)
        out.append("\nفحص تلقائي لحقول CA/SCC الخام\n")
        if (discoveredCaFields.isEmpty()) {
            out.append("لم يُعثر على حقول CA/SCC إضافية في استجابات واجهات Cellular التي قرأها التطبيق. هذا لا يعني أن CA متوقف؛ قد تكون البيانات غير مكشوفة عبر REST.\n")
        } else {
            discoveredCaFields.forEach { out.append(it).append('\n') }
        }
        val errors = responses.filterValues { it.first !in 200..299 }
        if (errors.isNotEmpty()) {
            out.append("\nواجهات لم تُقرأ بنجاح\n")
            errors.forEach { (path, pair) ->
                out.append(path).append(": HTTP ").append(pair.first)
                if (pair.second.isNotBlank()) out.append(" — ").append(formatDiagnosticResponse(pair.second).take(120))
                out.append('\n')
            }
        }
        out.append("\nلا يستنتج التطبيق B1/B3 من BandInfo رقمي غير موثق، ولا يعرض IMEI أو IMSI.")
        return out.toString().trim()
    }

    private fun statusTextSafe(value: String) {
        if (::statusText.isInitialized) statusText.text = value
    }

    private fun base(): String =
        if (::host.isInitialized) host.text.toString().trim().trimEnd('/').ifBlank { "http://192.168.1.1" } else "http://192.168.1.1"

    private fun updateRouterStatusTag() {
        val tag = routerStatusTag ?: return
        if (routerSessionReady) {
            tag.text = "●  جلسة موثقة"
            tag.setTextColor(Color.rgb(14, 126, 104))
            tag.background = shape(Color.rgb(224, 247, 241), 18)
        } else {
            tag.text = "●  غير مسجل"
            tag.setTextColor(muted)
            tag.background = shape(Color.rgb(235, 240, 246), 18)
        }
    }

    // A 401 means the in-memory router session is no longer authenticated.
    // Clear stale cookies and force the UI to require a fresh, user-initiated login.
    private fun trackAuth(result: Pair<Int, String>): Pair<Int, String> {
        if (result.first == 401) {
            routerSessionReady = false
            synchronized(cookieStore) { cookieStore.clear() }
            runOnUiThread { updateRouterStatusTag() }
        }
        return result
    }

    // All router HTTP traffic passes through the local-only API proxy.
    private fun get(path: String): Pair<Int, String> = trackAuth(routerProxy.get(path))

    private fun postForm(path: String, values: Map<String, String>): Pair<Int, String> =
        trackAuth(routerProxy.postForm(path, values))

    private fun putForm(path: String, values: Map<String, String>): Pair<Int, String> =
        trackAuth(routerProxy.putForm(path, values))

    private fun putJson(path: String, value: JSONObject): Pair<Int, String> =
        trackAuth(routerProxy.putJson(path, value))

    private fun deleteRequest(path: String): Pair<Int, String> =
        trackAuth(routerProxy.delete(path))

    private fun clientPostJson(path: String, value: JSONObject): Pair<Int, String> =
        trackAuth(routerProxy.postJson(path, value))

    private fun postEmpty(path: String): Pair<Int, String> =
        trackAuth(routerProxy.postEmpty(path))

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), Color.rgb(229, 237, 247))
        }
        elevation = dp(2).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(13) }
    }

    private fun fieldLabel(value: String) = TextView(this).apply {
        text = value
        textSize = 12f
        setTextColor(muted)
        setPadding(0, dp(9), 0, dp(2))
    }

    private fun statusLine(label: String, value: String, positive: Boolean) = TextView(this).apply {
        text = "$label: $value"
        textSize = 12f
        setTextColor(if (positive) Color.rgb(24, 130, 80) else Color.rgb(170, 90, 30))
        setPadding(0, dp(7), 0, dp(3))
    }

    private fun infoCard(title: String, message: String): LinearLayout = card().apply {
        addView(sectionTitle(title))
        addView(TextView(this@MainActivity).apply {
            text = message
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(7), 0, dp(2))
        })
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 16f
        setTypeface(null, Typeface.BOLD)
        setTextColor(navy)
    }

    private fun input(label: String, value: String, secret: Boolean = false) =
        EditText(this).apply {
            hint = label
            setText(value)
            textSize = 14f
            setSingleLine(true)
            if (secret) inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }

    private fun action(label: String, run: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.WHITE)
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(0, 145, 232), Color.rgb(27, 91, 190))
        ).apply { cornerRadius = dp(13).toFloat() }
        minHeight = dp(46)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        stateListAnimator = null
        setOnClickListener { run() }
    }

    private fun shape(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}