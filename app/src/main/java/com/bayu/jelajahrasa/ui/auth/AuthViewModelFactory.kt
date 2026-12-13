package com.bayu.jelajahrasa.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.bayu.jelajahrasa.data.local.AuthPreferences
import com.bayu.jelajahrasa.data.repository.AuthRepository

class AuthViewModelFactory(
    private val repository: AuthRepository,
    private val context: Context
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            val authPreferences = AuthPreferences(context.applicationContext)
            return AuthViewModel(repository, authPreferences) as T
        }

        throw IllegalArgumentException("ViewModel tidak dikenal.")
    }
}
