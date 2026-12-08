package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import com.example.BuildConfig
import com.example.data.model.AppReleaseConfig
import com.example.data.model.CompanyInfo
import com.example.data.model.CompanyProfile
import java.io.File
import java.io.FileOutputStream

object AppShareHelper {

    fun normalizeShareUrl(
        releaseConfig: AppReleaseConfig = AppReleaseConfig(),
        fallbackPackageName: String = "com.example"
    ): String {
        val configured = releaseConfig.appShareUrl.trim().ifBlank { releaseConfig.updateUrl.trim() }
        if (configured.isNotBlank()) {
            return if (configured.startsWith("http://", ignoreCase = true) ||
                configured.startsWith("https://", ignoreCase = true)
            ) {
                configured
            } else {
                "https://$configured"
            }
        }
        return "https://play.google.com/store/apps/details?id=$fallbackPackageName"
    }

    fun resolveShareUrl(
        context: Context,
        releaseConfig: AppReleaseConfig = AppReleaseConfig()
    ): String = normalizeShareUrl(releaseConfig, context.packageName)

    fun buildShareMessage(
        context: Context,
        companyProfile: CompanyProfile = CompanyProfile(),
        releaseConfig: AppReleaseConfig = AppReleaseConfig(),
        customNote: String = ""
    ): String {
        val companyName = companyProfile.companyName.ifBlank { CompanyInfo.NAME }
        val tagline = companyProfile.tagline.ifBlank { CompanyInfo.TAGLINE }
        val mobile = companyProfile.mobile.ifBlank { CompanyInfo.MOBILE }
        val email = companyProfile.email.ifBlank { CompanyInfo.ADMIN_EMAIL }
        val address = companyProfile.registeredOffice.ifBlank { CompanyInfo.ADDRESS }
        val shareUrl = resolveShareUrl(context, releaseConfig)
        val versionName = releaseConfig.latestVersionName.ifBlank { BuildConfig.VERSION_NAME }

        return buildString {
            appendLine("$companyName App ($tagline)")
            appendLine("Version: v$versionName")
            if (customNote.trim().isNotBlank()) {
                appendLine()
                appendLine(customNote.trim())
            }
            appendLine()
            appendLine("Download / Open App:")
            appendLine(shareUrl)
            appendLine()
            appendLine("Use this app for Debt Management, Facility Operations, Service Requests, Bookings, Attendance & GST Billing.")
            appendLine("Contact: $mobile | $email")
            append("Office: $address")
        }
    }

    fun shareAppInvite(
        context: Context,
        companyProfile: CompanyProfile = CompanyProfile(),
        releaseConfig: AppReleaseConfig = AppReleaseConfig(),
        customNote: String = ""
    ): Boolean {
        val companyName = companyProfile.companyName.ifBlank { CompanyInfo.NAME }
        val message = buildShareMessage(context, companyProfile, releaseConfig, customNote)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "$companyName Mobile App")
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(
                Intent.createChooser(intent, "Share $companyName App").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        }.getOrDefault(false)
    }

    fun shareAppViaWhatsApp(
        context: Context,
        companyProfile: CompanyProfile = CompanyProfile(),
        releaseConfig: AppReleaseConfig = AppReleaseConfig(),
        customNote: String = ""
    ): Boolean {
        val message = buildShareMessage(context, companyProfile, releaseConfig, customNote)
        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(waIntent)
            true
        }.getOrDefault(false)
        if (opened) return true
        return shareAppInvite(context, companyProfile, releaseConfig, customNote)
    }

    fun shareAppViaEmail(
        context: Context,
        companyProfile: CompanyProfile = CompanyProfile(),
        releaseConfig: AppReleaseConfig = AppReleaseConfig(),
        customNote: String = ""
    ): Boolean {
        val companyName = companyProfile.companyName.ifBlank { CompanyInfo.NAME }
        val message = buildShareMessage(context, companyProfile, releaseConfig, customNote)
        val emailIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Invitation to $companyName App")
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(
                Intent.createChooser(emailIntent, "Share via Email").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        }.getOrDefault(false)
    }

    fun shareAppViaSms(
        context: Context,
        companyProfile: CompanyProfile = CompanyProfile(),
        releaseConfig: AppReleaseConfig = AppReleaseConfig(),
        customNote: String = ""
    ): Boolean {
        val message = buildShareMessage(context, companyProfile, releaseConfig, customNote)
        return NotificationAlertHelper.openSmsComposer(context, "", message)
    }

    fun shareAppQrCode(
        context: Context,
        qrBitmap: Bitmap?,
        companyProfile: CompanyProfile = CompanyProfile(),
        releaseConfig: AppReleaseConfig = AppReleaseConfig(),
        customNote: String = ""
    ): Boolean {
        val bitmap = qrBitmap ?: return false
        val companyName = companyProfile.companyName.ifBlank { CompanyInfo.NAME }
        val message = buildShareMessage(context, companyProfile, releaseConfig, customNote)
        return runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val qrFile = File(dir, "SuperService_App_Share_QR.png")
            FileOutputStream(qrFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            ReportExporter.shareExportedFile(
                context = context,
                file = qrFile,
                mimeType = "image/png",
                subject = "Download $companyName App",
                bodyText = message
            )
            true
        }.getOrDefault(false)
    }

    fun copyShareInvite(
        context: Context,
        companyProfile: CompanyProfile = CompanyProfile(),
        releaseConfig: AppReleaseConfig = AppReleaseConfig(),
        customNote: String = ""
    ) {
        val message = buildShareMessage(context, companyProfile, releaseConfig, customNote)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Super Service App Share", message))
    }
}
