package com.dpouya.messages.features.spams

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dpouya.messages.core.components.InitialsAvatar
import com.dpouya.messages.core.components.MessagesSearchField
import com.dpouya.messages.core.components.ScreenTitle
import com.dpouya.messages.core.components.ThinDivider
import com.dpouya.messages.core.theme.Dimens
import com.dpouya.messages.core.theme.MessagesThemeTokens
import com.dpouya.messages.core.theme.MessagesTypography
import com.dpouya.messages.core.utils.formatConversationTime
import com.dpouya.messages.data.local.SpamConversationItem

@Composable
fun SpamScreen(
    viewModel: SpamViewModel,
    onOpenConversation: (Long) -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = MessagesThemeTokens.colors
    val conversations by viewModel.spamConversations.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.sync() }

    val totalMessages = conversations.sumOf { it.spamCount }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.mainBackground)
            .padding(contentPadding),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.screenPadding)
                .padding(top = Dimens.titleTop),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                ScreenTitle("Spam")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(
                            "${conversations.size} ${if (conversations.size == 1) "conversation" else "conversations"}",
                        )
                        if (totalMessages > 0) {
                            append(" · $totalMessages ${if (totalMessages == 1) "message" else "messages"}")
                        }
                    },
                    style = MessagesTypography.messagePreview,
                    color = colors.secondaryText,
                )
            }
            Icon(
                Icons.Outlined.Shield,
                contentDescription = "Spam",
                tint = colors.accent,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        MessagesSearchField(
            value = query,
            onValueChange = viewModel::onQueryChange,
            placeholder = "Search spam...",
            modifier = Modifier.padding(horizontal = Dimens.screenPadding),
        )
        Spacer(Modifier.height(12.dp))

        if (conversations.isEmpty()) {
            EmptySpamList(Modifier.weight(1f))
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(conversations, key = { it.conversationId }) { item ->
                    SpamConversationRow(
                        item = item,
                        onClick = { onOpenConversation(item.conversationId) },
                        onNotSpam = { viewModel.markNotSpam(item.conversationId) },
                        onDelete = { viewModel.deleteConversation(item.conversationId) },
                    )
                    ThinDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpamConversationRow(
    item: SpamConversationItem,
    onClick: () -> Unit,
    onNotSpam: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MessagesThemeTokens.colors
    val name = item.displayName.ifBlank { item.address }
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true },
            )
            .padding(horizontal = Dimens.screenPadding, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        InitialsAvatar(name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = MessagesTypography.contactName,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatConversationTime(item.latestTimestamp),
                    style = MessagesTypography.timestamp,
                    color = colors.secondaryText,
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = item.latestBody,
                style = MessagesTypography.messagePreview,
                color = colors.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = buildString {
                        append("${item.spamCount} spam ${if (item.spamCount == 1) "message" else "messages"}")
                        if (item.spamProbability > 0.0) {
                            append(" · ${(item.spamProbability * 100).toInt()}% probability")
                        }
                    },
                    color = colors.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onNotSpam,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = "Not spam",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                    )
                }
            }
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("Delete") },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onDelete()
                },
            )
            DropdownMenuItem(
                text = { Text("Not spam") },
                leadingIcon = { Icon(Icons.Outlined.Shield, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onNotSpam()
                },
            )
        }
    }
}

@Composable
private fun EmptySpamList(modifier: Modifier = Modifier) {
    val colors = MessagesThemeTokens.colors
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Outlined.Shield,
                contentDescription = null,
                tint = colors.mutedText,
                modifier = Modifier.size(58.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text("No spam conversations", style = MessagesTypography.emptyTitle, color = colors.primaryText)
            Spacer(Modifier.height(7.dp))
            Text(
                "Messages detected as spam will appear here.",
                style = MessagesTypography.messagePreview,
                color = colors.secondaryText,
            )
        }
    }
}
