package com.alpha.overlay

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class TouchAccessibilityService : AccessibilityService() {
    companion object {
        var instance: TouchAccessibilityService? = null
        var stickX = 1600f 
        var stickY = 800f
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun moveStick(dx: Float, dy: Float) {
        val path = Path()
        path.moveTo(stickX, stickY)
        path.lineTo(stickX + (dx * 200f), stickY + (dy * 200f))

        val stroke = GestureDescription.StrokeDescription(path, 0, 30)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }
}
