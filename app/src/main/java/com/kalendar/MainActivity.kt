package com.kalendar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kalendar.ui.KalendarRoot
import com.kalendar.ui.theme.KalendarTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as KalendarApplication).container
        setContent {
            KalendarTheme {
                KalendarRoot(container)
            }
        }
    }
}
