package tax.app.mehdighobadi.data.remote

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.concurrent.atomic.AtomicBoolean

/**
 * نگهداری امن توکن Bearer در EncryptedSharedPreferences.
 * توکن سرور به شکل "<id>|<secret>" است و عیناً ذخیره و استفاده می‌شود.
 *
 * ضد Race Condition برای 401: وقتی چند درخواست هم‌زمان 401 می‌گیرند، فقط
 * «نخستین» یکی باید توکن را پاک کند و UI را مطلع سازد (markSessionInvalidated).
 * پرچم درون-حافظه‌ای است و با لاگین موفق (ست‌شدن توکن جدید) ریست می‌شود.
 */
class TokenStore(context: Context) {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "irtax_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    /** true یعنی یک 401 قبلاً پردازش شده و نباید دوباره UI را به لاگین پرت کنیم */
    private val sessionInvalidated = AtomicBoolean(false)

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) {
            // لاگین موفق = نشست تازه؛ پرچم انصراف ریست می‌شود
            if (!value.isNullOrBlank()) sessionInvalidated.set(false)
            prefs.edit().putString(KEY_TOKEN, value).apply()
        }

    /** نام و ایمیل کاربر برای نمایش در UI (حساس نیست، ولی همان‌جا امن ذخیره می‌کنیم) */
    var userName: String?
        get() = prefs.getString(KEY_NAME, null)
        set(value) = prefs.edit().putString(KEY_NAME, value).apply()

    val isLoggedIn: Boolean get() = !token.isNullOrBlank()

    /**
     * فقط نخستین 401 هر نشست true برمی‌گرداند (compareAndSet اتمی است؛
     * بقیه درخواست‌های هم‌زمان false می‌گیرند و کاری انجام نمی‌دهند).
     * پاک‌سازی توکن روی ترد شبکه (OkHttp) انجام می‌شود، نه ترد اصلی.
     */
    fun markSessionInvalidated(): Boolean {
        if (!isLoggedIn) return false
        if (!sessionInvalidated.compareAndSet(false, true)) return false
        // پاک‌سازی مستقیم prefs؛ پرچم باید true بماند تا 401های بعدی هم رد شوند
        prefs.edit().clear().apply()
        return true
    }

    /** خروج دستی؛ پرچم را هم ریست می‌کند تا نشست بعدی از صفر شروع شود */
    fun clear() {
        sessionInvalidated.set(false)
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_TOKEN = "api_token"
        const val KEY_NAME = "user_name"
    }
}
