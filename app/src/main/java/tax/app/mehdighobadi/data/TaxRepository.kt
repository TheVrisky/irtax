package tax.app.mehdighobadi.data

import android.content.Context
import tax.app.mehdighobadi.data.local.TaxLawDatabase
import tax.app.mehdighobadi.data.local.loadContent
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.data.remote.LawSyncOutcome
import tax.app.mehdighobadi.data.remote.RemoteTaxDataSource

/** نتیجه جستجو در متن قوانین (شناسه فصل + عنوان نمایشی) */
data class SearchHit(val chapterId: String, val title: String)

/**
 * منبع داده‌ی قوانین.
 * فاز ۲: فقط LocalTaxDataSource (آفلاین).
 * فاز ۴-ب: TaxRepository خودش این interface را پیاده می‌کند (منبع فعال =
 * کش Room یا آفلاین) و RemoteTaxDataSource شبکه را می‌گیرد و در Room می‌نویسد.
 */
interface TaxDataSource {
    val content: TaxContent
    fun search(query: String): List<SearchHit>
}

/** منبع آفلاین همیشگی: همان TaxData — وقتی کش سرور خالی/ناموفق بود */
object LocalTaxDataSource : TaxDataSource {
    override val content: TaxContent get() = TaxData.content
    override fun search(query: String): List<SearchHit> =
        TaxData.searchInContent(query).map { (chapterId, title) -> SearchHit(chapterId, title) }
}

/**
 * ═══ نقطه دسترسی واحد UI به داده‌ی قوانین — فاز ۴-ب ═══
 *
 * اولویت‌بندی خواندن:
 *   ۱) کش Room (که پس از startup/هر sync در حافظه ساکن است)
 *   ۲) شبکه (GET /laws) — کش خالی یا کهنه: نتیجه با replaceAll اتمیک در Room
 *      ذخیره و بلافاصله در حافظه نو می‌شود
 *   ۳) داده‌ی آفلاین TaxData — وقتی کش خالی است و شبکه هم در دسترس نیست
 *
 * خواندن‌های UI همچنان همگام‌اند (content/chapters/search بدون تغییر) و
 * هیچ Fragment/Activity لازم نیست suspend شود؛ فقط MainActivity در onCreate
 * کش را در حافظه می‌آورد و sync خودکار را بی‌صدا می‌کوباند.
 */
class TaxRepository private constructor(context: Context) : TaxDataSource {

    private val appContext = context.applicationContext
    private val db = TaxLawDatabase.get(appContext)
    private val client = ApiClient.get(appContext)

    /** اسنپ‌شات حافظه — null یعنی هنوز کش خوانده نشده و باید آفلاین رفت */
    @Volatile
    private var snapshot: TaxContent? = null

    override val content: TaxContent get() = snapshot ?: LocalTaxDataSource.content
    val chapters: List<Chapter> get() = content.chapters

    fun findChapter(chapterId: String): Chapter? = chapters.find { it.id == chapterId }

    override fun search(query: String): List<SearchHit> =
        searchInContent(content, query).map { (chapterId, title) -> SearchHit(chapterId, title) }

    /**
     * خواندن کش Room در حافظه — بدون شبکه، سریع و بی‌صدا.
     * اگر کش خالی باشد حافظه دست‌نخورده می‌ماند (getter خودش آفلاین برمی‌گرداند).
     */
    suspend fun loadFromCache() {
        runCatching { db.loadContent() }.getOrNull()?.let { snapshot = it }
    }

