package com.krishna.zevu.payments

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.krishna.zevu.core.RustBridge

object UpiPayment {
    const val UPI_ID = "9389091301@fam"
    const val PAYEE_NAME = "Krishna"
    const val NOTE = "Support ZEVU"
    val PRESET_AMOUNTS = listOf(25, 50, 75, 100)

    fun validateAmount(raw: String): RustBridge.UpiResult = RustBridge.validateAmount(raw)

    fun buildUri(rawAmount: String): RustBridge.UpiResult =
        RustBridge.buildUpiUri(UPI_ID, PAYEE_NAME, rawAmount, NOTE)

    fun copyUpiId(context: Context): Boolean {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return false
        cm.setPrimaryClip(ClipData.newPlainText("ZEVU UPI ID", UPI_ID))
        return true
    }

    fun openUpiApp(context: Context, uriString: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Support ZEVU with UPI").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun sharePaymentDetails(context: Context, amountText: String, uriString: String) {
        val msg = buildString {
            appendLine("Support ZEVU (Made by Krishna)")
            appendLine("Amount: ₹$amountText")
            appendLine("UPI ID: $UPI_ID")
            appendLine()
            append("UPI Link: $uriString")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Support ZEVU")
            putExtra(Intent.EXTRA_TEXT, msg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share ZEVU support details").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }
}
