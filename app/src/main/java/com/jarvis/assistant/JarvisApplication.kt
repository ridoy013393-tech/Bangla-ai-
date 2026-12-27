package com.jarvis.assistant

import android.app.Application
import com.jarvis.assistant.service.JarvisController

class JarvisApplication : Application() {
    val controller: JarvisController by lazy { JarvisController(this) }
}
