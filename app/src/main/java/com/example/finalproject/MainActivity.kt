package com.example.finalproject

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.finalproject.core.navigation.AppNavigation
import com.example.finalproject.core.ui.FinalProjectTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as WarehouseApplication).container

        setContent {
            FinalProjectTheme {
                AppNavigation(appContainer)
            }
        }
    }
}
