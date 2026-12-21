package com.campsite1191.cove.util.coroutines

fun interface OnResult<T> {
    fun onResult(result: T?)
}
