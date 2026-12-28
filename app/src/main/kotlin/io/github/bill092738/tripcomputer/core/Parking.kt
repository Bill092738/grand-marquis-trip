package io.github.bill092738.tripcomputer.core

import java.util.Locale

/** What a navigation app understands. The dot is a dot in every language. */
private fun place(lat: Double, lon: Double) = String.format(Locale.US, "%.6f,%.6f", lat, lon)

/** Google Maps, on foot. */
fun walkTo(lat: Double, lon: Double) = "google.navigation:q=${place(lat, lon)}&mode=w"

/** Any other map, with a pin named [name]. */
fun showOnMap(lat: Double, lon: Double, name: String) = "geo:0,0?q=${place(lat, lon)}(${name.replace(' ', '+')})"
