package com.example.minimaltasks

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.example.minimaltasks.data.TaskRepository
import com.example.minimaltasks.ui.TaskApp
import com.example.minimaltasks.ui.getAdaptiveTypography

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
