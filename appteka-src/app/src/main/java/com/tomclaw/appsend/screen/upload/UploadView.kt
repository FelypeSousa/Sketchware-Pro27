package com.tomclaw.appsend.screen.upload

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.animation.ValueAnimator.INFINITE
import android.animation.ValueAnimator.REVERSE
import android.annotation.SuppressLint
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.tomclaw.appsend.util.adapter.SimpleRecyclerAdapter
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import com.jakewharton.rxrelay3.PublishRelay
import com.tomclaw.appsend.R
import com.tomclaw.appsend.categories.CategoryItem
import com.tomclaw.appsend.screen.upload.adapter.other_versions.VersionItem
import com.tomclaw.appsend.util.applyBottomInsetsWithImeAsMargin
import com.tomclaw.appsend.util.ActionItem
import com.tomclaw.appsend.util.ActionsAdapter
import com.tomclaw.appsend.util.bind
import com.tomclaw.appsend.util.hide
import com.tomclaw.appsend.util.hideWithAlphaAnimation
import com.tomclaw.appsend.util.show
import com.tomclaw.appsend.util.showWithAlphaAnimation
import com.tomclaw.appsend.util.svgToDrawable
import com.tomclaw.imageloader.util.fetch
import io.reactivex.rxjava3.core.Observable


interface UploadView {

    fun showProgress()

    fun showContent()

    fun contentUpdated()

    fun showError()

    fun hideError()

    fun showUnauthorizedError()

    fun showAgreementError()

    fun showCategories(items: List<CategoryItem>)

    fun showVersionsDialog(items: List<VersionItem>)

    fun showUploadDialog()

    fun showUploadProgress()

    fun resetUploadProgress()

    fun setAppIcon(url: String?)

    fun setUploadAppInfo(name: String, version: String, size: Long)

    fun setUploadProgress(value: Int)

    fun scrollToTop()

    fun navigationClicks(): Observable<Unit>

    fun retryClicks(): Observable<Unit>

    fun categorySelectedClicks(): Observable<CategoryItem>

    fun categoryClearedClicks(): Observable<Unit>

    fun versionClicks(): Observable<VersionItem>

    fun cancelClicks(): Observable<Unit>

    fun loginClicks(): Observable<Unit>

    fun pickAppClicks(): Observable<Int>

}

