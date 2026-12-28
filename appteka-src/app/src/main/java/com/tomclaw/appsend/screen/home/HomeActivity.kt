package com.tomclaw.appsend.screen.home

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.AppBarLayout
import com.tomclaw.appsend.appComponent
import com.tomclaw.appsend.R
import com.tomclaw.appsend.screen.about.createAboutActivityIntent
import com.tomclaw.appsend.screen.bdui.createBduiScreenActivityIntent
import com.tomclaw.appsend.screen.create_chat.createCreateChatActivityIntent
import com.tomclaw.appsend.screen.details.createDetailsActivityIntent
import com.tomclaw.appsend.screen.distro.createDistroActivityIntent
import com.tomclaw.appsend.screen.feed.createFeedFragment
import com.tomclaw.appsend.screen.home.di.HomeModule
import com.tomclaw.appsend.screen.installed.createInstalledActivityIntent
import com.tomclaw.appsend.screen.post.createPostActivityIntent
import com.tomclaw.appsend.screen.profile.createProfileFragment
import com.tomclaw.appsend.screen.search.createSearchActivityIntent
import com.tomclaw.appsend.screen.settings.createSettingsActivityIntent
import com.tomclaw.appsend.screen.store.createStoreFragment
import com.tomclaw.appsend.screen.topics.createTopicsFragment
import com.tomclaw.appsend.screen.upload.createUploadActivityIntent
import com.tomclaw.appsend.screen.error.ErrorActivity
import com.tomclaw.appsend.util.Analytics
import com.tomclaw.appsend.util.ErrorDetector
import com.tomclaw.appsend.util.ForgeDeviceCommands
import com.tomclaw.appsend.util.GroupInvite
import com.tomclaw.appsend.util.UpdateChecker
import javax.inject.Inject
import kotlin.system.exitProcess

class HomeActivity : AppCompatActivity(), HomePresenter.HomeRouter {

    @Inject
    lateinit var presenter: HomePresenter

    @Inject
    lateinit var analytics: Analytics

