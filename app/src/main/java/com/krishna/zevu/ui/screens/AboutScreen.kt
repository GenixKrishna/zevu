package com.krishna.zevu.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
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
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF0A0D16), Color(0xFF1A1430))))
                        .border(1.dp, ZevuColors.Violet.copy(0.45f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_zevu_brand_mark),
                        contentDescription = "ZEVU Logo",
                        modifier = Modifier.size(56.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("ZEVU", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ZevuColors.TextPrimary, letterSpacing = 4.sp)
                Text("Your Screen. Your Island. Your Experience.", fontSize = 12.5.sp, color = ZevuColors.TextSecondary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})", fontSize = 12.sp, color = ZevuColors.Cyan)
                Spacer(Modifier.height(4.dp))
                Text("Made by Krishna", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.Violet)
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(accentBorder = true) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Buy Me a Coffee", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Enjoying ZEVU? Support its development with a coffee. Every contribution helps me build better experiences.",
                    fontSize = 12.5.sp, color = ZevuColors.TextSecondary, textAlign = TextAlign.Center, lineHeight = 18.sp
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { showCoffeeSheet = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ZevuColors.Orange, contentColor = ZevuColors.Background)
                ) {
                    Icon(Icons.Rounded.Coffee, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Buy Me a Coffee · UPI QR", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Text("GitHub & Releases", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text("Open-source repository & verified APK releases for ZEVU.", fontSize = 12.sp, color = ZevuColors.TextSecondary)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/GenixKrishna/zevu")))
                        }
                    },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)
                ) { Text("Repository", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/GenixKrishna/zevu/releases")))
                        }
                    },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)
                ) { Text("Releases", fontSize = 12.sp) }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "• v3.0.0 — Full audit repair: unblocked WhatsApp/IG/TG/SMS previews, optional Lockscreen Accessibility Overlay, automatic AudioPlaybackCallback media fallback, opt-in InCallService & logo safe-zone polish\n" +
                    "• v2.0.0 — Complete reference-driven Dynamic Island UI redesign: modular MusicIsland hero, independent event capsules, MultiEvent split mode, stable WindowManager bounds & animated perimeter glow\n" +
                    "• v1.2.0 — Lockscreen Island, smart app-icon notifications, seconds clock, Weather & Festivals, new Z logo & launch animations\n" +
                    "• v1.1.0 — Liquid Glass redesign, EXTRA_MEDIA_SESSION fix, Media Diagnostics\n" +
                    "• v1.0.0 — Initial Kotlin + Rust JNI Dynamic Island release",
                fontSize = 11.5.sp, color = ZevuColors.TextSecondary, lineHeight = 16.5.sp
            )
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Text("Privacy & Architecture", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                "• Native Kotlin overlay & Compose UI + Rust core (${RustBridge.engineVersion()})\n" +
                    "• No root, no tracking, no personal data uploads\n" +
                    "• INTERNET permission is used solely for opt-in Weather (Open-Meteo) when enabled by you",
                fontSize = 12.sp, color = ZevuColors.TextSecondary, lineHeight = 17.5.sp
            )
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Text("Open-Source Notices", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                "• AndroidX & Jetpack Compose — Apache License 2.0\n" +
                    "• Kotlin & Coroutines — Apache License 2.0\n" +
                    "• Rust standard library — MIT / Apache License 2.0\n" +
                    "• ZXing Core (offline QR) — Apache License 2.0",
                fontSize = 12.sp, color = ZevuColors.TextSecondary, lineHeight = 17.5.sp
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showCoffeeSheet) BuyMeACoffeeSheet(onDismiss = { showCoffeeSheet = false })
}
