package com.liskovsoft.sharedutils.configparser

interface ConfigParser {
    fun get(key: String?): String?
    fun getBoolean(key: String?): Boolean
    fun getArray(key: String?): Array<String>?
}
