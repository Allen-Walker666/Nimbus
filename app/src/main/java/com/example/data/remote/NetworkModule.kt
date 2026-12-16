package com.example.data.remote

import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

object NetworkModule {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    private val converterFactory by lazy {
        KotlinxSerializationConverterFactory(json)
    }

    val openMeteoGeocodingApi: OpenMeteoGeocodingApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://geocoding-api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(converterFactory)
            .build()
            .create(OpenMeteoGeocodingApi::class.java)
    }

    val openMeteoForecastApi: OpenMeteoForecastApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(converterFactory)
            .build()
            .create(OpenMeteoForecastApi::class.java)
    }

    val yandexWeatherApi: YandexWeatherApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.weather.yandex.ru/")
            .client(okHttpClient)
            .addConverterFactory(converterFactory)
            .build()
            .create(YandexWeatherApi::class.java)
    }
}
