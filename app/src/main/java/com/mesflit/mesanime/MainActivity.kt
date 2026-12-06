package com.mesflit.mesanime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class Episode(val title: String, val hlsUrl: String, val vttUrl: String?)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val episodes = listOf(
            Episode(
                title = "One-Punch Man S1E1",
                hlsUrl = "https://mesflit.github.io/opm/s1e1/master.m3u8",
                vttUrl = "https://mesflit.github.io/opm/s1e1/tr.vtt"
            )
        )

        setContent {
            var activeEpisode by remember { mutableStateOf<Episode?>(null) }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF0F0F12)
            ) {
                if (activeEpisode != null) {
                    PlayerScreen(
                        hlsUrl = activeEpisode!!.hlsUrl,
                        vttUrl = activeEpisode!!.vttUrl
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(episodes) { ep ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1C22)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeEpisode = ep }
                            ) {
                                Text(
                                    text = ep.title,
                                    color = Color.White,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
