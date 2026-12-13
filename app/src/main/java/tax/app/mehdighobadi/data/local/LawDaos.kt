package tax.app.mehdighobadi.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.withTransaction

/**
 * ═══ DAO های کش قوانین (فاز ۴) ═══
 *
 * قرارداد مصرف:
 *  - خواندن UI: همیشه از TaxRepository (که این DAO ها را از داخل TaxLawDatabase
 *    صدا می‌زند) — Fragment/Activity مستقیماً DAO را مصرف نمی‌کند.
 *  - نوشتن: فقط از طریق LawLocalCache.replaceAll() که در یک تراکنش، کل کش را
 *    با محتوای تازه سرور جایگزین می‌کند.
 */

@Dao
interface LawChapterDao {

    @Query("SELECT * FROM law_chapters ORDER BY sortOrder ASC")
    suspend fun getAll(): List<LawChapterEntity>

    @Query("SELECT * FROM law_chapters WHERE chapterId = :chapterId LIMIT 1")
    suspend fun findById(chapterId: String): LawChapterEntity?

    @Query("SELECT COUNT(*) FROM law_chapters")
    suspend fun count(): Int

    @Upsert
    suspend fun upsertAll(chapters: List<LawChapterEntity>)

    @Query("DELETE FROM law_chapters")
    suspend fun deleteAll()

    @Query("DELETE FROM law_chapters WHERE chapterId NOT IN (:keptChapterIds)")
    suspend fun deleteStale(keptChapterIds: List<String>)
}

@Dao
interface LawArticleDao {

    /** مواد یک فصل، به ترتیب اصلی — برای ساخت Chapter.articles دامنه */
    @Query("SELECT * FROM law_articles WHERE chapterId = :chapterId ORDER BY orderIndex ASC")
    suspend fun getForChapter(chapterId: String): List<LawArticleEntity>

    /** همهٔ مواد مرتب‌شده — برای بازسازی یکجا TaxContent در حافظه */
    @Query("SELECT * FROM law_articles ORDER BY chapterId ASC, orderIndex ASC")
    suspend fun getAll(): List<LawArticleEntity>

    /** متن مواد برای جستجوی کامل‌متنِ ساده (شامل متن و JSON بخش‌ها/تبصره‌ها) */
    @Query(
        "SELECT number, content, sectionsJson, notesJson FROM law_articles " +
            "WHERE content LIKE '%' || :query || '%' " +
            "OR sectionsJson LIKE '%' || :query || '%' " +
            "OR notesJson LIKE '%' || :query || '%'"
    )
    suspend fun searchRaw(query: String): List<LawArticleSearchRow>

    @Query("SELECT COUNT(*) FROM law_articles WHERE chapterId = :chapterId")
    suspend fun countForChapter(chapterId: String): Int

    @Query("SELECT COUNT(*) FROM law_articles")
    suspend fun countAll(): Int

    @Upsert
    suspend fun upsertAll(articles: List<LawArticleEntity>)

    @Query("DELETE FROM law_articles WHERE chapterId = :chapterId")
    suspend fun deleteForChapter(chapterId: String)

    @Query("DELETE FROM law_articles")
    suspend fun deleteAll()
}

/** ردیف سبک برای جستجو — فقط فیلدهای متنی، بدون chapterId (کلید ترکیبی) */
data class LawArticleSearchRow(
    val number: String,
    val content: String,
    val sectionsJson: String,
    val notesJson: String
)

@Dao
interface LawSyncMetaDao {

    @Query("SELECT * FROM law_sync_meta WHERE id = 1 LIMIT 1")
    suspend fun get(): LawSyncMetaEntity?

    @Upsert
    suspend fun upsert(meta: LawSyncMetaEntity)
}

/**
 * نما از داخل دیتابیس: جایگزینی کل محتوا در یک تراکنش.
 * هر تغییری که وسط کار نیمه‌کاره بماند، کل تراکنش رول‌بک می‌شود؛
 * پس UI هرگز نیمی از قوانین جدید و نیمی از قدیم را نمی‌بیند.
 * (withTransaction از room-ktx استفاده می‌کند؛ DAO ها مستقیماً از TaxLawDatabase گرفته می‌شوند)
 */
class LawLocalCache(private val db: TaxLawDatabase) {

    private val chapterDao get() = db.lawChapterDao()
    private val articleDao get() = db.lawArticleDao()
    private val metaDao get() = db.lawSyncMetaDao()

    /** جایگزینی کامل محتوا + ثبت متادیتا — فقط همین متد باید بنویسد */
    suspend fun replaceAll(
        chapters: List<LawChapterEntity>,
        articles: List<LawArticleEntity>,
        meta: LawSyncMetaEntity
    ) {
        db.withTransaction {
            // ترتیب مهم است: اول قدیمی‌ها پاک، بعد فصل‌ها، بعد مواد (FK به فصل)، آخر متادیتا
            articleDao.deleteAll()
            chapterDao.deleteAll()
            chapterDao.upsertAll(chapters)
            articleDao.upsertAll(articles)
            metaDao.upsert(meta)
        }
    }

    suspend fun chapterCount(): Int = chapterDao.count()
    suspend fun articleCount(): Int = articleDao.countAll()
}
