package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.core.AppContainer

class AetherApplication : Application(), ImageLoaderFactory {

  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    container.performanceMonitor.startup.markApplicationCreate()
    container.startUpInitialization()
  }

  override fun newImageLoader(): ImageLoader = container.imageLoader
}
