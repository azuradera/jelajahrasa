package com.bayu.jelajahrasa.ui.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.bayu.jelajahrasa.JelajahRasaApp
import com.bayu.jelajahrasa.R
import com.bayu.jelajahrasa.databinding.FragmentLoginBinding
import com.bayu.jelajahrasa.util.registerTwoStageBackHandling
import com.bayu.jelajahrasa.util.setupClearableInput
import com.bayu.jelajahrasa.util.setupPasswordInputWithClear
import kotlinx.coroutines.launch

class LoginFragment : Fragment(R.layout.fragment_login) {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AuthViewModel by viewModels {
        val app = requireActivity().application as JelajahRasaApp
        AuthViewModelFactory(app.authRepository, requireContext())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentLoginBinding.bind(view)

        val emailBackHandler = registerTwoStageBackHandling(binding.emailInput)
        binding.emailLayout.setupClearableInput(binding.emailInput, emailBackHandler)

        val passBackHandler = registerTwoStageBackHandling(binding.passwordInput)
        binding.passwordLayout.setupPasswordInputWithClear(binding.passwordInput, passBackHandler)

        binding.registerLink.setOnClickListener {
            findNavController().navigate(
                R.id.action_login_to_register
            )
        }

        binding.forgotPasswordLink.setOnClickListener {
            findNavController().navigate(
                R.id.action_login_to_forgot_password
            )
        }

        binding.loginButton.setOnClickListener {
            login()
        }

        observeUiState()
    }

    private fun login() {
        val email = binding.emailInput.text.toString().trim()
        val password = binding.passwordInput.text.toString()

        binding.emailLayout.error = null
        binding.passwordLayout.error = null

        if (email.isBlank()) {
            binding.emailLayout.error = getString(R.string.error_empty_email)
            return
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailLayout.error = getString(R.string.error_invalid_email)
            return
        }

        if (password.isBlank()) {
            binding.passwordLayout.error = getString(R.string.error_empty_password)
            return
        }

        hideKeyboard()
        viewModel.login(email, password)
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.loadingIndicator.visibility =
                        if (state.isLoading) View.VISIBLE else View.GONE

                    val isLocked = state.isPermanentLockout || state.lockoutRemainingSeconds > 0
                    binding.loginButton.isEnabled = !state.isLoading && !isLocked
                    binding.registerLink.isEnabled = !state.isLoading && !isLocked

                    if (state.errorMessage != null) {
                        binding.errorMessage.visibility = View.VISIBLE

                        if (state.isPermanentLockout) {
                            val fullText = state.errorMessage
                            val adminEmail = "bayu.230170116@mhs.unimal.ac.id"
                            val spannable = SpannableString(fullText)
                            val startIndex = fullText.indexOf(adminEmail)
                            if (startIndex != -1) {
                                val endIndex = startIndex + adminEmail.length
                                val clickableSpan = object : ClickableSpan() {
                                    override fun onClick(widget: View) {
                                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                                            data = Uri.parse("mailto:$adminEmail")
                                            putExtra(Intent.EXTRA_SUBJECT, "Bantuan Pemulihan Akun Jelajah Rasa")
                                        }
                                        runCatching { startActivity(intent) }
                                    }
                                }
                                spannable.setSpan(clickableSpan, startIndex, endIndex, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                            binding.errorMessage.text = spannable
                            binding.errorMessage.movementMethod = LinkMovementMethod.getInstance()
                        } else {
                            binding.errorMessage.text = state.errorMessage
                        }
                    } else {
                        binding.errorMessage.visibility = View.GONE
                    }

                    if (state.isRedirectToForgotPassword && !state.isLoading) {
                        viewModel.clearRedirectState()
                        findNavController().navigate(R.id.action_login_to_forgot_password)
                    }

                    if (
                        state.user != null &&
                        !state.isLoading &&
                        findNavController().currentDestination?.id == R.id.loginFragment
                    ) {
                        findNavController().navigate(
                            R.id.action_login_to_home,
                            null,
                            navOptions {
                                popUpTo(R.id.loginFragment) {
                                    inclusive = true
                                }
                                launchSingleTop = true
                            }
                        )
                    }
                }
            }
        }
    }

    private fun hideKeyboard() {
        val inputMethodManager = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        inputMethodManager.hideSoftInputFromWindow(
            binding.root.windowToken,
            0
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