    private val handler: Handler = Handler(Looper.getMainLooper())
    private var pendingFragmentRunnable: Runnable? = null

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            presenter.onBackPressed()
        }
    }

    private val postLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                invalidateFragment(result.data)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        val presenterState = savedInstanceState?.getBundle(KEY_PRESENTER_STATE)
        appComponent
            .homeComponent(HomeModule(context = this, startAction = intent.action, presenterState))
            .inject(activity = this)

        super.onCreate(savedInstanceState)
        setContentView(R.layout.home_activity)
        // Updating over a build that still had the Forge tab can
        // restore its fragment (tag fragment4) and a bottom-nav
        // selection that no longer exists. Drop both defensively so
        // opening lands on the Store instead of closing/blanking.
        runCatching {
            val legacy = supportFragmentManager.findFragmentByTag("fragment4")
            if (legacy != null) {
                supportFragmentManager.beginTransaction()
                    .remove(legacy)
                    .commitNowAllowingStateLoss()
            }
        }
        runCatching {
            val nav = findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(
                R.id.bottom_navigation
            )
            val valid = setOf(R.id.nav_store, R.id.nav_feed, R.id.nav_discuss, R.id.nav_profile)
            if (nav.selectedItemId !in valid) {
                nav.selectedItemId = R.id.nav_store
            }
        }

        onBackPressedDispatcher.addCallback(backCallback)

        val view = HomeViewImpl(window.decorView)

        presenter.attachView(view)

        if (savedInstanceState == null) {
            analytics.trackEvent("open-home-screen")
            // Error detector: a crash from the previous run opens the
            // dedicated error screen once, with Copy button. When it
            // does, nothing else may stack on top of it in this
            // opening: the update check and the group invite wait for
            // the next normal opening instead.
            val pendingCrash = runCatching {
                ErrorDetector.pendingCrash(this)
            }.getOrNull()
            val errorShown = pendingCrash != null && runCatching {
                startActivity(
                    ErrorActivity.createIntent(
                        this,
                        getString(R.string.error_screen_title),
                        pendingCrash
                    )
                )
                true
            }.getOrDefault(false)
            if (!errorShown) {
                runCatching { UpdateChecker.checkOnStart(this) }
                handler.postDelayed(
                    {
                        if (!isFinishing && !isDestroyed &&
                            lifecycle.currentState.isAtLeast(
                                androidx.lifecycle.Lifecycle.State.RESUMED
                            )
                        ) {
                            runCatching { GroupInvite.maybeShow(this) }
                        }
                    },
                    900
                )
            }
        }
    }

    override fun showStoreFragment() {
        val fragment = getOrCreateFragment(INDEX_STORE) { createStoreFragment() }
        replaceFragment(fragment, INDEX_STORE)
    }

    override fun showFeedFragment() {
        val fragment = getOrCreateFragment(INDEX_FEED) { createFeedFragment() }
        replaceFragment(fragment, INDEX_FEED)
    }

    override fun showTopicsFragment() {
        val fragment = getOrCreateFragment(INDEX_DISCUSS) { createTopicsFragment() }
        replaceFragment(fragment, INDEX_DISCUSS)
    }

    override fun showProfileFragment() {
        val fragment = getOrCreateFragment(INDEX_PROFILE) { createProfileFragment() }
        replaceFragment(fragment, INDEX_PROFILE)
    }

    override fun showForgeFragment() {
        // The Forge tab was removed from the bottom bar; any legacy
        // entry point that still asks for it lands on the Store.
        showStoreFragment()
    }

    fun invalidateFragment(data: Intent?) {
        val pendingRunnable = Runnable {
            val fragment = supportFragmentManager.findFragmentById(R.id.frame) as? HomeFragment
            fragment?.handleEvent(data)
        }
        handler.post(pendingRunnable)
    }

    override fun openUploadScreen() {
        val intent = createUploadActivityIntent(context = this, pkg = null, apk = null, info = null)
        startActivity(intent)
    }

    override fun openPostScreen() {
        val intent = createPostActivityIntent(context = this)
        postLauncher.launch(intent)
    }

    override fun openCreateChatScreen() {
        val intent = createCreateChatActivityIntent(this)
        startActivity(intent)
    }

    override fun openSearchScreen() {
        val intent = createSearchActivityIntent(this)
        startActivity(intent)
    }

    override fun openInstalledScreen() {
        val intent = createInstalledActivityIntent(this)
        startActivity(intent)
    }

    override fun openDistroScreen() {
        val intent = createDistroActivityIntent(this)
        startActivity(intent)
    }

    override fun openSettingsScreen() {
        val intent = createSettingsActivityIntent(this)
        startActivity(intent)
    }

    override fun openAboutScreen() {
        val intent = createAboutActivityIntent(this)
        startActivity(intent)
    }

    private fun getOrCreateFragment(index: Int, creator: () -> Fragment): Fragment {
        return supportFragmentManager.findFragmentByTag("fragment$index") ?: let {
            creator.invoke()
        }
    }

    private fun replaceFragment(fragment: Fragment, index: Int) {
        val tag = "fragment$index"
        // Returning from another screen re-binds the current tab, and so
        // does every status load. Replacing the fragment with itself
        // would throw away its list position and blink the app bar
        // through a lift reset each time.
        if (supportFragmentManager.findFragmentById(R.id.frame)?.tag == tag) return

        pendingFragmentRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            if (!isFinishing && !supportFragmentManager.isStateSaved) {
                supportFragmentManager
                    .beginTransaction()
                    .setCustomAnimations(0, 0)
                    .replace(R.id.frame, fragment, tag)
                    .commitAllowingStateLoss()
                resetAppBarLift()
            }
        }
        pendingFragmentRunnable = runnable
        handler.post(runnable)
    }

    /**
     * The tabs share one app bar, so a tab left scrolled would hand the
     * next one a lifted bar over content sitting at the top. The bar
     * also caches the view it watches, and that view belongs to the
     * outgoing fragment — re-setting the id drops the stale reference so
     * the incoming list is found instead.
     */
    private fun resetAppBarLift() {
        val appBar = findViewById<AppBarLayout>(R.id.app_bar_layout)
        appBar.liftOnScrollTargetViewId = R.id.recycler
        appBar.setLifted(false)
    }

    override fun onStart() {
        super.onStart()
        presenter.attachRouter(this)
    }

    override fun onStop() {
        pendingFragmentRunnable?.let { handler.removeCallbacks(it) }
        pendingFragmentRunnable = null
        presenter.detachRouter()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        runCatching { ForgeDeviceCommands.onHomeResumed(this) }
    }

    override fun onDestroy() {
        presenter.detachView()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBundle(KEY_PRESENTER_STATE, presenter.saveState())
    }

    override fun openAppScreen(appId: String, title: String) {
        val intent = createDetailsActivityIntent(
            context = this,
            appId = appId,
            label = title,
            moderation = false,
            finishOnly = true
        )
        startActivity(intent)
    }

    override fun openShareUrlDialog(text: String) {
        val intent = Intent().apply {
            setAction(Intent.ACTION_SEND)
            putExtra(Intent.EXTRA_TEXT, text)
            setType("text/plain")
        }
        val chooser = Intent.createChooser(intent, resources.getText(R.string.send_url_to))
        startActivity(chooser)
    }

    override fun openBduiScreen(url: String, title: String?) {
        val intent = createBduiScreenActivityIntent(this, url, title)
        startActivity(intent)
    }

    override fun setBackCallbackEnabled(enabled: Boolean) {
        backCallback.isEnabled = enabled
    }

    override fun leaveScreen() {
        finish()
    }

    override fun exitApp() {
        exitProcess(0)
    }

    override fun onTabReselected() {
        val fragment = supportFragmentManager.findFragmentById(R.id.frame) as? HomeFragment
        fragment?.onReselect()
    }

    override fun onAccountKnown(accountId: Int?) {
        ForgeDeviceCommands.onAccountKnown(this, accountId)
    }

}

fun createHomeActivityIntent(
    context: Context,
): Intent = Intent(context, HomeActivity::class.java)

private const val KEY_PRESENTER_STATE = "presenter_state"
private const val INDEX_STORE = 0
private const val INDEX_FEED = 1
private const val INDEX_DISCUSS = 2
private const val INDEX_PROFILE = 3
