package com.tomclaw.appsend.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.tomclaw.appsend.BuildConfig
import com.tomclaw.appsend.R

/** Invite to the Sketchware Forge Telegram group, shown once per version. */
object GroupInvite {

    const val GROUP_URL = "https://t.me/+W0Gj9xeIuIZkMjYx"
    private const val PREFS = "group_invite"
    private const val KEY_SEEN_VERSION = "seen_version_code"

    fun maybeShow(activity: Activity) {
        // Optional invite: any failure just skips it, store opens.
        runCatching { maybeShowInternal(activity) }
    }

    private fun maybeShowInternal(activity: Activity) {
        // Never stack the invite over another screen (e.g. the error
        // screen): only show while Home is in the foreground, and do
        // not mark it seen when deferring, so the next normal opening
        // can still show it.
        if (activity.isFinishing || activity.isDestroyed) return
        val owner = activity as? LifecycleOwner
        if (owner != null &&
            !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            return
        }
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = BuildConfig.VERSION_CODE
        if (prefs.getInt(KEY_SEEN_VERSION, -1) == current) return
        prefs.edit().putInt(KEY_SEEN_VERSION, current).apply()
        show(activity)
    }

    fun openGroup(context: Context) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GROUP_URL)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, R.string.group_invite_no_app, Toast.LENGTH_LONG).show()
        }
    }

    private fun dp(context: Context, v: Int): Int =
        (v * context.resources.displayMetrics.density).toInt()

    private fun show(activity: Activity) {
        val dark = (activity.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val bg = if (dark) Color.rgb(0x1C, 0x1C, 0x1E) else Color.WHITE
        val text = if (dark) Color.WHITE else Color.rgb(0x1A, 0x1A, 0x1A)
        val muted = if (dark) Color.rgb(0xB0, 0xB0, 0xB5) else Color.rgb(0x66, 0x66, 0x66)
        val orange = Color.rgb(0xF5, 0x6A, 0x00)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            // Bottom padding keeps both buttons clear of the system
            // navigation bar; the sheet is its own window, so it sits
            // above the app bottom navigation, never behind it.
            setPadding(dp(activity, 24), dp(activity, 28), dp(activity, 24), dp(activity, 36))
            background = GradientDrawable().apply {
                setColor(bg)
                cornerRadii = floatArrayOf(
                    dp(activity, 28).toFloat(), dp(activity, 28).toFloat(),
                    dp(activity, 28).toFloat(), dp(activity, 28).toFloat(),
                    0f, 0f, 0f, 0f
                )
            }
        }
        root.addView(ImageView(activity).apply {
            setImageResource(R.mipmap.ic_launcher)
            layoutParams = LinearLayout.LayoutParams(dp(activity, 72), dp(activity, 72))
        })
        root.addView(TextView(activity).apply {
            setText(R.string.group_invite_title)
            textSize = 19f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(text)
            gravity = Gravity.CENTER
            setPadding(0, dp(activity, 16), 0, 0)
        })
        root.addView(TextView(activity).apply {
            setText(R.string.group_invite_message)
            textSize = 15f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(activity, 10), 0, dp(activity, 22))
        })

        val dialog = BottomSheetDialog(activity)
        root.addView(Button(activity).apply {
            setText(R.string.group_invite_join)
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(orange)
                cornerRadius = dp(activity, 28).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 56)
            )
            setOnClickListener {
                dialog.dismiss()
                openGroup(activity)
            }
        })
        root.addView(Button(activity).apply {
            setText(R.string.group_invite_later)
            textSize = 15f
            setTextColor(orange)
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = dp(activity, 28).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 52)
            ).apply { topMargin = dp(activity, 8) }
            setOnClickListener { dialog.dismiss() }
        })

        dialog.setContentView(root)
        dialog.show()
    }
}
