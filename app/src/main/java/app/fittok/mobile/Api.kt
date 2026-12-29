package app.fittok.mobile

import android.content.Context
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Multipart
import retrofit2.http.Path
import retrofit2.http.Query
import com.google.gson.annotations.SerializedName

data class ApiUser(val _id: String = "", val username: String = "", val displayName: String = "", val email: String = "", val bio: String = "", val avatar: String = "", val coverPhoto: String = "", val followers: List<String> = emptyList(), val following: List<String> = emptyList())
data class AuthResponse(val token: String = "", val user: ApiUser? = null, val pendingId: String? = null, val email: String? = null, val emailVerificationRequired: Boolean = false)
data class ApiFoodEntry(val _id: String? = null, val name: String = "", val brand: String = "", val imageUrl: String = "", val calories: Double = 0.0, val protein: Double = 0.0, val carbs: Double = 0.0, val fat: Double = 0.0, val fiber: Double = 0.0, val sugar: Double = 0.0, val sodium: Double = 0.0, val servingSize: Double = 1.0, val servingUnit: String = "serving", val servings: Double = 1.0)
data class CalorieLogResponse(val date: String = "", val breakfast: List<ApiFoodEntry> = emptyList(), val lunch: List<ApiFoodEntry> = emptyList(), val dinner: List<ApiFoodEntry> = emptyList(), val snacks: List<ApiFoodEntry> = emptyList(), val calorieGoal: Int = 2000)
data class LoginRequest(val email: String, val password: String)
data class FoodRequest(val name: String, val brand: String = "", val imageUrl: String = "", val source: String = "custom", val barcode: String = "", val calories: Double, val protein: Double = 0.0, val carbs: Double = 0.0, val fat: Double = 0.0, val fiber: Double = 0.0, val sugar: Double = 0.0, val sodium: Double = 0.0, val servingSize: Double = 1.0, val servingUnit: String = "serving", val servings: Double = 1.0)
data class VideoResponse(val _id: String? = null, val title: String = "", val videoUrl: String = "")
data class JogSessionRequest(val steps: Int, val distanceKm: Double, val caloriesBurned: Double, val durationSeconds: Int, val clientRunId: String? = null, val recordedAt: String? = null)
data class CardioSessionRequest(val cardioMode: String, val durationSeconds: Int, val distanceKm: Double?, val clientRunId: String)
data class WorkoutSessionApi(val _id: String? = null, val type: String = "", val steps: Int = 0, val distanceKm: Double = 0.0, val caloriesBurned: Double = 0.0, val durationSeconds: Int = 0, val createdAt: String? = null, val totalReps: Int = 0, val recordedAt: String? = null, val cardioMode: String? = null)
data class SessionsResponse(val sessions: List<WorkoutSessionApi> = emptyList(), val total: Int = 0)
data class PublicWorkoutResponse(val sessions: List<WorkoutSessionApi> = emptyList())
data class PushTokenRequest(val token: String)
data class RegisterRequest(val username: String, val email: String, val password: String, val displayName: String = "")
data class ForgotPasswordRequest(val email: String)
data class ResetPasswordRequest(val email: String, val code: String, val newPassword: String)
data class ProfileUpdateRequest(val displayName: String, val bio: String)
data class VideoPost(val _id: String = "", val title: String = "", val description: String = "", val videoUrl: String = "", val thumbnail: String = "", val author: ApiUser? = null, val likes: List<String> = emptyList(), val views: Int = 0, val createdAt: String? = null)
data class PublicProfileResponse(val user: ApiUser? = null, val videos: List<VideoPost> = emptyList())
data class ConversationApi(val _id: String = "", val participants: List<ApiUser> = emptyList(), val lastMessage: MessageApi? = null, val unread: Int = 0)
data class MessageApi(
    val _id: String = "",
    val conversation: String = "",
    val text: String = "",
    val type: String = "text",
    val mediaUrl: String = "",
    val sender: ApiUser? = null,
    val createdAt: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val delivered: Boolean = false,
    val read: Boolean = false
)
data class EgymExercise(val exercise: String, val reps: Int)
data class EgymSessionRequest(val exercises: List<EgymExercise>, val totalReps: Int, val totalExercises: Int, val durationSeconds: Int, val bestExercise: String = "", val notes: String = "")
data class RecipeApi(val _id: String = "", val title: String = "", val description: String = "", @SerializedName("image") val imageUrl: String = "", val ingredients: List<RecipeIngredient> = emptyList(), val ingredientLinks: List<String> = emptyList(), val dietTags: List<String> = emptyList(), val processed: Boolean = false, val goal: String = "maintain", val calories: Double = 0.0, val instructions: List<String> = emptyList(), val author: ApiUser? = null, val likes: List<String> = emptyList())
data class NotificationApi(val _id: String = "", val type: String = "", val message: String = "", val sender: ApiUser? = null, val read: Boolean = false, val createdAt: String? = null)
data class CommentApi(val _id: String = "", val text: String = "", val author: ApiUser? = null, val likes: List<String> = emptyList(), val createdAt: String? = null)
data class SoundApi(val _id: String = "", val title: String = "", val artist: String = "", val audioUrl: String = "", val usageCount: Int = 0, val owner: ApiUser? = null)
data class WorkoutStatsApi(val summary: Map<String, Double> = emptyMap(), val topExercises: List<Map<String, Any>> = emptyList(), val jogSummary: Map<String, Double> = emptyMap())
data class RecipeFeedResponse(val recipes: List<RecipeApi> = emptyList(), val total: Int = 0)
data class SoundResponse(val sounds: List<SoundApi> = emptyList())
data class SoundDetailResponse(val sound: SoundApi? = null, val posts: List<VideoPost> = emptyList())
data class VideoLikesResponse(val users: List<ApiUser> = emptyList())
data class UnreadCountResponse(val count: Int = 0)
data class FoodSearchResponse(val foods: List<ApiFoodEntry> = emptyList())
data class ConnectionsResponse(val followers: List<ApiUser> = emptyList(), val following: List<ApiUser> = emptyList())
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)
data class ChangeUsernameRequest(val username: String, val currentPassword: String)
data class ChangeUsernameResponse(val message: String = "", val user: ApiUser? = null)
data class ShareRequest(val kind: String, val title: String, val value: String, val subtitle: String, val targetUrl: String = "")
data class ShareResponse(val share: Map<String, Any> = emptyMap(), val url: String = "")
data class GifApi(val id: String = "", val title: String = "", val url: String = "")
data class GifResponse(val gifs: List<GifApi> = emptyList())
data class RecipeIngredient(val name: String, val quantity: Double = 1.0, val unit: String = "serving", val link: String = "", val processed: Boolean = false)
data class RecipeCreateRequest(val title: String, val description: String = "", val ingredients: List<RecipeIngredient>, val image: String, val ingredientLinks: List<String> = emptyList(), val dietTags: List<String> = emptyList(), val processed: Boolean = false, val goal: String = "maintain", val calories: Double = 0.0)
data class RecipeUpdateRequest(val title: String, val description: String = "", val ingredients: List<RecipeIngredient>, val ingredientLinks: List<String> = emptyList(), val dietTags: List<String> = emptyList(), val processed: Boolean = false, val goal: String = "maintain", val calories: Double = 0.0)
data class UserPreferences(val completed: Boolean = false, val diet: String = "none", val cuisines: List<String> = emptyList(), val goal: String = "maintain", val caloriePreference: Int = 2000, val organic: Boolean = false, val processed: Boolean = true, val mealRoutine: MealRoutine = MealRoutine())
data class MealRoutine(val breakfast: Boolean = false, val lunch: Boolean = false, val dinner: Boolean = false)
data class TwilioTokenResponse(val token: String = "", val identity: String = "", val roomName: String = "")

