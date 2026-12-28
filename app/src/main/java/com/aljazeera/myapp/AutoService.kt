package com.aljazeera.myapp

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AutoService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        inst = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {
    }

    override fun onDestroy() {
        inst = null
        super.onDestroy()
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
