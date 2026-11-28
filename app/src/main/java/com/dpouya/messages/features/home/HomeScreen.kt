package com.dpouya.messages.features.home

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dpouya.messages.core.di.AppContainer
import com.dpouya.messages.core.theme.MessagesThemeTokens
import com.dpouya.messages.core.theme.MessagesTypography
import com.dpouya.messages.data.repository.ContactItem
import com.dpouya.messages.data.preferences.ThemePreferences
import com.dpouya.messages.features.contacts.ContactsScreen
import com.dpouya.messages.features.inbox.InboxScreen
import com.dpouya.messages.features.inbox.InboxViewModel
import com.dpouya.messages.features.settings.SettingsScreen
import com.dpouya.messages.features.spams.SpamScreen
import com.dpouya.messages.features.spams.SpamViewModel

@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenConversation: (Long) -> Unit,
    onCompose: () -> Unit,
    onComposeContact: (ContactItem) -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onPrivacy: () -> Unit = {},
    onBlocked: () -> Unit = {},
    onSpams: () -> Unit,
    initialTab: Int = 0,
    onTabSelected: (Int) -> Unit = {},
) {
    val colors = MessagesThemeTokens.colors
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) { tab = initialTab }
    val inboxVm: InboxViewModel = viewModel(factory = InboxViewModel.Factory(container.smsRepository))
    val spamVm: SpamViewModel = viewModel(factory = SpamViewModel.Factory(container.smsRepository))
    val spamCount by container.smsRepository.observeSpamCount().collectAsState(initial = 0)

    Scaffold(
        containerColor = colors.mainBackground,
        bottomBar = {
            NavigationBar(
                containerColor = colors.mainBackground,
                tonalElevation = 0.dp,
            ) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0; onTabSelected(0) },
                    icon = { Icon(Icons.Outlined.ChatBubbleOutline, "Messages", modifier = Modifier.size(22.dp)) },
                    label = { Text("Messages", style = MessagesTypography.navLabel) },
                    colors = navColors(colors.accent, colors.mutedText),
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1; onTabSelected(1) },
                    icon = { Icon(Icons.Outlined.PeopleOutline, "Contacts", modifier = Modifier.size(22.dp)) },
                    label = { Text("Contacts", style = MessagesTypography.navLabel) },
                    colors = navColors(colors.accent, colors.mutedText),
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2; onTabSelected(2) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (spamCount > 0) {
                                    Badge { Text(spamCount.coerceAtMost(99).toString()) }
                                }
                            },
                        ) {
                            Icon(Icons.Outlined.Shield, "Spam", modifier = Modifier.size(22.dp))
                        }
                    },
                    label = { Text("Spam", style = MessagesTypography.navLabel) },
                    colors = navColors(colors.accent, colors.mutedText),
                )
                NavigationBarItem(
                    selected = tab == 3,
                    onClick = { tab = 3; onTabSelected(3) },
                    icon = { Icon(Icons.Outlined.Settings, "Settings", modifier = Modifier.size(22.dp)) },
                    label = { Text("Settings", style = MessagesTypography.navLabel) },
                    colors = navColors(colors.accent, colors.mutedText),
                )
            }
        },
    ) { padding ->
        when (tab) {
            0 -> InboxScreen(
                viewModel = inboxVm,
                onOpenConversation = onOpenConversation,
                onCompose = onCompose,
                onOpenSettings = onSettings,
                contentPadding = padding,
                themePreferences = container.themePreferences,
            )
            1 -> ContactsScreen(
                container = container,
                contentPadding = padding,
                onOpenComposeWith = onComposeContact,
            )
            2 -> SpamScreen(
                viewModel = spamVm,
                onOpenConversation = onOpenConversation,
                contentPadding = padding,
            )
            else -> SettingsScreen(
                themePreferences = container.themePreferences,
                onBack = { tab = 0; onTabSelected(0) },
                onAbout = onAbout,
                onNotifications = onNotifications,
                onPrivacy = onPrivacy,
                onBlocked = onBlocked,
                contentPadding = padding,
                showBackButton = false,
            )
        }
    }
}

@Composable
private fun navColors(selected: Color, unselected: Color) = NavigationBarItemDefaults.colors(
    selectedIconColor = selected,
    selectedTextColor = selected,
    unselectedIconColor = unselected,
    unselectedTextColor = unselected,
    indicatorColor = Color.Transparent,
)
