package com.liskovsoft.sharedutils.rx

fun interface OnResult<T> {
    fun onResult(result: T?)
}
