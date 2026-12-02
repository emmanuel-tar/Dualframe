package com.example.ui.gallery

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GalleryRepository
import com.example.data.MediaProcessingRepository
import com.example.domain.model.GalleryFilter
import com.example.domain.model.GalleryPairItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GalleryViewModel @Inject constructor(
    private val galleryRepository: GalleryRepository,
    private val mediaProcessor: MediaProcessingRepository
) : ViewModel() {

    private val _allPairs = MutableStateFlow<List<GalleryPairItem>>(emptyList())
    private val _filter = MutableStateFlow(GalleryFilter.ALL)
    val filter: StateFlow<GalleryFilter> = _filter.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _selectedPair = MutableStateFlow<GalleryPairItem?>(null)
    val selectedPair: StateFlow<GalleryPairItem?> = _selectedPair.asStateFlow()

    val filteredPairs: StateFlow<List<GalleryPairItem>> = combine(_allPairs, _filter) { items, activeFilter ->
        when (activeFilter) {
            GalleryFilter.ALL -> items
            GalleryFilter.PHOTOS -> items.filter { !it.isVideo }
            GalleryFilter.VIDEOS -> items.filter { it.isVideo }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            _allPairs.value = galleryRepository.loadDualFramePairs()
            _isLoading.value = false
        }
    }

    fun setFilter(filter: GalleryFilter) {
        _filter.value = filter
    }

    fun selectPair(item: GalleryPairItem?) {
        _selectedPair.value = item
    }

    fun deletePair(item: GalleryPairItem) {
        viewModelScope.launch {
            galleryRepository.deletePair(item)
            if (_selectedPair.value?.baseName == item.baseName) {
                _selectedPair.value = null
            }
            refresh()
        }
    }

    fun buildSharePairIntent(item: GalleryPairItem): Intent? {
        val uris = listOfNotNull(item.landscapeUri, item.portraitUri)
        return mediaProcessor.buildShareIntent(uris, item.isVideo)
    }

    fun buildShareSingleIntent(uri: Uri, isVideo: Boolean): Intent? {
        return mediaProcessor.buildShareIntent(listOf(uri), isVideo)
    }
}