interface FitTokApi {
    @POST("workouts/cardio-sessions") suspend fun saveCardio(@retrofit2.http.Header("Authorization") auth: String, @Body request: CardioSessionRequest): WorkoutSessionApi
    @POST("auth/register") suspend fun register(@Body request: RegisterRequest): AuthResponse
    @POST("auth/verify-email") suspend fun verifyEmail(@Body request: Map<String, String>): AuthResponse
    @POST("auth/resend-code") suspend fun resendCode(@Body request: Map<String, String>): Map<String, String>
    @POST("auth/change-password") suspend fun changePassword(@retrofit2.http.Header("Authorization") auth: String, @Body request: ChangePasswordRequest): Map<String, String>
    @POST("auth/login") suspend fun login(@Body request: LoginRequest): AuthResponse
    @POST("auth/forgot-password") suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Map<String, String>
    @POST("auth/reset-password") suspend fun resetPassword(@Body request: ResetPasswordRequest): Map<String, String>
    @retrofit2.http.DELETE("auth/delete-account") suspend fun deleteAccount(@retrofit2.http.Header("Authorization") auth: String): Map<String, String>
    @GET("auth/me") suspend fun me(@retrofit2.http.Header("Authorization") auth: String): AuthResponse
    @GET("calories/{date}") suspend fun calories(@retrofit2.http.Header("Authorization") auth: String, @Path("date") date: String): CalorieLogResponse
    @POST("calories/{date}/{meal}") suspend fun addFood(@retrofit2.http.Header("Authorization") auth: String, @Path("date") date: String, @Path("meal") meal: String, @Body request: FoodRequest): CalorieLogResponse
    @DELETE("calories/{date}/{meal}/{entryId}") suspend fun deleteFood(@retrofit2.http.Header("Authorization") auth: String, @Path("date") date: String, @Path("meal") meal: String, @Path("entryId") entryId: String): CalorieLogResponse
    @retrofit2.http.Multipart
    @POST("videos/upload") suspend fun uploadVideo(@retrofit2.http.Header("Authorization") auth: String, @retrofit2.http.Part video: MultipartBody.Part, @retrofit2.http.PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>): VideoResponse
    @POST("workouts/jog-sessions") suspend fun saveJogSession(@retrofit2.http.Header("Authorization") auth: String, @Body request: JogSessionRequest): WorkoutSessionApi
    @GET("workouts/sessions") suspend fun workoutSessions(@retrofit2.http.Header("Authorization") auth: String, @Query("page") page: Int = 1, @Query("limit") limit: Int = 20): SessionsResponse
    @GET("workouts/public/{username}") suspend fun publicWorkouts(@Path("username") username: String): PublicWorkoutResponse
    @POST("auth/push-token") suspend fun registerPushToken(@retrofit2.http.Header("Authorization") auth: String, @Body request: PushTokenRequest): Map<String, String>
    @GET("videos/feed") suspend fun feed(@retrofit2.http.Header("Authorization") auth: String? = null, @Query("page") page: Int = 1, @Query("limit") limit: Int = 20): List<VideoPost>
    @GET("messages/conversations") suspend fun conversations(@retrofit2.http.Header("Authorization") auth: String): List<ConversationApi>
    @POST("messages/conversations") suspend fun createConversation(@retrofit2.http.Header("Authorization") auth: String, @Body request: Map<String, String>): ConversationApi
    @GET("messages/conversations/{id}/messages") suspend fun messages(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String, @Query("page") page: Int = 1): List<MessageApi>
    @POST("messages/conversations/{id}/messages") suspend fun sendMessage(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String, @Body request: Map<String, String>): MessageApi
    @retrofit2.http.DELETE("messages/conversations/{conversationId}/messages/{messageId}") suspend fun deleteMessage(@retrofit2.http.Header("Authorization") auth: String, @Path("conversationId") conversationId: String, @Path("messageId") messageId: String): Map<String, String>
    @DELETE("messages/conversations/{id}")
    suspend fun clearConversation(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String)
    @PUT("messages/conversations/{id}/messages/{messageId}/reaction")
    suspend fun react(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String,
                      @Path("messageId") messageId: String, @Body payload: Map<String, String>): MessageApi
    @POST("messages/conversations/{id}/missed-call") suspend fun missedCall(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, String>
    @GET("messages/gifs") suspend fun gifs(@retrofit2.http.Header("Authorization") auth: String, @Query("q") query: String = "fitness"): GifResponse
    @retrofit2.http.Multipart @POST("messages/media/audio") suspend fun uploadMessageAudio(@retrofit2.http.Header("Authorization") auth: String, @retrofit2.http.Part audio: MultipartBody.Part): Map<String, String>
    @GET("users/{username}") suspend fun profile(@retrofit2.http.Header("Authorization") auth: String, @Path("username") username: String): PublicProfileResponse
    @PUT("users/me/update") suspend fun updateProfile(@retrofit2.http.Header("Authorization") auth: String, @Body request: ProfileUpdateRequest): Map<String, ApiUser>
    @Multipart @POST("users/me/avatar") suspend fun uploadAvatar(@retrofit2.http.Header("Authorization") auth: String, @retrofit2.http.Part avatar: MultipartBody.Part): Map<String, ApiUser>
    @Multipart @POST("users/me/cover") suspend fun uploadCover(@retrofit2.http.Header("Authorization") auth: String, @retrofit2.http.Part cover: MultipartBody.Part): Map<String, ApiUser>
    @POST("users/me/change-username") suspend fun changeUsername(@retrofit2.http.Header("Authorization") auth: String, @Body request: ChangeUsernameRequest): ChangeUsernameResponse
    @POST("users/me/request-email-change") suspend fun requestEmailChange(@retrofit2.http.Header("Authorization") auth: String, @Body request: Map<String, String>): Map<String, String>
    @POST("users/me/confirm-email-change") suspend fun confirmEmailChange(@retrofit2.http.Header("Authorization") auth: String, @Body request: Map<String, String>): Map<String, Any>
    @GET("users/{id}/connections") suspend fun connections(@Path("id") id: String): ConnectionsResponse
    @POST("users/{id}/follow") suspend fun followUser(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, Boolean>
    @POST("users/{id}/block") suspend fun blockUser(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, Any>
    @POST("users/{id}/report") suspend fun reportUser(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String, @Body request: Map<String, String>): Map<String, String>
    @GET("users/me/blocked") suspend fun blockedUsers(@retrofit2.http.Header("Authorization") auth: String): List<ApiUser>
    @GET("users/me/preferences") suspend fun preferences(@retrofit2.http.Header("Authorization") auth: String): UserPreferences
    @retrofit2.http.PUT("users/me/preferences") suspend fun savePreferences(@retrofit2.http.Header("Authorization") auth: String, @Body preferences: UserPreferences): UserPreferences
    @POST("twilio/video-token") suspend fun twilioVideoToken(@retrofit2.http.Header("Authorization") auth: String, @Body request: Map<String, String>): TwilioTokenResponse
    @POST("workouts/sessions") suspend fun saveEgym(@retrofit2.http.Header("Authorization") auth: String, @Body request: EgymSessionRequest): WorkoutSessionApi
    @GET("recipes/feed") suspend fun recipes(@retrofit2.http.Header("Authorization") auth: String? = null, @Query("search") search: String = ""): RecipeFeedResponse
    @POST("recipes") suspend fun createRecipe(@retrofit2.http.Header("Authorization") auth: String, @Body request: RecipeCreateRequest): RecipeApi
    @PUT("recipes/{id}") suspend fun updateRecipe(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String, @Body request: RecipeUpdateRequest): RecipeApi
    @DELETE("recipes/{id}") suspend fun deleteRecipe(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, String>
    @POST("recipes/{id}/like") suspend fun likeRecipe(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, Any>
    @POST("recipes/{id}/comment") suspend fun commentRecipe(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String, @Body request: Map<String, String>): Map<String, Any>
    @GET("sounds") suspend fun sounds(@retrofit2.http.Header("Authorization") auth: String? = null, @Query("q") query: String = ""): SoundResponse
    @GET("sounds/{id}") suspend fun soundDetail(@Path("id") id: String): SoundDetailResponse
    @retrofit2.http.Multipart @POST("sounds") suspend fun uploadSound(@retrofit2.http.Header("Authorization") auth: String, @retrofit2.http.Part audio: MultipartBody.Part, @retrofit2.http.PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>): SoundApi
    @GET("users/search") suspend fun searchUsers(@Query("q") query: String): List<ApiUser>
    @GET("videos/search") suspend fun searchVideos(@Query("q") query: String, @Query("category") category: String = ""): List<VideoPost>
    @GET("comments/video/{videoId}") suspend fun comments(@retrofit2.http.Header("Authorization") auth: String? = null, @Path("videoId") videoId: String): List<CommentApi>
    @POST("comments/video/{videoId}") suspend fun addComment(@retrofit2.http.Header("Authorization") auth: String, @Path("videoId") videoId: String, @Body request: Map<String, String>): CommentApi
    @POST("comments/{id}/like") suspend fun likeComment(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, Any>
    @DELETE("comments/{id}") suspend fun deleteComment(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, String>
    @POST("videos/{id}/like") suspend fun likeVideo(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, Any>
    @GET("videos/{id}/likes") suspend fun videoLikes(@retrofit2.http.Header("Authorization") auth: String? = null, @Path("id") id: String): VideoLikesResponse
    @DELETE("videos/{id}") suspend fun deleteVideo(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, String>
    @POST("videos/{id}/report") suspend fun reportVideo(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String, @Body request: Map<String, String>): Map<String, String>
    @retrofit2.http.Multipart @POST("videos/upload-slideshow") suspend fun uploadSlideshow(@retrofit2.http.Header("Authorization") auth: String, @retrofit2.http.PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>, @retrofit2.http.Part photos: List<MultipartBody.Part>): VideoPost
    @GET("notifications") suspend fun notifications(@retrofit2.http.Header("Authorization") auth: String): List<NotificationApi>
    @GET("notifications/unread-count") suspend fun unreadNotificationCount(@retrofit2.http.Header("Authorization") auth: String): UnreadCountResponse
    @PUT("notifications/mark-read") suspend fun markNotificationsRead(@retrofit2.http.Header("Authorization") auth: String): Map<String, String>
    @PUT("notifications/{id}/read") suspend fun markNotificationRead(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, String>
    @DELETE("notifications/{id}") suspend fun deleteNotification(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, String>
    @GET("workouts/stats") suspend fun workoutStats(@retrofit2.http.Header("Authorization") auth: String): WorkoutStatsApi
    @DELETE("workouts/sessions/{id}") suspend fun deleteWorkout(@retrofit2.http.Header("Authorization") auth: String, @Path("id") id: String): Map<String, String>
    @GET("calories/au-catalogue") suspend fun searchAustralianFood(@retrofit2.http.Header("Authorization") auth: String, @Query("q") query: String, @Query("kind") kind: String): FoodSearchResponse
    @GET("calories/food-search") suspend fun searchFood(@retrofit2.http.Header("Authorization") auth: String, @Query("q") query: String): FoodSearchResponse
    @POST("shares") suspend fun createShare(@retrofit2.http.Header("Authorization") auth: String, @Body request: ShareRequest): ShareResponse
    @GET("shares/{slug}") suspend fun getShare(@Path("slug") slug: String): Map<String, Any>
    @PUT("calories/{date}/goal") suspend fun updateGoal(@retrofit2.http.Header("Authorization") auth: String, @Path("date") date: String, @Body request: Map<String, Int>): CalorieLogResponse
    @retrofit2.http.Streaming @GET("calories/export/csv") suspend fun exportCalories(@retrofit2.http.Header("Authorization") auth: String, @Query("from") from: String, @Query("to") to: String): ResponseBody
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
    val userId: String get() = prefs.getString("userId", null).orEmpty()
    fun save(auth: AuthResponse) {
        prefs.edit().putString("token", auth.token).putString("userId", auth.user?._id)
            .putString("username", auth.user?.username?.ifBlank { auth.user.displayName } ?: "Sam").apply()
    }
    fun updateUser(user: ApiUser) { prefs.edit().putString("userId", user._id).putString("username", user.username.ifBlank { user.displayName }).apply() }
    fun clear() { prefs.edit().clear().apply() }
}
