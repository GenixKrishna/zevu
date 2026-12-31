package com.krishna.zevu.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.R
import com.krishna.zevu.permissions.PermissionManager
import com.krishna.zevu.ui.theme.ZevuColors
import kotlinx.coroutines.delay

/**
 * First-install ~2.5s cinematic onboarding intro:
 * 1. AMOLED black + subtle ambient glow
 * 2. Geometric ZEVU Z-symbol assembles smoothly
 * 3. Liquid light sweep passes across symbol
 * 4. ZEVU wordmark + tagline reveal
 * 5. Clean onboarding card to grant permissions & launch
 * Persisted via `config.onboardingCompleted` so it runs ONLY once after install.
 */
@Composable
fun FirstLaunchOnboarding(onComplete: () -> Unit) {
    val context = LocalContext.current
    val glow = remember { Animatable(0f) }
    val assemble = remember { Animatable(0f) }
    val sweep = remember { Animatable(-0.5f) }
    val textAlpha = remember { Animatable(0f) }
    var showSetup by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        glow.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        assemble.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
        sweep.animateTo(1.5f, tween(650, easing = FastOutSlowInEasing))
        textAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        delay(550)
        showSetup = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZevuColors.Background),
        contentAlignment = Alignment.Center
    ) {
        // Subtle breathing violet-cyan ambient halo
        Box(
            modifier = Modifier
                .size(280.dp)
                .alpha(glow.value * 0.42f)
                .background(
                    Brush.radialGradient(
                        listOf(
                            ZevuColors.Violet.copy(alpha = 0.55f),
                            ZevuColors.Cyan.copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )

        if (!showSetup) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Canvas(modifier = Modifier.size(120.dp)) {
                    val w = size.width
                    val h = size.height
                    val p = assemble.value
                    val offsetSlide = (1f - p) * 28f

                    // Top bar slides in from left
                    val topPath = Path().apply {
                        moveTo(w * 0.14f - offsetSlide, h * 0.18f)
                        lineTo(w * 0.74f - offsetSlide, h * 0.18f)
                        lineTo(w * 0.63f - offsetSlide, h * 0.32f)
                        lineTo(w * 0.14f - offsetSlide, h * 0.32f)
                        close()
                    }
                    drawPath(
                        topPath,
                        brush = Brush.linearGradient(listOf(Color.White, ZevuColors.Violet)),
                        alpha = p
                    )

                    // Diagonal slash scales in
                    val diagPath = Path().apply {
                        moveTo(w * 0.58f, h * 0.32f)
                        lineTo(w * 0.74f, h * 0.32f)
                        lineTo(w * 0.42f, h * 0.68f)
                        lineTo(w * 0.26f, h * 0.68f)
                        close()
                    }
                    drawPath(
                        diagPath,
                        brush = Brush.linearGradient(listOf(ZevuColors.Violet, ZevuColors.Cyan, ZevuColors.Green)),
                        alpha = (p * 1.15f).coerceIn(0f, 1f)
                    )

                    // Bottom bar slides in from right
                    val botPath = Path().apply {
                        moveTo(w * 0.26f + offsetSlide, h * 0.68f)
                        lineTo(w * 0.86f + offsetSlide, h * 0.68f)
                        lineTo(w * 0.86f + offsetSlide, h * 0.82f)
                        lineTo(w * 0.26f + offsetSlide, h * 0.82f)
                        close()
                    }
                    drawPath(
                        botPath,
                        brush = Brush.linearGradient(listOf(ZevuColors.Cyan, Color.White)),
                        alpha = p
                    )

                    // Island pulse node
                    drawCircle(
                        color = ZevuColors.Cyan,
                        radius = w * 0.058f * p,
                        center = Offset(w * 0.79f, h * 0.25f),
                        alpha = p
                    )

                    // Liquid light sweep
                    val sx = w * sweep.value
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                            start = Offset(sx - 40f, 0f),
                            end = Offset(sx + 40f, h)
                        ),
                        alpha = if (sweep.value in -0.4f..1.4f) 1f else 0f
                    )
                }

                Spacer(Modifier.height(22.dp))
                Text(
                    text = "ZEVU",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = ZevuColors.TextPrimary,
                    letterSpacing = 7.sp,
                    modifier = Modifier.alpha(textAlpha.value)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Your Screen. Your Island. Your Experience.",
                    fontSize = 13.sp,
                    color = ZevuColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.alpha(textAlpha.value)
                )
            }
        } else {
            AnimatedVisibility(visible = true, enter = fadeIn(tween(420))) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(ZevuColors.Surface.copy(alpha = 0.96f))
                        .border(
                            1.dp,
                            Brush.linearGradient(listOf(ZevuColors.Violet.copy(0.6f), ZevuColors.Cyan.copy(0.4f))),
                            RoundedCornerShape(28.dp)
                        )
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_zevu_brand_mark),
                        contentDescription = "ZEVU Logo",
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Welcome to ZEVU", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Enable Overlay and Notification Access so ZEVU can float above apps, work on your lockscreen, and display live music, messages & smart info.",
                        fontSize = 13.sp,
                        color = ZevuColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = { PermissionManager.openOverlaySettings(context) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ZevuColors.Violet, contentColor = ZevuColors.Background)
                    ) {
                        Text("1. Grant Overlay Permission", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { PermissionManager.openNotificationListenerSettings(context) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("2. Grant Notification & Media Access")
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onComplete,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ZevuColors.Cyan, contentColor = ZevuColors.Background)
                    ) {
                        Text("Enter ZEVU", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Made by Krishna", fontSize = 11.sp, color = ZevuColors.TextSecondary.copy(alpha = 0.72f))
                }
            }
        }
    }
}

/**
 * Subtle ~650ms app-opening logo reveal for subsequent launches.
 * Automatically skipped when system/app `reducedMotion` is enabled.
 */
@Composable
fun AppOpeningLogoReveal(
    reducedMotion: Boolean,
    onFinished: () -> Unit
) {
    val scale = remember { Animatable(0.84f) }
    val alpha = remember { Animatable(0f) }
    var visible by remember { mutableStateOf(!reducedMotion) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            onFinished()
            return@LaunchedEffect
        }
        alpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        scale.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        delay(180)
        visible = false
        delay(220)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(220))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ZevuColors.Background),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .scale(scale.value)
                    .alpha(alpha.value)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(130.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(ZevuColors.Violet.copy(0.32f), ZevuColors.Cyan.copy(0.14f), Color.Transparent)
                                )
                            )
                    )
                    Image(
                        painter = painterResource(id = R.drawable.ic_zevu_brand_mark),
                        contentDescription = "ZEVU",
                        modifier = Modifier.size(68.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "ZEVU",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = ZevuColors.TextPrimary,
                    letterSpacing = 5.sp
                )
            }
        }
    }
}
