package com.sagemcom.control

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import kotlinx.coroutines.*
import okhttp3.*
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val cookieStore = mutableListOf<Cookie>()
    private lateinit var output: TextView
    private lateinit var host: EditText
    private lateinit var username: EditText
    private lateinit var password: EditText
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
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 18)
            setBackgroundColor(Color.rgb(245, 247, 250))
        }
        val scroll = ScrollView(this).apply { addView(page) }
        page.addView(TextView(this).apply {
            text = "SAGEMCOM CONTROL\nF@st 5866T 5G"
            textSize = 23f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(20, 45, 75))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 20)
        })
        host = field("عنوان الراوتر", "http://192.168.1.1")
        username = field("اسم المستخدم", "admin")
        password = field("كلمة المرور", "", true)
        page.addView(host)
        page.addView(username)
        page.addView(password)
        page.addView(action("فحص الاتصال بالراوتر") { checkConnection() })
        page.addView(action("قراءة معلومات 4G و5G") { readNetwork() })
        output = TextView(this).apply {
            text = "اتصل بشبكة Wi-Fi الخاصة بالراوتر، ثم ابدأ بفحص الاتصال."
            textSize = 15f
            setTextColor(Color.DKGRAY)
            setPadding(12, 18, 12, 18)
        }
        page.addView(output)
        setContentView(scroll)
    }

    private fun field(label: String, value: String, secret: Boolean = false) =
        EditText(this).apply {
            hint = label
            setText(value)
            textSize = 16f
            if (secret) inputType = 129
        }

    private fun action(label: String, run: () -> Unit) =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            setOnClickListener { run() }
        }

    private fun base(): String =
        host.text.toString().trim().trimEnd('/').ifBlank { "http://192.168.1.1" }

    private fun get(path: String): Pair<Int, String> {
        val request = Request.Builder()
            .url(base() + path)
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            return response.code to response.body?.string().orEmpty()
        }
    }

    private fun show(value: String) { output.text = value }

    private fun checkConnection() {
        show("جارٍ فحص الاتصال...")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (code, body) = get("/api/v1/authenticated")
                    "فحص المصادقة\nHTTP $code\n$body"
                }.getOrElse { "تعذر الاتصال: ${it.message}" }
            }
            show(result)
        }
    }

    private fun readNetwork() {
        show("جارٍ قراءة بيانات الشبكة...")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val paths = listOf(
                    "/api/v1/cellular/network_type",
                    "/api/v1/cellular/interface",
                    "/api/v1/cellular/interface_5g",
                    "/api/v1/cellular/interface/network_mode",
                    "/api/v1/cellular/interface/network_search_mode"
                )
                buildString {
                    paths.forEach { path ->
                        append("\n--- ").append(path).append(" ---\n")
                        try {
                            val (code, body) = get(path)
                            append("HTTP ").append(code).append("\n")
                            append(body.take(2500)).append("\n")
                        } catch (error: Exception) {
                            append("خطأ: ").append(error.message).append("\n")
                        }
                    }
                }
            }
            show(result)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
