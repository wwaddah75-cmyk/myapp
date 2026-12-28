package com.aljazeera.myapp

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Window(
    var name: String = "",
    var pkg: String = "",
    var appLabel: String = "",
    var target: String = "",
    var method: String = ""
)

class MainActivity : Activity() {

    private val windows = ArrayList<Window>()
    private lateinit var listBox: LinearLayout
    private lateinit var accStatus: TextView
    private val file: File get() = File(filesDir, "windows.json")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
        }
        root.addView(TextView(this).apply { text = "نوافذ الأتمتة"; textSize = 24f })

        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)

        root.addView(Button(this).apply {
            text = "+ نافذة جديدة"
            setOnClickListener { editWindow(null) }
        })

        accStatus = TextView(this).apply { textSize = 16f; setPadding(0, 32, 0, 8) }
        root.addView(accStatus)
        root.addView(Button(this).apply {
            text = "تشغيل خدمة الإمكانية"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        setContentView(root)
        load()
        render()

        val c = intent?.getStringExtra("cmd")
        if (!c.isNullOrBlank()) runCmd(c)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val c = intent.getStringExtra("cmd")
        if (!c.isNullOrBlank()) runCmd(c)
    }

    private fun runCmd(raw: String) {
        val name = raw.trim()
        val w = windows.firstOrNull { it.name == name }
        if (w == null) {
            Toast.makeText(this, "ما في نافذة اسمها: " + name, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "شغّلت: " + w.name, Toast.LENGTH_SHORT).show()
        if (w.pkg.isNotEmpty()) {
            val i = packageManager.getLaunchIntentForPackage(w.pkg)
            if (i != null) startActivity(i)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::accStatus.isInitialized) {
            accStatus.text = if (AutoService.inst != null) "خدمة الإمكانية: شغالة ✅"
            else "خدمة الإمكانية: متوقفة — شغّلها من الزر"
        }
    }

    private fun load() {
        windows.clear()
        try {
            if (file.exists()) {
                val arr = JSONArray(file.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    windows.add(
                        Window(
                            o.optString("name"), o.optString("pkg"),
                            o.optString("appLabel"), o.optString("target"), o.optString("method")
                        )
                    )
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun save() {
        val arr = JSONArray()
        for (w in windows) {
            arr.put(
                JSONObject()
                    .put("name", w.name).put("pkg", w.pkg).put("appLabel", w.appLabel)
                    .put("target", w.target).put("method", w.method)
            )
        }
        file.writeText(arr.toString())
    }

    private fun render() {
        listBox.removeAllViews()
        if (windows.isEmpty()) {
            listBox.addView(TextView(this).apply { text = "ما في نوافذ — اضغط \"+ نافذة جديدة\""; textSize = 16f })
        }
        for ((i, w) in windows.withIndex()) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

            row.addView(Button(this).apply {
                text = w.name.ifEmpty { "(بلا اسم)" }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    Toast.makeText(this@MainActivity, "لسا قيد البناء: " + w.name, Toast.LENGTH_SHORT).show()
                }
            })
            row.addView(Button(this).apply {
                text = "تعديل"
                setOnClickListener { editWindow(i) }
            })
            row.addView(Button(this).apply {
                text = "حذف"
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setMessage("حذف النافذة وسيناريوها؟")
                        .setPositiveButton("حذف") { _, _ ->
                            windows.removeAt(i); save(); render()
                        }
                        .setNegativeButton("إلغاء", null)
                        .show()
                }
            })
            listBox.addView(row)

            listBox.addView(TextView(this).apply {
                text = "التطبيق: " + (if (w.appLabel.isEmpty()) w.pkg.ifEmpty { "—" } else w.appLabel) +
                        " | الوجهة: " + w.target.ifEmpty { "—" }
                textSize = 14f
            })
        }
    }

    private fun editWindow(idx: Int?) {
        val w = if (idx == null) Window() else windows[idx]

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 20)
        }

        val etName = EditText(this).apply { hint = "اسم النافذة"; setText(w.name) }
        val etApp = EditText(this).apply {
            hint = "التطبيق الوجهة (اضغط الزر تحته)"
            setText(if (w.appLabel.isEmpty()) w.pkg else w.appLabel + " — " + w.pkg)
            isEnabled = false
        }
        val etTarget = EditText(this).apply { hint = "القناة أو المحادثة بالاسم"; setText(w.target) }
        val etMethod = EditText(this).apply { hint = "طريقة النشر (توقيع، صياغة...)"; setText(w.method) }

        var chosenPkg = w.pkg
        var chosenLbl = w.appLabel

        box.addView(TextView(this).apply { text = "الاسم"; textSize = 14f })
        box.addView(etName)
        box.addView(Button(this).apply {
            text = "اختر التطبيق"
            setOnClickListener {
                pickApp { pkg, lbl ->
                    chosenPkg = pkg
                    chosenLbl = lbl
                    etApp.setText(lbl + " — " + pkg)
                }
            }
        })
        box.addView(etApp)
        box.addView(TextView(this).apply { text = "الوجهة"; textSize = 14f })
        box.addView(etTarget)
        box.addView(TextView(this).apply { text = "طريقة النشر"; textSize = 14f })
        box.addView(etMethod)

        AlertDialog.Builder(this)
            .setTitle(if (idx == null) "نافذة جديدة" else "تعديل النافذة")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val nw = Window(
                    etName.text.toString().trim(),
                    chosenPkg, chosenLbl,
                    etTarget.text.toString().trim(),
                    etMethod.text.toString().trim()
                )
                if (nw.name.isEmpty()) nw.name = "نافذة"
                if (idx == null) windows.add(nw) else windows[idx] = nw
                save(); render()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun pickApp(onPick: (String, String) -> Unit) {
        val pm = packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { it.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        val labels = apps.map { it.loadLabel(pm).toString() + "\n" + it.packageName }
        AlertDialog.Builder(this)
            .setTitle("اختر التطبيق")
            .setItems(labels.toTypedArray()) { _, i ->
                onPick(apps[i].packageName, apps[i].loadLabel(pm).toString())
            }
            .show()
    }
}
