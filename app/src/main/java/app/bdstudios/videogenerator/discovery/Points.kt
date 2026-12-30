package app.bdstudios.videogenerator.discovery

import java.text.NumberFormat
import java.util.Locale

/**
 * Poin Kredit shown to the person. The provider bills in rupiah; one point
 * is worth [IDR_PER_POINT] rupiah, so Rp 15.000 is 7,5 Poin.
 */
object Points {
    const val IDR_PER_POINT = 2_000.0

    private val format = NumberFormat.getNumberInstance(Locale("id", "ID")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }

    fun of(idr: Double): Double = idr / IDR_PER_POINT

    /** "7,5 Poin" */
    fun text(idr: Double): String = "${format.format(of(idr))} Poin"

    /** "7,5 Poin (± Rp 15.000)" */
    fun withRupiah(idr: Double): String = "${text(idr)} (± ${Rupiah.of(idr)})"
}
