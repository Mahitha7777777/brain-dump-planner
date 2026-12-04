package com.scheduler.app.data

import com.scheduler.domain.model.Category

object DefaultCategories {
    val all = listOf(
        Category(name = "Work", colorArgb = 0xFFF28B82),
        Category(name = "Home", colorArgb = 0xFFFDD663),
        Category(name = "Health", colorArgb = 0xFFC58AF9),
        Category(name = "Personal", colorArgb = 0xFFFF8BCB),
    )
}
