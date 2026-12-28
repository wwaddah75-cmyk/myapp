package com.aljazeera.myapp

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import org.json.JSONArray
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URLDecoder

class AutoService : AccessibilityService() {

    private var watch: Thread? = null
    private var server: ServerSocket? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        inst = this
        startWatch()
        startServer()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {
    }

    override fun onDestroy() {
        inst = null
        watch = null
        try { server?.close() } catch (e: Exception) {}
        super.onDestroy()
    }

    private fun toast(msg: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun log(msg: String) {
        try {
            File("/sdcard/myapp_log.txt").appendText(msg + "\n")
        } catch (e: Exception) {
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
        log("أمر: " + name)
        val w = findWindow(name)
        if (w == null) {
            log("ما في نافذة اسمها: " + name)
            toast("ما في نافذة اسمها: " + name)
            return
        }
        log("لقيت النافذة: " + w.name + " pkg=" + w.pkg)
        toast("شغّلت: " + w.name)
        if (w.pkg.isNotEmpty()) {
            val i = packageManager.getLaunchIntentForPackage(w.pkg)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    startActivity(i)
                    log("فتحت التطبيق")
                } catch (e: Exception) {
                    log("فشل الفتح: " + e.toString())
                }
            }
        }
    }

    private fun decode(s: String): String = URLDecoder.decode(s, "UTF-8")

    private fun param(query: String, key: String): String {
        for (kv in query.split("&")) {
            val i = kv.indexOf('=')
            if (i > 0 && kv.substring(0, i) == key) return decode(kv.substring(i + 1))
        }
        return ""
    }

    private fun findNodeByText(n: AccessibilityNodeInfo?, t: String): AccessibilityNodeInfo? {
        if (n == null) return null
        val tx = n.text?.toString() ?: ""
        val cd = n.contentDescription?.toString() ?: ""
        if (tx.contains(t) || cd.contains(t)) return n
        for (i in 0 until n.childCount) {
            val r = findNodeByText(n.getChild(i), t)
            if (r != null) return r
        }
        return null
    }

    private fun tapText(t: String): String {
        val root = rootInActiveWindow ?: return "no-root"
        val n = findNodeByText(root, t) ?: return "not-found"
        var cur: AccessibilityNodeInfo? = n
        while (cur != null) {
            if (cur.isClickable) {
                if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return "ok"
            }
            cur = cur.parent
        }
        return "not-clickable"
    }

    private fun typeText(t: String): String {
        val root = rootInActiveWindow ?: return "no-root"
        val f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return "no-focus"
        val b = Bundle()
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t)
        return if (f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) "ok" else "failed"
    }

    private fun handleRequest(line: String): String {
        val parts = line.split(" ")
        val full = parts.getOrNull(1) ?: "/"
        val qi = full.indexOf('?')
        val route = if (qi >= 0) full.substring(0, qi) else full
        val query = if (qi >= 0) full.substring(qi + 1) else ""
        return when (route) {
            "/screen" -> screenText()
            "/tap" -> tapText(param(query, "text"))
            "/type" -> typeText(param(query, "text"))
            "/back" -> {
                performGlobalAction(GLOBAL_ACTION_BACK)
                "ok"
            }
            "/home" -> {
                performGlobalAction(GLOBAL_ACTION_HOME)
                "ok"
            }
            "/cmd" -> {
                handle(param(query, "name"))
                "ok"
            }
            else -> "routes: /screen /tap?text= /type?text= /back /home /cmd?name="
        }
    }

    private fun startServer() {
        if (server != null) return
        Thread {
            try {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress("127.0.0.1", 8765))
                server = ss
                log("السيرفر شغال 8765")
                while (inst != null) {
                    val c = ss.accept()
                    Thread {
                        try {
                            val inp = c.getInputStream().bufferedReader()
                            val line = inp.readLine() ?: ""
                            val out = handleRequest(line)
                            val bytes = out.toByteArray(Charsets.UTF_8)
                            val w = c.getOutputStream()
                            w.write(("HTTP/1.0 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + bytes.size + "\r\n\r\n").toByteArray())
                            w.write(bytes)
                            w.flush()
                        } catch (e: Exception) {
                        } finally {
                            try { c.close() } catch (e: Exception) {}
                        }
                    }.start()
                }
            } catch (e: Exception) {
                log("server error: " + e.toString())
            }
        }.start()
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
