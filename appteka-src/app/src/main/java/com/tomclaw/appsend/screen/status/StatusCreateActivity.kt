package com.tomclaw.appsend.screen.status

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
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
import java.io.ByteArrayOutputStream

/**
 * Novo status: choose Foto or Texto (mockup approved by Felipe).
 * Foto opens a full-screen editor with caption and orange send
 * button; Texto is big text on a colored background. Status
 * stays visible for 24 hours.
 */
class StatusCreateActivity : AppCompatActivity() {

    private lateinit var container: FrameLayout
    private lateinit var nameInput: EditText
    private var pickedImage: Uri? = null
    private var captionInput: EditText? = null
    private var sendButton: Button? = null

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedImage = uri
            showPhotoEditor(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = FrameLayout(this)
        setContentView(container)
        showChooser()
    }

    private fun dp(value: Int): Int = StatusUi.dp(this, value)

    private fun showChooser() {
        container.removeAllViews()
        val scroll = ScrollView(this).apply {
            setBackgroundColor(StatusUi.background(this@StatusCreateActivity))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(32))
        }
        scroll.addView(content)
        StatusUi.applyBarInsets(scroll)
        container.addView(scroll)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_arrow_back)
            setColorFilter(StatusUi.text(this@StatusCreateActivity))
            setPadding(dp(10), dp(10), dp(10), dp(10))
            isClickable = true
            setOnClickListener { finish() }
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        })
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, 0, 0)
        }
        titles.addView(TextView(this).apply {
            setText(R.string.status_new_title)
            textSize = 30f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.text(this@StatusCreateActivity))
        })
        titles.addView(TextView(this).apply {
            setText(R.string.status_new_subtitle)
            textSize = 15f
            setTextColor(StatusUi.muted(this@StatusCreateActivity))
        })
        header.addView(titles)
        content.addView(header)

        val cards = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(24) }
        }
        cards.addView(choiceCard(
            titleRes = R.string.status_photo,
            subtitleRes = R.string.status_photo_subtitle,
            glyph = "◎",
            filled = true,
        ) {
            if (!ensureName()) return@choiceCard
            pickImage.launch(
                androidx.activity.result.PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    .build()
            )
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(220), 1f)
                .apply { marginEnd = dp(12) }
        })
        cards.addView(choiceCard(
            titleRes = R.string.status_text_kind,
            subtitleRes = R.string.status_text_subtitle,
            glyph = "T",
            filled = false,
        ) {
            if (!ensureName()) return@choiceCard
            showTextEditor()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(220), 1f)
        })
        content.addView(cards)

        content.addView(TextView(this).apply {
            setText(R.string.status_visible_24h)
            textSize = 14f
            setTextColor(StatusUi.text(this@StatusCreateActivity))
            background = GradientDrawable().apply {
                setColor(
                    if (StatusUi.isDark(this@StatusCreateActivity))
                        Color.rgb(0x2A, 0x2A, 0x2D) else Color.rgb(0xFF, 0xED, 0xDE)
                )
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(16) }
        })

        nameInput = EditText(this).apply {
            hint = getString(R.string.status_name_hint)
            setText(ForgeStatus.authorName(this@StatusCreateActivity))
            setTextColor(StatusUi.text(this@StatusCreateActivity))
            setHintTextColor(StatusUi.muted(this@StatusCreateActivity))
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(20) }
        }
        content.addView(nameInput)

        content.addView(Button(this).apply {
            setText(R.string.status_open_gallery)
            isAllCaps = false
            textSize = 16f
            setTextColor(StatusUi.text(this@StatusCreateActivity))
            background = StatusUi.cardBackground(this@StatusCreateActivity)
            setOnClickListener {
                if (!ensureName()) return@setOnClickListener
                pickImage.launch(
                    androidx.activity.result.PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        .build()
                )
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(60),
            ).apply { topMargin = dp(16) }
        })
    }

    private fun choiceCard(
        titleRes: Int,
        subtitleRes: Int,
        glyph: String,
        filled: Boolean,
        onClick: () -> Unit,
    ): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(
                    when {
                        filled && !StatusUi.isDark(this@StatusCreateActivity) ->
                            Color.rgb(0xFF, 0xED, 0xDE)
                        else -> StatusUi.card(this@StatusCreateActivity)
                    }
                )
                cornerRadius = dp(24).toFloat()
                setStroke(
                    dp(1),
                    if (StatusUi.isDark(this@StatusCreateActivity))
                        Color.rgb(0x33, 0x33, 0x36) else Color.rgb(0xF3, 0xD9, 0xC2),
                )
            }
            setPadding(dp(20), dp(20), dp(20), dp(20))
            isClickable = true
            setOnClickListener { onClick() }
        }
        card.addView(TextView(this).apply {
            text = glyph
            textSize = 34f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(if (filled) Color.WHITE else StatusUi.ORANGE)
            background = GradientDrawable().apply {
                setColor(
                    if (filled) StatusUi.ORANGE
                    else if (StatusUi.isDark(this@StatusCreateActivity))
                        Color.rgb(0x2A, 0x2A, 0x2D) else Color.rgb(0xFF, 0xED, 0xDE)
                )
                cornerRadius = dp(22).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(dp(84), dp(84))
        })
        card.addView(TextView(this).apply {
            setText(titleRes)
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(StatusUi.text(this@StatusCreateActivity))
            setPadding(0, dp(18), 0, 0)
        })
        card.addView(TextView(this).apply {
            setText(subtitleRes)
            textSize = 15f
            setTextColor(StatusUi.muted(this@StatusCreateActivity))
            setPadding(0, dp(4), 0, 0)
        })
        return card
    }

    private fun ensureName(): Boolean {
        val name = nameInput.text.toString().trim()
        if (name.isBlank()) {
            toast(R.string.status_name_required)
            nameInput.requestFocus()
            return false
        }
        ForgeStatus.saveAuthorName(this, name)
        return true
    }

    /** Full-screen photo editor: image, caption, orange send. */
    private fun showPhotoEditor(uri: Uri) {
        container.removeAllViews()
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        root.addView(ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageURI(uri)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        })
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_arrow_back)
            setColorFilter(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            isClickable = true
            setOnClickListener { showChooser() }
            layoutParams = FrameLayout.LayoutParams(dp(52), dp(52)).apply {
                topMargin = dp(16)
                marginStart = dp(12)
            }
        }.also { StatusUi.applyTopInsetMargin(it, 16) })
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM,
            )
        }.also { StatusUi.applyBarInsets(it, top = false, includeIme = true) }
        captionInput = EditText(this).apply {
            hint = getString(R.string.status_caption_hint)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(0xCC, 0xCC, 0xCC))
            background = GradientDrawable().apply {
                setColor(Color.argb(140, 0, 0, 0))
                cornerRadius = dp(28).toFloat()
            }
            setPadding(dp(20), dp(14), dp(20), dp(14))
            maxLines = 3
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginEnd = dp(12) }
        }
        bottom.addView(captionInput)
        sendButton = Button(this).apply {
            text = "➤"
            textSize = 20f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(StatusUi.ORANGE)
            }
            contentDescription = getString(R.string.status_publish)
            setOnClickListener { publishPhoto() }
            layoutParams = LinearLayout.LayoutParams(dp(60), dp(60))
        }
        bottom.addView(sendButton)
        root.addView(bottom)
        container.addView(root)
    }

    /** Text status: big text on a colored background. */
    private fun showTextEditor() {
        container.removeAllViews()
        val colors = listOf(
            "#F96D00", "#7B1FA2", "#1565C0", "#2E7D32", "#C62828", "#212121",
        )
        var selected = colors[0]
        val root = FrameLayout(this)
        val backgroundView = View(this).apply {
            setBackgroundColor(Color.parseColor(selected))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }
        root.addView(backgroundView)
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_arrow_back)
            setColorFilter(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            isClickable = true
            setOnClickListener { showChooser() }
            layoutParams = FrameLayout.LayoutParams(dp(52), dp(52)).apply {
                topMargin = dp(16)
                marginStart = dp(12)
            }
        }.also { StatusUi.applyTopInsetMargin(it, 16) })
        val textInput = EditText(this).apply {
            hint = getString(R.string.status_text_hint)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(200, 255, 255, 255))
            textSize = 42f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.15f)
            setPadding(dp(8), dp(16), dp(8), dp(16))
            background = null
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ).apply {
                marginStart = dp(24)
                marginEnd = dp(24)
                bottomMargin = dp(72)
            }
        }
        root.addView(textInput)

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM,
            )
        }.also { StatusUi.applyBarInsets(it, top = false, includeIme = true) }
        val palette = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        colors.forEach { hex ->
            palette.addView(View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(hex))
                    setStroke(dp(2), Color.WHITE)
                }
                isClickable = true
                setOnClickListener {
                    selected = hex
                    backgroundView.setBackgroundColor(Color.parseColor(hex))
                }
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                    marginStart = dp(5)
                    marginEnd = dp(5)
                }
            })
        }
        bottom.addView(palette)
        sendButton = Button(this).apply {
            setText(R.string.status_publish)
            isAllCaps = false
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.argb(90, 0, 0, 0))
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.WHITE)
            }
            setOnClickListener {
                val text = textInput.text.toString().trim()
                if (text.isBlank()) {
                    toast(R.string.status_text_or_image_required)
                    return@setOnClickListener
                }
                publish(kind = "text", text = text, imageUri = null, bgColor = selected)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(56),
            ).apply { topMargin = dp(16) }
        }
        bottom.addView(sendButton)
        root.addView(bottom)
        container.addView(root)
        textInput.requestFocus()
    }

    private fun publishPhoto() {
        val uri = pickedImage ?: run {
            toast(R.string.status_image_failed)
            return
        }
        publish(
            kind = "photo",
            text = captionInput?.text?.toString()?.trim().orEmpty(),
            imageUri = uri,
            bgColor = null,
        )
    }

    private fun publish(kind: String, text: String, imageUri: Uri?, bgColor: String?) {
        val name = ForgeStatus.authorName(this)
        sendButton?.isEnabled = false
        Thread {
            try {
                var imageUrl: String? = null
                if (imageUri != null) {
                    val jpeg = compressImage(imageUri)
                        ?: throw ForgeStatus.StatusException("image", false)
                    imageUrl = ForgeStatus.uploadImage(ForgeStatus.deviceId(this), jpeg)
                }
                ForgeStatus.createPost(
                    ForgeStatus.deviceId(this), name, text, imageUrl, kind, bgColor,
                )
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    toast(R.string.status_published)
                    finish()
                }
            } catch (e: ForgeStatus.StatusException) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    sendButton?.isEnabled = true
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
}
