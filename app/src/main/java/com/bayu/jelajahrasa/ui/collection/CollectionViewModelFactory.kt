package com.bayu.jelajahrasa.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.bayu.jelajahrasa.data.repository.AuthRepository
import com.bayu.jelajahrasa.data.repository.CollectionRepository

class CollectionViewModelFactory(
    private val collectionRepository: CollectionRepository,
    private val authRepository: AuthRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CollectionViewModel::class.java)) {
            return CollectionViewModel(
                collectionRepository,
                authRepository
            ) as T
        }

        throw IllegalArgumentException("ViewModel tidak dikenal.")
    }
}
