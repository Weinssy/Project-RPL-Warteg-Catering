package com.wartegpaksanam.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.wartegpaksanam.app.core.designsystem.WartegTheme
import com.wartegpaksanam.app.navigation.WartegNavGraph

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as WartegApplication).container
        setContent {
            WartegTheme {
                WartegNavGraph(container = container)
            }
        }
    }
}
