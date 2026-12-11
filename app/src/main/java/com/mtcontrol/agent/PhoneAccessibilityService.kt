package com.mtcontrol.agent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityEvent
import android.os.Bundle
import android.text.InputType
import java.util.Locale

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

    private fun collectVisibleText(node: AccessibilityNodeInfo, output: MutableList<String>, depth: Int = 0) {
        if (depth > 24 || output.size >= 160) return
        val label = if (node.isPassword) "••••••" else node.text?.toString()?.trim().orEmpty()
        val description = node.contentDescription?.toString()?.trim().orEmpty()
        if (label.isNotBlank()) output.add(label)
        if (description.isNotBlank() && description != label) output.add(description)
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectVisibleText(child, output, depth + 1)
        }
    }

    private fun clickText(target: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val activePackage = root.packageName?.toString().orEmpty()
        if (activePackage in setOf(
                "com.android.permissioncontroller",
                "com.google.android.permissioncontroller",
                "com.android.packageinstaller"
            )) return false
        val nodes = root.findAccessibilityNodeInfosByText(target)
        for (node in nodes) {
            var candidate: AccessibilityNodeInfo? = node
            var hops = 0
            while (candidate != null && hops < 8) {
                if (candidate.isClickable && candidate.isEnabled) {
                    return candidate.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                candidate = candidate.parent
                hops++
            }
        }
        return false
    }

    private fun typeIntoFocusedField(value: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        if (!focused.isEditable || !focused.isEnabled || focused.isPassword) return false
        val inputClass = focused.inputType and InputType.TYPE_MASK_CLASS
        if (inputClass != 0 && inputClass != InputType.TYPE_CLASS_TEXT) return false
        val fieldDescription = listOfNotNull(
            focused.hintText?.toString(),
            focused.contentDescription?.toString()
        ).joinToString(" ").lowercase(Locale.ROOT)
        val sensitiveFieldTerms = listOf(
            "password", "passcode", "pin", "otp", "verification code", "one-time code",
            "card number", "account number", "bank", "amount", "payment", "phone number",
            "पासवर्ड", "पिन", "ओटीपी", "सत्यापन कोड", "कार्ड नंबर", "खाता नंबर", "रकम", "भुगतान", "फोन नंबर"
        )
        if (sensitiveFieldTerms.any { fieldDescription.contains(it) }) return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun swipe(down: Boolean): Boolean {
        val dm = resources.displayMetrics
        val x = dm.widthPixels * 0.5f
        val fromY = if (down) dm.heightPixels * 0.28f else dm.heightPixels * 0.78f
        val toY = if (down) dm.heightPixels * 0.78f else dm.heightPixels * 0.28f
        val path = Path().apply { moveTo(x, fromY); lineTo(x, toY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 420))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        const val ACTION_BACK = 1
        const val ACTION_HOME = 2
        const val ACTION_SCROLL_DOWN = 3
        const val ACTION_SCROLL_UP = 4
        const val ACTION_SWIPE_DOWN = 5
        const val ACTION_SWIPE_UP = 6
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
                ACTION_SWIPE_DOWN -> service.swipe(true)
                ACTION_SWIPE_UP -> service.swipe(false)
                else -> false
            }
        }

        fun readScreen(): String {
            val service = active ?: return "Phone Control Accessibility is not connected."
            val root = service.rootInActiveWindow ?: return "No readable app screen is currently active."
            val items = mutableListOf<String>()
            service.collectVisibleText(root, items)
            return items.distinct().take(80).joinToString(" | ").ifBlank { "No readable text found on this screen." }
        }

        fun tapVisibleText(target: String): Boolean {
            val service = active ?: return false
            val blocked = listOf("pay", "payment", "send", "purchase", "buy", "delete", "remove account", "password", "security", "confirm", "subscribe", "भुगतान", "खरीद", "भेज", "हटाएं", "डिलीट", "खाता हटाएं", "पासवर्ड", "सुरक्षा", "पुष्टि", "सब्सक्राइब")
            if (blocked.any { target.lowercase(Locale.ROOT).contains(it) }) return false
            return service.clickText(target)
        }

        fun typeText(value: String): Boolean {
            if (value.length > 500) return false
            return active?.typeIntoFocusedField(value) ?: false
        }
    }
}
