package tax.app.mehdighobadi.data.remote

/**
 * پاکت استاندارد پاسخ سرور IRTax.
 * همه endpoint ها همیشه این ساختار را برمی‌گردانند:
 * { "data": ..., "message": "...", "errors": {...} }
 *
 * تشخیص موفقیت: errors تهی یا خالی باشد (سرور در ok() همیشه errors=null می‌گذارد).
 */
data class ApiEnvelope<T>(
    val data: T?,
    val message: String? = null,
    val errors: Map<String, List<String>>? = null
)

/**
 * نتیجه نهایی هر فراخوانی شبکه برای لایه UI.
 * داده‌ها قابل تهی هستند (مثلاً خروجی logout یا «سند فعالی منتشر نشده»).
 */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T?, val message: String?) : ApiResult<T>
    data class Failure(
        val message: String,
        val errors: Map<String, List<String>>? = null,
        val kind: Kind = Kind.SERVER
    ) : ApiResult<Nothing>

    enum class Kind { SERVER, VALIDATION, NETWORK, UNAUTHORIZED }
}
