package com.tomclaw.appsend.screen.upload

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * The published app a new version is being sent for. When present, the
 * upload form opens pre-filled with the current listing (screenshots,
 * description, category and flags loaded from the server); the user
 * only picks the new APK and writes what's new.
 */
@Parcelize
data class NewVersionTarget(
    val appId: String,
    val title: String,
    val packageName: String,
    val currentVersionCode: Int,
) : Parcelable
