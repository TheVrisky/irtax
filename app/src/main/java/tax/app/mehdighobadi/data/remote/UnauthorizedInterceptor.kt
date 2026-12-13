package tax.app.mehdighobadi.data.remote

import android.os.Handler
import android.os.Looper
import okhttp3.Interceptor
import okhttp3.Response

/**
 * اگر سرور 401 برگرداند (توکن باطل/منقضی)، فقط نخستین 401ِ نشست پردازش می‌شود:
 * توکن پاک شده و callback روی Main Thread اجرا می‌شود (ضد Freeze و Race Condition).
 * مسیر login مستثناست چون 401 آن یعنی «پسورد غلط» نه «توکن باطل».
 */
class UnauthorizedInterceptor(
    private val tokenStore: TokenStore,
    private val onUnauthorized: () -> Unit
) : Interceptor {

    /** همه عملیات UI (Toast / startActivity) باید روی Main Thread اجرا شود */
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val isLoginPath = chain.request().url.encodedPath.endsWith("auth/login")
        if (response.code == 401 && !isLoginPath && tokenStore.markSessionInvalidated()) {
            // پاک‌سازی توکن همین‌جا روی ترد OkHttp انجام شده؛
            // ناوبری به صفحه ورود با خیال راحت روی Main Thread اجرا می‌شود
            mainHandler.post { onUnauthorized() }
        }
        return response
    }
}
