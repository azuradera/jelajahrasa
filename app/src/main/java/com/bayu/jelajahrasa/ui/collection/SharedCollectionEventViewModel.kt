package com.bayu.jelajahrasa.ui.collection

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class SharedCollectionEventViewModel : ViewModel() {
    private val _snackEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snackEvents = _snackEvents.asSharedFlow()

    fun showSnackbar(message: String) {
        _snackEvents.tryEmit(message)
    }
}
