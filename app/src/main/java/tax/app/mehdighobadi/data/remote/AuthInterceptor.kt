package tax.app.mehdighobadi.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/**
 * به همه درخواست‌ها Accept: application/json اضافه می‌کند (بدون این، خطاها ممکن است HTML برگردند)
 * و اگر توکن موجود باشد، Authorization: Bearer <token> می‌گذارد.
 * برای مسیر login توکن قدیمی ارسال نمی‌شود.
 */
class AuthInterceptor(private val tokenStore: TokenStore) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val builder = request.newBuilder()
            .header("Accept", "application/json")
            .header("X-Client", "irtax-android")

        val skipAuth = request.url.encodedPath.endsWith("auth/login")
        if (!skipAuth) {
            tokenStore.token?.let { builder.header("Authorization", "Bearer $it") }
        }
        return chain.proceed(builder.build())
    }
}
