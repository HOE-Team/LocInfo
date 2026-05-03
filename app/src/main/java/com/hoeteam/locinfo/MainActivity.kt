package com.hoeteam.locinfo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.hoeteam.locinfo.ui.screens.HomeScreen
import com.hoeteam.locinfo.ui.theme.LocInfoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LocInfoTheme {
                HomeScreen()
            }
        }
    }
}
