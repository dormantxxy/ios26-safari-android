package com.ios26.safari

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Hilt 入口。需在 AndroidManifest.xml 的 <application> 上声明 android:name=".SafariApplication"。
 * 若 UI 层（寇界面）已提供同名 Application 类，请主理人协调二者合并，避免重复类定义。
 */
@HiltAndroidApp
class SafariApplication : Application()
