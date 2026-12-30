package com.krishna.zevu.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.BuildConfig
import com.krishna.zevu.R
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.ui.components.GlassCard
import com.krishna.zevu.ui.components.SectionHeader
import com.krishna.zevu.ui.theme.ZevuColors

@Composable
fun AboutScreen() {
    var showCoffeeSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SectionHeader("About ZEVU")

        GlassCard(accentBorder = true) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0A0D16), Color(0xFF1A1430))
                            )
                        )
                        .border(1.dp, ZevuColors.Violet.copy(0.45f), RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "ZEVU Logo",
                        modifier = Modifier.size(70.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "ZEVU",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = ZevuColors.TextPrimary,
                    letterSpacing = 3.sp
                )
                Text(
                    "Your Screen. Your Island. Your Experience.",
                    fontSize = 12.5.sp,
                    color = ZevuColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    fontSize = 12.sp,
                    color = ZevuColors.Cyan
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Made by Krishna",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ZevuColors.Violet
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        // Buy Me a Coffee Card
        GlassCard(accentBorder = true) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Buy Me a Coffee",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ZevuColors.TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Enjoying ZEVU? Support its development with a coffee. Every contribution helps me build better experiences.",
                    fontSize = 12.5.sp,
                    color = ZevuColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { showCoffeeSheet = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZevuColors.Orange,
                        contentColor = ZevuColors.Background
                    )
                ) {
                    Icon(Icons.Rounded.Coffee, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Buy Me a Coffee · UPI QR", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Text("Architecture & Engine", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                "• Native Kotlin Android overlay & Jetpack Compose UI\n" +
                    "• Rust Core Engine (${RustBridge.engineVersion()})\n" +
                    "• JNI bridge for priority queue, spring physics, FPS advisor & UPI validation\n" +
                    "• 100% offline, privacy-first, no root required",
                fontSize = 12.sp,
                color = ZevuColors.TextSecondary,
                lineHeight = 18.sp
            )
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Text("Open-Source Licences", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                "• AndroidX & Jetpack Compose — Apache License 2.0\n" +
                    "• Kotlin & Coroutines — Apache License 2.0\n" +
                    "• Rust standard library & jni-rs — MIT / Apache License 2.0\n" +
                    "• ZXing Core (offline QR generator) — Apache License 2.0",
                fontSize = 12.sp,
                color = ZevuColors.TextSecondary,
                lineHeight = 18.sp
            )
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showCoffeeSheet) {
        BuyMeACoffeeSheet(onDismiss = { showCoffeeSheet = false })
    }
}
