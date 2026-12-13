package com.bayu.jelajahrasa.ui.profile

import android.os.Bundle
import android.text.InputFilter
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.bayu.jelajahrasa.JelajahRasaApp
import com.bayu.jelajahrasa.MainActivity
import com.bayu.jelajahrasa.R
import com.bayu.jelajahrasa.ThemePreferences
import com.bayu.jelajahrasa.databinding.FragmentProfileBinding
import com.bayu.jelajahrasa.util.showAppSnackbar
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentProfileBinding.bind(view)

        setupAccount()
        setupTheme()
        setupLogout()
        setupScrollListener()
    }

    private fun setupAccount() {
        val app = requireActivity().application as JelajahRasaApp
        val user = app.authRepository.currentUser

        binding.profileEmail.text = user?.email ?: getString(R.string.detail_unknown)

        val displayName = user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")
            ?: "Pengguna"

        binding.profileName.text = displayName

        binding.editNicknameButton.setOnClickListener {
            showEditNicknameDialog(displayName)
        }
    }

    private fun showEditNicknameDialog(currentName: String) {
        val context = requireContext()
        val app = requireActivity().application as JelajahRasaApp

        val inputLayout = TextInputLayout(context, null, com.google.android.material.R.style.Widget_Material3_TextInputLayout_OutlinedBox).apply {
            setPadding(48, 24, 48, 0)
            hint = "Nama Panggilan"
            boxStrokeColor = ContextCompat.getColor(context, R.color.theme_text_secondary)
        }

        val editText = com.google.android.material.textfield.TextInputEditText(inputLayout.context).apply {
            setText(currentName)
            setSelection(currentName.length)
            filters = arrayOf(InputFilter.LengthFilter(30))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PERSON_NAME
        }

        inputLayout.addView(editText)

        val dialog = AlertDialog.Builder(context)
            .setTitle("Edit Nama Panggilan")
            .setView(inputLayout)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton("Simpan", null)
            .create()

        dialog.setOnShowListener {
            val saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            val cancelBtn = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)

            saveBtn?.setTextColor(ContextCompat.getColor(context, R.color.theme_text_secondary))
            cancelBtn?.setTextColor(ContextCompat.getColor(context, R.color.theme_text))

            saveBtn?.setOnClickListener {
                val newName = editText.text?.toString()?.trim().orEmpty()
                if (newName.isBlank()) {
                    inputLayout.error = "Nama panggilan tidak boleh kosong."
                    return@setOnClickListener
                }

                lifecycleScope.launch {
                    try {
                        app.authRepository.updateNickname(newName)
                        binding.profileName.text = newName
                        binding.root.showAppSnackbar("Nama panggilan berhasil diperbarui")
                        dialog.dismiss()
                    } catch (e: Exception) {
                        inputLayout.error = e.localizedMessage ?: "Gagal memperbarui nama."
                    }
                }
            }
        }

        dialog.window?.setBackgroundDrawable(ContextCompat.getDrawable(context, R.drawable.bg_card))
        dialog.show()
    }

    private fun setupTheme() {
        val selectedTheme = ThemePreferences.getTheme(requireContext())

        val selectedButton = when (selectedTheme) {
            ThemePreferences.LIGHT -> R.id.theme_light
            ThemePreferences.DARK -> R.id.theme_dark
            else -> R.id.theme_system
        }

        binding.themeToggleGroup.check(selectedButton)
        updateThemeToggleStyles(selectedButton)

        binding.themeToggleGroup.addOnButtonCheckedListener {
                _, checkedId, isChecked ->

            if (!isChecked) return@addOnButtonCheckedListener

            updateThemeToggleStyles(checkedId)

            val theme = when (checkedId) {
                R.id.theme_light -> ThemePreferences.LIGHT
                R.id.theme_dark -> ThemePreferences.DARK
                else -> ThemePreferences.SYSTEM
            }

            if (theme != ThemePreferences.getTheme(requireContext())) {
                ThemePreferences.saveTheme(
                    requireContext(),
                    theme
                )
            }
        }
    }

    private fun updateThemeToggleStyles(checkedId: Int) {
        val primaryColor = ContextCompat.getColor(requireContext(), R.color.theme_primary)
        val surfaceColor = ContextCompat.getColor(requireContext(), R.color.theme_surface)
        val textSecondaryColor = ContextCompat.getColor(requireContext(), R.color.theme_text_secondary)
        val onPrimaryColor = ContextCompat.getColor(requireContext(), R.color.theme_on_primary)
        val outlineColor = ContextCompat.getColor(requireContext(), R.color.theme_outline)

        val buttons = listOf(binding.themeSystem, binding.themeLight, binding.themeDark)
        for (btn in buttons) {
            if (btn.id == checkedId) {
                btn.backgroundTintList = android.content.res.ColorStateList.valueOf(primaryColor)
                btn.setTextColor(onPrimaryColor)
                btn.strokeColor = android.content.res.ColorStateList.valueOf(primaryColor)
            } else {
                btn.backgroundTintList = android.content.res.ColorStateList.valueOf(surfaceColor)
                btn.setTextColor(textSecondaryColor)
                btn.strokeColor = android.content.res.ColorStateList.valueOf(outlineColor)
            }
        }
    }

    private fun setupLogout() {
        binding.logoutButton.setOnClickListener {
            showLogoutConfirmation()
        }
    }

    private fun setupScrollListener() {
        binding.root.setOnScrollChangeListener(androidx.core.widget.NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            val dy = scrollY - oldScrollY
            if (dy > 10) {
                (requireActivity() as? MainActivity)?.setBottomNavVisibility(false)
            } else if (dy < -10 || scrollY <= 0) {
                (requireActivity() as? MainActivity)?.setBottomNavVisibility(true)
            }
        })
    }

    private fun showLogoutConfirmation() {
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(R.string.profile_logout_title)
            .setMessage(R.string.profile_logout_confirmation)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_logout) { _, _ ->
                logout()
            }
            .create()

        dialog.setOnShowListener {
            val positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            val negativeButton = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)

            positiveButton?.setTextColor(ContextCompat.getColor(requireContext(), R.color.soft_red))
            positiveButton?.textSize = 14f
            negativeButton?.setTextColor(ContextCompat.getColor(requireContext(), R.color.theme_text))
            negativeButton?.textSize = 14f
        }

        dialog.window?.setBackgroundDrawable(ContextCompat.getDrawable(requireContext(), R.drawable.bg_card))
        dialog.show()
    }

    private fun logout() {
        val app = requireActivity().application as JelajahRasaApp

        app.authRepository.logout()

        findNavController().navigate(
            R.id.loginFragment,
            null,
            navOptions {
                popUpTo(R.id.nav_graph) {
                    inclusive = true
                }
                launchSingleTop = true
            }
        )
    }

    override fun onDestroyView() {
        (requireActivity() as? MainActivity)?.setBottomNavVisibility(true)
        super.onDestroyView()
        _binding = null
    }
}
