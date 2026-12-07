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

    /** Adds the station to the first free preset slot, or removes it from favourites. */
    suspend fun toggleFavorite(station: Station) {
        val current = dao.get(station.id) ?: station
        if (current.isFavorite) {
            dao.upsert(current.copy(isFavorite = false, presetSlot = 0))
        } else {
            val used = dao.favoritesOnce().map { it.presetSlot }.toSet()
            var slot = 1
            while (slot in used) slot++
            dao.upsert(
                current.copy(
                    isFavorite = true,
                    presetSlot = slot,
                    favoritedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    /** Stores the station in preset [slot]; a station already there swaps to a free slot. */
    suspend fun assignPreset(station: Station, slot: Int) {
        val current = dao.get(station.id) ?: station
        val favourites = dao.favoritesOnce()
        val occupant = favourites.firstOrNull { it.presetSlot == slot && it.id != current.id }
        if (occupant != null) {
            val newSlot = if (current.isFavorite && current.presetSlot > 0) {
                current.presetSlot
            } else {
                val used = favourites.map { it.presetSlot }.toSet() + slot
                var s = 1
                while (s in used) s++
                s
            }
            dao.upsert(occupant.copy(presetSlot = newSlot))
        }
        dao.upsert(
            current.copy(
                isFavorite = true,
                presetSlot = slot,
                favoritedAt = if (current.isFavorite) current.favoritedAt else System.currentTimeMillis(),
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
