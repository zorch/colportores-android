package software.facts.app.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import software.facts.app.BuildConfig
import software.facts.app.R
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

class ApiException(val status: Int, override val message: String) : Exception(message) {
    /** 409 on /location/pings means sharing was switched off elsewhere. */
    val isConflict: Boolean get() = status == 409
}

interface FactsApi {
    @POST("auth/login") suspend fun login(@Body body: JsonObject): LoginResponse
    @POST("auth/forgot-password") suspend fun forgotPassword(@Body body: JsonObject): Message
    @POST("auth/logout") suspend fun logout(): Ok
    @GET("me") suspend fun me(): Envelope<User>
    @PATCH("me") suspend fun updateMe(@Body body: JsonObject): Envelope<User>
    @HTTP(method = "DELETE", path = "me", hasBody = true) suspend fun deleteAccount(@Body body: JsonObject): Ok
    @GET("me/options") suspend fun profileOptions(): ProfileOptions
    @Multipart @POST("me/avatar") suspend fun uploadAvatar(@Part photo: MultipartBody.Part): Envelope<User>
    @GET("me/scholarship") suspend fun myScholarship(): MyScholarship
    @GET("me/programs") suspend fun programs(): Envelope<List<Program>>
    @PUT("me/program") suspend fun switchProgram(@Body body: JsonObject): Envelope<User>

    @GET("home") suspend fun home(): Home
    @GET("dailies") suspend fun dailies(): Envelope<List<Daily>>
    @POST("dailies") suspend fun createDaily(@Body body: JsonObject): Envelope<Daily>
    @PATCH("dailies/{id}") suspend fun updateDaily(@Path("id") id: Int, @Body body: JsonObject): Envelope<Daily>
    @POST("dailies/{id}/books") suspend fun addBooks(@Path("id") id: Int, @Body body: JsonObject): Ok

    @GET("dashboard") suspend fun dashboard(): Dashboard
    @GET("reports/daily") suspend fun dailyReport(@Query("date") date: String): DailyReport
    @GET("dailies/pending") suspend fun pendingDailies(): Envelope<List<Daily>>
    @POST("dailies/{id}/{action}") suspend fun review(@Path("id") id: Int, @Path("action") action: String): Envelope<Daily>
    @GET("live-map") suspend fun liveMap(): LiveMap
    @GET("live-map/trail/{id}") suspend fun trail(@Path("id") userId: Int): Trail

    // Management (directors and leaders)
    @GET("members") suspend fun members(): MembersResponse
    @GET("members/candidates") suspend fun memberCandidates(): CandidatesResponse
    @POST("members") suspend fun addMembers(@Body body: JsonObject): Ok
    @GET("members/{id}") suspend fun member(@Path("id") id: Int): MemberDetail
    @DELETE("members/{id}") suspend fun removeMember(@Path("id") id: Int): Ok
    @POST("members/{id}/promote") suspend fun promoteMember(@Path("id") id: Int): Ok
    @GET("invitations") suspend fun invitations(): InvitationsResponse
    @POST("invitations") suspend fun invite(@Body body: JsonObject): Ok
    @DELETE("invitations/{id}") suspend fun cancelInvitation(@Path("id") id: Int): Ok
    @GET("scholarships") suspend fun scholarships(): ScholarshipReport
    @GET("books") suspend fun stock(): StockResponse
    @POST("books") suspend fun createBook(@Body body: JsonObject): Ok
    @POST("inventory/stock") suspend fun addStock(@Body body: JsonObject): Ok
    @POST("inventory/program") suspend fun assignToProgram(@Body body: JsonObject): Ok
    @GET("vans") suspend fun vans(): VansResponse
    @POST("vans") suspend fun createVan(@Body body: JsonObject): Ok
    @PATCH("vans/{id}") suspend fun updateVan(@Path("id") id: Int, @Body body: JsonObject): Ok
    @DELETE("vans/{id}") suspend fun deleteVan(@Path("id") id: Int): Ok
    @GET("analytics") suspend fun analytics(): Analytics

    @GET("program") suspend fun program(): ProgramResponse
    @PATCH("program") suspend fun updateProgram(@Body body: JsonObject): ProgramResponse
    @GET("program/options") suspend fun programOptions(): ProgramOptions
    @POST("programs") suspend fun createProgram(@Body body: JsonObject): Ok
    @GET("donations") suspend fun donations(): Donations
    @DELETE("dailies/{id}") suspend fun deleteDaily(@Path("id") id: Int): Ok
    @GET("advances") suspend fun advances(): AdvancesResponse
    @POST("advances") suspend fun createAdvance(@Body body: JsonObject): Ok
    @POST("advances/{id}/accept") suspend fun acceptAdvance(@Path("id") id: Int): Ok
    @DELETE("advances/{id}") suspend fun deleteAdvance(@Path("id") id: Int): Ok
    @GET("applications") suspend fun applications(@Query("status") status: String): ApplicationsResponse
    @GET("applications/{id}") suspend fun application(@Path("id") id: Int): ApplicationDetail
    @POST("applications/{id}/{action}") suspend fun decideApplication(@Path("id") id: Int, @Path("action") action: String): Ok
    @GET("users") suspend fun users(): UsersResponse
    @POST("users") suspend fun createUser(@Body body: JsonObject): Ok
    @DELETE("users/{id}") suspend fun deleteUser(@Path("id") id: Int): Ok

