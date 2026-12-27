package com.aljazeera.myapp

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var btnA: Button
    private lateinit var btnB: Button
    private lateinit var tvA: TextView
    private lateinit var tvB: TextView

    private var pkgA: String? = null
    private var lblA: String? = null
    private var pkgB: String? = null
    private var lblB: String? = null

    private val prefs by lazy { getSharedPreferences("myapp", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pkgA = prefs.getString("pkgA", null)
        lblA = prefs.getString("lblA", null)
        pkgB = prefs.getString("pkgB", null)
        lblB = prefs.getString("lblB", null)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
        }

        root.addView(TextView(this).apply {
            text = "اختر التطبيقين اللي بدك تربطهم"
            textSize = 22f
        })

        tvA = TextView(this).apply { textSize = 18f; setPadding(0, 40, 0, 8) }
        btnA = Button(this).apply {
            text = "اختر التطبيق الأول"
            setOnClickListener { pickApp(1) }
        }
        root.addView(tvA)
        root.addView(btnA)

        tvB = TextView(this).apply { textSize = 18f; setPadding(0, 40, 0, 8) }
        btnB = Button(this).apply {
            text = "اختر التطبيق الثاني"
            setOnClickListener { pickApp(2) }
        }
        root.addView(tvB)
        root.addView(btnB)

        val btnOpen = Button(this).apply {
            text = "افتح التطبيق الأول"
            setOnClickListener {
                val p = pkgA
                if (p != null) {
                    val i = packageManager.getLaunchIntentForPackage(p)
                    if (i != null) startActivity(i)
                }
            }
        }
        root.addView(btnOpen)

        setContentView(root)
        refreshLabels()
    }

    private fun refreshLabels() {
        tvA.text = if (lblA != null) "الأول: $lblA" else "الأول: - ما اخترت - "
        tvB.text = if (lblB != null) "الثاني: $lblB" else "الثاني: - ما اخترت - "
    }

    private fun pickApp(which: Int) {
        val pm = packageManager
        val myPkg = packageName
        val apps: List<ApplicationInfo> =
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { it.packageName != myPkg }
                .sortedBy { it.loadLabel(pm).toString().lowercase() }

        val labels = apps.map { it.loadLabel(pm).toString() + "\n" + it.packageName }
        AlertDialog.Builder(this)
            .setTitle("اختر التطبيق")
            .setItems(labels.toTypedArray()) { _, i ->
                val app = apps[i]
                val lbl = app.loadLabel(pm).toString()
                if (which == 1) {
                    pkgA = app.packageName; lblA = lbl
                } else {
                    pkgB = app.packageName; lblB = lbl
                }
                prefs.edit()
                    .putString("pkgA", pkgA).putString("lblA", lblA)
                    .putString("pkgB", pkgB).putString("lblB", lblB)
                    .apply()
                refreshLabels()
            }
            .show()
    }
}
