package com.tomclaw.appsend.screen.status

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.ForgeStatus
import com.tomclaw.appsend.util.StatusUi
import com.tomclaw.imageloader.util.fetch
import java.io.ByteArrayOutputStream

/**
 * Status Forge: single scroll screen (no tabs) with status
 * circles, a compose card (text + image) and posts with
 * reactions, on our Supabase server. When the server is not
 * activated yet the screen says so plainly and shows no
 * invented posts; every failure is visible with a retry.
 */
class StatusActivity : AppCompatActivity() {

    private lateinit var circlesRow: LinearLayout
    private lateinit var noticeCard: LinearLayout
    private lateinit var noticeText: TextView
    private lateinit var postsContainer: LinearLayout
    private lateinit var emptyText: TextView
    private lateinit var nameInput: EditText
    private lateinit var textInput: EditText
    private lateinit var imagePreview: ImageView
    private lateinit var publishButton: Button
    private var pickedImage: Uri? = null
    private var serverReady = false

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedImage = uri
            imagePreview.setImageURI(uri)
            imagePreview.visibility = View.VISIBLE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.status_title)
        setContentView(buildContent())
        loadPosts()
    }

    private fun dp(value: Int): Int = StatusUi.dp(this, value)

    private fun buildContent(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(StatusUi.background(this@StatusActivity))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(10), dp(16), dp(4))
        }
        topBar.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_arrow_back)
            setColorFilter(StatusUi.text(this@StatusActivity))
            setPadding(dp(10), dp(10), dp(10), dp(10))
            isClickable = true
            contentDescription = getString(R.string.status_title)
            setOnClickListener { finish() }
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        })
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            )
        }
        titles.addView(TextView(this).apply {
            setText(R.string.status_title)
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.text(this@StatusActivity))
        })
        titles.addView(TextView(this).apply {
            setText(R.string.status_subtitle)
            textSize = 13f
            setTextColor(StatusUi.muted(this@StatusActivity))
        })
        topBar.addView(titles)
        topBar.addView(TextView(this).apply {
            setText(R.string.status_refresh)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.ORANGE)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            isClickable = true
            setOnClickListener { loadPosts() }
        })
        StatusUi.applyBarInsets(topBar, bottom = false)
        root.addView(topBar)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f,
            )
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(32))
        }
        scroll.addView(content)
        StatusUi.applyBarInsets(scroll, top = false, includeIme = true)
        root.addView(scroll)

        circlesRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        content.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(circlesRow)
        })

        // Honest notice (server not activated / load failure) with retry.
        noticeText = TextView(this).apply {
            textSize = 14f
            setTextColor(StatusUi.text(this@StatusActivity))
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            )
        }
        noticeCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = StatusUi.cardBackground(this@StatusActivity)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12) }
        }
        noticeCard.addView(noticeText)
        noticeCard.addView(TextView(this).apply {
            setText(R.string.retry)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.ORANGE)
            setPadding(dp(12), dp(8), dp(4), dp(8))
            isClickable = true
            setOnClickListener { loadPosts() }
        })
        content.addView(noticeCard)

        content.addView(Button(this).apply {
            setText(R.string.status_new_title)
            isAllCaps = false
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = StatusUi.orangePill(this@StatusActivity)
            setOnClickListener {
                startActivity(
                    android.content.Intent(
                        this@StatusActivity, StatusCreateActivity::class.java,
                    )
                )
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54),
            ).apply { topMargin = dp(12) }
        })

        emptyText = TextView(this).apply {
            setText(R.string.status_empty)
            textSize = 15f
            setTextColor(StatusUi.muted(this@StatusActivity))
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(28), dp(16), dp(28))
            visibility = View.GONE
        }
        content.addView(emptyText)

        postsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        content.addView(postsContainer)
        return root
    }

    private fun buildComposeCard(): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = StatusUi.cardBackground(this@StatusActivity)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12) }
        }
        card.addView(TextView(this).apply {
            setText(R.string.status_compose_title)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.text(this@StatusActivity))
        })
        nameInput = EditText(this).apply {
            hint = getString(R.string.status_name_hint)
            setText(ForgeStatus.authorName(this@StatusActivity))
            setTextColor(StatusUi.text(this@StatusActivity))
            setHintTextColor(StatusUi.muted(this@StatusActivity))
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(10) }
        }
        card.addView(nameInput)
        textInput = EditText(this).apply {
            hint = getString(R.string.status_text_hint)
            setTextColor(StatusUi.text(this@StatusActivity))
            setHintTextColor(StatusUi.muted(this@StatusActivity))
            minLines = 2
            maxLines = 6
            gravity = Gravity.TOP
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(6) }
        }
        card.addView(textInput)
        imagePreview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(200),
            ).apply { topMargin = dp(10) }
        }
        card.addView(imagePreview)

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12) }
        }
        actions.addView(Button(this).apply {
            setText(R.string.status_add_image)
            isAllCaps = false
            setTextColor(StatusUi.ORANGE)
            background = StatusUi.cardBackground(this@StatusActivity)
            setOnClickListener {
                pickImage.launch(
                    androidx.activity.result.PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        .build()
                )
            }
            layoutParams = LinearLayout.LayoutParams(
                0, dp(52), 1f,
            ).apply { marginEnd = dp(10) }
        })
        publishButton = Button(this).apply {
            setText(R.string.status_publish)
            isAllCaps = false
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = StatusUi.orangePill(this@StatusActivity)
            setOnClickListener { publish() }
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
        }
        actions.addView(publishButton)
        card.addView(actions)
        return card
    }

    private fun loadPosts() {
        noticeCard.visibility = View.GONE
        Thread {
            try {
                val posts = ForgeStatus.fetchPosts(ForgeStatus.deviceId(this))
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    serverReady = true
                    renderPosts(posts)
                }
            } catch (e: ForgeStatus.StatusException) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    serverReady = false
                    noticeText.setText(
                        if (e.tablesMissing) R.string.status_server_not_activated
                        else R.string.status_load_failed
                    )
                    noticeCard.visibility = View.VISIBLE
                    renderCircles(emptyList())
                    postsContainer.removeAllViews()
                    emptyText.visibility = View.GONE
                }
            }
        }.start()
    }

    private fun renderCircles(posts: List<ForgeStatus.Post>) {
        circlesRow.removeAllViews()
        circlesRow.addView(
            StatusUi.circle(this, getString(R.string.status_your_status), own = true) {
                startActivity(
                    android.content.Intent(this, StatusCreateActivity::class.java)
                )
            }
        )
        posts.distinctBy { it.authorId }.take(12).forEach { post ->
            circlesRow.addView(
                StatusUi.circle(this, post.authorName, own = false) {
                    val intent = android.content.Intent(
                        this, StatusViewerActivity::class.java,
                    )
                    intent.putExtra(
                        StatusViewerActivity.EXTRA_AUTHOR_ID, post.authorId,
                    )
                    startActivity(intent)
                }
            )
        }
    }

    private fun renderPosts(posts: List<ForgeStatus.Post>) {
        renderCircles(posts)
        postsContainer.removeAllViews()
        emptyText.visibility = if (posts.isEmpty()) View.VISIBLE else View.GONE
        val myId = ForgeStatus.deviceId(this)
        posts.forEach { post -> postsContainer.addView(postCard(post, myId)) }
    }

    private fun postCard(post: ForgeStatus.Post, myId: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = StatusUi.cardBackground(this@StatusActivity)
            setPadding(dp(16), dp(16), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12) }
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = post.authorName.trim().take(1).uppercase().ifBlank { "?" }
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.text(this@StatusActivity))
            gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(
                    if (StatusUi.isDark(this@StatusActivity))
                        Color.rgb(0x2A, 0x2A, 0x2D) else Color.rgb(0xFF, 0xED, 0xDE)
                )
                setStroke(dp(3), StatusUi.ORANGE)
            }
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        })
        val who = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            )
        }
        who.addView(TextView(this).apply {
            text = post.authorName
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.text(this@StatusActivity))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        who.addView(TextView(this).apply {
            text = StatusUi.timeAgo(this@StatusActivity, post.createdAtMs)
            textSize = 13f
            setTextColor(StatusUi.muted(this@StatusActivity))
        })
        header.addView(who)
        if (post.authorId == myId) {
            header.addView(TextView(this).apply {
                setText(R.string.delete)
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(StatusUi.ORANGE)
                setPadding(dp(10), dp(8), dp(4), dp(8))
                isClickable = true
                setOnClickListener { deletePost(post) }
            })
        }
        card.addView(header)

        if (post.kind == "text" && post.text.isNotBlank()) {
            card.addView(TextView(this).apply {
                text = post.text
                textSize = 20f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(
                        try {
                            Color.parseColor(post.bgColor ?: "#F96D00")
                        } catch (e: Exception) {
                            StatusUi.ORANGE
                        }
                    )
                    cornerRadius = dp(16).toFloat()
                }
                setPadding(dp(20), dp(36), dp(20), dp(36))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp(12) }
            })
        } else if (post.text.isNotBlank()) {
            card.addView(TextView(this).apply {
                text = post.text
                textSize = 16f
                setTextColor(StatusUi.text(this@StatusActivity))
                setLineSpacing(0f, 1.25f)
                setPadding(0, dp(12), 0, 0)
            })
        }
        if (!post.imageUrl.isNullOrBlank()) {
            card.addView(ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(220),
                ).apply { topMargin = dp(12) }
                fetch(post.imageUrl) { centerCrop() }
            })
        }

        val reactions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        val heart = ImageView(this).apply {
            setImageResource(
                if (post.likedByMe) R.drawable.ic_favorite
                else R.drawable.ic_favorite_outline
            )
            setColorFilter(
                if (post.likedByMe) StatusUi.ORANGE
                else StatusUi.muted(this@StatusActivity)
            )
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        }
        val count = TextView(this).apply {
            text = post.likeCount.toString()
            textSize = 15f
            setTextColor(StatusUi.muted(this@StatusActivity))
            setPadding(dp(2), 0, dp(16), 0)
        }
        val likeClick = View.OnClickListener { toggleLike(post, heart, count) }
        heart.isClickable = true
        heart.setOnClickListener(likeClick)
        count.isClickable = true
        count.setOnClickListener(likeClick)
        reactions.addView(heart)
        reactions.addView(count)
        card.addView(reactions)
        return card
    }

    private fun toggleLike(post: ForgeStatus.Post, heart: ImageView, count: TextView) {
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
                    heart.setColorFilter(
                        if (target) StatusUi.ORANGE else StatusUi.muted(this)
                    )
                    count.text = post.likeCount.toString()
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

    private fun deletePost(post: ForgeStatus.Post) {
        Thread {
            try {
                ForgeStatus.deletePost(post.id)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    toast(R.string.status_deleted)
                    loadPosts()
                }
            } catch (e: ForgeStatus.StatusException) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    toast(
                        if (e.tablesMissing) R.string.status_server_not_activated
                        else R.string.status_delete_failed
                    )
                }
            }
        }.start()
    }

    private fun publish() {
        val name = nameInput.text.toString().trim()
        val text = textInput.text.toString().trim()
        if (name.isBlank()) {
            toast(R.string.status_name_required)
            nameInput.requestFocus()
            return
        }
        if (text.isBlank() && pickedImage == null) {
            toast(R.string.status_text_or_image_required)
            textInput.requestFocus()
            return
        }
        ForgeStatus.saveAuthorName(this, name)
        publishButton.isEnabled = false
        publishButton.setText(R.string.status_publishing)
        val imageUri = pickedImage
        Thread {
            try {
                var imageUrl: String? = null
                if (imageUri != null) {
                    val jpeg = compressImage(imageUri)
                        ?: throw ForgeStatus.StatusException("image", false)
                    imageUrl = ForgeStatus.uploadImage(
                        ForgeStatus.deviceId(this), jpeg,
                    )
                }
                ForgeStatus.createPost(
                    ForgeStatus.deviceId(this), name, text, imageUrl,
                )
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    publishButton.isEnabled = true
                    publishButton.setText(R.string.status_publish)
                    textInput.setText("")
                    pickedImage = null
                    imagePreview.visibility = View.GONE
                    toast(R.string.status_published)
                    loadPosts()
                }
            } catch (e: ForgeStatus.StatusException) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    publishButton.isEnabled = true
                    publishButton.setText(R.string.status_publish)
                    toast(
                        when {
                            e.tablesMissing -> R.string.status_server_not_activated
                            e.message == "image" -> R.string.status_image_failed
                            else -> R.string.status_post_failed
                        }
                    )
                }
            }
        }.start()
    }

    /** Downscales to at most 1280px and compresses as JPEG. */
    private fun compressImage(uri: Uri): ByteArray? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 1280) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return null
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.toByteArray()
        } catch (e: Exception) {
            null
        }
    }

    private fun toast(resId: Int) {
        Toast.makeText(this, resId, Toast.LENGTH_LONG).show()
    }

    companion object {
        const val EXTRA_COMPOSE = "compose"
    }
}
