package tax.app.mehdighobadi.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * تعریف endpoint ها — مسیرها نسبی به BASE_URL هستند.
 * هدرهای Accept و Authorization توسط AuthInterceptor به همه درخواست‌ها اضافه می‌شود.
 */
interface ApiService {

    // ---------- احراز هویت ----------

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): ApiEnvelope<LoginData>

    @POST("auth/logout")
    suspend fun logout(): ApiEnvelope<Unit?>

    // ---------- آزمون‌ها ----------

    @GET("exams")
    suspend fun exams(@Query("page") page: Int = 1): ApiEnvelope<Page<ExamSummary>>

    @GET("exams/{id}")
    suspend fun exam(@Path("id") id: String): ApiEnvelope<ExamDetail>

    @POST("exams/{id}/submit")
    suspend fun submitExam(@Path("id") id: String, @Body body: SubmitExamRequest): ApiEnvelope<ExamResult>

    // ---------- مکالمه‌ها ----------

    @GET("conversations")
    suspend fun conversations(): ApiEnvelope<List<Conversation>>

    @POST("conversations")
    suspend fun createConversation(@Body body: CreateConversationRequest): ApiEnvelope<Conversation>

    @GET("conversations/{id}/messages")
    suspend fun messages(
        @Path("id") id: String,
        @Query("after_id") afterId: String? = null,
        @Query("page") page: Int = 1
    ): ApiEnvelope<Page<ConversationMessage>>

    @POST("conversations/{id}/messages")
    suspend fun sendMessage(@Path("id") id: String, @Body body: SendMessageRequest): ApiEnvelope<ConversationMessage>
}
