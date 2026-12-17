package tax.app.mehdighobadi.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * تعریف endpoint ها — مسیرها نسبی به BuildConfig.API_BASE_URL هستند.
 * هدرهای Accept و Authorization توسط AuthInterceptor به همه درخواست‌ها اضافه می‌شود.
 *
 * ═══ الگوی افزودن endpoint جدید (فاز ۳ به بعد — محتوا از پنل Filament) ═══
 *  ۱) مدل داده: در ApiModels.kt یک data class بساز که با پاکت {data, message, errors} سرور بخواند.
 *  ۲) تابع suspend: به همین interface اضافه کن؛ برگشت همیشه ApiEnvelope<T> باشد
 *     (لیست‌های صفحه‌بندی‌شده: ApiEnvelope<Page<T>>، فیلترها با @Query، مسیرها با @Path).
 *  ۳) مصرف در UI: ApiClient.get(context).call { api.endpoint(...) } → ApiResult<T>
 *     کد 401 خودکار توسط UnauthorizedInterceptor مدیریت می‌شود؛ خطاها با پیام فارسی آماده‌اند.
 *  ۴) داده‌ی محلی: برای محتوایی که باید کش شود (مثل قوانین فاز ۴)، خواندن فقط از
 *     TaxRepository انجام می‌شود و Repository تصمیم می‌گیرد از Room یا API بخواند.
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

    // ---------- قوانین (فاز ۴-ب — سمت سرور فعال شد) ----------
    /**
     * فهرست کامل فصل‌ها/مواد برای کش محلی Room.
     * payload کوچک است و صفحه‌بندی ندارد؛ شکل LawsPayload دقیقاً مطابق سرور است
     * (data.chapters → articles → sections/notes + data.version).
     */
    @GET("laws")
    suspend fun laws(): ApiEnvelope<LawsPayload>

    // ---------- محاسبه‌گر مالیاتی (فاز ۵ — قرارداد نهایی سرور) ----------
    /**
     * سه نوع محاسبه روی یک endpoint (POST calculations)؛ شکل پاسخ به type وابسته است،
     * پس هر نوع امضای جداگانه با مدل مخصوص پاسخ خودش دارد (Gson فیلدهای غایب را نادیده می‌گیرد):
     *  salary  → monthlySalary + year   (پاسخ: معاف/مشمول/مالیات + اقلام)
     *  vat     → amount                 (پاسخ: مبلغ/نرخ/ارزش افزوده/جمع کل)
     *  penalty → taxAmount + daysLate   (پاسخ: مبلغ مالیات/جریمه/جمع کل + توضیح سرور)
     */
    @POST("calculations")
    suspend fun calculateSalary(@Body body: CalculationRequest): ApiEnvelope<SalaryCalculationResult>

    @POST("calculations")
    suspend fun calculateVat(@Body body: CalculationRequest): ApiEnvelope<VatCalculationResult>

    @POST("calculations")
    suspend fun calculatePenalty(@Body body: CalculationRequest): ApiEnvelope<PenaltyCalculationResult>
}
