package com.swonal.kiosk.ui

import android.annotation.SuppressLint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.swonal.kiosk.SwonalApp

/**
 * Adds crisp physical press-state feedback (opacity dip + haptic/click)
 * to any interactive button or pill without interfering with its OnClickListener.
 */
object PressFeedback {

    @SuppressLint("ClickableViewAccessibility")
    fun attach(vararg views: View) {
        views.forEach { attachSingle(it) }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun attachSingle(view: View) {
        view.isSoundEffectsEnabled = false
        view.clipToOutline = true
        view.setOnTouchListener { v, event ->
            if (!v.isEnabled) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    ConsoleMotion.press(v, true)
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
                MotionEvent.ACTION_UP -> {
                    ConsoleMotion.press(v, false)
                    (v.context.applicationContext as? SwonalApp)?.soundEngine?.playTap()
                }
                MotionEvent.ACTION_CANCEL -> {
                    ConsoleMotion.press(v, false)
                }
            }
            false
        }
    }
}
