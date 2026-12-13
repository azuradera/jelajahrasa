package com.bayu.jelajahrasa.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bayu.jelajahrasa.data.local.AuthPreferences
import com.bayu.jelajahrasa.data.repository.AuthRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val user: FirebaseUser? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isPasswordResetSent: Boolean = false,
    val resetEmailMessage: String? = null,
    val isRedirectToForgotPassword: Boolean = false,
    val isPermanentLockout: Boolean = false,
    val lockoutRemainingSeconds: Int = 0
)

class AuthViewModel(
    private val repository: AuthRepository,
    private val authPreferences: AuthPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var lockoutTimerJob: Job? = null

    init {
        observeAuthState()
        checkLockoutStatus()
    }

    private fun observeAuthState() {
        viewModelScope.launch {
            repository.authState.collect { user ->
                _uiState.value = _uiState.value.copy(user = user)
            }
        }
    }

    fun checkLockoutStatus() {
        if (authPreferences.lockoutCycles >= 10) {
            _uiState.value = _uiState.value.copy(
                isPermanentLockout = true,
                errorMessage = "Anda telah mencapai batas maksimal percobaan pemulihan akun. Silakan hubungi administrator melalui bayu.230170116@mhs.unimal.ac.id untuk mendapatkan bantuan."
            )
            return
        }

        val until = authPreferences.lockoutUntilTimestamp
        val now = System.currentTimeMillis()

        if (until > now) {
            startLockoutTimer(until)
        } else {
            authPreferences.lockoutUntilTimestamp = 0L
            _uiState.value = _uiState.value.copy(
                lockoutRemainingSeconds = 0,
                errorMessage = null
            )
        }
    }

    private fun startLockoutTimer(untilTimestamp: Long) {
        lockoutTimerJob?.cancel()
        lockoutTimerJob = viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val remainingMs = untilTimestamp - now
                if (remainingMs <= 0) {
                    authPreferences.lockoutUntilTimestamp = 0L
                    authPreferences.failedLoginAttempts = 0
                    _uiState.value = _uiState.value.copy(
                        lockoutRemainingSeconds = 0,
                        errorMessage = null
                    )
                    break
                }
                val remainingSec = (remainingMs / 1000).toInt() + 1
                _uiState.value = _uiState.value.copy(
                    lockoutRemainingSeconds = remainingSec,
                    errorMessage = "Aplikasi terkunci. Silakan tunggu $remainingSec detik sebelum mencoba lagi."
                )
                delay(1000)
            }
        }
    }

    fun register(nickname: String, email: String, password: String) {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null
            )

            try {
                val user = repository.register(nickname, email, password)
                authPreferences.resetAll()
                _uiState.value = _uiState.value.copy(
                    user = user,
                    isLoading = false,
                    errorMessage = null
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = exception.localizedMessage
                        ?: "Pendaftaran akun gagal. Silakan coba kembali."
                )
            }
        }
    }

    fun login(email: String, password: String) {
        if (_uiState.value.isLoading) return
        checkLockoutStatus()

        if (_uiState.value.isPermanentLockout) return
        if (_uiState.value.lockoutRemainingSeconds > 0) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null,
                isRedirectToForgotPassword = false
            )

            try {
                val user = repository.login(email, password)
                authPreferences.resetAll()
                _uiState.value = _uiState.value.copy(
                    user = user,
                    isLoading = false,
                    errorMessage = null
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val attempts = authPreferences.failedLoginAttempts + 1
                authPreferences.failedLoginAttempts = attempts

                val isPostReset = authPreferences.isPostResetPhase
                val cycles = authPreferences.lockoutCycles

                if (attempts >= 5) {
                    if (isPostReset || cycles > 0) {
                        val newCycles = cycles + 1
                        authPreferences.lockoutCycles = newCycles

                        if (newCycles >= 10) {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                isPermanentLockout = true,
                                errorMessage = "Anda telah mencapai batas maksimal percobaan pemulihan akun. Silakan hubungi administrator melalui bayu.230170116@mhs.unimal.ac.id untuk mendapatkan bantuan."
                            )
                        } else {
                            val lockoutEnd = System.currentTimeMillis() + 30_000L
                            authPreferences.lockoutUntilTimestamp = lockoutEnd
                            authPreferences.failedLoginAttempts = 0
                            _uiState.value = _uiState.value.copy(
                                isLoading = false
                            )
                            startLockoutTimer(lockoutEnd)
                        }
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = "Anda telah salah memasukkan kata sandi 5 kali. Silakan atur ulang kata sandi Anda.",
                            isRedirectToForgotPassword = true
                        )
                    }
                } else {
                    val remaining = 5 - attempts
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Login gagal. sisa $remaining kali percobaan."
                    )
                }
            }
        }
    }

    fun logout() {
        repository.logout()
        _uiState.value = AuthUiState()
    }

    fun resetPassword(email: String) {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null,
                isPasswordResetSent = false,
                resetEmailMessage = null
            )

            try {
                repository.resetPassword(email)
                authPreferences.isPostResetPhase = true
                authPreferences.failedLoginAttempts = 0

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isPasswordResetSent = true,
                    resetEmailMessage = "Tautan atur ulang kata sandi telah dikirim ke $email"
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = exception.localizedMessage
                        ?: "Terjadi kesalahan. Silakan coba kembali."
                )
            }
        }
    }

    fun clearResetState() {
        _uiState.value = _uiState.value.copy(
            isPasswordResetSent = false,
            resetEmailMessage = null,
            errorMessage = null
        )
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun clearRedirectState() {
        _uiState.value = _uiState.value.copy(isRedirectToForgotPassword = false)
    }
}
