package com.tomclaw.appsend.util

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.tomclaw.appsend.R
import java.text.DateFormat
import java.util.Date

/**
 * "Your devices" bottom sheet from the app details screen, matching
 * the approved mockup: one card per device of the same account with
 * a real state (Install / Update / Open), this device marked, an
 * honest empty state and visible errors with Copy error. The sheet
 * is its own window, so it sits above the bottom tabs, never behind.
 */
object ForgeDevicesUi {

    data class AppTarget(
        val appId: String,
        val packageName: String,
        val label: String,
        val versionName: String,
        val versionCode: Long,
    )

    private class Palette(activity: Activity) {
        val dark = (activity.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val bg = if (dark) Color.rgb(0x1C, 0x1C, 0x1E) else Color.WHITE
        val card = if (dark) Color.rgb(0x26, 0x26, 0x2A) else Color.WHITE
        val border = if (dark) Color.rgb(0x3A, 0x3A, 0x40) else Color.rgb(0xE8, 0xE2, 0xDC)
        val text = if (dark) Color.WHITE else Color.rgb(0x1A, 0x1A, 0x1A)
        val muted = if (dark) Color.rgb(0xB0, 0xB0, 0xB5) else Color.rgb(0x66, 0x66, 0x66)
        val orange = Color.rgb(0xF5, 0x6A, 0x00)
        val orangeSoft = if (dark) Color.rgb(0x3D, 0x27, 0x14) else Color.rgb(0xFF, 0xE8, 0xD6)
        val green = Color.rgb(0x2E, 0xB8, 0x5E)
        val grey = Color.rgb(0x9A, 0x9A, 0x9A)
    }

    private fun dp(context: Context, v: Int): Int =
        (v * context.resources.displayMetrics.density).toInt()