    @GET("flights") suspend fun flights(): FlightsResponse
    @POST("flights") suspend fun createFlight(@Body body: JsonObject): Ok
    @PATCH("flights/{id}") suspend fun updateFlight(@Path("id") id: Int, @Body body: JsonObject): Ok
    @POST("flights/{id}/done") suspend fun finishFlight(@Path("id") id: Int): Ok
    @DELETE("flights/{id}") suspend fun deleteFlight(@Path("id") id: Int): Ok
    @GET("rentals") suspend fun rentals(): RentalsResponse
    @POST("rentals") suspend fun createRental(@Body body: JsonObject): Ok
    @PATCH("rentals/{id}") suspend fun updateRental(@Path("id") id: Int, @Body body: JsonObject): Ok
    @DELETE("rentals/{id}") suspend fun deleteRental(@Path("id") id: Int): Ok
    @GET("online-orders") suspend fun onlineOrders(): OrdersResponse
    @POST("online-orders") suspend fun createOrder(@Body body: JsonObject): Ok
    @PATCH("online-orders/{id}") suspend fun updateOrder(@Path("id") id: Int, @Body body: JsonObject): Ok
    @DELETE("online-orders/{id}") suspend fun deleteOrder(@Path("id") id: Int): Ok
    @GET("finance/bank") suspend fun bankLedger(): BankLedger
    @POST("finance/bank") suspend fun createDeposit(@Body body: JsonObject): Ok
    @DELETE("finance/bank/{id}") suspend fun deleteDeposit(@Path("id") id: Int): Ok
    @GET("finance/budget") suspend fun budget(): BudgetSummary
    @GET("finance/accounts") suspend fun studentAccounts(): StudentAccounts
    @GET("finance/program-advances") suspend fun programAdvances(): ProgramAdvances
    @POST("finance/program-advances") suspend fun createProgramAdvance(@Body body: JsonObject): Ok
    @DELETE("finance/program-advances/{id}") suspend fun deleteProgramAdvance(@Path("id") id: Int): Ok

    // Push (all roles)
    @POST("devices") suspend fun registerDevice(@Body body: JsonObject): Ok
    @DELETE("devices/{token}") suspend fun unregisterDevice(@Path("token") token: String): Ok

    // Calendar (all roles)
    @GET("calendar") suspend fun calendar(): AgendaResponse
    @POST("calendar") suspend fun createEvent(@Body body: JsonObject): Ok
    @DELETE("calendar/{id}") suspend fun deleteEvent(@Path("id") id: Int): Ok

    @GET("location") suspend fun location(): LocationState
    @PUT("location/sharing") suspend fun setSharing(@Body body: JsonObject): LocationState
    @POST("location/pings") suspend fun pings(@Body body: JsonObject): Ok
}

/** [string] resolves a string resource: the fallback messages follow the phone's language (server messages stay in English). */
class ApiClient(private val tokens: TokenStore, private val string: (Int) -> String) {
    /** Called (off the main thread) on 401 so the session can drop a revoked token. */
    var onUnauthorized: (() -> Unit)? = null

    private val auth = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .header("Accept", "application/json")
            .apply { tokens.token?.let { header("Authorization", "Bearer $it") } }
            .build()
        val response = chain.proceed(request)
        if (response.code == 401 && !request.url.encodedPath.endsWith("auth/login")) onUnauthorized?.invoke()
        response
    }

    private val http = OkHttpClient.Builder()
        .addInterceptor(auth)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private val api: FactsApi = Retrofit.Builder()
        .baseUrl("${BuildConfig.API_BASE_URL}/api/v1/")
        .client(http)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(FactsApi::class.java)

    /** Every request goes through here so screens only ever see [ApiException] with a user-facing message. */
    suspend fun <T> call(block: suspend FactsApi.() -> T): T = try {
        api.block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        val status = e.code()
        val fallback = if (status == 429) string(R.string.error_too_many_attempts) else string(R.string.error_something_went_wrong).format(status)
        throw ApiException(status, message(e.response()?.errorBody()?.string().orEmpty()) ?: fallback)
    } catch (e: IOException) {
        throw ApiException(0, string(R.string.error_cant_reach_server))
    } catch (e: Exception) {
        throw ApiException(0, string(R.string.error_unexpected_response))
    }

    /** Bytes of an image the API points to (profile photos). */
    suspend fun image(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            http.newCall(Request.Builder().url(resolveImageUrl(url, BuildConfig.API_BASE_URL)).build()).execute().use { response ->
                if (response.isSuccessful) response.body.bytes() else null
            }
        }.getOrNull()
    }

    companion object {
        /**
         * Relative URLs hang off the server. A local Laravel also calls itself "localhost", which from
         * an emulator or a phone is the device itself: those are pointed back at the API's host.
         */
        internal fun resolveImageUrl(url: String, apiBaseUrl: String): String {
            if (url.startsWith("/")) return apiBaseUrl + url
            val local = Regex("^https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?(?=/|$)")
            return local.replace(url, apiBaseUrl)
        }

        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

        @Serializable
        private class ErrorBody(val message: String? = null, val errors: Map<String, List<String>>? = null)

        /** Laravel sends `{message, errors: {field: [..]}}`; the first field error is the most useful line. Null when the body says nothing. */
        fun message(body: String): String? {
            val parsed = runCatching { json.decodeFromString<ErrorBody>(body) }.getOrNull()
            parsed?.errors?.values?.firstOrNull()?.firstOrNull()?.let { return it }
            return parsed?.message?.takeIf { it.isNotEmpty() }
        }
    }
}
