package com.swonal.kiosk.ui.views

import com.swonal.kiosk.ui.PressFeedback
import android.content.Context
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.widget.TextViewCompat
import com.swonal.kiosk.R
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.theme.SwonalPalette

internal fun consoleBack(
    context: Context, palette: SwonalPalette, destination: String,
    scale: Float = context.resources.displayMetrics.density, action: () -> Unit
): TextView = AppCompatTextView(context).apply {
    text = destination
    styleConsoleBack(palette, scale)
    isFocusable = true
    setOnClickListener { action() }
    PressFeedback.attachSingle(this)
}

internal fun TextView.styleConsoleBack(p: SwonalPalette, scale: Float = resources.displayMetrics.density) {
    fun colors(normal: Int) = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf(android.R.attr.state_focused), intArrayOf()),
        intArrayOf(0xffff007a.toInt(), p.accentInk, normal)
    )
    background = null
    gravity = Gravity.START or Gravity.CENTER_VERTICAL
    setPadding(0, 0, 0, 0)
    minimumHeight = (52 * scale).toInt()
    maxLines = 1
    setTextSize(TypedValue.COMPLEX_UNIT_PX, 25 * scale)
    typeface = SwonalFonts.sansBold(context)
    setTextColor(colors(p.textPrimary))
    val size = (38 * scale).toInt()
    val arrow = context.getDrawable(R.drawable.ic_chevron_left)!!.mutate().apply {
        setBounds(0, 0, size, size)
        setTintList(colors(if (p.isDark) 0xffb4bfce.toInt() else p.textMuted))
    }
    setCompoundDrawablesRelative(arrow, null, null, null)
    compoundDrawablePadding = (6 * scale).toInt()
    TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
        this, (14 * scale).toInt(), (25 * scale).toInt(), 1, TypedValue.COMPLEX_UNIT_PX
    )
}
