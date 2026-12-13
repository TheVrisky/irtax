package tax.app.mehdighobadi.data.local

import tax.app.mehdighobadi.data.Article
import tax.app.mehdighobadi.data.Chapter
import tax.app.mehdighobadi.data.TaxContent

/**
 * ═══ مپرهای کش ↔ دامنه (فاز ۴) ═══
 *
 * هدف: وقتی RemoteTaxDataSource (از ApiService.laws) آماده شد، فقط این
 * توابع بین مدل‌های شبکه/کش و مدل‌های دامنه (Chapter/Article) پل می‌زنند و
 * هیچ Fragment/Activity تغییر نمی‌کند — همان قرارداد TaxDataSource فاز ۲.
 */

private val converters = LawTypeConverters()

// ---------- کش → دامنه (خواندن UI از Room) ----------

/**
 * بازسازی TaxContent کامل از کش؛ اگر کش خالی باشد null برمی‌گرداند
 * (یعنی TaxRepository باید به LocalTaxDataSource برگردد).
 */
suspend fun TaxLawDatabase.loadContent(): TaxContent? {
    val chapterDao = lawChapterDao()
    val articleDao = lawArticleDao()
    if (chapterDao.count() == 0) return null
    val chapters = chapterDao.getAll().map { ch ->
        val articles = articleDao.getForChapter(ch.chapterId).map { it.toDomain() }
        Chapter(id = ch.chapterId, title = ch.title, articles = articles)
    }
    return TaxContent(chapters = chapters)
}

fun LawArticleEntity.toDomain(): Article = Article(
    number = number,
    content = content,
    sections = converters.jsonToSections(sectionsJson),
    notes = converters.jsonToNotes(notesJson)
)

// ---------- دامنه → کش (نوشتن بعد از دریافت از سرور) ----------

fun Chapter.toEntity(sortOrder: Int): LawChapterEntity = LawChapterEntity(
    chapterId = id,
    title = title,
    sortOrder = sortOrder
)

fun Article.toEntity(chapterId: String, orderIndex: Int): LawArticleEntity = LawArticleEntity(
    chapterId = chapterId,
    orderIndex = orderIndex,
    number = number,
    content = content,
    sectionsJson = converters.sectionsToJson(sections),
    notesJson = converters.notesToJson(notes)
)

fun TaxContent.toEntities(): Pair<List<LawChapterEntity>, List<LawArticleEntity>> {
    val chapters = mutableListOf<LawChapterEntity>()
    val articles = mutableListOf<LawArticleEntity>()
    this.chapters.forEachIndexed { ci, ch ->
        chapters += ch.toEntity(ci)
        ch.articles.forEachIndexed { ai, art ->
            articles += art.toEntity(ch.id, ai)
        }
    }
    return chapters to articles
}
