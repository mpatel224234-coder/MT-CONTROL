package com.mtcontrol.agent

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityEvent

class PhoneAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (active === this) active = null
        super.onDestroy()
    }

    private fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        return findScrollable(root, forward)
    }

    private fun findScrollable(node: AccessibilityNodeInfo, forward: Boolean): Boolean {
        if (node.isScrollable) {
            val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                         else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            if (node.performAction(action)) return true
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findScrollable(child, forward)) return true
        }
        return false
    }

    companion object {
        const val ACTION_BACK = 1
        const val ACTION_HOME = 2
        const val ACTION_SCROLL_DOWN = 3
        const val ACTION_SCROLL_UP = 4
        @Volatile private var active: PhoneAccessibilityService? = null

        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, PhoneAccessibilityService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }

        fun perform(action: Int): Boolean {
            val service = active ?: return false
            return when (action) {
                ACTION_BACK -> service.performGlobalAction(GLOBAL_ACTION_BACK)
                ACTION_HOME -> service.performGlobalAction(GLOBAL_ACTION_HOME)
                ACTION_SCROLL_DOWN -> service.scroll(true)
                ACTION_SCROLL_UP -> service.scroll(false)
                else -> false
            }
        }
    }
}
