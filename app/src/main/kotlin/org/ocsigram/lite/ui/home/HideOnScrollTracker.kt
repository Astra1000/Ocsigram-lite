package org.ocsigram.lite.ui.home

class HideOnScrollTracker(
    private val hideDistancePx: Float,
    private val showDistancePx: Float,
) {
    private var distance = 0f

    fun onScrolled(dy: Float, atBottom: Boolean): Boolean? {
        if (dy == 0f) return null
        if (atBottom) {
            distance = 0f
            return false
        }
        if (distance != 0f && (dy > 0f) != (distance > 0f)) distance = 0f
        distance += dy
        return when {
            distance >= hideDistancePx -> true
            distance <= -showDistancePx -> false
            else -> null
        }
    }

    fun reset() {
        distance = 0f
    }
}
