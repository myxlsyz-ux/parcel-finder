package com.example.parcelfinder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.parcelfinder.ui.ParcelFinderScreen
import com.example.parcelfinder.ui.ParcelFinderTheme



class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()   // 沉浸式，配合系统返回手势
        super.onCreate(savedInstanceState)
        setContent {
            ParcelFinderTheme {
                ParcelFinderScreen()
            }
        }
    }
}
