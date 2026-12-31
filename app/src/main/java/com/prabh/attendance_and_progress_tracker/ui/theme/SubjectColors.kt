package com.prabh.attendance_and_progress_tracker.ui.theme

val SubjectColorPalette: List<Long> = listOf(
    0xFF4F8EF7, // Cobalt Blue
    0xFF2ECC71, // Emerald Green
    0xFFF39C12, // Amber
    0xFFE74C3C, // Coral Red
    0xFF9B59B6, // Amethyst Purple
    0xFF1ABC9C, // Teal
    0xFFE84393, // Rose Pink
    0xFF00BCD4, // Cyan
    0xFFFF7043, // Deep Orange
    0xFFAED581, // Lime Green
    0xFFFFD54F, // Soft Gold
    0xFF7986CB  // Indigo
)

fun nextDistinctSubjectColorHex(usedColorHexes: Collection<Long>): Long {
    val used = usedColorHexes.toSet()
    return SubjectColorPalette.firstOrNull { it !in used }
        ?: SubjectColorPalette[usedColorHexes.size % SubjectColorPalette.size]
}
