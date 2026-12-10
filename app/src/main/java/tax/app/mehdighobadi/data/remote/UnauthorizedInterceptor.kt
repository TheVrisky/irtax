package tax.app.mehdighobadi.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/**
 * اگر سرور 401 برگرداند (توکن باطل/منقضی)، توکن محلی پاک می‌شود و
 * callback به لایه UI داده می‌شود تا کاربر به صفحه ورود هدایت شود.
 * مسیر login مستثناست چون 401 آن یعنی «پسورد غلط» نه «توکن باطل».
 */
class UnauthorizedInterceptor(
    private val tokenStore: TokenStore,
    private val onUnauthorized: () -> Unit
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val isLoginPath = chain.request().url.encodedPath.endsWith("auth/login")
        if (response.code == 401 && !isLoginPath && tokenStore.isLoggedIn) {
            tokenStore.clear()
            onUnauthorized()
        }
        return response
    }
}
