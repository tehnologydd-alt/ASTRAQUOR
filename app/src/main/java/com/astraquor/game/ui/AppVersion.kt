package com.astraquor.game.ui

import android.content.Context

@Suppress("DEPRECATION")
internal fun appVersion(context:Context):String =
    runCatching { context.packageManager.getPackageInfo(context.packageName,0).versionName }.getOrNull() ?: "—"
