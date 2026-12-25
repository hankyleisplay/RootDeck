package com.hankyleisplay.rootdeck.domain.model

data class DeviceInfo(
    val model: String,
    val codename: String,
    val androidVersion: String,
    val apiLevel: Int,
    val kernelVersion: String,
    val securityPatch: String,
    val abi: String,
    val selinuxMode: String,
)
