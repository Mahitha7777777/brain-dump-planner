package com.scheduler.domain.model

/** A user-defined label with a color. [colorArgb] is a 0xAARRGGBB value. */
data class Category(
    val id: Long = 0,
    val name: String,
    val colorArgb: Long,
) {
    init {
        require(name.isNotBlank()) { "Category name must not be blank" }
    }
}
