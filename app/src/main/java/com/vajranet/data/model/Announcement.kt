package com.vajranet.data.model

data class Announcement(
    val id: String,
    val title: String,
    val content: String,
    val priority: String = "CRITICAL",
    val author: String = "Disaster Management Authority",
    val createdAt: String? = null
)
