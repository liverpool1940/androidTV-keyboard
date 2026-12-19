package com.example.tvkeyboard


import android.app.Application

class TvKeyboardApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Inter.init(this) // load Inter once, before any text style is touched
    }
}
