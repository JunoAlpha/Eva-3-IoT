package com.example.iot_eva2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.iot_eva2.ui.navigation.AppNavigation
import com.example.iot_eva2.ui.theme.IoTeva2Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IoTeva2Theme {
                AppNavigation()
            }
        }
    }
}
