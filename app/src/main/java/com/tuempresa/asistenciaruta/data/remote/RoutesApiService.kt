package com.tuempresa.asistenciaruta.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

data class RouteRequest(
    val origin: LocationWrapper,
    val destination: LocationWrapper,
    val travelMode: String, // "TRANSIT" o "DRIVE"
    val routingPreference: String? = null // "TRAFFIC_AWARE"
)

data class LocationWrapper(val location: LatLngWrapper)
data class LatLngWrapper(val latLng: LatLngData)
data class LatLngData(val latitude: Double, val longitude: Double)

data class RouteResponse(val routes: List<RouteInfo>?)
data class RouteInfo(
    val duration: String,
    val distanceMeters: Int
)

interface GoogleRoutesApi {
    @POST("directions/v2:computeRoutes")
    suspend fun calcularRuta(
        @Header("X-Goog-Api-Key") apiKey: String,
        @Header("X-Goog-FieldMask") fieldMask: String = "routes.duration,routes.distanceMeters",
        @Body request: RouteRequest
    ): RouteResponse

    companion object {
        fun create(): GoogleRoutesApi {
            return Retrofit.Builder()
                .baseUrl("https://routes.googleapis.com/")
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(GoogleRoutesApi::class.java)
        }
    }
}
