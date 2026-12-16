package com.example.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

@Serializable
data class YandexForecastResponse(
    val now: Long = 0L,
    val fact: YandexFactDto? = null,
    val forecasts: List<YandexDayForecastDto> = emptyList(),
)

@Serializable
data class YandexFactDto(
    val temp: Double = 0.0,
    @SerialName("feels_like") val feelsLike: Double = 0.0,
    val condition: String = "clear",
    @SerialName("wind_speed") val windSpeed: Double = 0.0,
    @SerialName("wind_dir") val windDir: String? = null,
    @SerialName("pressure_mm") val pressureMm: Int = 760,
    val humidity: Int = 50,
    val daytime: String = "d",
)

@Serializable
data class YandexDayForecastDto(
    val date: String = "",
    @SerialName("date_ts") val dateTs: Long = 0L,
    val parts: YandexPartsDto? = null,
    val hours: List<YandexHourDto> = emptyList(),
)

@Serializable
data class YandexPartsDto(
    val day: YandexDayPartDto? = null,
    val night: YandexDayPartDto? = null,
    @SerialName("day_short") val dayShort: YandexDayPartDto? = null,
    @SerialName("night_short") val nightShort: YandexDayPartDto? = null,
)

@Serializable
data class YandexDayPartDto(
    val temp: Double? = null,
    @SerialName("temp_min") val tempMin: Double? = null,
    @SerialName("temp_max") val tempMax: Double? = null,
    val condition: String? = null,
    @SerialName("prec_prob") val precProb: Int? = null,
)

@Serializable
data class YandexHourDto(
    val hour: String = "0",
    @SerialName("hour_ts") val hourTs: Long = 0L,
    val temp: Double = 0.0,
    val condition: String = "clear",
    @SerialName("prec_prob") val precProb: Int = 0,
)

interface YandexWeatherApi {
    @GET("v2/forecast")
    suspend fun getForecast(
        @Header("X-Yandex-Weather-Key") apiKey: String,
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("lang") lang: String = "ru_RU",
        @Query("limit") limit: Int = 7,
        @Query("hours") hours: Boolean = true,
    ): Response<YandexForecastResponse>
}
