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
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val cookieStore = mutableListOf<Cookie>()
    private lateinit var content: LinearLayout
    private lateinit var pageTitle: TextView
    private lateinit var statusText: TextView
    private lateinit var host: EditText
    private lateinit var username: EditText
    private lateinit var password: EditText
    private var currentPage = "الرئيسية"
    private var connectionResult: TextView? = null

    private val navy = Color.rgb(18, 39, 66)
    private val blue = Color.rgb(31, 105, 190)
    private val pale = Color.rgb(241, 246, 252)
    private val ink = Color.rgb(35, 49, 66)
    private val muted = Color.rgb(112, 128, 145)

    private val client = OkHttpClient.Builder().cookieJar(object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(cookieStore) {
                cookies.forEach { cookie ->
                    cookieStore.removeAll { it.name == cookie.name }
                    cookieStore.add(cookie)
                }
            }
        }
        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            synchronized(cookieStore) { cookieStore.filter { it.expiresAt > System.currentTimeMillis() } }
    }).connectTimeout(7, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = navy
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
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
            setPadding(dp(14), dp(10), dp(14), dp(8))
            setBackgroundColor(pale)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(12))
        }
        val menuButton = TextView(this).apply {
            text = "☰"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = shape(navy, 12)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply {
                marginEnd = dp(12)
            }
        }
        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pageTitle = TextView(this).apply {
            text = "الرئيسية"
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            setTextColor(navy)
        }
        titleBox.addView(pageTitle)
        titleBox.addView(TextView(this).apply {
            text = "إدارة راوتر F@st 5866T 5G"
            textSize = 11f
            setTextColor(muted)
            setPadding(0, dp(3), 0, 0)
        })
        header.addView(menuButton)
        header.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        main.addView(header)

        val scroller = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = true
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(18))
        }
        scroller.addView(content)
        main.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(main, FrameLayout.LayoutParams(-1, -1))

        val dim = View(this).apply {
            setBackgroundColor(0x77000000.toInt())
            visibility = View.GONE
            isClickable = true
        }
        val drawerScroll = ScrollView(this).apply {
            setBackgroundColor(navy)
            visibility = View.GONE
            elevation = dp(12).toFloat()
        }
        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(22), dp(14), dp(18))
        }
        drawer.addView(TextView(this).apply {
            text = "SAGEMCOM"
            textSize = 17f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(8), 0, dp(24))
        })
        val items = listOf("الرئيسية", "الاتصال", "Wi-Fi", "الأجهزة", "4G / 5G", "الإنترنت", "الأمان", "النظام")
        items.forEach { item ->
            val entry = TextView(this).apply {
                text = item
                textSize = 15f
                gravity = Gravity.CENTER_VERTICAL
                setTextColor(Color.WHITE)
                setPadding(dp(14), dp(15), dp(14), dp(15))
                background = shape(Color.TRANSPARENT, 12)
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
        root.addView(drawerScroll, FrameLayout.LayoutParams(dp(260), -1, Gravity.RIGHT))
        setContentView(root)
    }

    private fun showPage(page: String) {
        currentPage = page
        pageTitle.text = page
        content.removeAllViews()
        when (page) {
            "الرئيسية" -> homePage()
            "الاتصال" -> connectionPage()
            "Wi-Fi" -> infoPage("إدارة الشبكة اللاسلكية", "إعداد اسم الشبكة وكلمة المرور ونطاقي 2.4GHz و5GHz وشبكة الضيوف. لم يتم تفعيل أوامر التعديل قبل التحقق من واجهة الراوتر.")
            "الأجهزة" -> hostsPage()
            "4G / 5G" -> cellularPage()
            "الإنترنت" -> infoPage("إعدادات الإنترنت", "إعداد APN وDNS ووضع الاتصال واختبار السرعة وPing. القراءة والكتابة ستُفعّل بعد التحقق من مسارات API المدعومة.")
            "الأمان" -> infoPage("الأمان والتحكم", "إعداد كلمة مرور الراوتر، التحكم في الوصول، وقواعد الحماية. لن يرسل التطبيق تغييرات غير مؤكدة.")
            "النظام" -> infoPage("النظام والصيانة", "معلومات الجهاز وإصدار Firmware وإعادة التشغيل وسجل الأحداث. أوامر الصيانة تحتاج إلى التحقق من الصلاحيات والمسارات.")
        }
    }

    private fun homePage() {
        val hero = card()
        hero.addView(TextView(this).apply {
            text = "مرحباً بك"
            textSize = 13f
            setTextColor(Color.WHITE)
        })
        hero.addView(TextView(this).apply {
            text = "لوحة إدارة الشبكة"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(5), 0, dp(3))
        })
        hero.addView(TextView(this).apply {
            text = "Sagemcom F@st 5866T 5G"
            textSize = 12f
            setTextColor(Color.rgb(220, 234, 250))
        })
        content.addView(hero)

        val status = card()
        status.addView(sectionTitle("حالة الراوتر"))
        statusText = TextView(this).apply {
            text = "لم يتم فحص الاتصال بعد"
            textSize = 14f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        }
        status.addView(statusText)
        status.addView(action("فحص الاتصال") { checkConnection() })
        status.addView(action("قياس استجابة الراوتر") { measureRouterLatency() })
        content.addView(status)

        content.addView(sectionTitle("الإدارة السريعة"))
        val groups = listOf(
            Triple("الاتصال بالراوتر", "العنوان وبيانات الحساب", "الاتصال"),
            Triple("شبكة Wi-Fi", "إعدادات الشبكة اللاسلكية", "Wi-Fi"),
            Triple("الأجهزة المتصلة", "عرض وإدارة الأجهزة", "الأجهزة"),
            Triple("4G / 5G", "الإشارة والترددات", "4G / 5G"),
            Triple("الإنترنت", "DNS وAPN والاتصال", "الإنترنت")
        )
        groups.forEach { entry ->
            val tile = card()
            tile.addView(TextView(this).apply {
                text = entry.first
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(navy)
            })
            tile.addView(TextView(this).apply {
                text = entry.second
                textSize = 12f
                setTextColor(muted)
                setPadding(0, dp(4), 0, dp(8))
            })
            tile.addView(action("فتح القسم") { showPage(entry.third) })
            content.addView(tile)
        }
        content.addView(TextView(this).apply {
            text = "ملاحظة: الواجهة جاهزة للتطوير، لكن وظائف التحكم التي لم يتم التحقق من API الخاص بها لن تظهر كأنها تعمل."
            textSize = 11f
            setTextColor(muted)
            setPadding(dp(4), dp(8), dp(4), dp(12))
        })
    }

    private fun hostsPage() {
        val panel = card()
        panel.addView(sectionTitle("الأجهزة المتصلة"))
        panel.addView(TextView(this).apply {
            text = "قراءة قائمة الأجهزة من الراوتر عبر GET /api/v1/hosts. يتم تمييز الأجهزة النشطة عن غير النشطة."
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
            text = "جارٍ تحميل قائمة الأجهزة..."
            textSize = 13f
            setTextColor(ink)
            setPadding(dp(8), dp(12), dp(8), dp(12))
        })
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val (code, body) = get("/api/v1/hosts")
                    if (code !in 200..299) throw IllegalStateException("HTTP $code: " + body.take(500))
                    val root = JSONTokener(body).nextValue()
                    val list = when (root) {
                        is JSONArray -> {
                            val first = root.optJSONObject(0)
                            first?.optJSONObject("hosts")?.optJSONArray("list")
                        }
                        is JSONObject -> root.optJSONObject("hosts")?.optJSONArray("list")
                        else -> null
                    } ?: throw IllegalStateException("الاستجابة لا تحتوي على hosts.list")
                    val devices = mutableListOf<JSONObject>()
                    for (i in 0 until list.length()) {
                        list.optJSONObject(i)?.let { devices.add(it) }
                    }
                    devices
                }
            }
            if (currentPage != "الأجهزة") return@launch
            target.removeAllViews()
            outcome.onSuccess { devices ->
                val active = devices.count { it.optBoolean("active", false) }
                val summary = card()
                summary.addView(TextView(this@MainActivity).apply {
                    text = "إجمالي الأجهزة: ${devices.size}    نشطة: $active    غير نشطة: ${devices.size - active}"
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(navy)
                })
                target.addView(summary)
                if (devices.isEmpty()) {
                    target.addView(TextView(this@MainActivity).apply {
                        text = "لم يعرض الراوتر أي أجهزة."
                        setTextColor(muted)
                    })
                }
                devices.forEach { device ->
                    val name = device.optString("hostname").ifBlank { "جهاز بدون اسم" }
                    val ip = device.optString("ipaddress").ifBlank { "غير متاح" }
                    val mac = device.optString("macaddress").ifBlank { "غير متاح" }
                    val link = device.optString("link").ifBlank { "غير معروف" }
                    val band = device.opt("wireless")?.let {
                        if (it is JSONObject) it.optString("band", "") else ""
                    }.orEmpty()
                    val isActive = device.optBoolean("active", false)
                    val item = card()
                    item.addView(TextView(this@MainActivity).apply {
                        text = name
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(navy)
                    })
                    item.addView(TextView(this@MainActivity).apply {
                        text = (if (isActive) "● متصل الآن" else "○ غير نشط") +
                            "    •    $link" + if (band.isNotBlank()) "    •    نطاق $band" else ""
                        textSize = 12f
                        setTextColor(if (isActive) Color.rgb(24, 130, 80) else muted)
                        setPadding(0, dp(5), 0, dp(7))
                    })
                    item.addView(TextView(this@MainActivity).apply {
                        text = "IP: $ip\nMAC: $mac"
                        textSize = 12f
                        setTextColor(ink)
                    })
                    target.addView(item)
                }
                target.addView(TextView(this@MainActivity).apply {
                    text = "ملاحظة: هذه الصفحة للقراءة فقط حالياً. لم يتم تفعيل الحظر قبل التحقق من أمر الحظر الصحيح."
                    textSize = 11f
                    setTextColor(muted)
                    setPadding(dp(4), dp(4), dp(4), dp(12))
                })
            }.onFailure { error ->
                target.addView(TextView(this@MainActivity).apply {
                    text = "تعذر تحميل الأجهزة: ${error.message}\nتأكد من اتصال الهاتف بالراوتر ومن تسجيل الدخول في التطبيق."
                    textSize = 13f
                    setTextColor(Color.rgb(170, 55, 55))
                    setPadding(dp(8), dp(12), dp(8), dp(12))
                })
            }
        }
    }

    private fun cellularPage() {
        val c = card()
        c.addView(sectionTitle("معلومات شبكة الهاتف"))
        c.addView(TextView(this).apply {
            text = "قراءة نوع الشبكة وواجهات LTE و5G وأوضاع البحث من واجهات الراوتر المعروفة."
            textSize = 13f
            setTextColor(muted)
            setPadding(0, dp(4), 0, dp(12))
        })
        c.addView(action("قراءة معلومات 4G و5G") { readNetwork() })
        content.addView(c)
        val note = card()
        note.addView(sectionTitle("التحكم بالترددات"))
        note.addView(TextView(this).apply {
            text = "قفل الترددات ودمجها يحتاجان إلى مسارات وأوامر موثقة لهذا الإصدار من الراوتر. لن نعرض مفاتيح تشغيل وهمية أو نغيّر إعدادات الشبكة بالتخمين."
            textSize = 13f
            setTextColor(ink)
        })
        content.addView(note)
    }

    private fun infoPage(title: String, description: String) {
        val c = card()
        c.addView(sectionTitle(title))
        c.addView(TextView(this).apply {
            text = description
            textSize = 14f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(12))
        })
        content.addView(c)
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
        val savedHost = if (::host.isInitialized) host.text.toString() else "http://192.168.1.1"
        val savedUsername = if (::username.isInitialized) username.text.toString() else "admin"
        val savedPassword = if (::password.isInitialized) password.text.toString() else ""
        host = input("عنوان الراوتر", savedHost)
        username = input("اسم المستخدم", savedUsername)
        password = input("كلمة المرور", savedPassword, true)
        settings.addView(host)
        settings.addView(username)
        settings.addView(password)
        settings.addView(action("فحص اتصال الراوتر") { checkConnection() })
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
            text = "فحص الاتصال لا يعني تسجيل الدخول. واجهات الراوتر أعادت سابقاً HTTP 401 وHTTP 429؛ لذلك التطبيق لا يكرر محاولات الدخول تلقائياً ولا يخاطر بحظر الحساب."
            textSize = 13f
            setTextColor(ink)
        })
        content.addView(warning)
    }

    private fun checkConnection() {
        statusTextSafe("جارٍ فحص الاتصال...")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (code, body) = get("/api/v1/authenticated")
                    "فحص المصادقة\nHTTP " + code + "\n" + body
                }.getOrElse { "تعذر الاتصال: " + it.message }
            }
            statusTextSafe(result)
            if (currentPage == "الرئيسية" && ::statusText.isInitialized) statusText.text = result
            if (currentPage == "الاتصال") connectionResult?.text = result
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
                        get("/api/v1/authenticated")
                        val elapsed = (System.nanoTime() - start) / 1_000_000
                        samples.add(elapsed)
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

    private fun readNetwork() {
        val resultView = TextView(this).apply {
            text = "جارٍ قراءة بيانات الشبكة..."
            textSize = 13f
            setTextColor(ink)
            setPadding(dp(10), dp(12), dp(10), dp(12))
        }
        content.addView(resultView)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val paths = listOf(
                    "/api/v1/cellular/network_type",
                    "/api/v1/cellular/interface",
                    "/api/v1/cellular/interface_5g",
                    "/api/v1/cellular/interface/network_mode",
                    "/api/v1/cellular/interface/network_search_mode",
                    "/api/v1/cellular/interface/rssi",
                    "/api/v1/cellular/interface_5g/rssi"
                )
                buildString {
                    paths.forEach { path ->
                        append("\n--- ").append(path).append(" ---\n")
                        try {
                            val (code, body) = get(path)
                            append("HTTP ").append(code).append("\n")
                            append(formatResponse(body)).append("\n")
                        } catch (error: Exception) {
                            append("خطأ: ").append(error.message).append("\n")
                        }
                    }
                }
            }
            resultView.text = summarizeNetwork(result)
        }
    }

    private fun formatResponse(raw: String): String {
        return try {
            val value = JSONTokener(raw).nextValue()
            val lines = mutableListOf<String>()
            fun walk(item: Any?, prefix: String, depth: Int) {
                if (depth > 5 || lines.size >= 70) return
                when (item) {
                    is JSONObject -> {
                        val keys = item.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            walk(item.opt(key), if (prefix.isBlank()) key else "$prefix.$key", depth + 1)
                        }
                    }
                    is JSONArray -> {
                        for (i in 0 until minOf(item.length(), 20)) {
                            walk(item.opt(i), "$prefix[$i]", depth + 1)
                        }
                    }
                    JSONObject.NULL -> lines.add("$prefix: —")
                    null -> lines.add("$prefix: —")
                    else -> lines.add("$prefix: $item")
                }
            }
            walk(value, "", 0)
            if (lines.isEmpty()) raw.take(1800) else lines.joinToString("\n")
        } catch (_: Exception) {
            raw.take(1800).ifBlank { "لا توجد بيانات في الاستجابة." }
        }
    }


    private fun summarizeNetwork(raw: String): String {
        val lines = raw.lines()
        val aliases = linkedMapOf(
            "نوع الشبكة" to listOf("network_type", "networktype", "rat"),
            "RSSI" to listOf("rssi"),
            "RSRP" to listOf("rsrp"),
            "RSRQ" to listOf("rsrq"),
            "SINR" to listOf("sinr", "snr"),
            "PCI" to listOf("pci"),
            "النطاق / Band" to listOf("bandinfo", "band", "frequency_band"),
            "التردد" to listOf("earfcn", "arfcn", "frequency")
        )
        val output = StringBuilder("ملخص حالة الشبكة\\n\\n")
        aliases.forEach { (label, keys) ->
            val matches = lines.mapNotNull { line ->
                val split = line.split(":", limit = 2)
                if (split.size != 2) null
                else {
                    val key = split[0].substringAfterLast('.').substringAfterLast('[').lowercase()
                    if (keys.any { key == it || key.contains(it) }) split[1].trim() else null
                }
            }.distinct()
            if (matches.isNotEmpty()) {
                val usable = matches.filterNot { value ->
                    val normalized = value.trim().trim('"').lowercase()
                    normalized in setOf("-117", "-140", "-20", "unknown", "n/a", "null", "—", "")
                }
                if (usable.isEmpty()) {
                    output.append(label).append(": غير متاح / قيمة افتراضية من الراوتر\\n")
                } else {
                    output.append(label).append(": ").append(usable.joinToString(" / ")).append(System.lineSeparator())
                }
            }
        }
        if (output.toString() == "ملخص حالة الشبكة\n\n") {
            output.append("لم أتمكن من تمييز حقول الإشارة في الاستجابة. راجع التفاصيل أدناه.\n")
        }
        output.append("\nالتفاصيل الخام من الراوتر\n")
        output.append(raw.take(9000))
        return output.toString()
    }

    private fun statusTextSafe(value: String) {
        if (::statusText.isInitialized) statusText.text = value
    }

    private fun base(): String =
        if (::host.isInitialized) host.text.toString().trim().trimEnd('/').ifBlank { "http://192.168.1.1" } else "http://192.168.1.1"

    private fun get(path: String): Pair<Int, String> {
        val request = Request.Builder().url(base() + path)
            .header("Accept", "application/json").get().build()
        client.newCall(request).execute().use { response ->
            return response.code to response.body?.string().orEmpty()
        }
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(14), dp(14), dp(14))
        background = shape(Color.WHITE, 18)
        elevation = dp(2).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(12)
        }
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
            if (secret) inputType = android.text.InputType.TYPE_CLASS_TEXT
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }

    private fun action(label: String, run: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        setTextColor(Color.WHITE)
        background = shape(blue, 12)
        setPadding(dp(10), dp(3), dp(10), dp(3))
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