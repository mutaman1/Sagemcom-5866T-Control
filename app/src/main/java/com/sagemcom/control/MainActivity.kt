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
    @Volatile private var routerSessionReady = false
    private val loginInProgress = AtomicBoolean(false)
    private var connectionResult: TextView? = null

    private val navy = Color.rgb(18, 39, 66)
    private val blue = Color.rgb(31, 105, 190)
    private val pale = Color.rgb(241, 246, 252)
    private val ink = Color.rgb(35, 49, 66)
    private val muted = Color.rgb(112, 128, 145)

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
            "Wi-Fi" -> wifiPage()
            "الأجهزة" -> hostsPage()
            "4G / 5G" -> cellularPage()
            "الإنترنت" -> internetPage()
            "الأمان" -> securityPage()
            "النظام" -> systemPage()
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
                val active = devices.count { isDeviceActive(it) }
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
                    val isActive = isDeviceActive(device)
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

    // Router firmware may omit an explicit "active" flag and expose only DHCP lease time.
    private fun isDeviceActive(device: JSONObject): Boolean {
        val active = device.opt("active")
        if (active != null && active != JSONObject.NULL) {
            when (active) {
                is Boolean -> return active
                is Number -> return active.toInt() != 0
                is String -> when (active.trim().lowercase()) {
                    "true", "1", "yes", "connected", "online", "active" -> return true
                    "false", "0", "no", "disconnected", "offline", "inactive" -> return false
                }
            }
        }

        val status = device.optString("status", "").trim().lowercase()
        if (status in setOf("connected", "online", "active")) return true
        if (status in setOf("disconnected", "offline", "inactive")) return false

        val leaseValue = device.opt("lease")
        val leaseSeconds = when (leaseValue) {
            is Number -> leaseValue.toLong()
            is String -> leaseValue.trim().toLongOrNull()
            else -> null
        }
        return leaseSeconds != null && leaseSeconds > 0L
    }

    private fun cellularPage() {
        val intro = card()
        intro.addView(sectionTitle("شبكة الهاتف 4G / 5G"))
        intro.addView(TextView(this).apply {
            text = "قراءة مباشرة من واجهات Sagemcom. اضغط تحديث لجلب نوع الشبكة والإشارة والواجهات المتاحة."
            textSize = 13f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(10))
        })
        val result = TextView(this).apply {
            text = "لم يتم جلب بيانات الشبكة بعد."
            textSize = 13f
            setTextColor(ink)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        intro.addView(action("تحديث بيانات 4G / 5G") {
            result.text = "جارٍ الاتصال بالراوتر وقراءة بيانات الشبكة..."
            scope.launch {
                val value = withContext(Dispatchers.IO) {
                    val paths = listOf(
                        "/api/v1/device/features",
                        "/api/v1/cellular/network_type",
                        "/api/v1/cellular/interface",
                        "/api/v1/cellular/interface_5g",
                        "/api/v1/cellular/interface/network_mode",
                        "/api/v1/cellular/interface/network_search_mode",
                        "/api/v1/cellular/interface/rssi",
                        "/api/v1/cellular/interface_5g/rssi"
                    )
                    buildString {
                        paths.forEach { p ->
                            append("\n").append(p).append("\\n")
                            try {
                                val (code, body) = get(p)
                                append("HTTP ").append(code).append("\\n")
                                append(formatResponse(body)).append("\\n")
                            } catch (e: Exception) {
                                append("تعذر القراءة: ").append(e.message).append("\\n")
                            }
                        }
                    }
                }
                if (currentPage == "4G / 5G") result.text = summarizeNetwork(value)
            }
        })
        intro.addView(result)
        content.addView(intro)

        val modeCard = card()
        modeCard.addView(sectionTitle("وضع الشبكة (API رسمي من الراوتر)"))
        modeCard.addView(TextView(this).apply {
            text = "هذه الخيارات تغيّر وضع الاتصال العام فقط، ولا تقفل نطاق LTE بعينه ولا تضمن تشغيل 5G أو CA."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(8))
        })
        val networkModeOptions = arrayOf("Auto", "Disable 5G/4G", "4G only")
        val searchModeOptions = arrayOf("Auto", "Manual")
        modeCard.addView(fieldLabel("وضع الشبكة"))
        val networkModeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, networkModeOptions)
        }
        modeCard.addView(networkModeSpinner)
        modeCard.addView(fieldLabel("طريقة البحث عن الشبكة"))
        val searchModeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, searchModeOptions)
        }
        modeCard.addView(searchModeSpinner)
        val modeStatus = TextView(this).apply {
            text = "اضغط قراءة الإعدادات بعد تسجيل الدخول."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        }
        modeCard.addView(action("قراءة أوضاع الشبكة الحالية") {
            if (!routerSessionReady) {
                modeStatus.text = "سجّل الدخول إلى الراوتر أولاً."
            } else {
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
                            val mode = when (modeRoot) {
                                is JSONObject -> modeRoot.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_mode", "Auto")
                                is JSONArray -> modeRoot.optJSONObject(0)?.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_mode", "Auto")
                                else -> "Auto"
                            } ?: "Auto"
                            val search = when (searchRoot) {
                                is JSONObject -> searchRoot.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_search_mode", "Auto")
                                is JSONArray -> searchRoot.optJSONObject(0)?.optJSONObject("cellular")?.optJSONObject("interface")?.optString("network_search_mode", "Auto")
                                else -> "Auto"
                            } ?: "Auto"
                            mode to search
                        }
                    }
                    if (currentPage == "4G / 5G") {
                        result.onSuccess { (mode, search) ->
                            networkModeSpinner.setSelection(networkModeOptions.indexOf(mode).coerceAtLeast(0))
                            searchModeSpinner.setSelection(searchModeOptions.indexOf(search).coerceAtLeast(0))
                            modeStatus.text = "القيم الحالية: network_mode=$mode | network_search_mode=$search"
                        }.onFailure { modeStatus.text = "تعذر القراءة: ${it.message}" }
                    }
                }
            }
        })
        modeCard.addView(action("حفظ وضع الشبكة") {
            if (!routerSessionReady) {
                modeStatus.text = "سجّل الدخول إلى الراوتر أولاً."
            } else {
                val selectedMode = networkModeOptions[networkModeSpinner.selectedItemPosition]
                val selectedSearch = searchModeOptions[searchModeSpinner.selectedItemPosition]
                modeStatus.text = "جارٍ تطبيق الإعدادات..."
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val (modeCode, modeBody) = putJson(
                                "/api/v1/cellular/interface/network_mode",
                                JSONObject().put("mode", selectedMode)
                            )
                            if (modeCode !in 200..299) error("رفض وضع الشبكة: HTTP $modeCode - ${modeBody.take(300)}")
                            val (searchCode, searchBody) = putJson(
                                "/api/v1/cellular/interface/network_search_mode",
                                JSONObject().put("network_search_mode", selectedSearch)
                            )
                            if (searchCode !in 200..299) error("رفض طريقة البحث: HTTP $searchCode - ${searchBody.take(300)}")
                            "تم إرسال وضعي الشبكة والبحث. أعد القراءة للتأكد من القيم."
                        }
                    }
                    if (currentPage == "4G / 5G") modeStatus.text = result.getOrElse { "فشل الحفظ: ${it.message}" }
                }
            }
        })
        modeCard.addView(modeStatus)
        content.addView(modeCard)

        val bands = card()
        bands.addView(sectionTitle("الترددات والنطاقات"))
        bands.addView(TextView(this).apply {
            text = "سيظهر هنا Band وEARFCN/NR-ARFCN وPCI وعرض النطاق إذا أرسلها الراوتر ضمن بيانات الواجهة. لا توجد حتى الآن استجابة موثقة تسمح بتغيير Band أو قفله بأمان."
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        })
        bands.addView(TextView(this).apply {
            text = "قفل الترددات يحتاج معرفة أمر الكتابة الفعلي في Firmware هذا الراوتر. الفحص التالي يقرأ واجهات النطاق فقط ولا يغير أي إعداد."
            textSize = 12f
            setTextColor(Color.rgb(170, 90, 30))
        })
        bands.addView(TextView(this).apply {
            text = "لم نثبت وجود واجهة قراءة أو كتابة لهذه الإعدادات في Firmware SGJy100058. لن نرسل مسارات تخمينية؛ إذا كشف الراوتر إعداداً رسمياً فسنربطه بعد التحقق."
            textSize = 12f
            setTextColor(Color.rgb(170, 90, 30))
            setPadding(0, dp(8), 0, dp(4))
        })
        content.addView(bands)

        val ca = card()
        ca.addView(sectionTitle("دمج الترددات (CA)"))
        ca.addView(TextView(this).apply {
            text = "هذا القسم يقرأ حالة المودم من الواجهات المؤكدة فقط. سيعرض بيانات الخلايا الثانوية أو حالة CA إذا كان Firmware يكشفها. تفعيل 5G في قائمة الميزات لا يعني أن CA يعمل الآن."
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(8))
        })
        ca.addView(statusLine("ميزة 5G", "معلنة في device/features؛ اتصال 5G الفعلي يحتاج قراءة الواجهة", true))
        ca.addView(statusLine("حالة CA", "غير مؤكدة حالياً؛ بيانات الواجهة السابقة لم تثبت وجود خلايا ثانوية", false))
        ca.addView(action("قراءة حالة CA والخلايا من المودم") {
            probeRouterApis("تشخيص CA من الواجهات المؤكدة", listOf(
                "/api/v1/device/features",
                "/api/v1/cellular/network_type",
                "/api/v1/cellular/interface",
                "/api/v1/cellular/interface_5g"
            ))
        })
        ca.addView(TextView(this).apply {
            text = "الإجبار اليدوي لدمج نطاقات غير متاح بعد: لم نعثر على أمر كتابة موثق لهذا الإصدار. اختيار نطاقات مفضلة لا يضمن أن شبكة Asiacell ستفعّل تركيبة CA؛ ذلك يعتمد أيضاً على دعم المودم والمحطة والتوليفة المتاحة."
            textSize = 12f
            setTextColor(Color.rgb(170, 90, 30))
            setPadding(0, dp(8), 0, 0)
        })
        content.addView(ca)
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
                        if (pair.first !in 200..299) error("HTTP " + pair.first + ": " + pair.second.take(300))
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
        content.addView(infoCard("لماذا لا يوجد زر حفظ؟", "ملفات الواجهة تشير إلى حفظ بعض إعدادات Wi-Fi عبر XPath القديم، وليس عبر REST الذي تستخدمه هذه النسخة. لن نفعّل تغيير SSID أو كلمة المرور أو القناة حتى نثبت واجهة الكتابة الفعلية لتجنب فقدان الاتصال."))
        content.addView(infoCard("شبكة الضيوف وWPS", "المسارات موجودة في ملفات الواجهة، لكن لم يتم التحقق من استجابة هذه الوظائف على الراوتر؛ ستضاف بعد اختبارها."))
    }
    private fun internetPage() {
        content.addView(sectionTitle("إعدادات الإنترنت"))
        val wan = card()
        wan.addView(sectionTitle("اتصال الإنترنت"))
        wan.addView(statusLine("حالة الاتصال", "تُقرأ من واجهة الراوتر بعد توثيق endpoint الخاص بها", false))
        wan.addView(fieldLabel("نوع الاتصال"))
        wan.addView(input("تلقائي / LTE / 5G", ""))
        wan.addView(fieldLabel("اسم نقطة الوصول APN"))
        wan.addView(input("مثال: internet", ""))
        wan.addView(fieldLabel("اسم المستخدم APN"))
        wan.addView(input("اسم المستخدم (إن وجد)", ""))
        wan.addView(fieldLabel("كلمة مرور APN"))
        wan.addView(input("كلمة المرور (إن وجدت)", "", true))
        wan.addView(statusLine("تطبيق إعدادات APN", "غير مفعّل قبل توثيق طلب الكتابة", false))
        content.addView(wan)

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
                    val (code, body) = get("/api/v1/cellular/access_point/")
                    if (code !in 200..299) error("HTTP $code: ${body.take(400)}")
                    formatResponse(body)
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
            if (nameValue.isBlank()) { apnResult.text = "أدخل اسم APN."; return@action }
            if (apnProxyPort.text.isNotBlank() && portValue !in 1..65535) {
                apnResult.text = "منفذ Proxy يجب أن يكون بين 1 و65535."; return@action
            }
            android.app.AlertDialog.Builder(this)
                .setTitle("تأكيد إضافة APN")
                .setMessage("سيتم إضافة ملف APN باسم $nameValue. لن يتم تفعيل الملف تلقائياً.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("إضافة") { _, _ ->
                    apnResult.text = "جارٍ إضافة ملف APN..."
                    scope.launch {
                        val message = withContext(Dispatchers.IO) { runCatching {
                            val payload = JSONObject()
                                .put("enable", true)
                                .put("apn", nameValue)
                                .put("username", userValue)
                                .put("password", passValue)
                                .put("proxy", proxyValue)
                                .put("proxyPort", portValue)
                            val (code, body) = clientPostJson("/api/v1/cellular/access_point/", payload)
                            if (code !in 200..299) error("HTTP $code: ${body.take(400)}")
                            "قبل الراوتر إضافة ملف APN (HTTP $code). استخدم قراءة APN للتحقق من ظهوره."
                        }.getOrElse { "فشلت إضافة APN: ${it.message}" } }
                        if (currentPage == "الإنترنت") apnResult.text = message
                    }
                }.show()
        })
        apn.addView(apnResult)
        content.addView(apn)

        val dns = card()
        dns.addView(sectionTitle("خوادم DNS — IPv4"))
        dns.addView(TextView(this).apply { text = "قراءة وحفظ DNS عبر واجهة الراوتر الموثقة. غيّر الإعداد فقط إذا كنت تعرف عناوين الخوادم المطلوبة."; textSize = 12f; setTextColor(muted); setPadding(0, dp(6), 0, dp(8)) })
        val dnsEnabled = Switch(this).apply { text = "استخدام DNS يدوي"; setTextColor(ink); textSize = 14f }
        dns.addView(dnsEnabled)
        dns.addView(fieldLabel("DNS الأساسي IPv4"))
        val primaryDns = input("مثال: 1.1.1.1", "")
        dns.addView(primaryDns)
        dns.addView(fieldLabel("DNS الثانوي IPv4"))
        val secondaryDns = input("مثال: 8.8.8.8", "")
        dns.addView(secondaryDns)
        val dnsResult = TextView(this).apply { text = "لم تتم قراءة الإعدادات بعد."; textSize = 12f; setTextColor(muted); setPadding(0, dp(8), 0, dp(6)) }
        dns.addView(action("قراءة DNS الحالي") {
            if (!routerSessionReady) { dnsResult.text = "سجّل الدخول أولاً من قسم الاتصال."; return@action }
            dnsResult.text = "جارٍ قراءة DNS..."
            scope.launch {
                val outcome = withContext(Dispatchers.IO) { runCatching {
                    val pair = get("/api/v1/dns/ipv4")
                    if (pair.first !in 200..299) error("HTTP " + pair.first + ": " + pair.second.take(300))
                    val root = JSONTokener(pair.second).nextValue()
                    val first = if (root is JSONArray) root.optJSONObject(0) else root as? JSONObject
                    val staticDns = first?.optJSONObject("DNS")?.optJSONArray("static")?.optJSONObject(0) ?: error("DNS.static غير موجود")
                    val enabled = staticDns.optString("enable").equals("true", true) || staticDns.optString("enable") == "1"
                    Triple(enabled, staticDns.optString("primary", ""), staticDns.optString("secondary", ""))
                } }
                if (currentPage == "الإنترنت") outcome.onSuccess { v -> dnsEnabled.isChecked = v.first; primaryDns.setText(v.second); secondaryDns.setText(v.third); dnsResult.text = if (v.first) "DNS اليدوي مفعّل." else "DNS اليدوي متوقف؛ الراوتر يستخدم DNS المزود." }
                    .onFailure { e -> dnsResult.text = "فشلت القراءة: " + (e.message ?: "خطأ") }
            }
        })
        dns.addView(action("حفظ DNS") {
            if (!routerSessionReady) { dnsResult.text = "سجّل الدخول أولاً."; return@action }
            val p4 = primaryDns.text.toString().trim()
            val s4 = secondaryDns.text.toString().trim()
            fun validIpv4(v: String): Boolean {
                val parts = v.split(".")
                return parts.size == 4 && parts.all { part -> val n = part.toIntOrNull(); n != null && n in 0..255 && part.isNotEmpty() && (part.length == 1 || !part.startsWith("0")) }
            }
            if (dnsEnabled.isChecked && (!validIpv4(p4) || !validIpv4(s4))) { dnsResult.text = "أدخل عنواني IPv4 صحيحين."; return@action }
            android.app.AlertDialog.Builder(this).setTitle("تأكيد تغيير DNS")
                .setMessage(if (dnsEnabled.isChecked) "سيتم تطبيق خادمي DNS المدخلين. قد يؤدي إدخال عناوين خاطئة إلى تعذر فتح المواقع." else "سيتم إيقاف DNS اليدوي والعودة إلى DNS المزود.")
                .setNegativeButton("إلغاء", null).setPositiveButton("تأكيد") { _, _ ->
                    dnsResult.text = "جارٍ حفظ الإعداد..."
                    scope.launch {
                        val message = withContext(Dispatchers.IO) { runCatching {
                            val payload = JSONObject().put("enable", if (dnsEnabled.isChecked) 1 else 0).put("primary", p4).put("secondary", s4)
                            val pair = putJson("/api/v1/dns/ipv4", payload)
                            if (pair.first !in 200..299) error("HTTP " + pair.first + ": " + pair.second.take(300))
                            "قبل الراوتر طلب الحفظ (HTTP " + pair.first + "). اضغط قراءة DNS للتأكد من القيم."
                        }.getOrElse { "فشل الحفظ: " + (it.message ?: "خطأ غير معروف") } }
                        if (currentPage == "الإنترنت") dnsResult.text = message
                    }
                }.show()
        })
        dns.addView(dnsResult)
        content.addView(dns)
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

    private fun securityPage() {
        content.addView(sectionTitle("الأمان وإدارة الوصول"))
        val devices = card()
        devices.addView(sectionTitle("الأجهزة المتصلة"))
        devices.addView(TextView(this).apply {
            text = "اعرض أسماء الأجهزة وعناوين IP وMAC وحالة الاتصال من قائمة الأجهزة. الحظر الفعلي يحتاج طلب API موثقاً."
            textSize = 13f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(10))
        })
        devices.addView(action("عرض الأجهزة المتصلة") { showPage("الأجهزة") })
        devices.addView(statusLine("حظر جهاز / فك الحظر", "غير مفعّل: أمر الحظر غير موثق", false))
        devices.addView(TextView(this).apply {
            text = "لم يتم تأكيد واجهة حظر الأجهزة في هذا الإصدار. الحظر وفك الحظر غير مفعّلين حتى نلتقط طلباً رسمياً من صفحة الراوتر."
            textSize = 12f
            setTextColor(Color.rgb(170, 90, 30))
            setPadding(0, dp(8), 0, dp(4))
        })
        content.addView(devices)

        // MAC ACL endpoints and payloads are defined by this firmware's own GUI service.
        val acl = card()
        acl.addView(sectionTitle("حظر الأجهزة عبر عنوان MAC"))
        acl.addView(TextView(this).apply {
            text = "يعرض قواعد ACL من الراوتر. زر الحظر يضيف عنوان MAC إلى القائمة السوداء ثم يفعّل وضع BLACKLIST. لن يفعّل وضع السماح فقط (WHITELIST) حتى لا تفقد الوصول إلى الشبكة."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(8))
        })
        acl.addView(fieldLabel("اسم الجهاز (اختياري)"))
        val aclDevice = input("مثال: هاتف", "")
        acl.addView(aclDevice)
        acl.addView(fieldLabel("عنوان MAC"))
        val aclMac = input("AA:BB:CC:DD:EE:FF", "")
        acl.addView(aclMac)
        val aclStatus = TextView(this).apply {
            text = "لم تتم قراءة قائمة الحظر بعد."
            textSize = 12f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(6))
        }
        val aclList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        acl.addView(action("قراءة قواعد الحظر") {
            if (!routerSessionReady) { aclStatus.text = "سجّل الدخول أولاً."; return@action }
            aclStatus.text = "جارٍ قراءة قواعد ACL..."
            scope.launch {
                val outcome = withContext(Dispatchers.IO) { runCatching {
                    val (code, body) = get("/api/v1/wireless/acl")
                    if (code !in 200..299) error("HTTP $code: ${body.take(400)}")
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
                        row.addView(action("حذف هذه القاعدة") {
                            if (id.isBlank()) { aclStatus.text = "لم يرسل الراوتر معرّف القاعدة."; return@action }
                            android.app.AlertDialog.Builder(this@MainActivity)
                                .setTitle("حذف قاعدة MAC")
                                .setMessage("هل تريد حذف قاعدة $mac؟")
                                .setNegativeButton("إلغاء", null)
                                .setPositiveButton("حذف") { _, _ ->
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { runCatching {
                                            val (deleteCode, deleteBody) = deleteRequest("/api/v1/wireless/acl/rules/$id")
                                            if (deleteCode !in 200..299) error("HTTP $deleteCode: ${deleteBody.take(300)}")
                                            "تم حذف القاعدة. أعد قراءة القائمة للتحقق."
                                        }.getOrElse { "فشل الحذف: ${it.message}" } }
                                        if (currentPage == "الأمان") aclStatus.text = result
                                    }
                                }.show()
                        })
                        aclList.addView(row)
                    }
                }.onFailure { aclStatus.text = "تعذرت قراءة ACL: ${it.message}" }
            }
        })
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
                            val rule = JSONObject().put("enable", true).put("device", name).put("macaddress", mac)
                            val (addCode, addBody) = clientPostJson("/api/v1/wireless/acl/rules", rule)
                            if (addCode !in 200..299) error("فشل إضافة القاعدة: HTTP $addCode: ${addBody.take(300)}")
                            val (modeCode, modeBody) = putJson("/api/v1/wireless/acl", JSONObject().put("enable", -1))
                            if (modeCode !in 200..299) {
                                error("أضيفت القاعدة لكن تعذر تفعيل BLACKLIST: HTTP $modeCode: ${modeBody.take(300)}")
                            }
                            "تم إرسال قاعدة الحظر وتفعيل BLACKLIST. أعد قراءة القواعد للتأكد."
                        }.getOrElse { "تعذر إكمال الحظر: ${it.message}" } }
                        if (currentPage == "الأمان") aclStatus.text = result
                    }
                }.show()
        })
        acl.addView(aclStatus)
        acl.addView(aclList)
        content.addView(acl)

        val access = card()
        access.addView(sectionTitle("حماية لوحة الإدارة"))
        access.addView(fieldLabel("اسم مستخدم الإدارة"))
        access.addView(input("admin", "admin"))
        access.addView(fieldLabel("كلمة مرور الإدارة الجديدة"))
        access.addView(input("كلمة مرور جديدة", "", true))
        access.addView(fieldLabel("تأكيد كلمة المرور"))
        access.addView(input("أعد إدخال كلمة المرور", "", true))
        access.addView(statusLine("تغيير بيانات الإدارة", "غير مفعّل لتجنب تغيير غير قابل للاسترجاع", false))
        content.addView(access)

        val firewall = card()
        firewall.addView(sectionTitle("خيارات الحماية"))
        firewall.addView(statusLine("جدار الحماية", "حالة الراوتر غير مقروءة بعد", false))
        firewall.addView(statusLine("قائمة السماح / الحظر MAC", "تحتاج API موثقاً", false))
        firewall.addView(statusLine("WPS", "تحتاج API موثقاً", false))
        firewall.addView(statusLine("العزل بين الأجهزة", "تحتاج API موثقاً", false))
        content.addView(firewall)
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
                            "رفض الراوتر المحاولة مؤقتاً (HTTP 429). لا تعاود المحاولة الآن؛ انتظر انتهاء الحظر."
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
                            "فشل تسجيل الدخول: HTTP $code - " + body.take(300)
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
                    } else "رفض الراوتر الأمر: HTTP $code - " + body.take(300)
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
                    val (code, body) = get("/api/v1/authenticated")
                    "فحص المصادقة\nHTTP " + code + "\n" + body
                }.getOrElse { "تعذر الاتصال: " + it.message }
            }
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
                    val config = JSONObject()
                        .put("host", target)
                        .put("numberOfRepetitions", count)
                        .put("interface", "WAN")
                    val (configCode, configBody) = putJson("/api/v1/internet_utilities/ping_config", config)
                    if (configCode !in 200..299) {
                        throw IllegalStateException("رفض إعداد Ping: HTTP $configCode - " + configBody.take(400))
                    }
                    val (startCode, startBody) = putJson(
                        "/api/v1/internet_utilities/ping",
                        JSONObject().put("requested", true)
                    )
                    if (startCode !in 200..299) {
                        throw IllegalStateException("تعذر بدء Ping: HTTP $startCode - " + startBody.take(400))
                    }
                    var lastBody = ""
                    repeat(60) {
                        val (readCode, body) = get("/api/v1/internet_utilities/ping")
                        lastBody = body
                        if (readCode !in 200..299) {
                            throw IllegalStateException("تعذر قراءة نتيجة Ping: HTTP $readCode - " + body.take(300))
                        }
                        val root = JSONTokener(body).nextValue()
                        val first = when (root) {
                            is JSONArray -> root.optJSONObject(0)
                            is JSONObject -> root
                            else -> null
                        }
                        val state = first?.optString("diagnosticsState", "").orEmpty()
                        if (state.equals("completed", true) || state.equals("complete", true)) {
                            return@runCatching formatResponse(body)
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
                    val config = JSONObject()
                        .put("host", target)
                        .put("maxHopCount", hops)
                        .put("interface", "WAN")
                    val (configCode, configBody) = putJson("/api/v1/internet_utilities/traceroute_config", config)
                    if (configCode !in 200..299) {
                        throw IllegalStateException("رفض إعداد Traceroute: HTTP $configCode - " + configBody.take(400))
                    }
                    val (startCode, startBody) = putJson(
                        "/api/v1/internet_utilities/traceroute",
                        JSONObject().put("requested", true)
                    )
                    if (startCode !in 200..299) {
                        throw IllegalStateException("تعذر بدء Traceroute: HTTP $startCode - " + startBody.take(400))
                    }
                    var lastBody = ""
                    repeat(60) {
                        val (readCode, body) = get("/api/v1/internet_utilities/traceroute")
                        lastBody = body
                        if (readCode !in 200..299) {
                            throw IllegalStateException("تعذر قراءة نتيجة Traceroute: HTTP $readCode - " + body.take(300))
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
                            return@runCatching lines.joinToString("\\n")
                        }
                        if (state.contains("error", true) || state.contains("cancel", true)) {
                            throw IllegalStateException("انتهى Traceroute بحالة $state: " + formatResponse(body).take(700))
                        }
                        Thread.sleep(1000)
                    }
                    throw IllegalStateException("انتهت مهلة انتظار Traceroute. آخر استجابة:\\n" + formatResponse(lastBody).take(900))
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

    // Safe, read-only endpoint checks. These requests never modify router settings.
    private fun probeRouterApis(title: String, paths: List<String>) {
        val output = TextView(this).apply {
            text = "جارٍ فحص واجهات القراءة فقط..."
            textSize = 12f
            setTextColor(ink)
            setPadding(dp(10), dp(12), dp(10), dp(12))
        }
        val panel = card().apply {
            addView(sectionTitle(title))
            addView(output)
        }
        content.addView(panel)
        scope.launch {
            val report = withContext(Dispatchers.IO) {
                buildString {
                    paths.forEach { path ->
                        append("\n--- ").append(path).append(" ---\n")
                        try {
                            val (code, body) = get(path)
                            append("HTTP ").append(code).append("\\n")
                            append(formatResponse(body).take(1400)).append("\\n")
                        } catch (error: Exception) {
                            append("خطأ اتصال: ").append(error.message).append("\\n")
                        }
                    }
                }
            }
            output.text = report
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
                    "/api/v1/device/features",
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
            "معلومة النطاق (كما أرسلها الراوتر)" to listOf("bandinfo"),
            "التردد / EARFCN أو NR-ARFCN" to listOf("earfcn", "arfcn", "nr_arfcn", "frequency"),
            "حالة تجميع LTE (CA)" to listOf("caactive", "ca_active", "ltecamode"),
            "خلية التجميع الثانوية" to listOf("scc1bandinfo", "scc2bandinfo"),
            "عرض نطاق التنزيل" to listOf("dlbandwidth", "ltebandwidthdl"),
            "عرض نطاق الرفع" to listOf("ulbandwidth", "ltebandwidthul"),
            "معرّف الخلية" to listOf("cellidentity", "cellid")
        )
        val output = StringBuilder("ملخص حالة الشبكة\n\n")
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
                    output.append(label).append(": غير متاح / قيمة افتراضية من الراوتر\n")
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

    private fun postForm(path: String, values: Map<String, String>): Pair<Int, String> {
        val form = FormBody.Builder().apply {
            values.forEach { (key, value) -> add(key, value) }
        }.build()
        val request = Request.Builder().url(base() + path)
            .header("Accept", "application/json").post(form).build()
        client.newCall(request).execute().use { response ->
            return response.code to response.body?.string().orEmpty()
        }
    }

    private fun putJson(path: String, value: JSONObject): Pair<Int, String> {
        val body = value.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(base() + path)
            .header("Accept", "application/json")
            .put(body).build()
        client.newCall(request).execute().use { response ->
            return response.code to response.body?.string().orEmpty()
        }
    }

    private fun deleteRequest(path: String): Pair<Int, String> {
        val request = Request.Builder().url(base() + path)
            .header("Accept", "application/json")
            .delete().build()
        client.newCall(request).execute().use { response ->
            return response.code to response.body?.string().orEmpty()
        }
    }

    private fun clientPostJson(path: String, value: JSONObject): Pair<Int, String> {
        val body = value.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(base() + path)
            .header("Accept", "application/json")
            .post(body).build()
        client.newCall(request).execute().use { response ->
            return response.code to response.body?.string().orEmpty()
        }
    }

    private fun postEmpty(path: String): Pair<Int, String> {
        val request = Request.Builder().url(base() + path)
            .header("Accept", "application/json")
            .post(ByteArray(0).toRequestBody(null)).build()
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