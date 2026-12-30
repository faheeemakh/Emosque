package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.TimeUnit

data class VerifiedMosquePlace(
    val placeId: String,
    val name: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
)

object GooglePlacesService {

    private const val SEARCH_TEXT_URL = "https://places.googleapis.com/v1/places:searchText"
    private const val PLACEHOLDER_KEY = "MY_GOOGLE_PLACES_API_KEY"
    private const val FIELD_MASK =
        "places.id,places.displayName,places.formattedAddress,places.location,places.types,places.primaryType,places.addressComponents"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val allowedPlaceTypes = setOf("mosque", "place_of_worship")

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun isConfigured(): Boolean {
        val key = BuildConfig.GOOGLE_PLACES_API_KEY.trim()
        return key.isNotEmpty() && key != PLACEHOLDER_KEY
    }

    suspend fun searchMosques(
        query: String,
        city: String,
        state: String,
        country: String,
    ): Result<List<VerifiedMosquePlace>> {
        val apiKey = BuildConfig.GOOGLE_PLACES_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == PLACEHOLDER_KEY) {
            return Result.failure(
                IllegalStateException(
                    "Google Places API key is missing. Add GOOGLE_PLACES_API_KEY in AI Studio's Secrets panel."
                )
            )
        }

        val cleanCity = city.trim()
        val cleanState = state.trim()
        val cleanCountry = country.trim()
        val cleanQuery = query.trim()

        if (cleanCity.isEmpty() || cleanState.isEmpty() || cleanCountry.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Select Country, State, and City before searching for a mosque.")
            )
        }

        val textQuery = if (cleanQuery.isEmpty()) {
            "mosque in $cleanCity, $cleanState, $cleanCountry"
        } else {
            "$cleanQuery, $cleanCity, $cleanState, $cleanCountry"
        }

        return withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("textQuery", textQuery)
                    .put("includedType", "mosque")
                    .put("strictTypeFiltering", true)
                    .put("pageSize", 12)
                    .put("languageCode", "en")
                    .toString()

                val request = Request.Builder()
                    .url(SEARCH_TEXT_URL)
                    .post(payload.toRequestBody(jsonMediaType))
                    .header("X-Goog-Api-Key", apiKey)
                    .header("X-Goog-FieldMask", FIELD_MASK)
                    .header("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(mapHttpError(response.code, bodyStr))
                    }

                    val root = JSONObject(bodyStr)
                    val placesArr = root.optJSONArray("places") ?: return@withContext Result.success(emptyList())

                    val cityNorm = normalize(cleanCity)
                    val cityMatched = mutableListOf<VerifiedMosquePlace>()
                    val allVerified = mutableListOf<VerifiedMosquePlace>()

                    for (i in 0 until placesArr.length()) {
                        val obj = placesArr.optJSONObject(i) ?: continue
                        val placeId = obj.optString("id").trim()
                        val displayName = obj.optJSONObject("displayName")?.optString("text")?.trim().orEmpty()
                        val formattedAddress = obj.optString("formattedAddress").trim()

                        if (placeId.length < 5 || displayName.isEmpty() || formattedAddress.isEmpty()) continue
                        if (!isMosqueOrWorshipPlace(obj)) continue

                        val locObj = obj.optJSONObject("location")
                        val lat = locObj?.let { if (it.has("latitude")) it.optDouble("latitude") else null }
                            ?.takeIf { it.isFinite() && it in -90.0..90.0 }
                        val lng = locObj?.let { if (it.has("longitude")) it.optDouble("longitude") else null }
                            ?.takeIf { it.isFinite() && it in -180.0..180.0 }

                        val candidate = VerifiedMosquePlace(
                            placeId = placeId,
                            name = displayName,
                            address = formattedAddress,
                            latitude = lat,
                            longitude = lng,
                        )
                        allVerified.add(candidate)

                        if (matchesSelectedCity(cityNorm, formattedAddress, obj.optJSONArray("addressComponents"))) {
                            cityMatched.add(candidate)
                        }
                    }

                    // Enforce city restriction when Google returns city-aligned entries.
                    val result = if (cityMatched.isNotEmpty()) cityMatched else emptyList()
                    Result.success(result.distinctBy { it.placeId })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IOException(
                        e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Unable to search Google Maps right now. Check your connection."
                    )
                )
            }
        }
    }

    private fun isMosqueOrWorshipPlace(obj: JSONObject): Boolean {
        val primary = obj.optString("primaryType").trim().lowercase(Locale.ROOT)
        if (primary in allowedPlaceTypes) return true
        val types = obj.optJSONArray("types") ?: return false
        for (i in 0 until types.length()) {
            if (types.optString(i).trim().lowercase(Locale.ROOT) in allowedPlaceTypes) {
                return true
            }
        }
        return false
    }

    private val cityComponentTypes = setOf(
        "locality",
        "postal_town",
        "sublocality",
        "sublocality_level_1",
        "administrative_area_level_2",
        "administrative_area_level_3",
    )

    private fun matchesSelectedCity(
        cityNorm: String,
        formattedAddress: String,
        components: JSONArray?,
    ): Boolean {
        if (cityNorm.isEmpty()) return true
        val addrNorm = normalize(formattedAddress)
        if (addrNorm.contains(cityNorm)) return true

        if (components != null) {
            for (i in 0 until components.length()) {
                val comp = components.optJSONObject(i) ?: continue
                val types = comp.optJSONArray("types") ?: continue
                var isCityLike = false
                for (j in 0 until types.length()) {
                    if (types.optString(j) in cityComponentTypes) {
                        isCityLike = true
                        break
                    }
                }
                if (!isCityLike) continue

                val longText = normalize(comp.optString("longText"))
                val shortText = normalize(comp.optString("shortText"))
                if (longText.length >= 3 && (longText == cityNorm || longText.contains(cityNorm) || cityNorm.contains(longText))) {
                    return true
                }
                if (shortText.length >= 3 && shortText == cityNorm) {
                    return true
                }
            }
        }
        return false
    }

    private fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("\\bdistrict\\b|\\bdivision\\b|\\bcity\\b"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun mapHttpError(code: Int, bodyStr: String): IOException {
        val detail = runCatching {
            JSONObject(bodyStr).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        }.getOrNull()

        val message = when (code) {
            401, 403 -> "Google Places API rejected the request. Check that GOOGLE_PLACES_API_KEY is valid and Places API (New) is enabled."
            429 -> "Google Places API quota reached. Please try again shortly."
            else -> detail ?: "Google Maps search failed (HTTP $code)."
        }
        return IOException(message)
    }
}
