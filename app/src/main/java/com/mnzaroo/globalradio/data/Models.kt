package com.mnzaroo.globalradio.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A radio station. Also the Room entity for favourites, custom stations and history. */
@Entity(tableName = "stations")
data class Station(
    @PrimaryKey val id: String,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String = "",
    val country: String = "",
    val countryCode: String = "",
    val tags: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    val isCustom: Boolean = false,
    val isFavorite: Boolean = false,
    val favoritedAt: Long = 0,
    val lastPlayedAt: Long = 0,
) {
    val subtitle: String
        get() = listOfNotNull(
            country.takeIf { it.isNotBlank() },
            tags.split(',').map { it.trim() }.firstOrNull { it.isNotBlank() },
        ).joinToString(" • ")

    val quality: String
        get() = listOfNotNull(
            codec.takeIf { it.isNotBlank() },
            bitrate.takeIf { it > 0 }?.let { "${it}k" },
        ).joinToString(" ")
}

@Serializable
data class ApiStation(
    val stationuuid: String = "",
    val name: String = "",
    val url: String = "",
    @SerialName("url_resolved") val urlResolved: String = "",
    val favicon: String = "",
    val tags: String = "",
    val country: String = "",
    val countrycode: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
) {
    fun toStationOrNull(): Station? {
        val stream = urlResolved.ifBlank { url }
        if (stationuuid.isBlank() || stream.isBlank() || name.isBlank()) return null
        return Station(
            id = stationuuid,
            name = name.trim(),
            streamUrl = stream,
            faviconUrl = favicon,
            country = country,
            countryCode = countrycode,
            tags = tags,
            codec = codec,
            bitrate = bitrate,
        )
    }
}

@Serializable
data class ApiCountry(
    val name: String = "",
    @SerialName("iso_3166_1") val code: String = "",
    val stationcount: Int = 0,
)

@Serializable
data class ApiTag(
    val name: String = "",
    val stationcount: Int = 0,
)
