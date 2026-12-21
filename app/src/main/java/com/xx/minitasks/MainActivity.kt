package com.xx.minitasks

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.google.android.gms.ads.MobileAds
import com.xx.minitasks.data.TaskRepository
import com.xx.minitasks.ui.TaskApp
import com.xx.minitasks.ui.getAdaptiveTypography

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        MobileAds.initialize(this)
        val repository = TaskRepository(applicationContext)
        setContent {
            val adaptiveTypography = getAdaptiveTypography()
            MaterialTheme(typography = adaptiveTypography) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    TaskApp(repository)
                }
            }
        }
    }
}
