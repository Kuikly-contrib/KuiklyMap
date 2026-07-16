package com.example.myapplication

import android.app.Application
import com.tencent.tencentmap.mapsdk.maps.TencentMapInitializer

class KRApplication : Application() {

    init {
        application = this
    }

    override fun onCreate() {
        super.onCreate()

        // 腾讯地图 SDK 初始化：必须在任何 MapView 创建前完成
        // 1. 同意隐私协议
        TencentMapInitializer.setAgreePrivacy(this, true)
        // 2. 启动 SDK
        TencentMapInitializer.start(this)
    }

    companion object {
        lateinit var application: Application
    }
}