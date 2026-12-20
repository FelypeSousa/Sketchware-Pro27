package com.tomclaw.appsend.screen.store.adapter.header

import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import com.tomclaw.appsend.R
import com.tomclaw.appsend.screen.store.adapter.app.AppItem
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.Item
import com.tomclaw.appsend.util.adapter.ItemBlueprint
import com.tomclaw.appsend.util.adapter.ItemPresenter
import com.tomclaw.appsend.util.adapter.ItemView
import com.tomclaw.appsend.util.adapter.ViewHolderBuilder
import com.tomclaw.imageloader.util.fetch
import java.util.Locale

interface StoreHeaderView : ItemView {
    fun setBestApps(apps: List<AppItem>, listener: ((AppItem) -> Unit)?)
    fun setForgeApps(apps: List<AppItem>, loaded: Boolean, listener: ((AppItem) -> Unit)?)
    fun setOnSeeAllClickListener(listener: (() -> Unit)?)
}

class StoreHeaderViewHolder(view: View) : BaseItemViewHolder(view), StoreHeaderView {

    private val container: LinearLayout = view.findViewById(R.id.best_apps_container)
    private val forgeSection: View = view.findViewById(R.id.forge_section)
    private val forgeContainer: LinearLayout = view.findViewById(R.id.forge_apps_container)
    private val forgeScroll: View = view.findViewById(R.id.forge_apps_scroll)
    private val forgeEmpty: View = view.findViewById(R.id.forge_apps_empty)
    private val seeAll: View = view.findViewById(R.id.store_see_all)
    private val bestSeeAll: View = view.findViewById(R.id.store_best_see_all)
    private var seeAllListener: (() -> Unit)? = null

    init {
        seeAll.setOnClickListener { seeAllListener?.invoke() }
        bestSeeAll.setOnClickListener { seeAllListener?.invoke() }
    }

    override fun setBestApps(apps: List<AppItem>, listener: ((AppItem) -> Unit)?) {
        bindCards(container, apps, showForgeSeal = false, listener)
    }

    override fun setForgeApps(
        apps: List<AppItem>,
        loaded: Boolean,
        listener: ((AppItem) -> Unit)?
    ) {
        // Hidden while loading; once loaded, an empty result shows the
        // honest empty state instead of invented apps.
        forgeSection.isVisible = loaded
        forgeScroll.isVisible = apps.isNotEmpty()
        forgeEmpty.isVisible = loaded && apps.isEmpty()
        bindCards(forgeContainer, apps, showForgeSeal = true, listener)
    }

    private fun bindCards(
        container: LinearLayout,
        apps: List<AppItem>,
        showForgeSeal: Boolean,
        listener: ((AppItem) -> Unit)?
    ) {
        container.removeAllViews()
        val inflater = LayoutInflater.from(container.context)
        apps.forEach { app ->
            val card = inflater.inflate(R.layout.store_best_item, container, false)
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
            card.findViewById<View>(R.id.best_forge_seal).isVisible = showForgeSeal
            card.setOnClickListener { listener?.invoke(app) }
            card.findViewById<View>(R.id.best_install_button)
                .setOnClickListener { listener?.invoke(app) }
            container.addView(card)
        }
    }

    override fun setOnSeeAllClickListener(listener: (() -> Unit)?) {
        seeAllListener = listener
    }

    override fun onUnbind() {
        seeAllListener = null
    }
}

class StoreHeaderPresenter(
    private val listener: StoreHeaderListener
) : ItemPresenter<StoreHeaderView, StoreHeaderItem> {
    override fun bindView(view: StoreHeaderView, item: StoreHeaderItem, position: Int) {
        view.setBestApps(item.bestApps) { app -> listener.onBestAppClick(app.appId, app.title) }
        view.setForgeApps(item.forgeApps, item.forgeLoaded) { app ->
            listener.onForgeAppClick(app.appId, app.title)
        }
        view.setOnSeeAllClickListener { listener.onSeeAllClick() }
    }
}

class StoreHeaderBlueprint(override val presenter: ItemPresenter<StoreHeaderView, StoreHeaderItem>) :
    ItemBlueprint<StoreHeaderView, StoreHeaderItem> {
    override val viewHolderProvider = ViewHolderBuilder.ViewHolderProvider(
        layoutId = R.layout.store_banner_item,
        creator = { _, view -> StoreHeaderViewHolder(view) }
    )
    override fun isRelevantItem(item: Item) = item is StoreHeaderItem
}
