package tax.app.mehdighobadi.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * ═══ فاز ۴ — اسکیمای کش محلی قوانین (Room) ═══
 *
 * استراتژی: قوانین به‌صورت «هم‌نوشتن کل» (wholesale replace) از GET /laws
 * دریافت و اینجا کش می‌شوند؛ تا پاسخ سرور نیامده باشد، UI از LocalTaxDataSource
 * می‌خواند. پس این کش فقط یک کپی به‌روز از سرور است — نه منبع حقیقت —
 * بنابراین مهاجرت‌های سنگین لازم نیست (fallbackToDestructiveMigration).
 *
 * ساختار درختی مدل دامنه (Chapter → Article → Section/Note) به سه جدول تخت
 * تبدیل شده؛ برای جلوگیری از پیچیدگی JOIN های سه‌سطحی، بخش‌ها و تبصره‌های هر ماده
 * به‌صورت JSON (همان شکل payload سرور) در ستون‌های sectionsJson/notesJson ذخیره
 * می‌شوند و TypeConverter با Gson آنها را تبدیل می‌کند (LawTypeConverters).
 */

/** فصل قانون — متناظر با Chapter دامنه */
@Entity(tableName = "law_chapters")
data class LawChapterEntity(
    /** شناسه پایدار فصل مثل "fasl1" — کلید اصلی و کلید ارجاع مواد */
    @PrimaryKey
    val chapterId: String,
    /** عنوان نمایشی فصل */
    val title: String,
    /** ترتیب نمایش فصل (۰-محور) — با همین ستون مرتب می‌شود */
    val sortOrder: Int
)

/** مادهٔ قانون — متناظر با Article دامنه؛ متعلق به یک فصل */
@Entity(
    tableName = "law_articles",
    primaryKeys = ["chapterId", "orderIndex"],
    foreignKeys = [
        androidx.room.ForeignKey(
            entity = LawChapterEntity::class,
            parentColumns = ["chapterId"],
            childColumns = ["chapterId"],
            onDelete = androidx.room.ForeignKey.CASCADE
        )
    ],
    indices = [Index("chapterId")]
)
data class LawArticleEntity(
    /** شناسه فصل والد (بخشی از کلید ترکیبی + FK) */
    val chapterId: String,
    /** جایگاه ماده در فصل (۰-محور) — همان index دامنه، بخشی از کلید ترکیبی */
    val orderIndex: Int,
    /** شماره ماده مثل "ماده ۱" */
    val number: String,
    /** متن اصلی ماده */
    val content: String,
    /** بخش‌های الف/ب/... به‌صورت JSON (List<Section> دامنه) */
    val sectionsJson: String = "[]",
    /** تبصره‌ها به‌صورت JSON (List<Note> دامنه) */
    val notesJson: String = "[]"
)

/**
 * ردیف متادیتای همگام‌سازی — همیشه فقط یک ردیف با id=1.
 * بعد از هر sync موفق به‌روزرسانی می‌شود تا UI وضعیت کش را نشان دهد
 * و sync بعدی بتواند از updated_since استفاده کند.
 */
@Entity(tableName = "law_sync_meta")
data class LawSyncMetaEntity(
    /** همیشه ۱ — ردیف تک‌تایی */
    @PrimaryKey
    val id: Int = 1,
    /** آخرین همگام‌سازی موفق (epoch millis) — ۰ یعنی هنوز sync نشده */
    val lastSyncAtMillis: Long = 0L,
    /** تعداد فصل‌های ذخیره‌شده */
    val totalChapters: Int = 0,
    /** تعداد مواد ذخیره‌شده */
    val totalArticles: Int = 0,
    /** نسخهٔ اسکیمای داده سرور؛ اگر سرور تغییر ناسازگار بدهد این عدد عوض می‌شود */
    val apiSchemaVersion: Int = 1
)
