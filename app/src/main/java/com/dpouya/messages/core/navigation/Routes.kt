package com.dpouya.messages.core.navigation

import android.net.Uri

object Routes {
    const val Splash = "splash"
    const val Home = "home"
    const val Conversation = "conversation/{id}"
    const val Compose = "compose?draft={draft}"
    const val ContactDetails = "contact/{id}"
    const val Settings = "settings"
    const val Spams = "spams"
    const val About = "about"
    const val Notifications = "notifications"
    const val Privacy = "privacy"
    const val Blocked = "blocked"

    fun conversation(id: Long) = "conversation/$id"
    fun contact(id: Long) = "contact/$id"
    fun compose(draft: String? = null): String =
        if (draft.isNullOrBlank()) "compose" else "compose?draft=${Uri.encode(draft)}"
}
