package com.campsite1191.cove.sharedutils.querystringparser

interface UrlQueryString {
    fun remove(key: String?)
    fun get(key: String?): String?
    fun getFloat(key: String?): Float
    fun set(key: String?, value: String?)
    fun set(key: String?, value: Int)
    fun set(key: String?, value: Float)
    fun isEmpty(): Boolean
    fun isValid(): Boolean
    fun contains(key: String?): Boolean
}
