package tax.app.mehdighobadi.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import tax.app.mehdighobadi.data.Note
import tax.app.mehdighobadi.data.Section

/**
 * تبدیل‌کننده‌های JSON — بخش‌ها و تبصره‌ها همان شکل payload سرور ذخیره می‌شوند.
 * Gson از طریق وابستگی موجود converter-gson در دسترس است؛ وابستگی جدیدی اضافه نمی‌شود.
 */
class LawTypeConverters {

    private val gson = Gson()

    private val sectionType = object : TypeToken<List<Section>>() {}.type
    private val noteType = object : TypeToken<List<Note>>() {}.type

    @TypeConverter
    fun sectionsToJson(sections: List<Section>?): String =
        gson.toJson(sections, sectionType)

    @TypeConverter
    fun jsonToSections(json: String?): List<Section> =
        if (json.isNullOrBlank()) emptyList()
        else runCatching { gson.fromJson<List<Section>>(json, sectionType) }.getOrNull() ?: emptyList()

    @TypeConverter
    fun notesToJson(notes: List<Note>?): String =
        gson.toJson(notes, noteType)

    @TypeConverter
    fun jsonToNotes(json: String?): List<Note> =
        if (json.isNullOrBlank()) emptyList()
        else runCatching { gson.fromJson<List<Note>>(json, noteType) }.getOrNull() ?: emptyList()
}

/**
 * دیتابیس کش قوانین — نسخه ۱.
 *
 * - fallbackToDestructiveMigration: کش فقط کپی سرور است؛ تغییر اسکیما =
 *   بازسازی کامل کش در sync بعدی، بدون مهاجرت دستی.
 * - exportSchema = false: اسکیما از کد Entiti ها قابل استخراج است؛
 *   برای پروژهٔ فعلی فایل‌های JSON اسکیما لازم نیست.
 */
@Database(
    entities = [
        LawChapterEntity::class,
        LawArticleEntity::class,
        LawSyncMetaEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(LawTypeConverters::class)
abstract class TaxLawDatabase : RoomDatabase() {

    abstract fun lawChapterDao(): LawChapterDao
    abstract fun lawArticleDao(): LawArticleDao
    abstract fun lawSyncMetaDao(): LawSyncMetaDao

    /** نمای تراکنشی جایگزینی کل کش — تنها مسیر نوشتن مجاز */
    fun cache(): LawLocalCache = LawLocalCache(this)

    companion object {
        @Volatile
        private var instance: TaxLawDatabase? = null

        fun get(context: Context): TaxLawDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TaxLawDatabase::class.java,
                    "tax_laws.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
