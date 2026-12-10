package com.example.sipherdiary.ui.intruder

/**
 * Logika zoom foto penyusup, dipisah dari Compose supaya bisa diuji di JVM tanpa HP.
 * Dipakai oleh dialog pratinjau foto di layar Log Penyusup.
 */
object ZoomMath {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 4f
    const val DOUBLE_TAP_SCALE = 2.5f

    /** Perbesaran selalu di antara 1× (ukuran pas layar) dan 4×. */
    fun clampScale(scale: Float): Float = scale.coerceIn(MIN_SCALE, MAX_SCALE)

    /** Seberapa jauh foto boleh digeser dari tengah pada satu sumbu, dalam piksel. */
    fun maxOffset(containerSize: Float, scale: Float): Float =
        (containerSize * (clampScale(scale) - 1f) / 2f).coerceAtLeast(0f)

    /** Geseran dibatasi supaya tepi foto tidak lepas dari layar. */
    fun clampOffset(offset: Float, containerSize: Float, scale: Float): Float {
        val max = maxOffset(containerSize, scale)
        return offset.coerceIn(-max, max)
    }

    /** Ketuk dua kali: kalau belum diperbesar → 2,5×, kalau sudah → kembali 1×. */
    fun doubleTapTarget(currentScale: Float): Float =
        if (currentScale > MIN_SCALE) MIN_SCALE else DOUBLE_TAP_SCALE
}
