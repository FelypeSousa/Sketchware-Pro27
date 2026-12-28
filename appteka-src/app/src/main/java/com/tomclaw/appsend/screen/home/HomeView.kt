package com.tomclaw.appsend.screen.home

import android.view.MenuItem
import android.view.View
import android.widget.Button
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.appcompat.widget.Toolbar
import androidx.core.view.isVisible
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.tomclaw.appsend.util.ForgeSnackbar
import com.jakewharton.rxrelay3.PublishRelay
import com.tomclaw.appsend.R
import com.tomclaw.appsend.core.permissions.Capability
import com.tomclaw.appsend.core.permissions.CapabilityHintResolver
import com.tomclaw.appsend.util.applyBottomInsets
import com.tomclaw.appsend.util.applyBottomInsetsAsMargin
import com.tomclaw.appsend.util.applyBottomMarginForView
import com.tomclaw.appsend.util.applyTopInsets
import com.tomclaw.appsend.util.clicks
import com.tomclaw.appsend.util.hide
import com.tomclaw.appsend.util.show
import io.reactivex.rxjava3.core.Observable

interface HomeView {

    fun showStoreToolbar()

    fun showFeedToolbar()

    fun showDiscussToolbar()

    fun showProfileToolbar()

    fun showForgeToolbar()

    fun selectStoreTab()

    fun selectDiscussTab()

    fun selectProfileTab()

    fun showUnreadBadge(count: Int)

    fun showFeedBadge(count: Int)

    fun showModerationBadge(count: Int)

    fun hideUnreadBadge()

    fun hideFeedBadge()

    fun hideModerationBadge()

    fun showUpdateBlock()

    fun hideUpdateBlock()

    fun showUploadButton()

    fun showPostButton()

    fun showCreateChatButton()

    fun hideFabButtons()

    fun showStatusDialog(block: Boolean, title: String?, message: String)

    /**
     * Surface a denied global capability to the user. Implementations
     * should render the hint (resolved via CapabilityHintResolver) as a
     * Material 3 Snackbar near the active FAB so the cause is obvious
     * without blocking the screen.
     */
    fun showCapabilityDenied(
        capability: com.tomclaw.appsend.core.permissions.Capability,
    )

    fun storeClicks(): Observable<Unit>

    fun feedClicks(): Observable<Unit>

    fun discussClicks(): Observable<Unit>

    fun profileClicks(): Observable<Unit>

    fun forgeClicks(): Observable<Unit>

    fun uploadClicks(): Observable<Unit>

    fun postClicks(): Observable<Unit>

    fun createChatClicks(): Observable<Unit>

    fun updateClicks(): Observable<Unit>

    fun laterClicks(): Observable<Unit>

    fun searchClicks(): Observable<Unit>

    fun profileShareClicks(): Observable<Unit>

    fun installedClicks(): Observable<Unit>

    fun distroClicks(): Observable<Unit>

    fun settingsClicks(): Observable<Unit>

    fun aboutClicks(): Observable<Unit>

    fun exitAppClicks(): Observable<Unit>

    fun tabReselectClicks(): Observable<Unit>

}

class HomeViewImpl(view: View) : HomeView {

    private val context = view.context
    private val coordinator: View = view.findViewById(R.id.coordinator)
    private val appBar: View = view.findViewById(R.id.app_bar_layout)
    private val toolbar: Toolbar = view.findViewById(R.id.toolbar)
    private val storeHeader: View = view.findViewById(R.id.store_header)
    private val storePublishButton: View = view.findViewById(R.id.store_publish_button)
    private val storeSearchBar: View = view.findViewById(R.id.store_search_bar)
    private val storeFilters: View = view.findViewById(R.id.store_filters)
    private val updateBlock: View = view.findViewById(R.id.update_block)
    private val frameLayout: View = view.findViewById(R.id.frame)
    private val bottomNavigation: BottomNavigationView = view.findViewById(R.id.bottom_navigation)
    private val uploadButton: FloatingActionButton = view.findViewById(R.id.fab_upload)
    private val postButton: FloatingActionButton = view.findViewById(R.id.fab_post)
    private val createChatButton: FloatingActionButton = view.findViewById(R.id.fab_create_chat)
    private val updateButton: Button = view.findViewById(R.id.update)
    private val laterButton: Button = view.findViewById(R.id.update_later)

