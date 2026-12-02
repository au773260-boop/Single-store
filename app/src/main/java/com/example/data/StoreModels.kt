package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppCategory(val label: String) {
    PRODUCTIVITY("Productivity"),
    GAMES("Games"),
    TOOLS("Tools"),
    EDUCATION("Education"),
    MEDIA("Media");

    companion object {
        fun fromRaw(raw: String?): AppCategory =
            entries.firstOrNull { it.name == raw } ?: TOOLS
    }
}

@Keep
@IgnoreExtraProperties
data class StoreApp(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val tagline: String = "",
    val description: String = "",
    val developerName: String = "",
    val category: String = AppCategory.TOOLS.name,
    val version: String = "1.0.0",
    val sizeLabel: String = "12 MB",
    val downloadUrl: String = "",
    val iconUrl: String = "",
    val accentHex: String = "#1A4B8C",
    val published: Boolean = true,
    val featured: Boolean = false,
    val downloads: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedCategory: AppCategory
        get() = AppCategory.fromRaw(category)
}

val StoreApp.isDirectApk: Boolean
    get() = downloadUrl.trim().substringBefore('?').substringBefore('#').endsWith(".apk", ignoreCase = true)

@Keep
@IgnoreExtraProperties
data class AppReview(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appId: String = "",
    val authorName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val visible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteApp(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
