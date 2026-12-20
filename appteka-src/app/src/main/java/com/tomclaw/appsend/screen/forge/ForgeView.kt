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
import java.util.Locale

interface ForgeView {

    fun downloadClicks(): Observable<Unit>

    fun showForgeApps(apps: List<AppItem>, loaded: Boolean, listener: (AppItem) -> Unit)

    fun scrollToTop()

}

class ForgeViewImpl(view: View) : ForgeView {

    private val scroll: NestedScrollView = view.findViewById(R.id.recycler)
    private val downloadButton: View = view.findViewById(R.id.forge_download_button)
    private val previewContainer: LinearLayout =
        view.findViewById(R.id.forge_preview_container)
    private val forgeAppsScroll: View = view.findViewById(R.id.forge_made_scroll)
    private val forgeAppsContainer: LinearLayout =
        view.findViewById(R.id.forge_made_container)
    private val forgeAppsLoading: View = view.findViewById(R.id.forge_made_loading)
    private val forgeAppsEmpty: View = view.findViewById(R.id.forge_made_empty)

    private val downloadRelay = PublishRelay.create<Unit>()

    init {
        downloadButton.clicks(downloadRelay)
        bindPreviewCards()
    }

    override fun downloadClicks(): Observable<Unit> = downloadRelay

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

    /**
     * Illustrative preview cards, labelled as such in the layout.
     * They are not screenshots and never claim to be: real captures
     * replace them when they exist.
     */
    private fun bindPreviewCards() {
        val previews = listOf(
            Triple(
                R.drawable.ic_forge_code,
                R.string.forge_preview_blocks_title,
                R.string.forge_preview_blocks_text
            ),
            Triple(
                R.drawable.ic_code,
                R.string.forge_preview_code_title,
                R.string.forge_preview_code_text
            ),
            Triple(
                R.drawable.ic_store,
                R.string.forge_preview_publish_title,
                R.string.forge_preview_publish_text
            )
        )
        previewContainer.removeAllViews()
        val inflater = LayoutInflater.from(previewContainer.context)
        previews.forEach { (iconRes, titleRes, textRes) ->
            val card = inflater.inflate(R.layout.forge_preview_card, previewContainer, false)
            card.findViewById<ImageView>(R.id.forge_preview_icon).setImageResource(iconRes)
            card.findViewById<TextView>(R.id.forge_preview_title).setText(titleRes)
            card.findViewById<TextView>(R.id.forge_preview_text).setText(textRes)
            previewContainer.addView(card)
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
