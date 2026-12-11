package com.mtcontrol.agent

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * User-authorized bridge for screen understanding and navigation.
 * Actions will be dispatched only from explicit user commands and confirmed plans.
 */
class PhoneAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Phase 1: service lifecycle and event bridge.
        // Screen parsing and safe action planning are added in later milestones.
    }

    override fun onInterrupt() = Unit
}
