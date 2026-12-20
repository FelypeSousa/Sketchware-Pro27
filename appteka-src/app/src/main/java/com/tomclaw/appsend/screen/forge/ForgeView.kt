package com.tomclaw.appsend.screen.forge

import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import com.jakewharton.rxrelay3.PublishRelay
import com.tomclaw.appsend.R
import com.tomclaw.appsend.screen.store.adapter.app.AppItem
import com.tomclaw.appsend.util.clicks
import com.tomclaw.imageloader.util.fetch
import io.reactivex.rxjava3.core.Observable
import java.text.NumberFormat
import java.util.Locale

interface ForgeView {

    fun downloadClicks(): Observable<Unit>

    /**
     * Real release data from GitHub, or null for the embedded
     * fallback already in the layout (v7.0.1, no size shown —
     * a size is only ever displayed when it is the real one).
     */
    fun showReleaseInfo(info: ForgeReleaseInfo?)

    fun showForgeApps(apps: List<AppItem>, loaded: Boolean, listener: (AppItem) -> Unit)

    fun scrollToTop()

}

class ForgeViewImpl(view: View) : ForgeView {

    private val scroll: NestedScrollView = view.findViewById(R.id.recycler)
    private val downloadButton: View = view.findViewById(R.id.forge_download_button)
    private val versionValue: TextView = view.findViewById(R.id.forge_ide_version_value)
    private val downloadNote: TextView = view.findViewById(R.id.forge_download_note)
    private val versionLine: TextView = view.findViewById(R.id.forge_version_line)
    private val whatsNewText: TextView = view.findViewById(R.id.forge_whats_new_text)
    private val bannerIcon: ImageView = view.findViewById(R.id.forge_banner_icon)
    private val identityIcon: ImageView = view.findViewById(R.id.forge_identity_icon)
    private val screenshotsContainer: LinearLayout =
        view.findViewById(R.id.forge_screenshots_container)
    private val forgeAppsScroll: View = view.findViewById(R.id.forge_made_scroll)
    private val forgeAppsContainer: LinearLayout =
        view.findViewById(R.id.forge_made_container)
    private val forgeAppsLoading: View = view.findViewById(R.id.forge_made_loading)
    private val forgeAppsEmpty: View = view.findViewById(R.id.forge_made_empty)

    private val downloadRelay = PublishRelay.create<Unit>()

    init {
        downloadButton.clicks(downloadRelay)
        bindIcon()
        bindScreenshots()
    }

    override fun downloadClicks(): Observable<Unit> = downloadRelay

    override fun showReleaseInfo(info: ForgeReleaseInfo?) {
        if (info == null) return // embedded fallback stays as-is
        val context = versionValue.context
        // Local copy so the null check smart-casts: info.version is a
        // String? property, and getString format args are non-null.
        val version = info.version
        if (version != null) {
            versionValue.text = version
            versionLine.text =
                context.getString(R.string.forge_version_line_dynamic, version)
        }
        if (info.sizeBytes > 0) {
            val size = formatSize(info.sizeBytes)
            downloadNote.text = if (version != null) {
                context.getString(
                    R.string.forge_download_note_dynamic, version, size
                )
            } else {
                context.getString(R.string.forge_download_note_size, size)
            }
        }
        info.whatsNew?.let { whatsNewText.text = it }
    }

    // Real size in MB with one decimal, locale-aware ("129 MB",
    // "123,4 MB" in pt-BR); a whole number drops the decimal.
    private fun formatSize(sizeBytes: Long): String {
        val megabytes = sizeBytes / 1_000_000.0
        val format = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 1
        }
        return format.format(megabytes) + " MB"
    }

    override fun showForgeApps(
        apps: List<AppItem>,
        loaded: Boolean,
        listener: (AppItem) -> Unit
    ) {
        // Loading, then the real apps or the honest empty state.
        forgeAppsLoading.isVisible = !loaded
        forgeAppsScroll.isVisible = apps.isNotEmpty()
        forgeAppsEmpty.isVisible = loaded && apps.isEmpty()
        bindAppCards(apps, listener)
    }

    override fun scrollToTop() {
        scroll.smoothScrollTo(0, 0)
    }

    // The real Sketchware Forge icon, in the banner and the identity
    // row. Decoded from a Base64 text asset; see ForgeImages.
    private fun bindIcon() {
        ForgeImages.into(bannerIcon, ForgeImages.ICON)
        ForgeImages.into(identityIcon, ForgeImages.ICON)
    }

    // Real Sketchware Forge screenshots in a horizontal carousel.
    private fun bindScreenshots() {
        screenshotsContainer.removeAllViews()
        val inflater = LayoutInflater.from(screenshotsContainer.context)
        ForgeImages.SCREENSHOTS.forEach { assetPath ->
            val card = inflater.inflate(
                R.layout.forge_screenshot_card,
                screenshotsContainer,
                false
            ) as ImageView
            ForgeImages.into(card, assetPath)
            screenshotsContainer.addView(card)
        }
    }

    // Same card as the store home "Made with Sketchware Forge"
    // carousel (store_best_item), seal included.
    private fun bindAppCards(apps: List<AppItem>, listener: (AppItem) -> Unit) {
        forgeAppsContainer.removeAllViews()
        val inflater = LayoutInflater.from(forgeAppsContainer.context)
        apps.forEach { app ->
            val card = inflater.inflate(R.layout.store_best_item, forgeAppsContainer, false)
            val image: ImageView = card.findViewById(R.id.best_card_image)
            val icon: ImageView = card.findViewById(R.id.best_app_icon)
            image.fetch((app.cardImage ?: app.icon).orEmpty()) {
                centerCrop()
                placeholder(R.drawable.app_placeholder)
            }
            icon.fetch(app.icon.orEmpty()) {
                centerCrop()
                placeholder(R.drawable.app_placeholder)
            }
            card.findViewById<TextView>(R.id.best_app_title).text = app.title
            card.findViewById<TextView>(R.id.best_app_category).text =
                app.category?.title ?: app.version
            val rating = if (app.rating > 0) {
                String.format(Locale.getDefault(), "★ %.1f", app.rating)
            } else ""
            card.findViewById<TextView>(R.id.best_app_meta).text =
                listOf(rating, app.size).filter { it.isNotBlank() }.joinToString("  •  ")
            card.findViewById<View>(R.id.best_forge_seal).isVisible = true
            card.setOnClickListener { listener(app) }
            card.findViewById<View>(R.id.best_install_button)
                .setOnClickListener { listener(app) }
            forgeAppsContainer.addView(card)
        }
    }

}
