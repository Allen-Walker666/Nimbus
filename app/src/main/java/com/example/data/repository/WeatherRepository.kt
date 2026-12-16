package com.example.data.repository

import com.example.data.local.WeatherPreferencesDataStore
import com.example.data.remote.OpenMeteoForecastApi
import com.example.data.remote.OpenMeteoForecastResponse
import com.example.data.remote.OpenMeteoGeocodingApi
import com.example.data.remote.YandexForecastResponse
import com.example.data.remote.YandexWeatherApi
import com.example.model.CityLocation
import com.example.model.CurrentWeather
import com.example.model.DailyForecastItem
import com.example.model.HourlyForecastItem
import com.example.model.WeatherCondition
import com.example.model.WeatherForecast
import com.example.model.WeatherFormatter
import com.example.model.WidgetUpdateLogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class WeatherFetchResult(
    val forecast: WeatherForecast?,
    val errorMessage: String? = null,
    val usedCache: Boolean = false,
)

class WeatherRepository(
    private val dataStore: WeatherPreferencesDataStore,
    private val geocodingApi: OpenMeteoGeocodingApi,
    private val openMeteoApi: OpenMeteoForecastApi,
    private val yandexApi: YandexWeatherApi,
) {
    private val ruLocale = Locale.forLanguageTag("ru-RU")
    private val hourFormatter = DateTimeFormatter.ofPattern("HH:mm", ruLocale)
    private val dayOfWeekFormatter = DateTimeFormatter.ofPattern("EE", ruLocale)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", ruLocale)

    suspend fun searchCities(query: String): Result<List<CityLocation>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            return@withContext Result.success(emptyList())
        }
        runCatching {
            val response = executeOpenMeteoWithRetry {
                geocodingApi.searchCities(name = trimmed, count = 12, language = "ru")
            }
            if (!response.isSuccessful) {
                error("Ошибка поиска города: HTTP ${response.code()}")
            }
            response.body()?.results.orEmpty().map { dto ->
                CityLocation(
                    id = "om_${dto.id}",
                    name = dto.name,
                    region = dto.admin1.orEmpty(),
                    country = dto.country.orEmpty(),
                    latitude = dto.latitude,
                    longitude = dto.longitude,
                )
            }
        }
    }

    suspend fun testYandexApiKey(apiKey: String, city: CityLocation): Result<String> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            if (key.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Ключ не введён"))
            }
            runCatching {
                val resp = yandexApi.getForecast(
                    apiKey = key,
                    latitude = city.latitude,
                    longitude = city.longitude,
                )
                if (resp.isSuccessful && resp.body()?.fact != null) {
                    "Ключ валиден (HTTP ${resp.code()}, ${city.name}: ${resp.body()?.fact?.temp?.roundToInt()}°)"
                } else {
                    error("Яндекс.Погода вернула HTTP ${resp.code()}")
                }
            }
        }

    suspend fun getWeatherWithFallback(
        location: CityLocation,
        widgetId: Int = -1,
    ): WeatherFetchResult = withContext(Dispatchers.IO) {
        val yandexKey = dataStore.getYandexApiKey().trim()
        var yandexFailureNote: String? = null

        if (yandexKey.isNotEmpty()) {
            try {
                val yandexResp = yandexApi.getForecast(
                    apiKey = yandexKey,
                    latitude = location.latitude,
                    longitude = location.longitude,
                )
                val body = yandexResp.body()
                if (yandexResp.isSuccessful && body?.fact != null) {
                    val forecast = mapYandexForecast(location, body, yandexResp.code())
                    dataStore.saveCachedWeather(forecast)
                    dataStore.appendUpdateLog(
                        WidgetUpdateLogEntry(
                            timestampMillis = System.currentTimeMillis(),
                            widgetId = widgetId,
                            cityName = location.name,
                            source = "Яндекс.Погода",
                            httpStatus = yandexResp.code(),
                            success = true,
                        )
                    )
                    return@withContext WeatherFetchResult(forecast = forecast)
                } else {
                    yandexFailureNote = "Яндекс HTTP ${yandexResp.code()}"
                    dataStore.appendUpdateLog(
                        WidgetUpdateLogEntry(
                            timestampMillis = System.currentTimeMillis(),
                            widgetId = widgetId,
                            cityName = location.name,
                            source = "Яндекс.Погода",
                            httpStatus = yandexResp.code(),
                            success = false,
                            errorMessage = "$yandexFailureNote -> переход на Open-Meteo",
                        )
                    )
                }
            } catch (t: Throwable) {
                yandexFailureNote = "Яндекс ошибка: ${t.localizedMessage ?: t.javaClass.simpleName}"
                dataStore.appendUpdateLog(
                    WidgetUpdateLogEntry(
                        timestampMillis = System.currentTimeMillis(),
                        widgetId = widgetId,
                        cityName = location.name,
                        source = "Яндекс.Погода",
                        httpStatus = 0,
                        success = false,
                        errorMessage = "$yandexFailureNote -> переход на Open-Meteo",
                    )
                )
            }
        }

        // Open-Meteo primary or automatic fallback with retry for 502/503/504 or network timeouts
        try {
            val omResp = executeOpenMeteoWithRetry {
                openMeteoApi.getForecast(
                    latitude = location.latitude,
                    longitude = location.longitude,
                )
            }
            val body = omResp.body()
            if (omResp.isSuccessful && body?.current != null) {
                val sourceLabel = if (yandexFailureNote != null) {
                    "Open-Meteo (резерв)"
                } else {
                    "Open-Meteo"
                }
                val forecast = mapOpenMeteoForecast(location, body, omResp.code(), sourceLabel)
                dataStore.saveCachedWeather(forecast)
                dataStore.appendUpdateLog(
                    WidgetUpdateLogEntry(
                        timestampMillis = System.currentTimeMillis(),
                        widgetId = widgetId,
                        cityName = location.name,
                        source = sourceLabel,
                        httpStatus = omResp.code(),
                        success = true,
                        errorMessage = yandexFailureNote,
                    )
                )
                return@withContext WeatherFetchResult(
                    forecast = forecast,
                    errorMessage = yandexFailureNote,
                )
            } else {
                val err = "Open-Meteo HTTP ${omResp.code()}"
                dataStore.appendUpdateLog(
                    WidgetUpdateLogEntry(
                        timestampMillis = System.currentTimeMillis(),
                        widgetId = widgetId,
                        cityName = location.name,
                        source = "Open-Meteo",
                        httpStatus = omResp.code(),
                        success = false,
                        errorMessage = err,
                    )
                )
                return@withContext loadCachedOrError(location, err)
            }
        } catch (t: Throwable) {
            val err = "Нет сети: ${t.localizedMessage ?: t.javaClass.simpleName}"
            dataStore.appendUpdateLog(
                WidgetUpdateLogEntry(
                    timestampMillis = System.currentTimeMillis(),
                    widgetId = widgetId,
                    cityName = location.name,
                    source = "Open-Meteo",
                    httpStatus = 0,
                    success = false,
                    errorMessage = err,
                )
            )
            return@withContext loadCachedOrError(location, err)
        }
    }

    private suspend fun <T> executeOpenMeteoWithRetry(
        maxRetries: Int = 2,
        delayMillis: Long = 1200L,
        call: suspend () -> Response<T>,
    ): Response<T> {
        var attempt = 0
        while (true) {
            try {
                val response = call()
                val code = response.code()
                if ((code == 502 || code == 503 || code == 504) && attempt < maxRetries) {
                    attempt++
                    delay(delayMillis)
                    continue
                }
                return response
            } catch (e: IOException) {
                if (attempt >= maxRetries) throw e
                attempt++
                delay(delayMillis)
            }
        }
    }

    private suspend fun loadCachedOrError(
        location: CityLocation,
        errorMsg: String,
    ): WeatherFetchResult {
        val cached = dataStore.getCachedWeather(location.locationKey)
        return if (cached != null) {
            WeatherFetchResult(
                forecast = cached.copy(isCached = true),
                errorMessage = errorMsg,
                usedCache = true,
            )
        } else {
            WeatherFetchResult(
                forecast = null,
                errorMessage = errorMsg,
                usedCache = false,
            )
        }
    }

    private fun mapOpenMeteoForecast(
        location: CityLocation,
        dto: OpenMeteoForecastResponse,
        httpStatus: Int,
        sourceName: String,
    ): WeatherForecast {
        val cur = dto.current!!
        val isDay = cur.isDay == 1
        val dailyDto = dto.daily
        val todayMax = dailyDto?.temperature2mMax?.firstOrNull()?.roundToInt() ?: cur.temperature2m.roundToInt()
        val todayMin = dailyDto?.temperature2mMin?.firstOrNull()?.roundToInt() ?: cur.temperature2m.roundToInt()

        val current = CurrentWeather(
            temperatureC = cur.temperature2m.roundToInt(),
            feelsLikeC = cur.apparentTemperature.roundToInt(),
            dayTempC = todayMax,
            nightTempC = todayMin,
            humidityPercent = cur.relativeHumidity2m,
            pressureMmHg = WeatherFormatter.hpaToMmHg(cur.surfacePressure),
            windSpeedMs = cur.windSpeed10m.roundToInt(),
            windDirectionRu = WeatherFormatter.degreesToCompassRu(cur.windDirection10m),
            condition = WeatherCondition.fromWmoCode(cur.weatherCode, isDay),
            isDay = isDay,
        )

        val nowEpoch = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val hourlyDto = dto.hourly
        val hourlyItems = mutableListOf<HourlyForecastItem>()
        if (hourlyDto != null) {
            val size = hourlyDto.time.size
            for (i in 0 until size) {
                val timeStr = hourlyDto.time[i]
                val ldt = runCatching { LocalDateTime.parse(timeStr) }.getOrNull() ?: continue
                val epoch = ldt.atZone(zone).toInstant().toEpochMilli()
                // Include slots starting from the current/next hour
                if (epoch >= nowEpoch - 30 * 60_000L) {
                    val temp = hourlyDto.temperature2m.getOrNull(i)?.roundToInt() ?: continue
                    val wmo = hourlyDto.weatherCode.getOrNull(i) ?: 0
                    val hourIsDay = (hourlyDto.isDay.getOrNull(i) ?: 1) == 1
                    val precip = hourlyDto.precipitationProbability.getOrNull(i) ?: 0
                    hourlyItems.add(
                        HourlyForecastItem(
                            epochMillis = epoch,
                            hourLabel = ldt.format(hourFormatter),
                            temperatureC = temp,
                            precipitationProbability = precip,
                            condition = WeatherCondition.fromWmoCode(wmo, hourIsDay),
                        )
                    )
                    if (hourlyItems.size >= 24) break
                }
            }
        }

        val dailyItems = mutableListOf<DailyForecastItem>()
        if (dailyDto != null) {
            for (i in dailyDto.time.indices) {
                val dateStr = dailyDto.time[i]
                val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: continue
                val maxT = dailyDto.temperature2mMax.getOrNull(i)?.roundToInt() ?: continue
                val minT = dailyDto.temperature2mMin.getOrNull(i)?.roundToInt() ?: continue
                val wmo = dailyDto.weatherCode.getOrNull(i) ?: 0
                val precip = dailyDto.precipitationProbabilityMax.getOrNull(i) ?: 0
                val dow = date.format(dayOfWeekFormatter)
                    .replaceFirstChar { it.titlecase(ruLocale) }
                    .trimEnd('.')
                val dateLabel = date.format(shortDateFormatter).trimEnd('.')
                dailyItems.add(
                    DailyForecastItem(
                        dateIso = dateStr,
                        dayOfWeekShort = if (i == 0) "Сегодня" else dow,
                        dateShort = dateLabel,
                        tempDayC = maxT,
                        tempNightC = minT,
                        precipitationProbability = precip,
                        condition = WeatherCondition.fromWmoCode(wmo, true),
                    )
                )
            }
        }

        return WeatherForecast(
            location = location,
            current = current,
            hourly = hourlyItems,
            daily = dailyItems.take(7),
            fetchedAtMillis = System.currentTimeMillis(),
            sourceName = sourceName,
            httpStatus = httpStatus,
            isCached = false,
        )
    }

    private fun mapYandexForecast(
        location: CityLocation,
        dto: YandexForecastResponse,
        httpStatus: Int,
    ): WeatherForecast {
        val fact = dto.fact!!
        val isDay = fact.daytime == "d"
        val today = dto.forecasts.firstOrNull()
        val dayTemp = (today?.parts?.dayShort?.temp ?: today?.parts?.day?.temp ?: fact.temp).roundToInt()
        val nightTemp = (today?.parts?.nightShort?.temp ?: today?.parts?.night?.temp ?: fact.temp).roundToInt()

        val current = CurrentWeather(
            temperatureC = fact.temp.roundToInt(),
            feelsLikeC = fact.feelsLike.roundToInt(),
            dayTempC = dayTemp,
            nightTempC = nightTemp,
            humidityPercent = fact.humidity,
            pressureMmHg = fact.pressureMm,
            windSpeedMs = fact.windSpeed.roundToInt(),
            windDirectionRu = WeatherFormatter.yandexWindDirToRu(fact.windDir),
            condition = WeatherCondition.fromYandexCondition(fact.condition, isDay),
            isDay = isDay,
        )

        val nowEpoch = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val hourlyItems = dto.forecasts.flatMap { dayDto ->
            dayDto.hours.mapNotNull { h ->
                val epoch = h.hourTs * 1000L
                if (epoch < nowEpoch - 30 * 60_000L) return@mapNotNull null
                val ldt = Instant.ofEpochMilli(epoch).atZone(zone).toLocalDateTime()
                val hourNum = ldt.hour
                val hourIsDay = hourNum in 6..20
                HourlyForecastItem(
                    epochMillis = epoch,
                    hourLabel = ldt.format(hourFormatter),
                    temperatureC = h.temp.roundToInt(),
                    precipitationProbability = h.precProb,
                    condition = WeatherCondition.fromYandexCondition(h.condition, hourIsDay),
                )
            }
        }.take(24)

        val dailyItems = dto.forecasts.mapIndexedNotNull { idx, dayDto ->
            val date = runCatching { LocalDate.parse(dayDto.date) }.getOrNull() ?: return@mapIndexedNotNull null
            val dPart = dayDto.parts?.dayShort ?: dayDto.parts?.day
            val nPart = dayDto.parts?.nightShort ?: dayDto.parts?.night
            val maxT = (dPart?.tempMax ?: dPart?.temp ?: fact.temp).roundToInt()
            val minT = (nPart?.tempMin ?: nPart?.temp ?: fact.temp).roundToInt()
            val cond = dPart?.condition ?: fact.condition
            val precip = dPart?.precProb ?: 0
            val dow = date.format(dayOfWeekFormatter)
                .replaceFirstChar { it.titlecase(ruLocale) }
                .trimEnd('.')
            DailyForecastItem(
                dateIso = dayDto.date,
                dayOfWeekShort = if (idx == 0) "Сегодня" else dow,
                dateShort = date.format(shortDateFormatter).trimEnd('.'),
                tempDayC = maxT,
                tempNightC = minT,
                precipitationProbability = precip,
                condition = WeatherCondition.fromYandexCondition(cond, true),
            )
        }.take(7)

        return WeatherForecast(
            location = location,
            current = current,
            hourly = hourlyItems,
            daily = dailyItems,
            fetchedAtMillis = System.currentTimeMillis(),
            sourceName = "Яндекс.Погода",
            httpStatus = httpStatus,
            isCached = false,
        )
    }
}