    fun show(
        activity: Activity,
        accountId: Int?,
        app: AppTarget,
        onLoginClick: () -> Unit,
    ) {
        val palette = Palette(activity)
        val dialog = BottomSheetDialog(activity)
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 10), dp(activity, 20), dp(activity, 36))
            background = GradientDrawable().apply {
                setColor(palette.bg)
                cornerRadii = floatArrayOf(
                    dp(activity, 28).toFloat(), dp(activity, 28).toFloat(),
                    dp(activity, 28).toFloat(), dp(activity, 28).toFloat(),
                    0f, 0f, 0f, 0f
                )
            }
        }
        // Drag handle
        content.addView(View(activity).apply {
            background = GradientDrawable().apply {
                setColor(palette.border)
                cornerRadius = dp(activity, 3).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(dp(activity, 44), dp(activity, 5)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(activity, 16)
            }
        })
        content.addView(TextView(activity).apply {
            setText(R.string.devices_sheet_title)
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(palette.text)
        })
        content.addView(TextView(activity).apply {
            setText(R.string.devices_sheet_subtitle)
            textSize = 14f
            setTextColor(palette.muted)
            setPadding(0, dp(activity, 4), 0, dp(activity, 16))
        })
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        val scroll = ScrollView(activity).apply {
            isFillViewport = false
            addView(body)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        content.addView(scroll)

        dialog.setContentView(content)
        dialog.show()

        if (accountId == null) {
            showLogin(activity, palette, body) {
                dialog.dismiss()
                onLoginClick()
            }
            return
        }

        showLoading(activity, palette, body)
        Thread {
            try {
                // Registering first makes this device appear with a
                // fresh snapshot even before the home screen ran.
                ForgeDevices.register(activity, accountId)
                val devices = ForgeDevices.fetchDevices(accountId)
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    showDevices(activity, palette, body, accountId, app, devices)
                }
            } catch (error: Throwable) {
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    showError(activity, palette, body, error) {
                        dialog.dismiss()
                        show(activity, accountId, app, onLoginClick)
                    }
                }
            }
        }.start()
    }

    private fun showLoading(activity: Activity, palette: Palette, body: LinearLayout) {
        body.removeAllViews()
        body.addView(ProgressBar(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 40), dp(activity, 40)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(activity, 16)
            }
        })
        body.addView(TextView(activity).apply {
            setText(R.string.devices_loading)
            textSize = 14f
            setTextColor(palette.muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(activity, 12), 0, dp(activity, 16))
        })
    }

    private fun showLogin(
        activity: Activity,
        palette: Palette,
        body: LinearLayout,
        onLoginClick: () -> Unit,
    ) {
        body.removeAllViews()
        body.addView(TextView(activity).apply {
            setText(R.string.devices_login_title)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(palette.text)
        })
        body.addView(TextView(activity).apply {
            setText(R.string.devices_login_message)
            textSize = 14f
            setTextColor(palette.muted)
            setPadding(0, dp(activity, 6), 0, dp(activity, 18))
        })
        body.addView(orangeButton(activity, palette, activity.getString(R.string.devices_login_button)) {
            onLoginClick()
        })
    }

    private fun showError(
        activity: Activity,
        palette: Palette,
        body: LinearLayout,
        error: Throwable,
        onRetry: () -> Unit,
    ) {
        body.removeAllViews()
        val notActivated = (error as? ForgeDevices.DevicesException)?.tablesMissing == true
        body.addView(TextView(activity).apply {
            setText(R.string.error_screen_title)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(palette.text)
        })
        body.addView(TextView(activity).apply {
            text = if (notActivated) {
                activity.getString(R.string.devices_server_not_activated)
            } else {
                error.message ?: error.toString()
            }
            textSize = 14f
            setTextColor(palette.muted)
            setPadding(0, dp(activity, 6), 0, dp(activity, 18))
        })
        body.addView(orangeButton(activity, palette, activity.getString(R.string.retry)) {
            onRetry()
        })
        body.addView(Button(activity).apply {
            setText(R.string.devices_copy_error)
            textSize = 15f
            setTextColor(palette.orange)
            isAllCaps = false
            background = GradientDrawable().apply { setColor(Color.TRANSPARENT) }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 52)
            ).apply { topMargin = dp(activity, 6) }
            setOnClickListener {
                val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE)
                    as? ClipboardManager
                clipboard?.setPrimaryClip(
                    ClipData.newPlainText("error", error.stackTraceToString())
                )
                Toast.makeText(activity, R.string.devices_error_copied, Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun showDevices(
        activity: Activity,
        palette: Palette,
        body: LinearLayout,
        accountId: Int,
        app: AppTarget,
        devices: List<ForgeDevices.Device>,
    ) {
        body.removeAllViews()
        val myId = ForgeDevices.deviceId(activity)
        val sorted = devices.sortedWith(
            compareByDescending<ForgeDevices.Device> { it.deviceId == myId }
                .thenByDescending { it.lastSeenMs }
        )
        val others = sorted.filter { it.deviceId != myId }
        for (device in sorted) {
            body.addView(deviceCard(activity, palette, accountId, app, device, device.deviceId == myId))
        }
        if (others.isEmpty()) {
            body.addView(TextView(activity).apply {
                setText(R.string.devices_none_title)
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(palette.text)
                setPadding(0, dp(activity, 14), 0, 0)
            })
            body.addView(TextView(activity).apply {
                setText(R.string.devices_none_message)
                textSize = 14f
                setTextColor(palette.muted)
                setPadding(0, dp(activity, 4), 0, dp(activity, 6))
            })
        }
        body.addView(TextView(activity).apply {
            text = "+  " + activity.getString(R.string.devices_add_hint)
            textSize = 13f
            setTextColor(palette.orange)
            gravity = Gravity.CENTER
            setPadding(dp(activity, 12), dp(activity, 16), dp(activity, 12), dp(activity, 4))
        })
        body.addView(TextView(activity).apply {
            setText(R.string.devices_sync_note)
            textSize = 12f
            setTextColor(palette.muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(activity, 8), 0, 0)
        })
    }

    private fun deviceCard(
        activity: Activity,
        palette: Palette,
        accountId: Int,
        app: AppTarget,
        device: ForgeDevices.Device,
        isThisDevice: Boolean,
    ): View {
        val installedCode = device.installedVersionCode(app.packageName)
        val action = when {
            installedCode == null || installedCode < 0 -> ForgeDevices.ACTION_INSTALL
            installedCode < app.versionCode -> ForgeDevices.ACTION_UPDATE
            else -> ForgeDevices.ACTION_OPEN
        }
        val statusText = when (action) {
            ForgeDevices.ACTION_INSTALL -> activity.getString(R.string.devices_not_installed)
            ForgeDevices.ACTION_UPDATE -> activity.getString(R.string.devices_old_version)
            else -> activity.getString(R.string.devices_installed_current)
        }
        val dotColor = when (action) {
            ForgeDevices.ACTION_OPEN -> palette.green
            ForgeDevices.ACTION_UPDATE -> palette.orange
            else -> palette.grey
        }
        val detailText = when (action) {
            ForgeDevices.ACTION_UPDATE -> activity.getString(
                R.string.devices_update_available, app.versionName
            )
            ForgeDevices.ACTION_INSTALL -> activity.getString(R.string.devices_available_install)
            else -> {
                val seen = if (System.currentTimeMillis() - device.lastSeenMs < 3 * 60 * 1000) {
                    activity.getString(R.string.devices_connected_now)
                } else if (device.lastSeenMs > 0) {
                    activity.getString(
                        R.string.devices_last_seen,
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(device.lastSeenMs))
                    )
                } else {
                    ""
                }
                listOf(
                    device.androidVersion.takeIf { it.isNotBlank() }?.let {
                        activity.getString(R.string.devices_android_version, it)
                    },
                    seen.takeIf { it.isNotBlank() },
                ).filterNotNull().joinToString(" · ")
            }
        }

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(activity, 14), dp(activity, 14), dp(activity, 14), dp(activity, 14))
            background = GradientDrawable().apply {
                setColor(palette.card)
                cornerRadius = dp(activity, 18).toFloat()
                setStroke(dp(activity, 1), palette.border)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(activity, 12) }
        }
        // Phone glyph tile, like the mockup.
        card.addView(TextView(activity).apply {
            text = "▯"
            textSize = 26f
            setTextColor(palette.orange)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(palette.orangeSoft)
                cornerRadius = dp(activity, 14).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(dp(activity, 52), dp(activity, 52))
        })
        val texts = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            ).apply { marginStart = dp(activity, 14); marginEnd = dp(activity, 10) }
        }
        texts.addView(TextView(activity).apply {
            text = if (isThisDevice) {
                device.model + " · " + activity.getString(R.string.devices_this_device)
            } else {
                device.model
            }
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(palette.text)
            maxLines = 2
        })
        texts.addView(TextView(activity).apply {
            text = "●  $statusText"
            textSize = 13f
            setTextColor(dotColor)
            setPadding(0, dp(activity, 3), 0, 0)
        })
        if (detailText.isNotBlank()) {
            texts.addView(TextView(activity).apply {
                text = detailText
                textSize = 12f
                setTextColor(palette.muted)
                setPadding(0, dp(activity, 2), 0, 0)
            })
        }
        card.addView(texts)

        if (!isThisDevice) {
            val labelRes = when (action) {
                ForgeDevices.ACTION_INSTALL -> R.string.install
                ForgeDevices.ACTION_UPDATE -> R.string.update
                else -> R.string.open
            }
            val statusLine = TextView(activity).apply {
                textSize = 12f
                setTextColor(palette.muted)
                gravity = Gravity.CENTER
                visibility = View.GONE
                setPadding(0, dp(activity, 6), 0, 0)
            }
            val button = Button(activity).apply {
                setText(labelRes)
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                isAllCaps = false
                if (action == ForgeDevices.ACTION_OPEN) {
                    setTextColor(palette.orange)
                    background = GradientDrawable().apply {
                        setColor(Color.TRANSPARENT)
                        cornerRadius = dp(activity, 24).toFloat()
                        setStroke(dp(activity, 1), palette.orange)
                    }
                } else {
                    setTextColor(Color.WHITE)
                    background = GradientDrawable().apply {
                        setColor(palette.orange)
                        cornerRadius = dp(activity, 24).toFloat()
                    }
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(activity, 44)
                )
                setPadding(dp(activity, 18), 0, dp(activity, 18), 0)
                setOnClickListener {
                    if (action == ForgeDevices.ACTION_OPEN) {
                        MaterialAlertDialogBuilder(activity)
                            .setTitle(R.string.devices_open_confirm_title)
                            .setMessage(
                                activity.getString(
                                    R.string.devices_open_confirm_message,
                                    app.label, device.model
                                )
                            )
                            .setPositiveButton(R.string.open) { _, _ ->
                                send(activity, accountId, app, device, action, this, statusLine)
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    } else {
                        send(activity, accountId, app, device, action, this, statusLine)
                    }
                }
            }
            val right = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(button)
                addView(statusLine)
            }
            card.addView(right)
        }
        return card
    }

    private fun send(
        activity: Activity,
        accountId: Int,
        app: AppTarget,
        device: ForgeDevices.Device,
        action: String,
        button: Button,
        statusLine: TextView,
    ) {
        button.isEnabled = false
        statusLine.visibility = View.VISIBLE
        statusLine.setText(R.string.devices_state_sent)
        Thread {
            try {
                val commandId = ForgeDevices.sendCommand(
                    context = activity,
                    accountId = accountId,
                    toDeviceId = device.deviceId,
                    action = action,
                    appId = app.appId,
                    packageName = app.packageName,
                    label = app.label,
                    versionName = app.versionName,
                    versionCode = app.versionCode,
                )
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.devices_sent_to, device.model),
                        Toast.LENGTH_LONG
                    ).show()
                }
                watchState(activity, commandId, statusLine, button)
            } catch (error: Throwable) {
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    button.isEnabled = true
                    statusLine.text = activity.getString(R.string.devices_state_error)
                    ErrorDetector.show(
                        activity,
                        activity.getString(R.string.error_screen_title),
                        error
                    )
                }
            }
        }.start()
    }

    /** Polls the command state back to the sender, visibly. */
    private fun watchState(
        activity: Activity,
        commandId: String,
        statusLine: TextView,
        button: Button,
    ) {
        val deadline = System.currentTimeMillis() + 5 * 60 * 1000
        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(4000)
            val command = try {
                ForgeDevices.fetchCommand(commandId)
            } catch (_: Throwable) {
                null
            } ?: continue
            val textRes = when (command.state) {
                ForgeDevices.STATE_SENT -> R.string.devices_state_sent
                ForgeDevices.STATE_RECEIVED -> R.string.devices_state_received
                ForgeDevices.STATE_INSTALLING -> R.string.devices_state_installing
                ForgeDevices.STATE_DONE -> R.string.devices_state_done
                ForgeDevices.STATE_DECLINED -> R.string.devices_state_declined
                ForgeDevices.STATE_ERROR -> R.string.devices_state_error
                else -> R.string.devices_state_sent
            }
            activity.runOnUiThread {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    statusLine.setText(textRes)
                }
            }
            if (command.state == ForgeDevices.STATE_DONE ||
                command.state == ForgeDevices.STATE_DECLINED ||
                command.state == ForgeDevices.STATE_ERROR
            ) {
                activity.runOnUiThread {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        button.isEnabled = true
                    }
                }
                return
            }
        }
        activity.runOnUiThread {
            if (!activity.isFinishing && !activity.isDestroyed) {
                button.isEnabled = true
            }
        }
    }

    private fun orangeButton(
        activity: Activity,
        palette: Palette,
        label: String,
        onClick: () -> Unit,
    ): Button = Button(activity).apply {
        text = label
        textSize = 16f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.WHITE)
        isAllCaps = false
        background = GradientDrawable().apply {
            setColor(palette.orange)
            cornerRadius = dp(activity, 28).toFloat()
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 56)
        )
        setOnClickListener { onClick() }
    }
}