    private val storeRelay = PublishRelay.create<Unit>()
    private val feedRelay = PublishRelay.create<Unit>()
    private val discussRelay = PublishRelay.create<Unit>()
    private val profileRelay = PublishRelay.create<Unit>()
    private val forgeRelay = PublishRelay.create<Unit>()
    private val uploadRelay = PublishRelay.create<Unit>()
    private val postRelay = PublishRelay.create<Unit>()
    private val createChatRelay = PublishRelay.create<Unit>()
    private val updateRelay = PublishRelay.create<Unit>()
    private val laterRelay = PublishRelay.create<Unit>()
    private val searchRelay = PublishRelay.create<Unit>()
    private val profileShareRelay = PublishRelay.create<Unit>()
    private val installedRelay = PublishRelay.create<Unit>()
    private val distroRelay = PublishRelay.create<Unit>()
    private val settingsRelay = PublishRelay.create<Unit>()
    private val aboutRelay = PublishRelay.create<Unit>()
    private val exitAppRelay = PublishRelay.create<Unit>()
    private val tabReselectRelay = PublishRelay.create<Unit>()

    init {
        toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.menu_search -> searchRelay.accept(Unit)
                R.id.menu_share -> profileShareRelay.accept(Unit)
                R.id.menu_installed -> installedRelay.accept(Unit)
                R.id.menu_distro -> distroRelay.accept(Unit)
                R.id.menu_settings -> settingsRelay.accept(Unit)
                R.id.menu_about -> aboutRelay.accept(Unit)
            }
            true
        }

        bottomNavigation.setOnItemSelectedListener { item: MenuItem ->
            when (item.itemId) {
                R.id.nav_store -> storeRelay.accept(Unit)
                R.id.nav_feed -> feedRelay.accept(Unit)
                R.id.nav_discuss -> discussRelay.accept(Unit)
                R.id.nav_profile -> profileRelay.accept(Unit)
                // No Forge tab in the bottom bar anymore; any other
                // (legacy/restored) item falls back to the Store.
                else -> storeRelay.accept(Unit)
            }
            true
        }

        bottomNavigation.setOnItemReselectedListener { tabReselectRelay.accept(Unit) }

        // The store header's publish/search affordances reuse the same
        // relays as the FAB and toolbar search, so the capability
        // guard and routing stay exactly as they were.
        storePublishButton.clicks(uploadRelay)
        storeSearchBar.clicks(searchRelay)
        uploadButton.clicks(uploadRelay)
        postButton.clicks(postRelay)
        createChatButton.clicks(createChatRelay)
        updateButton.clicks(updateRelay)
        laterButton.clicks(laterRelay)

        // Apply edge-to-edge insets. The top one belongs to the app bar,
        // which takes it as padding and so paints its own background —
        // lifted colour included — behind the status bar. Padding the
        // coordinator here instead would push the bar clear of the
        // status bar and apply the inset twice.
        // Top inset on the shared app bar: without this the
        // News/Discussions/Profile toolbar title sat under the
        // status bar clock. The store header shares this bar, so
        // all four tabs now start below the status bar.
        appBar.applyTopInsets()
        bottomNavigation.applyBottomInsets()
        frameLayout.applyBottomMarginForView(bottomNavigation)
        uploadButton.applyBottomInsetsAsMargin()
        postButton.applyBottomInsetsAsMargin()
        createChatButton.applyBottomInsetsAsMargin()
    }

    override fun showStoreToolbar() {
        // The store tab carries its own branded header (logo, publish
        // button, search bar) instead of the shared toolbar.
        toolbar.isVisible = false
        storeHeader.isVisible = true
        with(toolbar) {
            setTitle(R.string.tab_store)
            menu.clear()
            inflateMenu(R.menu.store_menu)
            invalidateMenu()
        }
        // Filters are part of the store's chrome, so they come and go
        // with its title and menu. The store screen owns what they do;
        // the app bar only owns where they sit.
        storeFilters.isVisible = true
    }

    override fun showFeedToolbar() {
        toolbar.isVisible = true
        storeHeader.isVisible = false
        with(toolbar) {
            setTitle(R.string.tab_feed)
            menu.clear()
            inflateMenu(R.menu.home_menu)
            invalidateMenu()
        }
        storeFilters.isVisible = false
    }

    override fun showDiscussToolbar() {
        toolbar.isVisible = true
        storeHeader.isVisible = false
        with(toolbar) {
            setTitle(R.string.tab_discuss)
            menu.clear()
            inflateMenu(R.menu.home_menu)
            invalidateMenu()
        }
        storeFilters.isVisible = false
    }

    override fun showProfileToolbar() {
        toolbar.isVisible = true
        storeHeader.isVisible = false
        with(toolbar) {
            setTitle(R.string.tab_profile)
            menu.clear()
            inflateMenu(R.menu.user_menu)
            invalidateMenu()
        }
        storeFilters.isVisible = false
    }

    override fun showForgeToolbar() {
        toolbar.isVisible = true
        storeHeader.isVisible = false
        with(toolbar) {
            setTitle(R.string.forge_create_title)
            menu.clear()
            inflateMenu(R.menu.home_menu)
            invalidateMenu()
        }
        storeFilters.isVisible = false
    }

    override fun selectStoreTab() {
        bottomNavigation.selectedItemId = R.id.nav_store
    }

    override fun selectDiscussTab() {
        bottomNavigation.selectedItemId = R.id.nav_discuss
    }

    override fun selectProfileTab() {
        bottomNavigation.selectedItemId = R.id.nav_profile
    }

    override fun showUnreadBadge(count: Int) {
        bottomNavigation.getOrCreateBadge(R.id.nav_discuss).apply {
            number = count
            isVisible = true
        }
    }

    override fun showFeedBadge(count: Int) {
        bottomNavigation.getOrCreateBadge(R.id.nav_feed).apply {
            number = count
            isVisible = true
        }
    }

    override fun showModerationBadge(count: Int) {
        bottomNavigation.getOrCreateBadge(R.id.nav_profile).apply {
            number = count
            isVisible = true
        }
    }

    override fun hideUnreadBadge() {
        bottomNavigation.getBadge(R.id.nav_discuss)?.apply {
            clearNumber()
            isVisible = false
        }
    }

    override fun hideFeedBadge() {
        bottomNavigation.getBadge(R.id.nav_feed)?.apply {
            clearNumber()
            isVisible = false
        }
    }

    override fun hideModerationBadge() {
        bottomNavigation.getBadge(R.id.nav_profile)?.apply {
            clearNumber()
            isVisible = false
        }
    }

    override fun showUpdateBlock() {
        updateBlock.show()
    }

    override fun hideUpdateBlock() {
        updateBlock.hide()
    }

    override fun showUploadButton() {
        uploadButton.show()
    }

    override fun showPostButton() {
        postButton.show()
    }

    override fun showCreateChatButton() {
        createChatButton.show()
    }

    override fun hideFabButtons() {
        uploadButton.hide()
        postButton.hide()
        createChatButton.hide()
    }

    override fun showStatusDialog(block: Boolean, title: String?, message: String) {
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(!block)
            .setPositiveButton(R.string.ok) { _, _ ->
                if (block) {
                    exitAppRelay.accept(Unit)
                }
            }
            .show()
    }

    override fun showCapabilityDenied(capability: Capability) {
        val text = CapabilityHintResolver(context.resources).resolveText(capability)
        // Anchor on the bottom navigation so the Snackbar floats above
        // it (rather than overlaying it) and the FAB does not jump
        // upward via the default Snackbar/FAB CoordinatorLayout
        // behaviour. Material 3 Expressive Snackbar guideline.
        ForgeSnackbar.make(coordinator, text, Snackbar.LENGTH_LONG)
            .setAnchorView(bottomNavigation)
            .show()
    }

    override fun storeClicks(): Observable<Unit> = storeRelay

    override fun feedClicks(): Observable<Unit> = feedRelay

    override fun discussClicks(): Observable<Unit> = discussRelay

    override fun profileClicks(): Observable<Unit> = profileRelay

    override fun forgeClicks(): Observable<Unit> = forgeRelay

    override fun uploadClicks(): Observable<Unit> = uploadRelay

    override fun postClicks(): Observable<Unit> = postRelay

    override fun createChatClicks(): Observable<Unit> = createChatRelay

    override fun updateClicks(): Observable<Unit> = updateRelay

    override fun laterClicks(): Observable<Unit> = laterRelay

    override fun searchClicks(): Observable<Unit> = searchRelay

    override fun profileShareClicks(): Observable<Unit> = profileShareRelay

    override fun installedClicks(): Observable<Unit> = installedRelay

    override fun distroClicks(): Observable<Unit> = distroRelay

    override fun settingsClicks(): Observable<Unit> = settingsRelay

    override fun aboutClicks(): Observable<Unit> = aboutRelay

    override fun exitAppClicks(): Observable<Unit> = exitAppRelay

    override fun tabReselectClicks(): Observable<Unit> = tabReselectRelay

}
