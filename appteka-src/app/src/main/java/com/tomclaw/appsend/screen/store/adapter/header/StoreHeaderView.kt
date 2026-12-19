package com.tomclaw.appsend.screen.store.adapter.header

import android.view.View
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.Item
import com.tomclaw.appsend.util.adapter.ItemBlueprint
import com.tomclaw.appsend.util.adapter.ItemPresenter
import com.tomclaw.appsend.util.adapter.ItemView
import com.tomclaw.appsend.util.adapter.ViewHolderBuilder

interface StoreHeaderView : ItemView {

    fun setOnFeaturedClickListener(listener: (() -> Unit)?)

    fun setOnSeeAllClickListener(listener: (() -> Unit)?)

}

class StoreHeaderViewHolder(view: View) : BaseItemViewHolder(view), StoreHeaderView {

    private val banner: View = view.findViewById(R.id.featured_banner)
    private val installButton: View = view.findViewById(R.id.featured_install_button)
    private val seeAll: View = view.findViewById(R.id.store_see_all)

    private var featuredListener: (() -> Unit)? = null
    private var seeAllListener: (() -> Unit)? = null

    init {
        banner.setOnClickListener { featuredListener?.invoke() }
        installButton.setOnClickListener { featuredListener?.invoke() }
        seeAll.setOnClickListener { seeAllListener?.invoke() }
    }

    override fun setOnFeaturedClickListener(listener: (() -> Unit)?) {
        featuredListener = listener
    }

    override fun setOnSeeAllClickListener(listener: (() -> Unit)?) {
        seeAllListener = listener
    }

    override fun onUnbind() {
        featuredListener = null
        seeAllListener = null
    }

}

class StoreHeaderPresenter(
    private val listener: StoreHeaderListener
) : ItemPresenter<StoreHeaderView, StoreHeaderItem> {

    override fun bindView(view: StoreHeaderView, item: StoreHeaderItem, position: Int) {
        view.setOnFeaturedClickListener { listener.onFeaturedClick() }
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
