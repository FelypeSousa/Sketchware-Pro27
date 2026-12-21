package com.tomclaw.appsend.screen.status

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.ForgeStatus
import com.tomclaw.appsend.util.StatusUi

/**
 * Status comments, single screen: like a comment, reply to a
 * comment, and the status author's own replies are highlighted
 * with the Forge seal and a Developer label.
 */
class StatusCommentsActivity : AppCompatActivity() {

    private lateinit var listContainer: LinearLayout
    private lateinit var noticeText: TextView
    private lateinit var input: EditText
    private lateinit var replyingToText: TextView
    private var replyParent: ForgeStatus.Comment? = null
    private var statusId: String = ""
    private var statusAuthorId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        statusId = intent.getStringExtra(EXTRA_STATUS_ID).orEmpty()
        statusAuthorId = intent.getStringExtra(EXTRA_AUTHOR_ID).orEmpty()
        setContentView(buildContent())
        load()
    }

    private fun dp(value: Int): Int = StatusUi.dp(this, value)

    private fun buildContent(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(StatusUi.background(this@StatusCommentsActivity))
        }
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(10), dp(16), dp(6))
        }
        topBar.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_arrow_back)
            setColorFilter(StatusUi.text(this@StatusCommentsActivity))
            setPadding(dp(10), dp(10), dp(10), dp(10))
            isClickable = true
            setOnClickListener { finish() }
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        })
        topBar.addView(TextView(this).apply {
            setText(R.string.status_comments)
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.text(this@StatusCommentsActivity))
        })
        StatusUi.applyBarInsets(topBar, bottom = false)
        root.addView(topBar)

        noticeText = TextView(this).apply {
            textSize = 14f
            setTextColor(StatusUi.muted(this@StatusCommentsActivity))
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(18), dp(20), dp(18))
            visibility = View.GONE
        }
        root.addView(noticeText)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f,
            )
        }
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(6), dp(16), dp(20))
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        replyingToText = TextView(this).apply {
            textSize = 13f
            setTextColor(StatusUi.ORANGE)
            setPadding(dp(20), dp(8), dp(20), 0)
            visibility = View.GONE
            isClickable = true
            setOnClickListener {
                replyParent = null
                visibility = View.GONE
            }
        }
        root.addView(replyingToText)

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(14))
        }
        input = EditText(this).apply {
            hint = getString(R.string.status_comment_hint)
            setTextColor(StatusUi.text(this@StatusCommentsActivity))
            setHintTextColor(StatusUi.muted(this@StatusCommentsActivity))
            background = StatusUi.cardBackground(this@StatusCommentsActivity)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            maxLines = 3
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            ).apply { marginEnd = dp(10) }
        }
        StatusUi.applyBarInsets(bottom, top = false, includeIme = true)
        bottom.addView(input)
        bottom.addView(TextView(this).apply {
            text = "➤"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(StatusUi.ORANGE)
            }
            isClickable = true
            contentDescription = getString(R.string.status_reply)
            setOnClickListener { send() }
            layoutParams = LinearLayout.LayoutParams(dp(54), dp(54))
        })
        root.addView(bottom)
        return root
    }

    private fun load() {
        Thread {
            try {
                val comments = ForgeStatus.fetchComments(
                    statusId, ForgeStatus.deviceId(this),
                )
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    render(comments)
                }
            } catch (e: ForgeStatus.StatusException) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    noticeText.setText(
                        if (e.tablesMissing) R.string.status_server_not_activated
                        else R.string.status_load_failed
                    )
                    noticeText.visibility = View.VISIBLE
                    noticeText.isClickable = true
                    noticeText.setOnClickListener { load() }
                }
            }
        }.start()
    }

    private fun render(comments: List<ForgeStatus.Comment>) {
        listContainer.removeAllViews()
        if (comments.isEmpty()) {
            noticeText.setText(R.string.status_comments_empty)
            noticeText.visibility = View.VISIBLE
            return
        }
        noticeText.visibility = View.GONE
        val byParent = comments.groupBy { it.parentId }
        byParent[null].orEmpty().forEach { comment ->
            listContainer.addView(commentCard(comment, indent = 0))
            byParent[comment.id].orEmpty().forEach { reply ->
                listContainer.addView(commentCard(reply, indent = 36))
            }
        }
    }

    private fun commentCard(comment: ForgeStatus.Comment, indent: Int): View {
        val isDeveloper = comment.authorId == statusAuthorId &&
            statusAuthorId.isNotBlank()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = if (isDeveloper) {
                GradientDrawable().apply {
                    setColor(
                        if (StatusUi.isDark(this@StatusCommentsActivity))
                            Color.rgb(0x33, 0x22, 0x14) else Color.rgb(0xFF, 0xED, 0xDE)
                    )
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(1), StatusUi.ORANGE)
                }
            } else {
                StatusUi.cardBackground(this@StatusCommentsActivity)
            }
            setPadding(dp(16), dp(14), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(10)
                marginStart = dp(indent)
            }
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = comment.authorName
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.text(this@StatusCommentsActivity))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        if (isDeveloper) {
            header.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_forge_seal)
                contentDescription =
                    getString(R.string.forge_seal_content_description)
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                    marginStart = dp(6)
                }
            })
            header.addView(TextView(this).apply {
                setText(R.string.status_developer)
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(StatusUi.ORANGE)
                setPadding(dp(6), 0, 0, 0)
            })
        }
        header.addView(TextView(this).apply {
            text = StatusUi.timeAgo(this@StatusCommentsActivity, comment.createdAtMs)
            textSize = 12f
            setTextColor(StatusUi.muted(this@StatusCommentsActivity))
            setPadding(dp(8), 0, 0, 0)
        })
        card.addView(header)
        card.addView(TextView(this).apply {
            text = comment.text
            textSize = 15f
            setTextColor(StatusUi.text(this@StatusCommentsActivity))
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp(6), 0, 0)
        })
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        val heart = ImageView(this).apply {
            setImageResource(
                if (comment.likedByMe) R.drawable.ic_favorite
                else R.drawable.ic_favorite_outline
            )
            setColorFilter(
                if (comment.likedByMe) StatusUi.ORANGE
                else StatusUi.muted(this@StatusCommentsActivity)
            )
            setPadding(dp(4), dp(4), dp(4), dp(4))
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
        }
        val count = TextView(this).apply {
            text = comment.likeCount.toString()
            textSize = 14f
            setTextColor(StatusUi.muted(this@StatusCommentsActivity))
            setPadding(dp(2), 0, dp(18), 0)
            isClickable = true
        }
        val likeClick = View.OnClickListener { toggleLike(comment, heart, count) }
        heart.setOnClickListener(likeClick)
        count.setOnClickListener(likeClick)
        actions.addView(heart)
        actions.addView(count)
        actions.addView(TextView(this).apply {
            setText(R.string.status_reply)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.ORANGE)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            isClickable = true
            setOnClickListener {
                replyParent = comment
                replyingToText.text = getString(
                    R.string.status_replying_to, comment.authorName,
                )
                replyingToText.visibility = View.VISIBLE
                input.requestFocus()
            }
        })
        card.addView(actions)
        return card
    }

    private fun toggleLike(
        comment: ForgeStatus.Comment,
        heart: ImageView,
        count: TextView,
    ) {
        val target = !comment.likedByMe
        Thread {
            try {
                ForgeStatus.setCommentLiked(
                    comment.id, ForgeStatus.deviceId(this), target,
                )
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    comment.likedByMe = target
                    comment.likeCount += if (target) 1 else -1
                    if (comment.likeCount < 0) comment.likeCount = 0
                    heart.setImageResource(
                        if (target) R.drawable.ic_favorite
                        else R.drawable.ic_favorite_outline
                    )
                    heart.setColorFilter(
                        if (target) StatusUi.ORANGE else StatusUi.muted(this)
                    )
                    count.text = comment.likeCount.toString()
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

    private fun send() {
        val text = input.text.toString().trim()
        if (text.isBlank()) return
        val name = ForgeStatus.authorName(this)
        if (name.isBlank()) {
            toast(R.string.status_name_required)
            return
        }
        val parent = replyParent
        Thread {
            try {
                ForgeStatus.addComment(
                    statusId, parent?.id, ForgeStatus.deviceId(this), name, text,
                )
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    input.setText("")
                    replyParent = null
                    replyingToText.visibility = View.GONE
                    load()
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

    private fun toast(resId: Int) {
        Toast.makeText(this, resId, Toast.LENGTH_LONG).show()
    }

    companion object {
        const val EXTRA_STATUS_ID = "status_id"
        const val EXTRA_AUTHOR_ID = "author_id"
        const val EXTRA_AUTHOR_NAME = "author_name"
    }
}
