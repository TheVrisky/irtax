package tax.app.mehdighobadi.data.remote

import tax.app.mehdighobadi.data.TaxContent
import tax.app.mehdighobadi.data.local.LawSyncMetaEntity
import tax.app.mehdighobadi.data.local.TaxLawDatabase
import tax.app.mehdighobadi.data.local.toEntities

/**
 * ═══ منبع راه‌دور قوانین (فاز ۴-ب) ═══
 *
 * GET /laws را صدا می‌زند، payload را به مدل‌های دامنه مپ می‌کند و با
 * LawLocalCache.replaceAll در «یک تراکنش اتمیک» در Room ذخیره می‌کند.
 *
 * این object فقط می‌نویسد؛ خواندن همیشه از TaxRepository انجام می‌شود
 * (اول کش Room، بعد آفلاین) تا هیچ Fragment/Activity تغییر نکند.
 */

/** نتیجهٔ همگام‌سازی قوانین */
sealed interface LawSyncOutcome {
    /** کش Room با دادهٔ تازهٔ سرور به‌روز شد */
    data class Updated(val chapters: Int, val articles: Int) : LawSyncOutcome

    /** sync لازم نبود — کش موجود تازه است */
    data class Skipped(val reason: String) : LawSyncOutcome

    /** شبکه در دسترس نبود؛ از کش/دادهٔ آفلاین استفاده می‌شود */
    data class Offline(val message: String) : LawSyncOutcome

    /** پاسخ نامعتبر از سرور */
    data class Invalid(val message: String) : LawSyncOutcome
}

object RemoteTaxDataSource {

    /**
     * دریافت و ذخیرهٔ کامل قوانین. هرگز استثنا پرتاب نمی‌کند —
     * هر خطا به LawSyncOutcome تبدیل می‌شود تا caller فقط با when تصمیم بگیرد.
     */
    suspend fun syncInto(db: TaxLawDatabase, client: ApiClient): LawSyncOutcome = try {
        val result = client.call { client.api.laws() }
        when (result) {
            is ApiResult.Failure ->
                if (result.kind == ApiResult.Kind.NETWORK)
                    LawSyncOutcome.Offline(result.message)
                else
                    LawSyncOutcome.Invalid(result.message)

            is ApiResult.Success -> {
                val payload = result.data
                when {
                    payload == null -> LawSyncOutcome.Invalid("پاسخ سرور خالی بود")

                    // فهرست خالی یعنی «هیچی منتشر نشده»؛ کش موجود را عمداً پاک نمی‌کنیم
                    // تا یک اشتباه پنل ادمین، کل محتوای آفلاین کاربر را نابود نکند
                    payload.chapters.isEmpty() ->
                        LawSyncOutcome.Invalid("سرور فهرست خالی برگرداند؛ کش حفظ شد")

                    else -> {
                        val content: TaxContent = payload.toDomainContent()
                        val (chapterEntities, articleEntities) = content.toEntities()
                        val meta = LawSyncMetaEntity(
                            lastSyncAtMillis = System.currentTimeMillis(),
                            totalChapters = chapterEntities.size,
                            totalArticles = articleEntities.size,
                            apiSchemaVersion = payload.version?.toIntOrNull() ?: 1
                        )
                        db.cache().replaceAll(chapterEntities, articleEntities, meta)
                        LawSyncOutcome.Updated(chapterEntities.size, articleEntities.size)
                    }
                }
            }
        }
    } catch (e: Exception) {
        // هر خطای پیش‌بینی‌نشده (مثلاً JSON خراب) هم خاموش و امن مدیریت می‌شود
        LawSyncOutcome.Invalid("خطای همگام‌سازی: ${e.message ?: e.javaClass.simpleName}")
    }
}
