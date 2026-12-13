package tax.app.mehdighobadi.data

import android.content.Context

/** نتیجه جستجو در متن قوانین (شناسه فصل + عنوان نمایشی) */
data class SearchHit(val chapterId: String, val title: String)

/**
 * منبع داده‌ی قوانین.
 * فاز ۲: فقط LocalTaxDataSource (آفلاین).
 * فاز ۴: پیاده‌سازی جدید Remote (از ApiService) + کش Room؛ فقط این interface عوض/اضافه می‌شود، UI دست‌نخورده می‌ماند.
 */
interface TaxDataSource {
    val content: TaxContent
    fun search(query: String): List<SearchHit>
}

/** منبع آفلاین فعلی: همان TaxData با رفتار بدون تغییر */
object LocalTaxDataSource : TaxDataSource {
    override val content: TaxContent get() = TaxData.content
    override fun search(query: String): List<SearchHit> =
        TaxData.searchInContent(query).map { (chapterId, title) -> SearchHit(chapterId, title) }
}

/**
 * نقطه دسترسی واحد UI به داده‌ی قوانین (فاز ۲-ب-نهایی، آماده‌سازی فاز ۴).
 *
 * امروز: کاملاً آفلاین از TaxData.
 * فاز ۴: این کلاس مبدل می‌شود به:
 *   - refresh(): از ApiService.laws() می‌گیرد و در Room کش می‌کند
 *   - chapters/search: اول از Room می‌خوانند و بعد از refresh نو می‌شوند
 * کافی است source به RemoteTaxDataSource عوض شود؛ هیچ Fragment/Activity تغییر نمی‌کند.
 */
class TaxRepository private constructor(context: Context) {

    private val source: TaxDataSource = LocalTaxDataSource

    val content: TaxContent get() = source.content
    val chapters: List<Chapter> get() = source.content.chapters

    fun findChapter(chapterId: String): Chapter? = chapters.find { it.id == chapterId }

    fun search(query: String): List<SearchHit> = source.search(query)

    companion object {
        @Volatile
        private var instance: TaxRepository? = null

        fun get(context: Context): TaxRepository =
            instance ?: synchronized(this) {
                instance ?: TaxRepository(context.applicationContext).also { instance = it }
            }
    }
}
