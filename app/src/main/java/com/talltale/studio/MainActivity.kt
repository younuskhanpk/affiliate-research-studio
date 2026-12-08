package com.talltale.studio

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.Typeface
import android.view.View
import android.view.Gravity
import android.widget.*
import android.text.InputType
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.io.DataOutputStream
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var baseUrl: EditText
    private lateinit var prompt: EditText
    private lateinit var duration: EditText
    private lateinit var style: Spinner
    private lateinit var status: TextView
    private lateinit var skillsBox: LinearLayout
    private lateinit var output: TextView
    private val PICK_FILE = 42

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun label(t: String, size: Float = 14f): TextView = TextView(this).apply {
        text = t; textSize = size; setTextColor(0xFFEAF1FA.toInt())
        setPadding(0, dp(8), 0, dp(5))
    }
    private fun button(t: String, action: () -> Unit): Button = Button(this).apply {
        text = t; setOnClickListener { action() }
    }
    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
            setBackgroundColor(0xFF0A1220.toInt())
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        content.addView(label("TALLTALE  AI STUDIO", 23f).apply { setTypeface(null, Typeface.BOLD) })
        content.addView(label("Android companion • PC rendering control", 12f).apply { setTextColor(0xFF9AADC4.toInt()) })
        content.addView(label("1. Connect to your PC"))
        baseUrl = EditText(this).apply {
            setSingleLine(true); setText("http://192.168.1.100:8765")
            hint = "http://PC-LAN-IP:8765"; textSize = 14f
        }
        content.addView(baseUrl)
        content.addView(button("Test connection") { testConnection() })
        content.addView(label("2. Create a story"))
        prompt = EditText(this).apply {
            hint = "Apni video story ka prompt likhein..."
            minLines = 4; gravity = Gravity.TOP; textSize = 15f
        }
        content.addView(prompt, LinearLayout.LayoutParams(-1, dp(125)))
        duration = EditText(this).apply {
            setSingleLine(true); inputType = InputType.TYPE_CLASS_NUMBER; setText("240"); hint = "Duration seconds"
        }
        content.addView(label("Duration (seconds)"))
        content.addView(duration)
        style = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Realistic cinematic 3D", "Stylized 3D animation", "Documentary realism", "2D illustrated story"))
        }
        content.addView(label("Visual style"))
        content.addView(style)
        content.addView(button("Generate storyboard") { generate() })
        content.addView(label("3. Skills library"))
        content.addView(button("Refresh skills") { refreshSkills() })
        content.addView(button("Upload skill file / ZIP") { pickSkill() })
        skillsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(skillsBox)
        content.addView(label("4. Storyboard result"))
        output = label("No storyboard yet.")
        content.addView(output)
        status = label("Ready. PC Studio must be running on the same Wi-Fi network.", 12f).apply {
            setTextColor(0xFF8DE7B8.toInt())
        }
        root.addView(status)
        setContentView(root)
    }

    private fun url(path: String): String {
        var s = baseUrl.text.toString().trim().trimEnd('/')
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
        return s + path
    }

    private fun request(method: String, path: String, body: String? = null): String {
        val c = URL(url(path)).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 7000
        c.readTimeout = 120000
        c.setRequestProperty("Accept", "application/json")
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        if (code !in 200..299) throw Exception("HTTP $code: $response")
        return response
    }

    private fun onUi(block: () -> Unit) = runOnUiThread(block)
    private fun work(msg: String, job: () -> Unit) {
        status.text = msg
        io.execute {
            try { job() } catch (e: Exception) { onUi { status.text = "Error: ${e.message}" } }
        }
    }

    private fun testConnection() = work("Connecting to PC...") {
        val res = request("GET", "/api/skills")
        val count = JSONObject(res).optJSONArray("skills")?.length() ?: 0
        onUi { status.text = "Connected! $count skills found on PC." }
        refreshSkills()
    }

    private fun generate() {
        val p = prompt.text.toString().trim()
        if (p.isEmpty()) { Toast.makeText(this, "Pehle story prompt likhein.", Toast.LENGTH_SHORT).show(); return }
        val seconds = duration.text.toString().toIntOrNull()?.coerceIn(20, 900) ?: 240
        val body = JSONObject().put("prompt", p).put("duration", seconds)
            .put("style", style.selectedItem.toString()).toString()
        work("Generating storyboard on PC...") {
            val obj = JSONObject(request("POST", "/api/generate", body))
            val scenes = obj.optJSONArray("scenes") ?: JSONArray()
            val sb = StringBuilder()
            sb.append(obj.optString("title")).append("\n")
            sb.append(obj.optString("engine")).append("\n")
            sb.append("Skills: ").append(obj.optJSONArray("skills_applied")?.join(", ") ?: "none").append("\n\n")
            for (i in 0 until scenes.length()) {
                val sc = scenes.getJSONObject(i)
                sb.append("SCENE ").append(sc.optInt("number")).append(" • ")
                    .append(sc.optInt("duration_seconds")).append("s\n")
                sb.append(sc.optString("visual")).append("\n")
                sb.append("Camera: ").append(sc.optString("camera")).append("\n\n")
            }
            onUi { output.text = sb.toString(); status.text = "Storyboard received from PC." }
        }
    }

    private fun refreshSkills() = work("Loading skills from PC...") {
        val arr = JSONObject(request("GET", "/api/skills")).optJSONArray("skills") ?: JSONArray()
        onUi {
            skillsBox.removeAllViews()
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(5), 0, dp(5))
                }
                val name = TextView(this).apply {
                    text = item.optString("name"); textSize = 13f
                    setTextColor(0xFFEAF1FA.toInt())
                }
                row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
                val check = CheckBox(this).apply {
                    text = "Active"; isChecked = item.optBoolean("enabled")
                    setTextColor(0xFFB8C8DA.toInt())
                    setOnCheckedChangeListener { _, checked ->
                        val b = JSONObject().put("name", item.optString("name")).put("enabled", checked).toString()
                        work("Updating skill...") { request("POST", "/api/skill/toggle", b); onUi { status.text = "Skill updated." } }
                    }
                }
                row.addView(check)
                skillsBox.addView(row)
            }
            status.text = "Loaded ${arr.length()} skills."
        }
    }

    private fun pickSkill() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "text/plain", "application/json", "application/octet-stream"))
        }
        startActivityForResult(i, PICK_FILE)
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_FILE && resultCode == Activity.RESULT_OK) {
            val uri = data?.data ?: return
            upload(uri)
        }
    }

    private fun upload(uri: Uri) = work("Uploading skill to PC...") {
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw Exception("Cannot read selected file")
        if (bytes.size > 12 * 1024 * 1024) throw Exception("Maximum file size is 12 MB")
        val name = (queryName(uri) ?: "uploaded_skill.txt").replace("\"", "").replace("\\", "")
        val boundary = "----TALLTALE${System.currentTimeMillis()}"
        val conn = URL(url("/api/upload")).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.doOutput = true
        conn.connectTimeout = 10000; conn.readTimeout = 120000
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        DataOutputStream(conn.outputStream).use { out ->
            out.writeBytes("--$boundary\r\n")
            out.writeBytes("Content-Disposition: form-data; name=\"files\"; filename=\"$name\"\r\n")
            out.writeBytes("Content-Type: application/octet-stream\r\n\r\n")
            out.write(bytes); out.writeBytes("\r\n--$boundary--\r\n")
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val result = stream?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        if (code !in 200..299) throw Exception("Upload failed: $result")
        onUi { status.text = "Skill uploaded to PC."; refreshSkills() }
    }

    private fun queryName(uri: Uri): String? {
        val cursor = contentResolver.query(uri, null, null, null, null) ?: return null
        cursor.use {
            val idx = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (it.moveToFirst() && idx >= 0) return it.getString(idx)
        }
        return null
    }

    override fun onDestroy() { super.onDestroy(); io.shutdown() }
}
