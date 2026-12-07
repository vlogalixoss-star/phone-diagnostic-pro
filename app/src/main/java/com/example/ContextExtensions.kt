package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** Returns the hosting Activity when this Context is backed by one. */
fun Context.findActivity(): Activity? {
    var current: Context = this
    while (true) {
        when (current) {
            is Activity -> return current
            is ContextWrapper -> current = current.baseContext
            else -> return null
        }
    }
}
