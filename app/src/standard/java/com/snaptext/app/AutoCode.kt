package com.snaptext.app

import android.content.Context

/** Customer version: no text message features at all. */
object AutoCode {
    const val available = false
    fun hasPermission(ctx: Context) = false
    fun isOn(ctx: Context) = false
    fun setEnabled(ctx: Context, on: Boolean) {}
    fun permissionsToRequest(): Array<String> = emptyArray()
}
