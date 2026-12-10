package com.wartegpaksanam.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.LeaderLine
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegTheme
import com.wartegpaksanam.app.core.designsystem.WartegTone

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WartegTheme {
                WartegScaffoldPlaceholder()
            }
        }
    }
}

@Composable
private fun WartegScaffoldPlaceholder() {
    Scaffold(
        containerColor = WartegColors.CreamBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WartegCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(label = "Warteg Pak Sanam", tone = WartegTone.OK)
                    Text(
                        text = "Katering & Kasir Harian",
                        style = MaterialTheme.typography.headlineMedium,
                        color = WartegColors.EspressoInk
                    )
                    DashedDivider()
                    LeaderLine(
                        label = "Server Default",
                        value = BuildConfig.DEFAULT_BASE_URL.removePrefix("https://")
                    )
                }
            }
            NoticeBanner(
                tone = WartegTone.NEUTRAL,
                message = "Scaffolding proyek Compose Material 3 & sistem desain aktif."
            )
        }
    }
}
