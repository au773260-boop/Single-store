package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppCategory
import com.example.data.AppReview
import com.example.data.FavoriteApp
import com.example.data.StoreApp
import com.example.data.StoreRepository
import com.example.data.UiState
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class StoreViewModel(
    private val repository: StoreRepository,
    val currentUserId: String,
    val isAdmin: Boolean,
    private val currentUserDisplayName: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<AppCategory?>(null)
    val selectedCategory: StateFlow<AppCategory?> = _selectedCategory.asStateFlow()

    private val _selectedAppId = MutableStateFlow<String?>(null)
    val selectedAppId: StateFlow<String?> = _selectedAppId.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val appsState: StateFlow<UiState<List<StoreApp>>> = repository.observeApps(includeDrafts = isAdmin)
        .map<List<StoreApp>, UiState<List<StoreApp>>> { apps ->
            val sorted = apps.sortedWith(
                compareByDescending<StoreApp> { it.featured }
                    .thenByDescending { it.downloads }
                    .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
            )
            UiState.Success(sorted)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing store apps", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load store catalog"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val favoriteIdsState: StateFlow<Set<String>> = repository.observeFavorites(currentUserId)
        .map { list -> list.map { it.appId }.toSet() }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing favorites", firestoreError ?: error)
            emit(emptySet())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val reviewsState: StateFlow<UiState<List<AppReview>>> = _selectedAppId
        .flatMapLatest { appId ->
            if (appId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeReviews(appId)
                    .map<List<AppReview>, UiState<List<AppReview>>> { reviews ->
                        UiState.Success(reviews.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) })
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing reviews", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load reviews"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: AppCategory?) {
        _selectedCategory.value = category
    }

    fun openAppDetails(appId: String?) {
        _selectedAppId.value = appId
    }

    fun saveApp(
        existingApp: StoreApp?,
        title: String,
        tagline: String,
        description: String,
        developerName: String,
        category: AppCategory,
        version: String,
        sizeLabel: String,
        downloadUrl: String,
        iconUrl: String,
        accentHex: String,
        published: Boolean,
        featured: Boolean,
        onComplete: () -> Unit
    ) {
        if (!isAdmin) {
            _events.tryEmit("Only the store owner can publish or edit apps.")
            return
        }
        if (_isSaving.value) return

        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingApp == null) {
                repository.createApp(
                    title = title,
                    tagline = tagline,
                    description = description,
                    developerName = developerName,
                    category = category,
                    version = version,
                    sizeLabel = sizeLabel,
                    downloadUrl = downloadUrl,
                    iconUrl = iconUrl,
                    accentHex = accentHex,
                    published = published,
                    featured = featured
                )
            } else {
                repository.updateApp(
                    appId = existingApp.id,
                    title = title,
                    tagline = tagline,
                    description = description,
                    developerName = developerName,
                    category = category,
                    version = version,
                    sizeLabel = sizeLabel,
                    downloadUrl = downloadUrl,
                    iconUrl = iconUrl,
                    accentHex = accentHex,
                    published = published,
                    featured = featured
                )
            }
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(if (existingApp == null) "App listed in Single Store" else "App listing updated")
                onComplete()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to save app listing")
            }
        }
    }

    fun toggleAppPublished(app: StoreApp) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.updateApp(
                appId = app.id,
                title = app.title,
                tagline = app.tagline,
                description = app.description,
                developerName = app.developerName,
                category = app.resolvedCategory,
                version = app.version,
                sizeLabel = app.sizeLabel,
                downloadUrl = app.downloadUrl,
                iconUrl = app.iconUrl,
                accentHex = app.accentHex,
                published = !app.published,
                featured = app.featured
            ).onSuccess {
                _events.tryEmit(if (!app.published) "${app.title} is now live" else "${app.title} moved to drafts")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Unable to update visibility")
            }
        }
    }

    fun deleteApp(app: StoreApp, onDeleted: () -> Unit = {}) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.deleteApp(app.id)
                .onSuccess {
                    if (_selectedAppId.value == app.id) {
                        _selectedAppId.value = null
                    }
                    _events.tryEmit("${app.title} removed from store")
                    onDeleted()
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Unable to delete app")
                }
        }
    }

    fun toggleFavorite(appId: String, currentlyFavorite: Boolean) {
        viewModelScope.launch {
            repository.toggleFavorite(currentUserId, appId, currentlyFavorite)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to update saved apps")
                }
        }
    }

    fun recordDownload(appId: String) {
        viewModelScope.launch {
            repository.recordDownload(appId)
        }
    }

    fun submitReview(appId: String, rating: Int, comment: String, hasExistingReview: Boolean) {
        viewModelScope.launch {
            repository.submitReview(
                userId = currentUserId,
                appId = appId,
                authorName = currentUserDisplayName,
                rating = rating,
                comment = comment,
                hasExistingReview = hasExistingReview
            ).onSuccess {
                _events.tryEmit("Review saved")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to submit review")
            }
        }
    }

    fun deleteReview(appId: String) {
        viewModelScope.launch {
            repository.deleteReview(
                userId = currentUserId,
                appId = appId
            ).onSuccess {
                _events.tryEmit("Review removed")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to remove review")
            }
        }
    }

    fun notifyMessage(message: String) {
        _events.tryEmit(message)
    }

    private companion object {
        const val TAG = "StoreVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
