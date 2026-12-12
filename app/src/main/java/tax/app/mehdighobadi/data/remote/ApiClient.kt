package tax.app.mehdighobadi.data.remote

import android.content.Context
import android.content.pm.ApplicationInfo
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import tax.app.mehdighobadi.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * نقطه دسترسی واحد به شبکه.
 * استفاده: ApiClient.get(context).api  و  ApiClient.get(context).tokenStore
 */
class ApiClient private constructor(context: Context) {

    val tokenStore = TokenStore(context)

    /** UI این callback را به navigate-to-login وصل می‌کند (از ترد شبکه خوانده می‌شود، پس volatile) */
    @Volatile
    var onUnauthorized: () -> Unit = {}

    val api: ApiService by lazy { buildRetrofit(context).create(ApiService::class.java) }

    private fun buildRetrofit(context: Context): Retrofit {
        val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

        val logging = HttpLoggingInterceptor().apply {
            level = if (debuggable) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.BASIC
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenStore))
            .addInterceptor(UnauthorizedInterceptor(tokenStore) { onUnauthorized() })
            .addInterceptor(logging)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL) // فاز ۲-ب-نهایی: از BuildConfig، نه هاردکد
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    /**
     * اجرای امن هر فراخوانی: پاکت سرور را به ApiResult تبدیل می‌کند و
     * خطاهای HTTP و شبکه را هم به شکل یکدست برمی‌گرداند.
     */
    suspend fun <T> call(block: suspend () -> ApiEnvelope<T>): ApiResult<T> = try {
        val env = block()
        if (env.errors.isNullOrEmpty()) {
            ApiResult.Success(env.data, env.message)
        } else {
            ApiResult.Failure(env.message ?: "درخواست تأیید نشد.", env.errors, ApiResult.Kind.VALIDATION)
        }
    } catch (e: HttpException) {
        val env = parseErrorBody(e)
        if (e.code() == 401) {
            ApiResult.Failure(env?.message ?: "احراز هویت نامعتبر است.", env?.errors, ApiResult.Kind.UNAUTHORIZED)
        } else {
            ApiResult.Failure(env?.message ?: "خطای سرور (کد ${e.code()}).", env?.errors)
        }
    } catch (e: IOException) {
        ApiResult.Failure("اتصال به سرور برقرار نشد؛ اینترنت را بررسی کنید.", null, ApiResult.Kind.NETWORK)
    }

    /**
     * بدنه خطای HTTP را به پاکت استاندارد تبدیل می‌کند.
     * نکته: با TypeToken نوع کامل generic را به Gson می‌دهیم (Class با star projection خطای نوع می‌دهد).
     */
    private fun parseErrorBody(e: HttpException): ApiEnvelope<Unit?>? {
        val raw = e.response()?.errorBody()?.string() ?: return null
        return try {
            val type = object : TypeToken<ApiEnvelope<Unit?>>() {}.type
            Gson().fromJson<ApiEnvelope<Unit?>>(raw, type)
        } catch (_: Exception) {
            null
        }
    }

    companion object {

        /**
         * آدرس پایه API از BuildConfig می‌آید (فاز ۲-ب-نهایی).
         * برای Staging فقط buildConfigField در build.gradle.kts عوض می‌شود، نه کد.
         */
        @Deprecated(
            "از BuildConfig.API_BASE_URL استفاده کنید",
            ReplaceWith("BuildConfig.API_BASE_URL")
        )
        val BASE_URL = BuildConfig.API_BASE_URL

        @Volatile
        private var instance: ApiClient? = null

        fun get(context: Context): ApiClient =
            instance ?: synchronized(this) {
                instance ?: ApiClient(context.applicationContext).also { instance = it }
            }
    }
}
