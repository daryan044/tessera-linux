// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * Russian localization support for strings built outside composables (services, managers,
 * enums, notifications). Initialized once in [LauncherApplication.onCreate]; UI code keeps
 * using stringResource/context.getString directly.
 */
object AppStrings {
    @Volatile
    private var appContext: Context? = null

    /** Unit tests have no Android context; they can supply English strings instead. */
    @Volatile
    private var testGetter: ((Int, Array<out Any>) -> String?)? = null
    @Volatile
    private var testPlural: ((Int, Int, Array<out Any>) -> String?)? = null

    fun init(context: Context) {
        appContext = context.applicationContext ?: context
    }

    fun get(@StringRes id: Int, vararg args: Any): String =
        appContext?.getString(id, *args)
            ?: testGetter?.invoke(id, args)
            ?: ""

    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String =
        appContext?.resources?.getQuantityString(id, count, *args)
            ?: testPlural?.invoke(id, count, args)
            ?: ""

    internal fun setTestResolver(
        getter: (Int, Array<out Any>) -> String?,
        plural: (Int, Int, Array<out Any>) -> String?,
    ) {
        testGetter = getter
        testPlural = plural
    }
}
