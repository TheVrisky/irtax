package tax.app.mehdighobadi.data.remote

/**
 * مدل‌های شبکه — نام فیلدها دقیقاً مطابق خروجی V1Controller.php بک‌اند (camelCase).
 * فقط endpoint های لاگین، آزمون‌ها و مکالمه‌ها (استراتژی هیبرید فاز ۲).
 */

// ---------- احراز هویت ----------

data class LoginRequest(val email: String, val password: String)

data class LoginData(
    val token: String,       // به شکل "<id>|<secret>" — عیناً در هدر Bearer استفاده می‌شود
    val tokenType: String?,
    val user: UserInfo?
)

data class UserInfo(val id: String?, val name: String?, val email: String?)

// ---------- ساختار صفحه‌بندی مشترک ----------

data class Page<T>(
    val items: List<T>,
    val currentPage: Int,
    val lastPage: Int,
    val perPage: Int,
    val total: Int
)

// ---------- آزمون‌ها ----------

data class ExamSummary(
    val id: String,
    val title: String?,
    val description: String?,
    val questionCount: Int,
    val durationMinutes: Int?
)

data class ExamDetail(
    val id: String,
    val title: String?,
    val description: String?,
    val questionCount: Int,
    val durationMinutes: Int?,
    val questions: List<ExamQuestion>
)

data class ExamQuestion(val id: String, val text: String?, val options: List<ExamOption>)

data class ExamOption(val id: String, val text: String?)

/**
 * بدنه ثبت نتیجه آزمون: کلیدها id سؤال و مقادیر id گزینه انتخابی.
 * مثال: {"answers": {"2": "5", "7": "12"}}
 */
data class SubmitExamRequest(val answers: Map<String, String>)

data class ExamResult(
    val id: String,
    val score: Double,
    val correctCount: Int,
    val totalQuestions: Int,
    val message: String?
)

// ---------- مکالمه‌ها (پشتیبانی) ----------

data class Conversation(
    val id: String,
    val subject: String?,
    val status: String?,
    val updatedAt: String?
)

data class CreateConversationRequest(val subject: String, val message: String)

data class SendMessageRequest(val body: String)

data class ConversationMessage(
    val id: String,
    val body: String?,
    val senderType: String?,   // "user" یا "admin"
    val createdAt: String?
)

// ---------- محاسبه‌گر مالیاتی (فاز ۵ — قرارداد نهایی سرور، مرجع) ----------

/**
 * بدنه درخواست محاسبه — POST /api/v1/calculations
 * بسته به type فقط فیلدهای مربوطه مقدار می‌گیرند (بقیه null می‌مانند):
 *  salary  → monthlySalary + year
 *  vat     → amount
 *  penalty → taxAmount + daysLate
 */
data class CalculationRequest(
    val type: String,
    val monthlySalary: Long? = null,
    val year: Int? = null,
    val amount: Long? = null,
    val taxAmount: Long? = null,
    val daysLate: Int? = null
)

/**
 * پاسخ type="salary" — خروجی واقعی سرور:
 * {year, currency:"TOMAN", monthlySalary, exempt, taxable, tax, items}
 * exempt: بخش معاف | taxable: مشمول | tax: مالیات متعلق (واحد: تومان)
 */
data class SalaryCalculationResult(
    val year: Int? = null,
    val currency: String? = null,
    val monthlySalary: Long? = null,
    val exempt: Long? = null,
    val taxable: Long? = null,
    val tax: Long? = null,
    val items: List<CalculationItem>? = null
)

/** پاسخ type="vat" — خروجی واقعی سرور: {currency, amount, rate, vat, total} */
data class VatCalculationResult(
    val currency: String? = null,
    val amount: Long? = null,
    val rate: Double? = null,
    val vat: Long? = null,
    val total: Long? = null
)

/**
 * پاسخ type="penalty" — خروجی واقعی سرور:
 * {currency, taxAmount, daysLate, monthlyRate, estimatedDailyRate, penalty,
 *  total, calculationMethod, notice} — جریمه برآورد روزانه تناسبی است.
 */
data class PenaltyCalculationResult(
    val currency: String? = null,
    val taxAmount: Long? = null,
    val daysLate: Int? = null,
    val monthlyRate: Double? = null,
    val estimatedDailyRate: Double? = null,
    val penalty: Long? = null,
    val total: Long? = null,
    val calculationMethod: String? = null,
    val notice: String? = null
)

/** یک قلم از جزئیات محاسبه حقوق (مثلاً «معافیت سالانه حقوق» یا «پله اول نرخ...») */
data class CalculationItem(
    val title: String?,
    val amount: Long? = null
)
