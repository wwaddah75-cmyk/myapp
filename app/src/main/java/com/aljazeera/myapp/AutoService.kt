package com.aljazeera.myapp

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import org.json.JSONArray
import java.io.File

class AutoService : AccessibilityService() {

    private var watch: Thread? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        inst = this
        startWatch()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {
    }

    override fun onDestroy() {
        inst = null
        watch = null
        super.onDestroy()
    }

    private fun toast(msg: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun findWindow(name: String): Window? {
        try {
            val f = File(filesDir, "windows.json")
            if (!f.exists()) return null
            val arr = JSONArray(f.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("name") == name) {
                    return Window(
                        o.optString("name"), o.optString("pkg"),
                        o.optString("appLabel"), o.optString("target"), o.optString("method")
                    )
                }
            }
        } catch (e: Exception) {
        }
        return null
    }

    private fun startWatch() {
        if (watch != null) return
        watch = Thread {
            var last = ""
            while (inst != null) {
                try {
                    val f = File("/sdcard/myapp_cmd.txt")
                    if (f.exists()) {
                        val cmd = f.readText().trim()
                        if (cmd.isNotEmpty() && cmd != last) {
                            last = cmd
                            handle(cmd)
                        }
                    }
                } catch (e: Exception) {
                }
                try {
                    Thread.sleep(800)
                } catch (e: Exception) {
                    break
                }
            }
        }
        watch?.start()
    }

    private fun handle(cmd: String) {
        val name = cmd.removePrefix("run").trim()
        val w = findWindow(name)
        if (w == null) {
            toast("ما في نافذة اسمها: " + name)
            return
        }
        toast("شغّلت: " + w.name)
        if (w.pkg.isNotEmpty()) {
            val i = packageManager.getLaunchIntentForPackage(w.pkg)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
            }
        }
    }

    companion object {
        @Volatile
        var inst: AutoService? = null

        fun screenText(): String {
            val root = inst?.rootInActiveWindow ?: return ""
            val sb = StringBuilder()
            collect(root, sb)
            return sb.toString().trim()
        }

        private fun collect(n: AccessibilityNodeInfo?, sb: StringBuilder) {
            if (n == null) return
            val t = n.text?.toString()
            if (!t.isNullOrBlank()) sb.append(t).append("\n")
            for (i in 0 until n.childCount) collect(n.getChild(i), sb)
        }
    }
}
