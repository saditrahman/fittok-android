package app.fittok.mobile

import android.content.Context
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class ApiUser(val username: String = "", val displayName: String = "", val email: String = "")
data class AuthResponse(val token: String = "", val user: ApiUser? = null)
data class ApiFoodEntry(val _id: String? = null, val name: String = "", val brand: String = "", val imageUrl: String = "", val calories: Double = 0.0, val protein: Double = 0.0, val carbs: Double = 0.0, val fat: Double = 0.0, val fiber: Double = 0.0, val sugar: Double = 0.0, val sodium: Double = 0.0, val servingSize: Double = 1.0, val servingUnit: String = "serving", val servings: Double = 1.0)
data class CalorieLogResponse(val date: String = "", val breakfast: List<ApiFoodEntry> = emptyList(), val lunch: List<ApiFoodEntry> = emptyList(), val dinner: List<ApiFoodEntry> = emptyList(), val snacks: List<ApiFoodEntry> = emptyList(), val calorieGoal: Int = 2000)
data class LoginRequest(val email: String, val password: String)
data class FoodRequest(val name: String, val brand: String = "", val imageUrl: String = "", val source: String = "custom", val calories: Double, val protein: Double = 0.0, val carbs: Double = 0.0, val fat: Double = 0.0, val fiber: Double = 0.0, val sugar: Double = 0.0, val sodium: Double = 0.0, val servingSize: Double = 1.0, val servingUnit: String = "serving", val servings: Double = 1.0)
data class VideoResponse(val _id: String? = null, val title: String = "", val videoUrl: String = "")
data class JogSessionRequest(val steps: Int, val distanceKm: Double, val caloriesBurned: Double, val durationSeconds: Int)
data class WorkoutSessionApi(val _id: String? = null, val type: String = "", val steps: Int = 0, val distanceKm: Double = 0.0, val caloriesBurned: Double = 0.0, val durationSeconds: Int = 0, val createdAt: String? = null)
data class SessionsResponse(val sessions: List<WorkoutSessionApi> = emptyList(), val total: Int = 0)
data class PushTokenRequest(val token: String)

interface FitTokApi {
    @POST("auth/login") suspend fun login(@Body request: LoginRequest): AuthResponse
    @GET("auth/me") suspend fun me(@retrofit2.http.Header("Authorization") auth: String): AuthResponse
    @GET("calories/{date}") suspend fun calories(@retrofit2.http.Header("Authorization") auth: String, @Path("date") date: String): CalorieLogResponse
    @POST("calories/{date}/{meal}") suspend fun addFood(@retrofit2.http.Header("Authorization") auth: String, @Path("date") date: String, @Path("meal") meal: String, @Body request: FoodRequest): CalorieLogResponse
    @DELETE("calories/{date}/{meal}/{entryId}") suspend fun deleteFood(@retrofit2.http.Header("Authorization") auth: String, @Path("date") date: String, @Path("meal") meal: String, @Path("entryId") entryId: String): CalorieLogResponse
    @retrofit2.http.Multipart
    @POST("videos/upload") suspend fun uploadVideo(@retrofit2.http.Header("Authorization") auth: String, @retrofit2.http.Part video: MultipartBody.Part, @retrofit2.http.PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>): VideoResponse
    @POST("workouts/jog-sessions") suspend fun saveJogSession(@retrofit2.http.Header("Authorization") auth: String, @Body request: JogSessionRequest): WorkoutSessionApi
    @GET("workouts/sessions") suspend fun workoutSessions(@retrofit2.http.Header("Authorization") auth: String, @Query("page") page: Int = 1, @Query("limit") limit: Int = 20): SessionsResponse
    @POST("auth/push-token") suspend fun registerPushToken(@retrofit2.http.Header("Authorization") auth: String, @Body request: PushTokenRequest): Map<String, String>
}

object ApiClient {
    val service: FitTokApi by lazy {
        Retrofit.Builder().baseUrl(BuildConfig.API_BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(FitTokApi::class.java)
    }
}

class Session(context: Context) {
    private val prefs = context.getSharedPreferences("fittok_session", Context.MODE_PRIVATE)
    val token: String? get() = prefs.getString("token", null)
    val username: String get() = prefs.getString("username", "Sam") ?: "Sam"
    fun save(auth: AuthResponse) { prefs.edit().putString("token", auth.token).putString("username", auth.user?.displayName?.ifBlank { auth.user.username } ?: "Sam").apply() }
    fun clear() { prefs.edit().clear().apply() }
}
