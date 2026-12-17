package com.liskovsoft.sharedutils.rx

fun interface OnError {
    fun onError(error: Throwable?)
}
