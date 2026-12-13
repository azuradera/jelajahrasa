package com.bayu.jelajahrasa.util

import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import com.bayu.jelajahrasa.R
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputLayout

fun buildTmdbPosterUrl(posterPath: String?, size: String = "w500"): String? {
    val cleanPath = posterPath?.trim()
    if (cleanPath.isNullOrBlank() || cleanPath == "null") return null
    return if (cleanPath.startsWith("/")) {
        "https://image.tmdb.org/t/p/$size$cleanPath"
    } else {
        "https://image.tmdb.org/t/p/$size/$cleanPath"
    }
}

fun Fragment.registerTwoStageBackHandling(
    editText: EditText,
    onClearExtra: (() -> Unit)? = null
): (Boolean) -> Unit {
    val callback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (editText.hasFocus()) {
                isEnabled = false
                editText.text?.clear()
                onClearExtra?.invoke()
                editText.clearFocus()
            } else {
                isEnabled = false
            }
        }
    }

    requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callback)

    return { hasFocus ->
        callback.isEnabled = hasFocus
    }
}

fun TextInputLayout.setupAdaptiveSearchInput(
    editText: EditText,
    onFocusChangeExtra: ((Boolean) -> Unit)? = null,
    onClearOrSearch: (() -> Unit)? = null
) {
    endIconMode = TextInputLayout.END_ICON_CUSTOM
    setEndIconDrawable(android.R.drawable.ic_menu_close_clear_cancel)
    setEndIconTintList(ContextCompat.getColorStateList(context, R.color.theme_text_secondary))

    isEndIconVisible = editText.hasFocus()

    editText.setOnFocusChangeListener { _, hasFocus ->
        isEndIconVisible = hasFocus
        if (hasFocus) {
            startIconDrawable = null
        } else {
            setStartIconDrawable(android.R.drawable.ic_menu_search)
            setStartIconTintList(ContextCompat.getColorStateList(context, R.color.theme_text_secondary))
        }
        onFocusChangeExtra?.invoke(hasFocus)
    }

    setEndIconOnClickListener {
        if (editText.text.isNullOrEmpty()) {
            editText.clearFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(editText.windowToken, 0)
            isEndIconVisible = false
        } else {
            editText.text?.clear()
            onClearOrSearch?.invoke()
            editText.requestFocus()
            isEndIconVisible = true
        }
    }
}

fun TextInputLayout.setupClearableInput(
    editText: EditText,
    onFocusChangeExtra: ((Boolean) -> Unit)? = null
) {
    endIconMode = TextInputLayout.END_ICON_CUSTOM
    setEndIconDrawable(android.R.drawable.ic_menu_close_clear_cancel)
    setEndIconTintList(ContextCompat.getColorStateList(context, R.color.theme_text_secondary))

    isEndIconVisible = editText.hasFocus()

    editText.setOnFocusChangeListener { _, hasFocus ->
        isEndIconVisible = hasFocus
        onFocusChangeExtra?.invoke(hasFocus)
    }

    setEndIconOnClickListener {
        if (editText.text.isNullOrEmpty()) {
            editText.clearFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(editText.windowToken, 0)
            isEndIconVisible = false
        } else {
            editText.text?.clear()
            editText.requestFocus()
            isEndIconVisible = true
        }
    }
}

fun TextInputLayout.setupPasswordInputWithClear(
    editText: EditText,
    onFocusChangeExtra: ((Boolean) -> Unit)? = null
) {
    setStartIconDrawable(android.R.drawable.ic_menu_close_clear_cancel)
    setStartIconTintList(ContextCompat.getColorStateList(context, R.color.theme_text_secondary))

    isStartIconVisible = editText.hasFocus()

    editText.setOnFocusChangeListener { _, hasFocus ->
        isStartIconVisible = hasFocus
        onFocusChangeExtra?.invoke(hasFocus)
    }

    setStartIconOnClickListener {
        if (editText.text.isNullOrEmpty()) {
            editText.clearFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(editText.windowToken, 0)
            isStartIconVisible = false
        } else {
            editText.text?.clear()
            editText.requestFocus()
            isStartIconVisible = true
        }
    }
}

fun View.showAppSnackbar(message: String) {
    val snackbar = Snackbar.make(this, message, Snackbar.LENGTH_SHORT)
    val sbView = snackbar.view
    ViewCompat.setBackgroundTintList(sbView, null)
    sbView.background = ContextCompat.getDrawable(context, R.drawable.bg_card)

    val textView = sbView.findViewById<android.widget.TextView>(com.google.android.material.R.id.snackbar_text)
    textView?.setTextColor(ContextCompat.getColor(context, R.color.theme_text))
    textView?.textSize = 14f
    textView?.setPadding(24, 16, 24, 16)
    textView?.maxLines = 3

    val params = sbView.layoutParams as? android.view.ViewGroup.MarginLayoutParams
    params?.setMargins(
        params.leftMargin + 24,
        params.topMargin,
        params.rightMargin + 24,
        params.bottomMargin + 220
    )
    sbView.layoutParams = params

    snackbar.show()
}

fun Context.showDeleteConfirmationDialog(
    message: String,
    onConfirm: () -> Unit
) {
    val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
        .setTitle("Konfirmasi Hapus")
        .setMessage(message)
        .setNegativeButton(R.string.action_cancel, null)
        .setPositiveButton("Hapus") { _, _ ->
            onConfirm()
        }
        .create()

    dialog.setOnShowListener {
        val positiveButton = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
        val negativeButton = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE)

        positiveButton?.setTextColor(ContextCompat.getColor(this, R.color.soft_red))
        positiveButton?.textSize = 14f
        negativeButton?.setTextColor(ContextCompat.getColor(this, R.color.theme_text))
        negativeButton?.textSize = 14f
    }

    dialog.window?.setBackgroundDrawable(ContextCompat.getDrawable(this, R.drawable.bg_card))
    dialog.show()
}

fun MaterialAutoCompleteTextView.setupDynamicDropdownHeight(maxVisibleItems: Int = 4) {
    setOnClickListener {
        showCustomDropDown(maxVisibleItems)
    }
    setOnFocusChangeListener { _, hasFocus ->
        if (hasFocus) {
            showCustomDropDown(maxVisibleItems)
        }
    }
}

private fun MaterialAutoCompleteTextView.showCustomDropDown(maxVisibleItems: Int) {
    val count = adapter?.count ?: 0
    if (count > 0) {
        val itemHeightPx = (44 * resources.displayMetrics.density).toInt()
        val calculatedHeight = count * itemHeightPx
        val maxHeight = (44 * maxVisibleItems * resources.displayMetrics.density).toInt()
        dropDownHeight = minOf(calculatedHeight, maxHeight)
    }
    showDropDown()
}
