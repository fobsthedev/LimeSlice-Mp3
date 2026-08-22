package com.example.myapplication

import android.content.Context
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatEditText

class TimeEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatEditText(context, attrs) {

    private var updating = false

    init {
        // Maximum length: HH:MM:SS
        filters = arrayOf(
            InputFilter.LengthFilter(8)
        )

        // Use numeric keyboard
        inputType = android.text.InputType.TYPE_CLASS_NUMBER

        addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) {
            }

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) {
            }

            override fun afterTextChanged(s: Editable?) {

                if (updating) return

                val currentText = s.toString()

                // Remove colons and non-numeric characters
                val digits = currentText
                    .replace(":", "")
                    .filter { it.isDigit() }
                    .take(6)

                val formatted = when {
                    digits.length <= 2 ->
                        digits

                    digits.length <= 4 ->
                        "${digits.substring(0, 2)}:${digits.substring(2)}"

                    else ->
                        "${digits.substring(0, 2)}:" +
                                "${digits.substring(2, 4)}:" +
                                digits.substring(4)
                }

                if (formatted != currentText) {

                    updating = true

                    setText(formatted)
                    setSelection(formatted.length)

                    updating = false
                }
            }
        })
    }


    /**
     * Checks if the entered time is valid.
     * Format: HH:MM:SS
     */
    fun isValidTime(): Boolean {

        val value = text.toString()

        val parts = value.split(":")

        if (parts.size != 3) {
            return false
        }

        val hours = parts[0].toIntOrNull() ?: return false
        val minutes = parts[1].toIntOrNull() ?: return false
        val seconds = parts[2].toIntOrNull() ?: return false

        return hours in 0..23 &&
                minutes in 0..59 &&
                seconds in 0..59
    }
}