class UploadViewImpl(
    view: View,
    private val preferences: UploadPreferencesProvider,
    private val adapter: SimpleRecyclerAdapter
) : UploadView {

    private val context = view.context
    private val toolbar: Toolbar = view.findViewById(R.id.toolbar)
    private val flipper: ViewFlipper = view.findViewById(R.id.flipper)
    private val recycler: RecyclerView = view.findViewById(R.id.recycler)
    private val error: View = view.findViewById(R.id.error)
    private val progress: View = view.findViewById(R.id.overlay_progress)
    private val retryButton: View = view.findViewById(R.id.retry_button)
    private val uploadProgress: ProgressBar = view.findViewById(R.id.upload_progress)
    private val uploadPercent: TextView = view.findViewById(R.id.upload_percent)
    private val uploadStage: TextView = view.findViewById(R.id.upload_stage)
    private val appIcon: ImageView = view.findViewById(R.id.app_icon)
    private val appIconContainer: View = view.findViewById(R.id.app_icon_container)
    private val cancelButton: View = view.findViewById(R.id.cancel_button)
    private val uploadAppName: TextView = view.findViewById(R.id.upload_app_name)
    private val uploadAppMeta: TextView = view.findViewById(R.id.upload_app_meta)
    private val stageIcons = listOf(R.id.stage1_icon, R.id.stage2_icon, R.id.stage3_icon, R.id.stage4_icon)
        .map { view.findViewById<android.widget.ImageView>(it) }
    private val stageSpinners = listOf(R.id.stage1_spinner, R.id.stage2_spinner, R.id.stage3_spinner, R.id.stage4_spinner)
        .map { view.findViewById<View>(it) }
    private val stageTexts = listOf(R.id.stage1_text, R.id.stage2_text, R.id.stage3_text, R.id.stage4_text)
        .map { view.findViewById<TextView>(it) }

    private val navigationRelay = PublishRelay.create<Unit>()
    private val retryRelay = PublishRelay.create<Unit>()
    private val categorySelectedRelay = PublishRelay.create<CategoryItem>()
    private val categoryClearedRelay = PublishRelay.create<Unit>()
    private val versionRelay = PublishRelay.create<VersionItem>()
    private val cancelRelay = PublishRelay.create<Unit>()
    private val loginRelay = PublishRelay.create<Unit>()
    private val pickAppRelay = PublishRelay.create<Int>()

    private var bounceAnimator: ValueAnimator? = null
    private var rotationAnimator: ValueAnimator? = null

    private val layoutManager: LinearLayoutManager

    init {
        toolbar.setNavigationOnClickListener { navigationRelay.accept(Unit) }
        retryButton.setOnClickListener { retryRelay.accept(Unit) }
        cancelButton.setOnClickListener { cancelRelay.accept(Unit) }

        val orientation = RecyclerView.VERTICAL
        layoutManager = LinearLayoutManager(view.context, orientation, false)
        adapter.setHasStableIds(true)
        recycler.adapter = adapter
        recycler.layoutManager = layoutManager
        recycler.itemAnimator = DefaultItemAnimator()
        recycler.itemAnimator?.changeDuration = DURATION_MEDIUM

        // Insets: content keeps clear of the navigation bar, and of the
        // keyboard so the field being filled in stays in sight.
        recycler.applyBottomInsetsWithImeAsMargin()
    }

    override fun showProgress() {
        progress.showWithAlphaAnimation(animateFully = true)
    }

    override fun showContent() {
        flipper.displayedChild = CHILD_CONTENT
        progress.hideWithAlphaAnimation(animateFully = false)
        bounceAnimator?.cancel()
        rotationAnimator?.cancel()
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun contentUpdated() {
        adapter.notifyDataSetChanged()
    }

    override fun showError() {
        error.show()
    }

    override fun hideError() {
        error.hide()
    }

    override fun showUnauthorizedError() {
        Snackbar
            .make(recycler, R.string.authorization_required_message, Snackbar.LENGTH_INDEFINITE)
            .setAction(R.string.login_button) {
                loginRelay.accept(Unit)
            }
            .show()
    }

    override fun showAgreementError() {
        Snackbar
            .make(recycler, R.string.agree_with_upload_notice, Snackbar.LENGTH_LONG)
            .show()
    }

    override fun showCategories(items: List<CategoryItem>) {
        val dialog = BottomSheetDialog(context)

        val actionView = View.inflate(context, R.layout.bottom_sheet_actions, null)
        val actionsRecycler: RecyclerView = actionView.findViewById(R.id.actions_recycler)

        val actions = mutableListOf<ActionItem>()

        // "Not defined" item
        actions.add(
            ActionItem(
                id = 0,
                title = context.getString(R.string.category_not_defined),
                iconRes = R.drawable.ic_category,
                iconSvg = null
            )
        )

        // Category items
        for (item in items) {
            actions.add(
                ActionItem(
                    id = item.id,
                    title = item.title,
                    iconRes = 0,
                    iconSvg = item.icon
                )
            )
        }

        val actionsAdapter = ActionsAdapter(actions) { itemId ->
            dialog.dismiss()
            if (itemId == 0) {
                categoryClearedRelay.accept(Unit)
            } else {
                items.find { it.id == itemId }?.let {
                    categorySelectedRelay.accept(it)
                }
            }
        }

        actionsRecycler.layoutManager = LinearLayoutManager(context)
        actionsRecycler.adapter = actionsAdapter

        dialog.setContentView(actionView)
        dialog.show()
    }

    override fun showVersionsDialog(items: List<VersionItem>) {
        val bottomSheetDialog = BottomSheetDialog(context)
        val sheetView = View.inflate(context, R.layout.bottom_sheet_actions, null)
        val actionsRecycler: RecyclerView = sheetView.findViewById(R.id.actions_recycler)

        val actions = items.map { item ->
            val icon = if (item.compatible) {
                if (item.newer) R.drawable.ic_new else R.drawable.ic_download_circle
            } else {
                R.drawable.ic_alert_circle
            }
            ActionItem(item.versionId, item.title, icon)
        }

        val actionsAdapter = ActionsAdapter(actions) { actionId ->
            bottomSheetDialog.dismiss()
            items.find { it.versionId == actionId }?.let {
                versionRelay.accept(it)
            }
        }

        actionsRecycler.layoutManager = LinearLayoutManager(context)
        actionsRecycler.adapter = actionsAdapter

        bottomSheetDialog.setContentView(sheetView)
        bottomSheetDialog.show()
    }

    override fun showUploadDialog() {
        val bottomSheetDialog = BottomSheetDialog(context)
        val sheetView = View.inflate(context, R.layout.bottom_sheet_actions, null)
        val actionsRecycler: RecyclerView = sheetView.findViewById(R.id.actions_recycler)

        val actions = listOf(
            ActionItem(MENU_APK, context.getString(R.string.pick_apk), R.drawable.ic_file_apk_box),
            ActionItem(MENU_INSTALLED, context.getString(R.string.pick_installed), R.drawable.ic_apps_box)
        )

        val actionsAdapter = ActionsAdapter(actions) { actionId ->
            bottomSheetDialog.dismiss()
            pickAppRelay.accept(actionId)
        }

        actionsRecycler.layoutManager = LinearLayoutManager(context)
        actionsRecycler.adapter = actionsAdapter

        bottomSheetDialog.setContentView(sheetView)
        bottomSheetDialog.show()
    }

    override fun showUploadProgress() {
        flipper.displayedChild = CHILD_UPLOAD
        // Modern sending screen: icon stays still with an orange glow,
        // no bouncing/tilting. Stage text follows real progress.
        appIcon.rotation = 0f
        appIconContainer.setPadding(0, 0, 0, 0)
    }

    override fun resetUploadProgress() {
        showUploadProgress()
        uploadProgress.progress = 0
        uploadPercent.bind(context.getString(R.string.percent, 0))
    }

    override fun setAppIcon(url: String?) {
        if (url.isNullOrEmpty()) {
            appIcon.scaleType = ImageView.ScaleType.CENTER_CROP
            appIcon.setImageResource(R.drawable.app_placeholder)
        } else {
            appIcon.fetch(url) {
                centerCrop()
                placeholder(R.drawable.app_placeholder)
                onLoading { imageView ->
                    imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                    imageView.setImageResource(R.drawable.app_placeholder)
                }
            }
        }
    }

    override fun setUploadAppInfo(name: String, version: String, size: Long) {
        uploadAppName.text = name
        uploadAppMeta.text = if (version.isNotEmpty() && size > 0) {
            context.getString(
                R.string.upload_version_size, version,
                android.text.format.Formatter.formatFileSize(context, size)
            )
        } else if (size > 0) {
            android.text.format.Formatter.formatFileSize(context, size)
        } else {
            version
        }
    }

    override fun setUploadProgress(value: Int) {
        if (flipper.displayedChild != CHILD_UPLOAD) showUploadProgress()
        uploadProgress.setProgressWithAnimation(value, 500)
        uploadPercent.bind(context.getString(R.string.percent, value))
        uploadStage.text = context.getString(
            when {
                value >= 100 -> R.string.upload_stage_publishing
                value > 0 -> R.string.upload_stage_sending
                else -> R.string.upload_stage_preparing
            }
        )
        // Checklist stages derived from real upload progress:
        // APK < 30, screenshots 30-54, feature card 55-89,
        // publishing 90-100 (65% shows card as current, like mockup).
        val current = when {
            value >= 90 -> 3
            value >= 55 -> 2
            value >= 30 -> 1
            else -> 0
        }
        stageIcons.forEachIndexed { index, icon ->
            val done = value >= 100 || index < current
            val active = !done && index == current
            icon.visibility = if (active) View.INVISIBLE else View.VISIBLE
            stageSpinners[index].visibility = if (active) View.VISIBLE else View.GONE
            if (done) {
                icon.setImageResource(R.drawable.ic_check_circle)
                icon.setColorFilter(0xFFF96D00.toInt())
            } else if (!active) {
                icon.setImageResource(R.drawable.ic_stage_pending)
                icon.clearColorFilter()
            }
            stageTexts[index].setTextColor(
                if (done || active) {
                    val tv = android.util.TypedValue()
                    context.theme.resolveAttribute(R.attr.text_primary_color, tv, true)
                    tv.data
                } else {
                    val tv = android.util.TypedValue()
                    context.theme.resolveAttribute(R.attr.text_secondary_color, tv, true)
                    tv.data
                }
            )
        }
    }

    override fun scrollToTop() {
        recycler.scrollToPosition(0)
    }

    override fun navigationClicks(): Observable<Unit> = navigationRelay

    override fun retryClicks(): Observable<Unit> = retryRelay

    override fun categorySelectedClicks(): Observable<CategoryItem> = categorySelectedRelay

    override fun categoryClearedClicks(): Observable<Unit> = categoryClearedRelay

    override fun versionClicks(): Observable<VersionItem> = versionRelay

    override fun cancelClicks(): Observable<Unit> = cancelRelay

    override fun loginClicks(): Observable<Unit> = loginRelay

    override fun pickAppClicks(): Observable<Int> = pickAppRelay

    @SuppressLint("AnimatorKeep")
    fun ProgressBar.setProgressWithAnimation(progress: Int, duration: Long = 1500) {
        val objectAnimator = ObjectAnimator.ofInt(this, "progress", progress)
        objectAnimator.duration = duration
        objectAnimator.interpolator = LinearInterpolator()
        objectAnimator.start()
    }

}

private const val DURATION_MEDIUM = 300L
private const val CHILD_CONTENT = 0
private const val CHILD_UPLOAD = 1
internal const val MENU_APK = 1
internal const val MENU_INSTALLED = 2
