package com.tomclaw.appsend.screen.uploads

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.appcompat.app.AppCompatActivity
import com.tomclaw.appsend.util.adapter.ItemBinder
import com.tomclaw.appsend.util.adapter.AdapterPresenter
import com.tomclaw.appsend.util.adapter.SimpleRecyclerAdapter
import com.tomclaw.appsend.appComponent
import com.tomclaw.appsend.R
import com.tomclaw.appsend.screen.details.createDetailsActivityIntent
import com.tomclaw.appsend.screen.upload.createUploadActivityIntent
import com.tomclaw.appsend.util.ActionItem
import com.tomclaw.appsend.util.ActionsAdapter
import com.tomclaw.appsend.screen.uploads.di.UploadsModule
import com.tomclaw.appsend.util.Analytics
import com.tomclaw.appsend.util.ZipParcelable
import com.tomclaw.appsend.util.getParcelableCompat
import javax.inject.Inject

class UploadsActivity : AppCompatActivity(), UploadsPresenter.UploadsRouter {

    @Inject
    lateinit var presenter: UploadsPresenter

    @Inject
    lateinit var adapterPresenter: AdapterPresenter

    @Inject
    lateinit var binder: ItemBinder

    @Inject
    lateinit var analytics: Analytics

    private val invalidateDetailsResultLauncher =
        registerForActivityResult(StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                presenter.invalidateApps()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        val userId = intent.getIntExtra(EXTRA_USER_ID, 0)
        val isOwnApps = intent.getBooleanExtra(EXTRA_IS_OWN_APPS, false)
        val presenterState = savedInstanceState
            ?.getParcelableCompat(KEY_PRESENTER_STATE, ZipParcelable::class.java)
            ?.restore<Bundle>()
        appComponent
            .uploadsComponent(UploadsModule(this, userId, isOwnApps, presenterState))
            .inject(activity = this)

        super.onCreate(savedInstanceState)
        setContentView(R.layout.uploads_activity)

        val adapter = SimpleRecyclerAdapter(adapterPresenter, binder)
        val view = UploadsViewImpl(window.decorView, adapter)

        presenter.attachView(view)

        if (savedInstanceState == null) {
            analytics.trackEvent("open-files-screen")
        }
    }

    override fun onStart() {
        super.onStart()
        presenter.attachRouter(this)
    }

    override fun onStop() {
        presenter.detachRouter()
        super.onStop()
    }

    override fun onDestroy() {
        presenter.detachView()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(KEY_PRESENTER_STATE, ZipParcelable(presenter.saveState()))
    }

    override fun openAppScreen(appId: String, title: String) {
        openAppScreen(appId, title, openEdit = false)
    }

    private fun openAppScreen(appId: String, title: String, openEdit: Boolean) {
        val intent = createDetailsActivityIntent(
            context = this,
            appId = appId,
            label = title,
            moderation = false,
            finishOnly = true,
            openEdit = openEdit
        )
        invalidateDetailsResultLauncher.launch(intent)
    }

    override fun openEditOptions(
        appId: String,
        title: String,
        packageName: String,
        verCode: Int,
    ) {
        // Pencil on a published app: edit the listing, send a new
        // version, or just look at how the app is doing. Editing goes
        // through the details screen, which loads the per-app
        // capability from the server before opening the edit form, so
        // ownership is still validated server-side.
        val bottomSheetDialog = BottomSheetDialog(this)
        val sheetView = View.inflate(this, R.layout.bottom_sheet_actions, null)
        val actionsRecycler: RecyclerView = sheetView.findViewById(R.id.actions_recycler)
        val actions = listOf(
            ActionItem(
                ACTION_EDIT_LISTING,
                getString(R.string.edit_listing),
                R.drawable.ic_edit
            ),
            ActionItem(
                ACTION_SEND_NEW_VERSION,
                getString(R.string.send_new_version),
                R.drawable.ic_cloud_upload
            ),
            ActionItem(
                ACTION_VIEW_STATUS,
                getString(R.string.view_app_status),
                R.drawable.ic_info
            )
        )
        actionsRecycler.layoutManager = LinearLayoutManager(this)
        actionsRecycler.adapter = ActionsAdapter(actions) { actionId ->
            bottomSheetDialog.dismiss()
            when (actionId) {
                ACTION_EDIT_LISTING -> openAppScreen(appId, title, openEdit = true)
                ACTION_SEND_NEW_VERSION -> invalidateDetailsResultLauncher.launch(
                    createUploadActivityIntent(
                        context = this,
                        pkg = null,
                        apk = null,
                        info = null,
                        newVersionTarget =
                            com.tomclaw.appsend.screen.upload.NewVersionTarget(
                                appId = appId,
                                title = title,
                                packageName = packageName,
                                currentVersionCode = verCode,
                            )
                    )
                )
                ACTION_VIEW_STATUS -> openAppScreen(appId, title)
            }
        }
        bottomSheetDialog.setContentView(sheetView)
        bottomSheetDialog.show()
    }

    override fun leaveScreen() {
        finish()
    }

}

fun createUploadsActivityIntent(
    context: Context,
    userId: Int,
    isOwnApps: Boolean = false
): Intent = Intent(context, UploadsActivity::class.java)
    .putExtra(EXTRA_USER_ID, userId)
    .putExtra(EXTRA_IS_OWN_APPS, isOwnApps)

private const val EXTRA_USER_ID = "user_id"
private const val EXTRA_IS_OWN_APPS = "is_own_apps"
private const val ACTION_EDIT_LISTING = 1
private const val ACTION_SEND_NEW_VERSION = 2
private const val ACTION_VIEW_STATUS = 3
private const val KEY_PRESENTER_STATE = "presenter_state"
