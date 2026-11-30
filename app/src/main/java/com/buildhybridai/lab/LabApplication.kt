package com.buildhybridai.lab

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

class LabApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // initializeApp returns null when google-services.json wasn't in the build.
        if (FirebaseApp.initializeApp(this) == null) return

        // Firebase AI Logic requires App Check. The debug provider prints a token to
        // Logcat, which you register in the Firebase console. A release build needs
        // a real attestation provider such as Play Integrity.
        if (BuildConfig.DEBUG) {
            Firebase.appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        }
    }
}
