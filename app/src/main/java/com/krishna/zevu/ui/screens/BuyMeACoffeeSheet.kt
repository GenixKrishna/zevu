package com.krishna.zevu.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.payments.QrCodeGenerator
import com.krishna.zevu.payments.UpiPayment
import com.krishna.zevu.ui.theme.ZevuColors

/**
 * Fully functional offline UPI Creator Support sheet ("Buy Me a Coffee").
 * - Predefined amounts: ₹25, ₹50, ₹75, ₹100
 * - Custom amount input with strict Rust validation (rejects 0, negatives, > ₹1,00,000, malformed)
 * - Local ZXing QR code generation from exact RFC-3986 encoded UPI URI
 * - Copy UPI ID, Share details, and open compatible UPI app intent
 * - Transparent security notice: never fabricates payment completion or collects UPI PIN
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuyMeACoffeeSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedPreset by remember { mutableStateOf<Int?>(50) }
    var useCustom by remember { mutableStateOf(false) }
    var customInput by remember { mutableStateOf("") }

    var activeAmountText by remember { mutableStateOf("50") }
    var activeUri by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(selectedPreset, useCustom, customInput) {
        val raw = if (useCustom) customInput else (selectedPreset?.toString() ?: "")
        when (val amtRes = UpiPayment.validateAmount(raw)) {
            is RustBridge.UpiResult.Success -> {
                validationError = null
                activeAmountText = amtRes.value
                when (val uriRes = UpiPayment.buildUri(amtRes.value)) {
                    is RustBridge.UpiResult.Success -> {
                        activeUri = uriRes.value
                        qrBitmap = QrCodeGenerator.generate(uriRes.value, 720)
                    }
                    is RustBridge.UpiResult.Error -> {
                        activeUri = ""
                        qrBitmap = null
                        validationError = uriRes.message
                    }
                }
            }
            is RustBridge.UpiResult.Error -> {
                activeUri = ""
                qrBitmap = null
                validationError = if (useCustom && customInput.isBlank()) null else amtRes.message
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0C0F16),
        contentColor = ZevuColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ZevuColors.TextPrimary)
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Buy Me a Coffee",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ZevuColors.TextPrimary
                    )
                    Text(
                        "ZEVU · Made by Krishna",
                        fontSize = 12.sp,
                        color = ZevuColors.Violet
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(ZevuColors.Violet.copy(0.25f), ZevuColors.Orange.copy(0.25f))
                            )
                        )
                        .border(1.dp, ZevuColors.Orange.copy(0.4f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Coffee, contentDescription = null, tint = ZevuColors.Orange)
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Enjoying ZEVU? Support its development with a coffee. Every contribution helps me build better experiences.",
                fontSize = 13.sp,
                color = ZevuColors.TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))
            // Four predefined amount cards: ₹25, ₹50, ₹75, ₹100
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UpiPayment.PRESET_AMOUNTS.forEach { amount ->
                    val selected = !useCustom && selectedPreset == amount
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) ZevuColors.Violet.copy(alpha = 0.22f)
                                else ZevuColors.Surface
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) ZevuColors.Violet else Color.White.copy(0.08f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                useCustom = false
                                selectedPreset = amount
                            }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "₹$amount",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) ZevuColors.TextPrimary else ZevuColors.TextSecondary,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            // Custom amount selector + input
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (useCustom) ZevuColors.Cyan.copy(0.10f) else ZevuColors.Surface)
                    .border(
                        1.dp,
                        if (useCustom) ZevuColors.Cyan.copy(0.55f) else Color.White.copy(0.08f),
                        RoundedCornerShape(16.dp)
                    )
                    .clickable { useCustom = true }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column {
                    Text(
                        "Custom Amount",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (useCustom) ZevuColors.Cyan else ZevuColors.TextSecondary
                    )
                    if (useCustom) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = customInput,
                            onValueChange = { customInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            placeholder = { Text("Enter amount in INR (max 100000)") },
                            prefix = { Text("₹ ", color = ZevuColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
                            singleLine = true,
                            isError = validationError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZevuColors.Cyan,
                                unfocusedBorderColor = Color.White.copy(0.15f),
                                focusedTextColor = ZevuColors.TextPrimary,
                                unfocusedTextColor = ZevuColors.TextPrimary
                            )
                        )
                    }
                }
            }

            if (validationError != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = validationError!!,
                    fontSize = 12.sp,
                    color = ZevuColors.Red
                )
            }

            Spacer(Modifier.height(18.dp))
            // High-resolution local QR panel
            if (qrBitmap != null && activeUri.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap!!.asImageBitmap(),
                        contentDescription = "UPI QR code for ₹$activeAmountText",
                        modifier = Modifier.size(210.dp),
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Selected Amount: ₹$activeAmountText",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ZevuColors.Green,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "UPI ID: ${UpiPayment.UPI_ID}",
                    fontSize = 13.sp,
                    color = ZevuColors.TextSecondary
                )

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val opened = UpiPayment.openUpiApp(context, activeUri)
                        if (!opened) {
                            Toast.makeText(context, "No UPI app found. Scan the QR or copy UPI ID.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZevuColors.Violet,
                        contentColor = ZevuColors.Background
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open UPI App · ₹$activeAmountText", fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (UpiPayment.copyUpiId(context)) {
                                Toast.makeText(context, "UPI ID copied: ${UpiPayment.UPI_ID}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy UPI")
                    }
                    OutlinedButton(
                        onClick = { UpiPayment.sharePaymentDetails(context, activeAmountText, activeUri) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "QR codes are generated locally on your device. Payment is completed securely inside your chosen UPI app. ZEVU never collects your UPI PIN, banking details, or marks a donation complete automatically.",
                fontSize = 11.sp,
                color = ZevuColors.TextSecondary.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                lineHeight = 15.sp
            )
        }
    }
}
