package tax.app.mehdighobadi.data.remote

import tax.app.mehdighobadi.data.Article
import tax.app.mehdighobadi.data.Chapter
import tax.app.mehdighobadi.data.Note
import tax.app.mehdighobadi.data.Section
import tax.app.mehdighobadi.data.TaxContent

/**
 * ═══ مدل‌های شبکهٔ قوانین (فاز ۴-ب) ═══
 *
 * دقیقاً مطابق خروجی GET /api/v1/laws سرور — پاکت ApiEnvelope با
 * data.chapters[] / data.version. نام فیلدها همان camelCase خروجی
 * V1Controller.php است تا Gson بدون هیچ تنظیم اضافه بخواند.
 *
 * فیلدها nullable تا payload ناقص سرور هرگز Gson را نشکند؛ فیلدهای
 * بی‌ارزش در مپرهای پایین به‌دست رسته دور ریخته می‌شوند.
 */

data class LawsPayload(
    val chapters: List<LawChapterDto> = emptyList(),
    val version: String? = null
)

data class LawChapterDto(
    val chapterId: String? = null,
    val title: String? = null,
    val sortOrder: Int = 0,
    val articles: List<LawArticleDto> = emptyList()
)

data class LawArticleDto(
    val articleId: String? = null,
    val number: String? = null,
    val content: String? = null,
    val orderIndex: Int = 0,
    val sections: List<LawSectionDto> = emptyList(),
    val notes: List<LawNoteDto> = emptyList()
)

data class LawSectionDto(
    val title: String? = null,
    val content: String? = null
)

data class LawNoteDto(
    val label: String? = null,
    val content: String? = null
)

// ---------- مپر DTO → دامنه (UI از این لایه بی‌خبر است) ----------

/** کل payload به TaxContent؛ ترتیب فصل‌ها با sortOrder سرور برقرار می‌شود */
fun LawsPayload.toDomainContent(): TaxContent = TaxContent(
    chapters = chapters
        .sortedBy { it.sortOrder }
        .mapNotNull { it.toDomain() }
)

fun LawChapterDto.toDomain(): Chapter? {
    val id = chapterId?.takeIf { it.isNotBlank() } ?: return null
    val t = title?.takeIf { it.isNotBlank() } ?: return null
    return Chapter(
        id = id,
        title = t,
        articles = articles.mapNotNull { it.toDomain() }
    )
}

fun LawArticleDto.toDomain(): Article? {
    val n = number?.takeIf { it.isNotBlank() } ?: return null
    val c = content ?: return null
    return Article(
        number = n,
        content = c,
        sections = sections.mapNotNull { it.toDomain() },
        notes = notes.mapNotNull { it.toDomain() }
    )
}

fun LawSectionDto.toDomain(): Section? {
    val t = title?.takeIf { it.isNotBlank() } ?: return null
    return Section(title = t, content = content ?: "")
}

fun LawNoteDto.toDomain(): Note? {
    val l = label?.takeIf { it.isNotBlank() } ?: return null
    return Note(label = l, content = content ?: "")
}
