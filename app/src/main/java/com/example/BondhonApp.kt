package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.messaging.messaging

class BondhonApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        if (ensureFirebaseInitialized()) {
            initAppCheck()
            subscribeToNoticeTopic()
        }
    }

    private fun ensureFirebaseInitialized(): Boolean {
        return try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this) != null
            } else {
                true
            }
        } catch (e: Exception) {
            Log.w("BondhonApp", "FirebaseApp init skipped: ${e.message}")
            false
        }
    }

    private fun initAppCheck() {
        try {
            val isDebug = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            val providerFactory = if (isDebug) {
                DebugAppCheckProviderFactory.getInstance()
            } else {
                PlayIntegrityAppCheckProviderFactory.getInstance()
            }
            Firebase.appCheck.installAppCheckProviderFactory(providerFactory)
        } catch (e: Exception) {
            Log.w("BondhonApp", "AppCheck init skipped: ${e.message}")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTICE_CHANNEL_ID,
                "সংগঠন নোটিশ বোর্ড",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "বন্ধন বিজনেস গ্রুপের জরুরি বিজ্ঞপ্তি ও সভার নোটিফিকেশন"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun subscribeToNoticeTopic() {
        try {
            Firebase.messaging.subscribeToTopic("bondhon_notices")
        } catch (e: Exception) {
            Log.w("BondhonApp", "FCM topic subscribe skipped: ${e.message}")
        }
    }

    companion object {
        const val NOTICE_CHANNEL_ID = "bondhon_notices"
        const val ORG_ID = "bondhon_main"
        const val SUPER_ADMIN_UID = "Z8JcZDWuS3T4gwPmtCL1ugFpL1p2"
    }
}
