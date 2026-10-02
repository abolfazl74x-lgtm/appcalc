package com.example.data.db

import java.util.UUID

enum class BlockType { TEXT, IMAGE, AUDIO }

data class NoteBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: BlockType,
    val textContent: String = "",
    val mediaUri: String? = null,
    val timestamp: String? = java.time.Instant.now().toString()
)
