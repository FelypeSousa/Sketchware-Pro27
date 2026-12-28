package com.tomclaw.appsend.util

import android.view.ContextThemeWrapper
import android.view.View
import androidx.annotation.StringRes
import com.google.android.material.snackbar.Snackbar
import com.tomclaw.appsend.R

/**
 * Every Snackbar in the app goes through here.
 *
 * A real crash on the owner's phone (saving the profile, test.35)
 * showed SnackbarLayout inflating against a hosting theme where
 * attr/colorOnSurface did not resolve:
 * "SnackbarLayout requires a value for the attr/colorOnSurface
 * attribute to be set in your app theme". The themes now carry the
 * full Material colour set, and this wrapper additionally pins a
 * guaranteed Forge overlay (light/dark aware via forge colours) on
 * the inflation context, so no screen, dialog or bottom sheet can
 * crash showing a Snackbar again — success or error.
 */
object ForgeSnackbar {

    fun make(view: View, text: CharSequence, duration: Int): Snackbar =
        Snackbar.make(themed(view), view, text, duration)

    fun make(view: View, @StringRes resId: Int, duration: Int): Snackbar =
        Snackbar.make(themed(view), view, view.resources.getText(resId), duration)

    private fun themed(view: View): ContextThemeWrapper =
        ContextThemeWrapper(view.context, R.style.ForgeSnackbarThemeOverlay)
}
