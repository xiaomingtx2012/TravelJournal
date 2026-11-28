package cn.traveljournal.app.data.remote

import cn.traveljournal.app.BuildConfig
import cn.traveljournal.app.data.local.TripEntity
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

data class Place(
    val n: String, val c: String, val t: String,
    val code: String?, val lat: Double, val lng: Double
)
data class PlaceResponse(val count: Int, val results: List<Place>)
data class SyncResponse(val trips: List<TripEntity>?, val updatedAt: Long?, val ok: Boolean?, val saved: Int?)
data class PushBody(val trips: List<TripEntity>)
data class LookupResponse(
    val found: Boolean, val message: String?,
    val callsign: String?, val trainNo: String?, val airline: String?,
    val from: Place?, val to: Place?,
    /** 以下字段来自按日期的航班排班查询 */
    val dateExact: Boolean? = null,
    val departTime: String? = null,
    val arriveTime: String? = null,
    val scheduledDepartTime: String? = null,
    val scheduledArriveTime: String? = null,
    val arriveDayOffset: Int? = null,
    val fromTerminal: String? = null,
    val toTerminal: String? = null,
    val gate: String? = null,
    val actual: Boolean? = null
)
data class TrainStop(
    val n: String, val c: String, val t: String, val code: String?,
    val lat: Double, val lng: Double,
    val arrive: String?, val depart: String?, val no: String?
)
data class StopsResponse(
    val found: Boolean, val message: String?, val trainNo: String?,
    val origin: String?, val terminal: String?, val stops: List<TrainStop>?
)

interface TravelApi {
    @GET("api/places")
    suspend fun searchPlaces(
        @Query("q") q: String,
        @Query("type") type: String? = null
    ): PlaceResponse

    @GET("api/flight/search")
    suspend fun flightSearch(
        @Query("no") no: String,
        @Query("date") date: String? = null
    ): LookupResponse

    @GET("api/train/search")
    suspend fun trainSearch(@Query("no") no: String, @Query("date") date: String): LookupResponse

    @GET("api/train/stops")
    suspend fun trainStops(@Query("no") no: String, @Query("date") date: String): StopsResponse

    @GET("api/sync/{deviceId}")
    suspend fun pull(@Path("deviceId") deviceId: String): SyncResponse

    @POST("api/sync/{deviceId}")
    suspend fun push(@Path("deviceId") deviceId: String, @Body body: PushBody): SyncResponse
}

object ApiClient {
    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            // 后端分享链接需要携带 sharecode 访问凭据
            val url = chain.request().url.newBuilder()
                .addQueryParameter("sharecode", BuildConfig.API_SHARE_CODE)
                .build()
            chain.proceed(chain.request().newBuilder().url(url).build())
        }
        .build()

    val api: TravelApi = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(TravelApi::class.java)
}
