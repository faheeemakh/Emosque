package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.Mosque

object MapsNavigator {

    private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

    private fun destinationQuery(mosque: Mosque): String {
        val parts = listOf(mosque.name, mosque.address, mosque.city, mosque.state, mosque.country)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return parts.joinToString(", ")
    }

    /**
     * Launches direct turn-by-turn navigation to the mosque in Google Maps.
     * Falls back seamlessly to the Google Maps web directions URL if the app is unavailable.
     */
    fun openNavigation(context: Context, mosque: Mosque) {
        val lat = mosque.latitude
        val lng = mosque.longitude
        val encodedDest = if (lat != null && lng != null) {
            "$lat,$lng"
        } else {
            Uri.encode(destinationQuery(mosque))
        }

        val appUri = Uri.parse("google.navigation:q=$encodedDest&mode=d")
        val appIntent = Intent(Intent.ACTION_VIEW, appUri).apply {
            setPackage(GOOGLE_MAPS_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val placeParam = mosque.placeId.trim().takeIf { it.isNotEmpty() }
            ?.let { "&destination_place_id=${Uri.encode(it)}" }
            .orEmpty()
        val webUri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1&destination=$encodedDest$placeParam&travelmode=driving"
        )
        launchWithFallback(context, appIntent, webUri)
    }

    /**
     * Opens the mosque's exact pin on Google Maps.
     */
    fun openLocationPin(context: Context, mosque: Mosque) {
        val label = Uri.encode(destinationQuery(mosque))
        val lat = mosque.latitude
        val lng = mosque.longitude

        val appUri = if (lat != null && lng != null) {
            Uri.parse("geo:$lat,$lng?q=$lat,$lng($label)")
        } else {
            Uri.parse("geo:0,0?q=$label")
        }
        val appIntent = Intent(Intent.ACTION_VIEW, appUri).apply {
            setPackage(GOOGLE_MAPS_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val webQuery = if (lat != null && lng != null) "$lat,$lng" else label
        val placeParam = mosque.placeId.trim().takeIf { it.isNotEmpty() }
            ?.let { "&query_place_id=${Uri.encode(it)}" }
            .orEmpty()
        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$webQuery$placeParam")
        launchWithFallback(context, appIntent, webUri)
    }

    /**
     * Searches nearby mosques directly inside Google Maps using the user's current coordinates if known.
     */
    fun openNearbyMosques(context: Context, userLat: Double? = null, userLng: Double? = null) {
        val appUri = if (userLat != null && userLng != null) {
            Uri.parse("geo:$userLat,$userLng?q=mosques")
        } else {
            Uri.parse("geo:0,0?q=mosques+near+me")
        }
        val appIntent = Intent(Intent.ACTION_VIEW, appUri).apply {
            setPackage(GOOGLE_MAPS_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=mosques+near+me")
        launchWithFallback(context, appIntent, webUri)
    }

    /**
     * Opens the dialer for the mosque's front-desk contact number.
     */
    fun dialPhone(context: Context, phone: String) {
        val clean = phone.trim()
        if (clean.isEmpty()) return
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(clean)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No phone dialer found on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Opens Android share sheet with mosque details, prayer times, and Google Maps link.
     */
    fun shareMosque(context: Context, mosque: Mosque) {
        val lat = mosque.latitude
        val lng = mosque.longitude
        val dest = if (lat != null && lng != null) "$lat,$lng" else Uri.encode(destinationQuery(mosque))
        val placeParam = mosque.placeId.trim().takeIf { it.isNotEmpty() }
            ?.let { "&query_place_id=${Uri.encode(it)}" }
            .orEmpty()
        val mapsLink = "https://www.google.com/maps/search/?api=1&query=$dest$placeParam"
        val pt = mosque.prayerTimes
        val text = buildString {
            appendLine(mosque.name)
            appendLine(listOf(mosque.address, mosque.city, mosque.state).filter { it.isNotBlank() }.joinToString(", "))
            appendLine()
            appendLine("Prayer Times:")
            appendLine("Fajr: ${pt.fajr} | Dhuhr: ${pt.dhuhr} | Asr: ${pt.asr}")
            appendLine("Maghrib: ${pt.maghrib} | Isha: ${pt.isha} | Jummah: ${pt.jummah}")
            appendLine()
            append("Directions: $mapsLink")
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, mosque.name)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, "Share ${mosque.name}"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No sharing app available.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchWithFallback(context: Context, appIntent: Intent, webUri: Uri) {
        try {
            context.startActivity(appIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    "Install Google Maps or a browser to open directions.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
}
