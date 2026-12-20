package com.tomclaw.appsend.util

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import android.widget.LinearLayout
import android.widget.TextView
import com.tomclaw.appsend.R

/** Shared look for Status Forge: light/dark with orange, like the rest of the store. */
object StatusUi {

    val ORANGE: Int = Color.rgb(0xF9, 0x6D, 0x00)

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    /**
     * Edge-to-edge is on for every activity, so Status screens must
     * keep their controls clear of the status/navigation bars (and
     * the keyboard for bottom bars). Base padding is preserved and
     * the real system insets are added on top of it — nothing gets
     * cut by the navigation bar or hidden behind the keyboard.
     */
    /**
     * Status screens are rebuilt dynamically (viewer after load,
     * editors after picking a photo), so views are often created
     * before they are attached. requestApplyInsets() on a detached
     * view is dropped by Android and the bars then cover the
     * controls — re-request every time the view attaches.
     */
    private fun requestInsetsOnAttach(view: View) {
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                ViewCompat.requestApplyInsets(v)
            }

            override fun onViewDetachedFromWindow(v: View) = Unit
        })
        if (view.isAttachedToWindow) ViewCompat.requestApplyInsets(view)
    }

    /** System bars + display cutout + tappable elements, whichever is largest. */
    private fun barInsets(windowInsets: WindowInsetsCompat) =
        windowInsets.getInsets(
            WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or
                WindowInsetsCompat.Type.tappableElement()
        )

    fun applyBarInsets(view: View, top: Boolean = true, bottom: Boolean = true, includeIme: Boolean = false) {
        val baseLeft = view.paddingLeft
        val baseTop = view.paddingTop
        val baseRight = view.paddingRight
        val baseBottom = view.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, windowInsets ->
            val bars = barInsets(windowInsets)
            val ime = if (includeIme) {
                windowInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            } else 0
            v.updatePadding(
                left = baseLeft + bars.left,
                top = baseTop + if (top) bars.top else 0,
                right = baseRight + bars.right,
                bottom = baseBottom + if (bottom) maxOf(bars.bottom, ime) else 0,
            )
            windowInsets
        }
        requestInsetsOnAttach(view)
    }

    /** Adds the status-bar inset to a view's top margin (floating buttons). */
    fun applyTopInsetMargin(view: View, baseTopDp: Int) {
        val context = view.context
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, windowInsets ->
            val bars = barInsets(windowInsets)
            v.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                topMargin = dp(context, baseTopDp) + bars.top
            }
            windowInsets
        }
        requestInsetsOnAttach(view)
    }

    fun isDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun background(context: Context): Int =
        if (isDark(context)) Color.rgb(0x12, 0x12, 0x13) else Color.rgb(0xF7, 0xF4, 0xF0)

    fun card(context: Context): Int =
        if (isDark(context)) Color.rgb(0x1C, 0x1C, 0x1E) else Color.WHITE

    fun text(context: Context): Int =
        if (isDark(context)) Color.rgb(0xF5, 0xF5, 0xF5) else Color.rgb(0x16, 0x16, 0x16)

    fun muted(context: Context): Int =
        if (isDark(context)) Color.rgb(0xB0, 0xB0, 0xB5) else Color.rgb(0x66, 0x66, 0x66)

    fun cardBackground(context: Context): GradientDrawable =
        GradientDrawable().apply {
            setColor(card(context))
            cornerRadius = dp(context, 20).toFloat()
            setStroke(
                dp(context, 1),
                if (isDark(context)) Color.rgb(0x33, 0x33, 0x36)
                else Color.rgb(0xE8, 0xE2, 0xDA),
            )
        }

    fun orangePill(context: Context): GradientDrawable =
        GradientDrawable().apply {
            setColor(ORANGE)
            cornerRadius = dp(context, 28).toFloat()
        }

    /**
     * Status circle: initial letter inside an orange ring, name
     * below. [own] renders the dashed "your status" add circle.
     */
    fun circle(
        context: Context,
        name: String,
        own: Boolean,
        onClick: () -> Unit,
    ): LinearLayout {
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(context, 6), dp(context, 4), dp(context, 6), dp(context, 4))
            isClickable = true
            setOnClickListener { onClick() }
        }
        val ring = TextView(context).apply {
            text = if (own) "+" else name.trim().take(1).uppercase().ifBlank { "?" }
            textSize = if (own) 26f else 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (own) ORANGE else text(context))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(
                    if (own) Color.TRANSPARENT
                    else if (isDark(context)) Color.rgb(0x2A, 0x2A, 0x2D)
                    else Color.rgb(0xFF, 0xED, 0xDE)
                )
                setStroke(dp(context, 3), ORANGE)
            }
            layoutParams = LinearLayout.LayoutParams(dp(context, 64), dp(context, 64))
        }
        column.addView(ring)
        column.addView(TextView(context).apply {
            text = name
            textSize = 13f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(text(context))
            gravity = Gravity.CENTER
            setPadding(0, dp(context, 6), 0, 0)
            layoutParams = LinearLayout.LayoutParams(dp(context, 76), LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        if (own) {
            column.addView(TextView(context).apply {
                setText(R.string.status_add)
                textSize = 12f
                setTextColor(muted(context))
                gravity = Gravity.CENTER
            })
        }
        return column
    }

    fun timeAgo(context: Context, createdAtMs: Long): String {
        if (createdAtMs <= 0L) return ""
        val diffMin = (System.currentTimeMillis() - createdAtMs) / 60000L
        return when {
            diffMin < 1 -> context.getString(R.string.status_time_now)
            diffMin < 60 -> context.getString(R.string.status_time_minutes, diffMin.toInt())
            diffMin < 60 * 24 -> context.getString(R.string.status_time_hours, (diffMin / 60).toInt())
            else -> context.getString(R.string.status_time_days, (diffMin / (60 * 24)).toInt())
        }
    }
}
