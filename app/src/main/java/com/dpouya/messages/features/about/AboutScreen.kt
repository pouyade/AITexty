package com.dpouya.messages.features.about

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dpouya.messages.core.components.BackIconButton
import com.dpouya.messages.core.theme.Dimens
import com.dpouya.messages.core.theme.MessagesThemeTokens
import com.dpouya.messages.core.theme.MessagesTypography

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val colors = MessagesThemeTokens.colors
    val context = LocalContext.current
    val version = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "1.0.0"
    val features = listOf(
        "SMS inbox and conversations", "On-device spam detection", "Spam message filtering",
        "Contact browsing and search", "Light, dark and system themes", "English and Persian language selection"
    )
    Column(Modifier.fillMaxSize().background(colors.mainBackground).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BackIconButton(onBack)
            Text("About AITexty", style = MessagesTypography.sectionTitle, color = colors.primaryText)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Dimens.screenPadding)) {
            Spacer(Modifier.height(16.dp))
            Text("AITexty", style = MessagesTypography.aboutTitle, color = colors.primaryText)
            Text("Version $version", style = MessagesTypography.timestamp, color = colors.secondaryText)
            Spacer(Modifier.height(8.dp))
            Text("A privacy-focused SMS app with on-device spam detection.", color = colors.secondaryText)
            Spacer(Modifier.height(22.dp))
            Text("App features", style = MessagesTypography.sectionTitle, color = colors.primaryText)
            features.forEach { Text("•  $it", modifier = Modifier.padding(top = 9.dp), color = colors.primaryText) }
            Spacer(Modifier.height(22.dp))
            Text("Privacy", style = MessagesTypography.sectionTitle, color = colors.primaryText)
            Text(
                "SMS content is processed on your device for spam detection and stored locally so the app can display your conversations. The supplied source code contains no SMS-upload endpoint or analytics/tracking integration. The app does not send your SMS content to an AI or other remote server. SMS sending happens only when you choose to send a message, through Android's SMS service.",
                modifier = Modifier.padding(top = 8.dp), color = colors.secondaryText
            )
            Spacer(Modifier.height(22.dp))
            Text("Developer", style = MessagesTypography.sectionTitle, color = colors.primaryText)
            Text("Pouya Demokri", modifier = Modifier.padding(top = 8.dp), color = colors.primaryText, fontWeight = FontWeight.SemiBold)
            AboutLink("Website · dpouya.com", "https://dpouya.com", Icons.Outlined.Language)
            AboutLink("GitHub · @pouyade", "https://github.com/pouyade", Icons.Outlined.Code)
            AboutLink("LinkedIn · Pouya Demokri", "https://www.linkedin.com/in/pouya-demokri-54443b414/", Icons.Outlined.Link)
            AboutLink("Source code · AITexty", "https://github.com/pouyade/AITexty", Icons.Outlined.Code)
            AboutLink("Telegram · @dpouya_com", "https://t.me/dpouya_com", Icons.Outlined.Send)
            Spacer(Modifier.height(18.dp))
            Button(onClick = {
                val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Try AITexty — https://github.com/pouyade/AITexty")
                context.startActivity(Intent.createChooser(share, "Share AITexty"))
            }, modifier = Modifier.fillMaxWidth()) { Text("Share app") }
            Spacer(Modifier.height(24.dp))
            Text("Open-source project · https://github.com/pouyade/AITexty", color = colors.secondaryText, style = MessagesTypography.timestamp)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AboutLink(title: String, url: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val colors = MessagesThemeTokens.colors
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(top = 9.dp).clip(RoundedCornerShape(14.dp))
        .background(colors.secondaryBackground).clickable {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.accent)
        Spacer(Modifier.width(12.dp))
        Text(title, color = colors.primaryText)
    }
}
