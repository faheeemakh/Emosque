package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object LocationDirectoryService {

    private const val BASE_URL = "https://countriesnow.space/api/v0.1"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val cacheMutex = Mutex()

    @Volatile
    private var cachedCountriesAndStates: Map<String, List<String>>? = null
    private val cachedCities = mutableMapOf<String, List<String>>()

    suspend fun getCountries(): Result<List<String>> {
        return loadCountriesAndStates().map { map ->
            map.keys.sortedWith(String.CASE_INSENSITIVE_ORDER)
        }
    }

    suspend fun getStates(country: String): Result<List<String>> {
        val cleanCountry = country.trim()
        if (cleanCountry.isEmpty()) return Result.success(emptyList())
        return loadCountriesAndStates().map { map ->
            map[cleanCountry]
                ?: map.entries.firstOrNull { it.key.equals(cleanCountry, ignoreCase = true) }?.value
                ?: emptyList()
        }
    }

    suspend fun getCities(country: String, state: String): Result<List<String>> {
        val cleanCountry = country.trim()
        val cleanState = state.trim()
        if (cleanCountry.isEmpty() || cleanState.isEmpty()) return Result.success(emptyList())

        val cacheKey = "${cleanCountry.lowercase()}|${cleanState.lowercase()}"
        cacheMutex.withLock {
            cachedCities[cacheKey]?.let { return Result.success(it) }
        }

        return withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("country", cleanCountry)
                    .put("state", cleanState)
                    .toString()

                val request = Request.Builder()
                    .url("$BASE_URL/countries/state/cities")
                    .post(payload.toRequestBody(jsonMediaType))
                    .header("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val serverMsg = parseServerMessage(bodyStr)
                        return@withContext Result.failure(
                            IOException(serverMsg ?: "Could not load cities (HTTP ${response.code}).")
                        )
                    }

                    val root = JSONObject(bodyStr)
                    if (root.optBoolean("error", false)) {
                        val msg = root.optString("msg").takeIf { it.isNotBlank() }
                        return@withContext Result.failure(
                            IOException(msg ?: "No cities found for $cleanState.")
                        )
                    }

                    val dataArr = root.optJSONArray("data")
                    val cities = buildList {
                        if (dataArr != null) {
                            for (i in 0 until dataArr.length()) {
                                val name = dataArr.optString(i).trim()
                                if (name.isNotEmpty()) add(name)
                            }
                        }
                    }
                        .distinctBy { it.lowercase() }
                        .sortedWith(String.CASE_INSENSITIVE_ORDER)

                    cacheMutex.withLock {
                        cachedCities[cacheKey] = cities
                    }
                    Result.success(cities)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IOException(
                        e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Unable to load cities. Check your internet connection."
                    )
                )
            }
        }
    }

    private suspend fun loadCountriesAndStates(): Result<Map<String, List<String>>> {
        cachedCountriesAndStates?.let { return Result.success(it) }

        return cacheMutex.withLock {
            cachedCountriesAndStates?.let { return Result.success(it) }

            withContext(Dispatchers.IO) {
                try {
                    val request = Request.Builder()
                        .url("$BASE_URL/countries/states")
                        .get()
                        .header("Accept", "application/json")
                        .build()

                    client.newCall(request).execute().use { response ->
                        val bodyStr = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            val serverMsg = parseServerMessage(bodyStr)
                            return@withContext Result.failure(
                                IOException(serverMsg ?: "Could not load countries (HTTP ${response.code}).")
                            )
                        }

                        val root = JSONObject(bodyStr)
                        if (root.optBoolean("error", false)) {
                            val msg = root.optString("msg").takeIf { it.isNotBlank() }
                            return@withContext Result.failure(
                                IOException(msg ?: "Failed to load location directory.")
                            )
                        }

                        val dataArr = root.optJSONArray("data")
                            ?: return@withContext Result.failure(IOException("Location directory returned empty data."))

                        val parsed = LinkedHashMap<String, List<String>>(dataArr.length())
                        for (i in 0 until dataArr.length()) {
                            val countryObj = dataArr.optJSONObject(i) ?: continue
                            val countryName = countryObj.optString("name").trim()
                            if (countryName.isEmpty()) continue

                            val statesArr = countryObj.optJSONArray("states")
                            val states = buildList {
                                if (statesArr != null) {
                                    for (j in 0 until statesArr.length()) {
                                        val stateName = statesArr.optJSONObject(j)
                                            ?.optString("name")
                                            ?.trim()
                                            .orEmpty()
                                        if (stateName.isNotEmpty()) add(stateName)
                                    }
                                }
                            }
                                .distinctBy { it.lowercase() }
                                .sortedWith(String.CASE_INSENSITIVE_ORDER)

                            parsed[countryName] = states
                        }

                        if (parsed.isEmpty()) {
                            return@withContext Result.failure(IOException("No countries returned by location service."))
                        }

                        cachedCountriesAndStates = parsed
                        Result.success(parsed)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(
                        IOException(
                            e.localizedMessage?.takeIf { it.isNotBlank() }
                                ?: "Unable to load countries. Check your internet connection."
                        )
                    )
                }
            }
        }
    }

    private fun parseServerMessage(raw: String): String? = runCatching {
        JSONObject(raw).optString("msg").takeIf { it.isNotBlank() }
    }.getOrNull()
}
