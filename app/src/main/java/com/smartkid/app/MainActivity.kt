package com.smartkid.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.smartkid.app.ui.SmartKidRoot
import com.smartkid.app.ui.theme.SmartKidTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartKidTheme {
                SmartKidRoot()
            }
        }
    }
}
