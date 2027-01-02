package com.mikonoma.remindmed.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.mikonoma.remindmed.R

enum class MainScreen(@StringRes val title: Int, @DrawableRes val icon: Int) {
    TODAY(R.string.today, R.drawable.ic_today),
    MEDS(R.string.meds, R.drawable.ic_pill),
    HISTORY(R.string.history, R.drawable.ic_history),
}