    /**
     * فاز ۴-ب — sync خودکار در باز شدن اپ:
     *  ۱) اول کش Room در حافظه می‌آید (UI بلافاصله چیزی برای نمایش دارد)
     *  ۲) اگر اینترنت بود، نسخهٔ تازه از سرور گرفته و در Room ذخیره می‌شود
     *  ۳) اگر شبکه قطع بود، همین‌جا تمام می‌شود — بدون هیچ پیام خطایی؛
     *     getter ها خودشان کش Room موجود یا دادهٔ آفلاین را برمی‌گردانند
     *
     * payload قوانین کوچک است (چند KB)؛ پس در هر باز شدن اپ تلاش می‌کنیم
     * تا آخرین تغییرات پنل ادمین همیشه در اپ دیده شود.
     */
    suspend fun syncOnOpen() {
        loadFromCache()
        val outcome = RemoteTaxDataSource.syncInto(db, client)
        if (outcome is LawSyncOutcome.Updated) loadFromCache()
    }

    /**
     * sync با منطق کهنگی: اگر کش تازه باشد (کمتر از STALE_MS از آخرین sync
     * گذشته و خالی هم نیست) شبکه صدا زده نمی‌شود — مناسب pull-to-refresh
     * یا sync های دوره‌ای آینده. با force=true کش همیشه از سرور نو می‌شود.
     */
    suspend fun syncNow(force: Boolean = false): LawSyncOutcome {
        loadFromCache()
        if (!force) {
            val meta = runCatching { db.lawSyncMetaDao().get() }.getOrNull()
            val fresh = meta != null &&
                meta.totalChapters > 0 &&
                System.currentTimeMillis() - meta.lastSyncAtMillis < STALE_MS
            if (fresh) return LawSyncOutcome.Skipped("کش تازه است")
        }
        val outcome = RemoteTaxDataSource.syncInto(db, client)
        if (outcome is LawSyncOutcome.Updated) loadFromCache()
        return outcome
    }

    companion object {
        /** کش قدیمی‌تر از این محسوس کهنه است و syncNow(false) شبکه را صدا می‌زند */
        const val STALE_MS = 15 * 60 * 1000L

        @Volatile
        private var instance: TaxRepository? = null

        fun get(context: Context): TaxRepository =
            instance ?: synchronized(this) {
                instance ?: TaxRepository(context.applicationContext).also { instance = it }
            }

        /**
         * محتوای فعال برای کلاس‌های data-level بدون context (مثل AppRepository.ArticleRef):
         * همان اسنپ‌شات کش Room، و اگر هنوز خوانده نشده، آفلاین.
         */
        val activeContent: TaxContent
            get() = instance?.content ?: LocalTaxDataSource.content
    }
}

/**
 * جستجوی عمومی روی هر TaxContent — همان معناشناسی TaxData.searchInContent
 * اما مستقل از منبع داده (کش سرور یا آفلاین): نرمال‌سازی ی/ک عربی→فارسی،
 * حذف اعراب و فاصله‌ها.
 */
internal fun searchInContent(content: TaxContent, rawQuery: String): List<Pair<String, String>> {
    val normalizedQuery = normalize(rawQuery)
    if (normalizedQuery.length < 2) return emptyList()
    val results = linkedSetOf<Pair<String, String>>()
    content.chapters.forEach { chapter ->
        if (normalize(chapter.title).contains(normalizedQuery)) {
            results.add(chapter.id to chapter.title)
        }
        chapter.articles.forEach { article ->
            val searchableText = buildString {
                append(article.number).append(' ').append(article.content).append(' ')
                article.sections.forEach { append(it.title).append(' ').append(it.content).append(' ') }
                article.notes.forEach { append(it.label).append(' ').append(it.content).append(' ') }
            }
            if (normalize(searchableText).contains(normalizedQuery)) {
                results.add(chapter.id to "${article.number} - ${chapter.title}")
            }
        }
    }
    return results.take(30)
}

private fun normalize(value: String): String = value
    .replace('ي', 'ی')
    .replace('ك', 'ک')
    .replace('ة', 'ه')
    .replace('ۀ', 'ه')
    .replace(Regex("[\u064B-\u065F\u0670]"), "")
    .replace(Regex("\\s+"), " ")
    .trim()
