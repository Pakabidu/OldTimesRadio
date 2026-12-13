package uk.dx.oldtimesradio

/** The set's seasonal dressing. Pure Kotlin, so it can be tested. */
object Season {
    /**
     * Christmas: the string of lights and the bow go up on 1 December and come down on
     * 1 February ([month] 1–12).
     */
    fun christmas(month: Int, day: Int): Boolean = month == 12 || month == 1
}
