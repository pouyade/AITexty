package com.dpouya.messages.features.conversation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Forward
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.ReportGmailerrorred
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dpouya.messages.core.components.BackIconButton
import com.dpouya.messages.core.components.InitialsAvatar
import com.dpouya.messages.core.components.MessagesIconButton
import com.dpouya.messages.core.components.ThinDivider
import com.dpouya.messages.core.theme.Dimens
import com.dpouya.messages.core.theme.MessagesThemeTokens
import com.dpouya.messages.core.theme.MessagesTypography
import com.dpouya.messages.core.theme.ThemeMode
import com.dpouya.messages.core.utils.formatMessageTime
import com.dpouya.messages.data.local.MessageEntity
import com.dpouya.messages.data.preferences.ThemePreferences
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ConversationScreen(
    viewModel: ConversationViewModel,
    themePreferences: ThemePreferences,
    onBack: () -> Unit,
    onOpenContact: (Long) -> Unit,
    onForward: (String) -> Unit = {},
) {
    val colors = MessagesThemeTokens.colors
    val conversation by viewModel.conversation.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val spamResults by viewModel.spamResults.collectAsStateWithLifecycle()
    val checkingMessages by viewModel.checkingMessages.collectAsStateWithLifecycle()
    val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val scope = rememberCoroutineScope()
    var showEmojiKeywords by remember { mutableStateOf(false) }
    var spamDialogMessage by remember { mutableStateOf<MessageEntity?>(null) }
    val listState = rememberLazyListState()
    val maxBubble = LocalConfiguration.current.screenWidthDp.dp * 0.78f

    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }

    Column(Modifier.fillMaxSize().background(colors.mainBackground).imePadding()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().height(Dimens.chatToolbar).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BackIconButton(onBack)
            InitialsAvatar(conversation?.displayName ?: conversation?.address ?: "?", size = Dimens.chatAvatar)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable(enabled = conversation != null) { conversation?.let { onOpenContact(it.id) } }) {
                Text(conversation?.displayName ?: "", style = MessagesTypography.contactName, color = colors.primaryText, maxLines = 1)
                Text("Mobile", style = MessagesTypography.timestamp, color = colors.secondaryText)
            }
            MessagesIconButton(if (themeMode == ThemeMode.DARK) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                "Toggle theme", onClick = { scope.launch { themePreferences.setThemeMode(if (themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK) } }, size = 40.dp)
            MessagesIconButton(Icons.Outlined.Phone, "Call", onClick = {}, size = 40.dp)
            MessagesIconButton(Icons.Outlined.MoreVert, "More", onClick = {}, size = 40.dp)
        }
        ThinDivider()
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages, key = { it.id }) { message ->
                MessageBubble(
                    message = message,
                    maxWidth = maxBubble,
                    onForward = { onForward(message.body) },
                    onDelete = { viewModel.deleteMessage(message) },
                    onCheckSpam = {
                        spamDialogMessage = message
                        viewModel.checkSpam(message)
                    },
                )
            }
        }
        ThinDivider()
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            MessagesIconButton(Icons.Outlined.AttachFile, "Attach", onClick = {}, size = 40.dp)
            Spacer(Modifier.width(6.dp))
            BasicTextField(value = draft, onValueChange = viewModel::onDraftChange,
                modifier = Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(Dimens.searchRadius)).background(colors.inputBackground).padding(horizontal = 14.dp, vertical = 12.dp),
                textStyle = MessagesTypography.messagePreview.copy(color = colors.primaryText), cursorBrush = SolidColor(colors.accent),
                decorationBox = { inner -> if (draft.isEmpty()) Text("Type a message...", style = MessagesTypography.messagePreview, color = colors.mutedText); inner() })
            Spacer(Modifier.width(4.dp))
            MessagesIconButton(Icons.Outlined.EmojiEmotions, "Show emoji and keywords", onClick = { showEmojiKeywords = true }, size = 40.dp)
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(Dimens.send).clip(RoundedCornerShape(Dimens.buttonRadius)).background(colors.accent).clickable(enabled = draft.isNotBlank()) { viewModel.send() }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.Send, "Send", tint = colors.onAccent, modifier = Modifier.size(18.dp))
            }
        }
    }
    if (showEmojiKeywords) {
        val emojiRegex = Regex("[\\uD83C-\\uDBFF][\\uDC00-\\uDFFF]")
        val emojis = messages.flatMap { emojiRegex.findAll(it.body).map { match -> match.value }.toList() }
            .distinct()
            .ifEmpty { listOf("😀", "😂", "❤️", "👍", "🙏", "🎉", "😍", "😢", "🔥", "👌") }
        val stop = setOf("the", "and", "for", "you", "your", "are", "this", "that", "with", "from", "have", "has", "was", "به", "از", "را", "در", "برای", "و", "با", "این", "آن")
        val keywords = messages.flatMap { Regex("[\\p{L}\\p{N}]{3,}").findAll(it.body.lowercase(Locale.ROOT)).map { m -> m.value }.toList() }
            .filterNot { it in stop }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(12)
        AlertDialog(onDismissRequest = { showEmojiKeywords = false }, title = { Text("Emoji & keywords") },
            text = {
                Column {
                    Text("Emojis", fontWeight = FontWeight.SemiBold)
                    if (emojis.isEmpty()) {
                        Text("No emoji found", modifier = Modifier.padding(vertical = 8.dp))
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            emojis.forEach { emoji ->
                                Text(
                                    text = emoji,
                                    fontSize = 24.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            viewModel.onDraftChange(draft + emoji)
                                            showEmojiKeywords = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    Text("Frequent words", fontWeight = FontWeight.SemiBold)
                    Text(keywords.joinToString(" · ") { "${it.key} (${it.value})" }.ifBlank { "No keywords found" })
                }
            },
            confirmButton = { TextButton(onClick = { showEmojiKeywords = false }) { Text("Close") } })
    }
    spamDialogMessage?.let { message ->
        val checking = message.id in checkingMessages
        val prediction = spamResults[message.id]
        AlertDialog(
            onDismissRequest = { spamDialogMessage = null },
            title = { Text("Check for spam") },
            text = {
                Column {
                    Text(
                        text = message.body,
                        style = MessagesTypography.messagePreview,
                        color = colors.secondaryText,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    when {
                        checking -> Text("Checking…", color = colors.primaryText)
                        prediction == null -> Text("No result yet.", color = colors.secondaryText)
                        prediction.isSpam -> Text(
                            "Likely spam · ${(prediction.spamProbability * 100).toInt()}% probability",
                            color = colors.error,
                            fontWeight = FontWeight.SemiBold,
                        )
                        else -> Text(
                            "Looks like normal mail · ${(prediction.spamProbability * 100).toInt()}% spam probability",
                            color = colors.primaryText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            },
            confirmButton = {
                if (prediction != null) {
                    TextButton(
                        onClick = {
                            viewModel.markMessageSpam(message, prediction.spamProbability)
                            spamDialogMessage = null
                        },
                    ) { Text("Mark as spam") }
                }
            },
            dismissButton = {
                Row {
                    if (prediction != null) {
                        TextButton(
                            onClick = {
                                viewModel.markMessageNotSpam(message)
                                spamDialogMessage = null
                            },
                        ) { Text("Not spam") }
                    }
                    TextButton(onClick = { spamDialogMessage = null }) { Text("Close") }
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: MessageEntity,
    maxWidth: androidx.compose.ui.unit.Dp,
    onForward: () -> Unit,
    onDelete: () -> Unit,
    onCheckSpam: () -> Unit,
) {
    val colors = MessagesThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    var menuExpanded by remember { mutableStateOf(false) }
    val outgoing = message.isOutgoing
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start) {
        Box(
            Modifier
                .widthIn(max = maxWidth)
                .clip(RoundedCornerShape(Dimens.bubbleRadius))
                .background(if (outgoing) colors.outgoingMessage else colors.incomingMessage)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { menuExpanded = true },
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Text(message.body, style = MessagesTypography.chatMessage, color = if (outgoing) colors.onAccent else colors.primaryText)
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Copy") },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        clipboard.setText(AnnotatedString(message.body))
                        menuExpanded = false
                    },
                )
                DropdownMenuItem(
                    text = { Text("Forward") },
                    leadingIcon = { Icon(Icons.Outlined.Forward, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onForward()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete") },
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    },
                )
                if (!outgoing) {
                    DropdownMenuItem(
                        text = { Text("Check for spam") },
                        leadingIcon = { Icon(Icons.Outlined.Shield, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onCheckSpam()
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        val status = when {
            !outgoing -> formatMessageTime(message.timestamp)
            message.status == MessageEntity.Status.FAILED -> "${formatMessageTime(message.timestamp)} · Failed"
            message.status == MessageEntity.Status.DELIVERED -> "${formatMessageTime(message.timestamp)} · Delivered"
            else -> "${formatMessageTime(message.timestamp)} · Sent"
        }
        Text(status, style = MessagesTypography.timestamp.copy(fontSize = 10.sp), color = if (message.status == MessageEntity.Status.FAILED) colors.error else colors.secondaryText)
        if (!outgoing && message.spamLabel.equals("spam", ignoreCase = true)) {
            Row(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(colors.accent.copy(alpha = .12f)).padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ReportGmailerrorred, null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("Spam detected · ${(message.spamProbability * 100).toInt()}%", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
