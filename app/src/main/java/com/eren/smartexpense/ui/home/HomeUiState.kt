package com.eren.smartexpense.ui.home

import com.eren.smartexpense.data.model.Expense

data class HomeUiState( // Sadece veri taşiıyan sınıf
    val expenses: List<Expense> = emptyList(), // Ekranda gösterilecek liste
    val totalInKurus: Long = 0,
)