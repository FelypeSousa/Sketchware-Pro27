package com.tomclaw.appsend.screen.status

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.ForgeStatus
import com.tomclaw.appsend.util.StatusUi
import com.tomclaw.imageloader.util.fetch

/**
 * Full-screen status viewer: progress bar, tap right/left to
 * move, reply field and like at the bottom, comments one tap
 * away. Single screen, no tabs.
 */
class StatusViewerActivity : AppCompatActivity() {

    private lateinit var container: FrameLayout
    private var posts: List<ForgeStatus.Post> = emptyList()
    private var index = 0
    private var progress = 0
    private val handler = Handler(Looper.getMainLooper())
    private var progressBar: ProgressBar? = null
    private var ticking = false

    private val tick = object : Runnable {
        override fun run() {
            if (!ticking) return
            progress += 2
            progressBar?.progress = progress
            if (progress >= 100) {
                next()
            } else {
                handler.postDelayed(this, 100)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        setContentView(container)
        load()
    }

    override fun onPause() {
        super.onPause()
        stopTicking()
    }

    override fun onResume() {
        super.onResume()
        if (posts.isNotEmpty()) startTicking()
    }

    private fun dp(value: Int): Int = StatusUi.dp(this, value)

    private fun load() {
        val authorId = intent.getStringExtra(EXTRA_AUTHOR_ID)
        Thread {
            try {
                val all = ForgeStatus.fetchPosts(ForgeStatus.deviceId(this))
                val filtered = if (authorId.isNullOrBlank()) all
                else all.filter { it.authorId == authorId }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    posts = filtered
                    if (posts.isEmpty()) {
                        toast(R.string.status_empty)
                        finish()
                    } else {
                        index = 0
                        showPost()
                    }
                }
            } catch (e: ForgeStatus.StatusException) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    toast(
                        if (e.tablesMissing) R.string.status_server_not_activated
                        else R.string.status_load_failed
                    )
                    finish()
                }
            }
        }.start()
    }

    private fun startTicking() {
        stopTicking()
        ticking = true
        handler.postDelayed(tick, 100)
    }

    private fun stopTicking() {
        ticking = false
        handler.removeCallbacks(tick)
    }

    private fun next() {
        if (index + 1 < posts.size) {
            index++
            showPost()
        } else {
            finish()
        }
    }

    private fun previous() {
        if (index > 0) {
            index--
            showPost()
        } else {
            progress = 0
            progressBar?.progress = 0
        }
    }

    private fun showPost() {
        val post = posts[index]
        progress = 0
        container.removeAllViews()

        if (post.kind == "text") {
            val bg = try {
                Color.parseColor(post.bgColor ?: "#F96D00")
            } catch (e: Exception) {
                StatusUi.ORANGE
            }
            container.addView(View(this).apply {
                setBackgroundColor(bg)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
            })
            container.addView(TextView(this).apply {
                text = post.text
                textSize = 42f
                setLineSpacing(0f, 1.15f)
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER,
                ).apply {
                    marginStart = dp(24)
                    marginEnd = dp(24)
                    bottomMargin = dp(72)
                }
            })
        } else {
            container.addView(ImageView(this).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
                if (!post.imageUrl.isNullOrBlank()) {
                    fetch(post.imageUrl) { centerCrop() }
                }
            })
            if (post.text.isNotBlank()) {
                container.addView(TextView(this).apply {
                    text = post.text
                    textSize = 17f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        setColor(Color.argb(140, 0, 0, 0))
                        cornerRadius = dp(16).toFloat()
                    }
                    setPadding(dp(16), dp(10), dp(16), dp(10))
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM,
                    ).apply {
                        marginStart = dp(16)
                        marginEnd = dp(16)
                        bottomMargin = dp(160)
                    }
                })
            }
        }

        // Tap zones: left third previous, right third next.
        container.addView(View(this).apply {
            isClickable = true
            setOnClickListener { previous() }
            layoutParams = FrameLayout.LayoutParams(
                dp(110), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.START,
            ).apply { topMargin = dp(120); bottomMargin = dp(150) }
        })
        container.addView(View(this).apply {
            isClickable = true
            setOnClickListener { next() }
            layoutParams = FrameLayout.LayoutParams(
                dp(110), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END,
            ).apply { topMargin = dp(120); bottomMargin = dp(150) }
        })

        // Progress + author header.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), 0)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP,
            )
        }
        progressBar = ProgressBar(
            this, null, android.R.attr.progressBarStyleHorizontal,
        ).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            progressBackgroundTintList =
                android.content.res.ColorStateList.valueOf(Color.argb(90, 255, 255, 255))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(4),
            )
        }
        header.addView(progressBar)
        val who = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        who.addView(TextView(this).apply {
            text = post.authorName.trim().take(1).uppercase().ifBlank { "?" }
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(90, 0, 0, 0))
                setStroke(dp(3), StatusUi.ORANGE)
            }
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
        })
        val names = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            )
        }
        names.addView(TextView(this).apply {
            text = post.authorName
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        names.addView(TextView(this).apply {
            text = StatusUi.timeAgo(this@StatusViewerActivity, post.createdAtMs)
            textSize = 13f
            setTextColor(Color.rgb(0xDD, 0xDD, 0xDD))
        })
        who.addView(names)
        who.addView(TextView(this).apply {
            text = "✕"
            textSize = 20f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(8), dp(4), dp(8))
            isClickable = true
            setOnClickListener { finish() }
        })
        header.addView(who)
        StatusUi.applyBarInsets(header, bottom = false)
        container.addView(header)

        // Bottom: reply + like + comments.
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(16))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM,
            )
        }
        val replyInput = EditText(this).apply {
            hint = getString(R.string.status_reply_hint)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(0xCC, 0xCC, 0xCC))
            background = GradientDrawable().apply {
                setColor(Color.argb(120, 0, 0, 0))
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.argb(160, 255, 255, 255))
            }
            setPadding(dp(18), dp(12), dp(18), dp(12))
            maxLines = 2
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            ).apply { marginEnd = dp(10) }
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) stopTicking() else startTicking()
            }
        }
        bottom.addView(replyInput)
        bottom.addView(TextView(this).apply {
            text = "➤"
            textSize = 19f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(StatusUi.ORANGE)
            }
            isClickable = true
            contentDescription = getString(R.string.status_reply)
            setOnClickListener { sendReply(post, replyInput) }
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
                .apply { marginEnd = dp(8) }
        })
        val heart = ImageView(this).apply {
            setImageResource(
                if (post.likedByMe) R.drawable.ic_favorite
                else R.drawable.ic_favorite_outline
            )
            setColorFilter(if (post.likedByMe) StatusUi.ORANGE else Color.WHITE)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            isClickable = true
            contentDescription = getString(R.string.status_like)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }
        heart.setOnClickListener { toggleLike(post, heart) }
        bottom.addView(heart)
        bottom.addView(TextView(this).apply {
            setText(R.string.status_comments)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(10), dp(4), dp(10))
            isClickable = true
            setOnClickListener {
                stopTicking()
                val intent = Intent(
                    this@StatusViewerActivity, StatusCommentsActivity::class.java,
                )
                intent.putExtra(StatusCommentsActivity.EXTRA_STATUS_ID, post.id)
                intent.putExtra(StatusCommentsActivity.EXTRA_AUTHOR_ID, post.authorId)
                intent.putExtra(StatusCommentsActivity.EXTRA_AUTHOR_NAME, post.authorName)
                startActivity(intent)
            }
        })
        StatusUi.applyBarInsets(bottom, top = false, includeIme = true)
        container.addView(bottom)
        startTicking()
    }

    private fun sendReply(post: ForgeStatus.Post, input: EditText) {
        val text = input.text.toString().trim()
        if (text.isBlank()) return
        val name = ForgeStatus.authorName(this)
        if (name.isBlank()) {
            toast(R.string.status_name_required)
            return
        }
        Thread {
            try {
                ForgeStatus.addComment(
                    post.id, null, ForgeStatus.deviceId(this), name, text,
                )
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    input.setText("")
                    toast(R.string.status_reply_sent)
                }
            } catch (e: ForgeStatus.StatusException) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    toast(
                        if (e.tablesMissing) R.string.status_server_not_activated
                        else R.string.status_comment_failed
                    )
                }
            }
        }.start()
    }

    private fun toggleLike(post: ForgeStatus.Post, heart: ImageView) {
        val target = !post.likedByMe
        Thread {
            try {
                ForgeStatus.setLiked(post.id, ForgeStatus.deviceId(this), target)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    post.likedByMe = target
                    post.likeCount += if (target) 1 else -1
                    if (post.likeCount < 0) post.likeCount = 0
                    heart.setImageResource(
                        if (target) R.drawable.ic_favorite
                        else R.drawable.ic_favorite_outline
                    )
                    heart.setColorFilter(if (target) StatusUi.ORANGE else Color.WHITE)
                }
            } catch (e: ForgeStatus.StatusException) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    toast(
                        if (e.tablesMissing) R.string.status_server_not_activated
                        else R.string.status_like_failed
                    )
                }
            }
        }.start()
    }

    private fun toast(resId: Int) {
        Toast.makeText(this, resId, Toast.LENGTH_LONG).show()
    }

    companion object {
        const val EXTRA_AUTHOR_ID = "author_id"
    }
}
