package com.tomclaw.appsend.util

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.tomclaw.appsend.R
import com.tomclaw.appsend.screen.status.StatusActivity

/**
 * Status circles at the top of Discussions (single screen, no
 * tabs). Tapping a circle, "See all" or "Your status" opens the
 * Status screen. When the server is not activated yet, an honest
 * notice sits under the circles instead of invented people.
 */
object StatusStrip {

    fun bind(container: LinearLayout, activity: Activity) {
        val context = container.context
        container.removeAllViews()
        container.orientation = LinearLayout.VERTICAL
        container.setPadding(
            StatusUi.dp(context, 16), StatusUi.dp(context, 12),
            StatusUi.dp(context, 16), StatusUi.dp(context, 4),
        )

        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(context).apply {
            setText(R.string.status_title)
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.text(context))
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            )
        })
        titleRow.addView(TextView(context).apply {
            setText(R.string.status_see_all)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.ORANGE)
            setPadding(
                StatusUi.dp(context, 12), StatusUi.dp(context, 6),
                StatusUi.dp(context, 12), StatusUi.dp(context, 6),
            )
            isClickable = true
            setOnClickListener { open(activity, compose = false) }
        })
        container.addView(titleRow)
        container.addView(TextView(context).apply {
            setText(R.string.status_subtitle)
            textSize = 13f
            setTextColor(StatusUi.muted(context))
            setPadding(0, StatusUi.dp(context, 2), 0, StatusUi.dp(context, 8))
        })

        val circlesRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        circlesRow.addView(
            StatusUi.circle(
                context,
                context.getString(R.string.status_your_status),
                own = true,
            ) { open(activity, compose = true) }
        )
        container.addView(HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(circlesRow)
        })

        val notice = TextView(context).apply {
            textSize = 13f
            setTextColor(StatusUi.muted(context))
            setPadding(0, StatusUi.dp(context, 6), 0, StatusUi.dp(context, 6))
            visibility = android.view.View.GONE
        }
        container.addView(notice)

        Thread {
            try {
                val posts = ForgeStatus.fetchPosts(ForgeStatus.deviceId(context))
                val authors = posts.distinctBy { it.authorId }.take(12)
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    authors.forEach { post ->
                        circlesRow.addView(
                            StatusUi.circle(context, post.authorName, own = false) {
                                open(activity, compose = false)
                            }
                        )
                    }
                }
            } catch (e: ForgeStatus.StatusException) {
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    notice.setText(
                        if (e.tablesMissing) R.string.status_server_not_activated
                        else R.string.status_load_failed
                    )
                    notice.visibility = android.view.View.VISIBLE
                    notice.isClickable = true
                    notice.setOnClickListener { bind(container, activity) }
                }
            }
        }.start()
    }

    private fun open(activity: Activity, compose: Boolean) {
        val intent = Intent(activity, StatusActivity::class.java)
        intent.putExtra(StatusActivity.EXTRA_COMPOSE, compose)
        activity.startActivity(intent)
    }
}
