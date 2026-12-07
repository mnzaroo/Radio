package com.mnzaroo.globalradio.data

import kotlinx.coroutines.flow.Flow
import java.util.UUID

class StationRepository(
    private val api: RadioBrowserApi,
    private val dao: StationDao,
) {
    val favorites: Flow<List<Station>> = dao.favorites()
    val custom: Flow<List<Station>> = dao.custom()
    val recents: Flow<List<Station>> = dao.recents()
    val favoriteIds: Flow<List<String>> = dao.favoriteIds()

    suspend fun search(query: String, countryCode: String?, tag: String?): List<Station> =
        api.search(query, countryCode, tag).mapNotNull { it.toStationOrNull() }

    suspend fun countries(): List<ApiCountry> = api.countries()

    suspend fun tags(): List<ApiTag> = api.tags()

    suspend fun toggleFavorite(station: Station) {
        val current = dao.get(station.id) ?: station
        dao.upsert(
            current.copy(
                isFavorite = !current.isFavorite,
                favoritedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun markPlayed(station: Station) {
        val current = dao.get(station.id) ?: station
        dao.upsert(current.copy(lastPlayedAt = System.currentTimeMillis()))
        if (!station.isCustom) api.registerClick(station.id)
    }

    suspend fun addCustom(name: String, url: String, country: String) {
        dao.upsert(
            Station(
                id = "custom-" + UUID.randomUUID(),
                name = name.trim(),
                streamUrl = url.trim(),
                country = country.trim(),
                isCustom = true,
            ),
        )
    }

    suspend fun deleteCustom(station: Station) = dao.delete(station)
}
