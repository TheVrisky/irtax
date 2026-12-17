package tax.app.mehdighobadi.ui.calculator

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.data.remote.ApiEnvelope
import tax.app.mehdighobadi.data.remote.ApiResult
import tax.app.mehdighobadi.data.remote.CalculationRequest
import tax.app.mehdighobadi.data.remote.PenaltyCalculationResult
import tax.app.mehdighobadi.data.remote.SalaryCalculationResult
import tax.app.mehdighobadi.data.remote.VatCalculationResult
import tax.app.mehdighobadi.databinding.ActivityCalculatorBinding
import tax.app.mehdighobadi.theme.ThemeManager
import tax.app.mehdighobadi.ui.auth.LoginActivity
import tax.app.mehdighobadi.ui.common.toFaDigits
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * محاسبه‌گر مالیاتی (فاز ۵) — قرارداد نهایی سرور (مرجع):
 * سه نوع محاسبه روی POST /api/v1/calculations:
 *  salary  → monthlySalary + year   → پاسخ: معاف / مشمول / مالیات + اقلام
 *  vat     → amount                 → پاسخ: مبلغ / ارزش افزوده / جمع کل
 *  penalty → taxAmount + daysLate   → پاسخ: مبلغ مالیات / جریمه / جمع کل
 * واحد نمایش مبالغ تومان است (currency پاسخ سرور: TOMAN).
 */
class CalculatorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCalculatorBinding
    private val client by lazy { ApiClient.get(this) }
    private var selectedYear: Int = DEFAULT_YEAR

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager(this).applyNightMode()
        ThemeManager(this).applyAccent(this)
        super.onCreate(savedInstanceState)
        binding = ActivityCalculatorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        // انتخاب سال مالی (پیش‌فرض: سال جاری) — فقط برای نوع «حقوق»
        val yearAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            YEARS.map { it.toString().toFaDigits() }
        )
        binding.actYear.setAdapter(yearAdapter)
        binding.actYear.setText(DEFAULT_YEAR.toString().toFaDigits(), false)
        binding.actYear.setOnItemClickListener { _, _, pos, _ ->
            selectedYear = YEARS[pos]
        }

        // فیلدهای فرم بر اساس نوع محاسبه تغییر می‌کنند
        binding.tgType.addOnButtonCheckedListener { _, _, _ -> applyTypeUi() }
        applyTypeUi()

        binding.btnCalculate.setOnClickListener { submit() }
        binding.btnLoginNow.setOnClickListener { startActivity(LoginActivity.intent(this)) }
    }

    /** نوع محاسبه انتخاب‌شده در ToggleGroup */
    private fun selectedType(): String = when (binding.tgType.checkedButtonId) {
        R.id.btn_type_vat -> TYPE_VAT
        R.id.btn_type_penalty -> TYPE_PENALTY
        else -> TYPE_SALARY
    }

    /** نمایش/پنهان‌سازی فیلدها و برچسب مبلغ بر اساس نوع انتخاب‌شده */
    private fun applyTypeUi() {
        when (selectedType()) {
            TYPE_SALARY -> {
                binding.tilAmount.hint = getString(R.string.calc_salary_amount_label)
                binding.tilYear.isVisible = true
                binding.tilDays.isVisible = false
            }
            TYPE_VAT -> {
                binding.tilAmount.hint = getString(R.string.calc_amount_label)
                binding.tilYear.isVisible = false
                binding.tilDays.isVisible = false
            }
            TYPE_PENALTY -> {
                binding.tilAmount.hint = getString(R.string.calc_penalty_tax_label)
                binding.tilYear.isVisible = false
                binding.tilDays.isVisible = true
            }
        }
        binding.resultSection.isVisible = false
    }

    private fun submit() {
        val amount = parseAmount(binding.etAmount.text?.toString().orEmpty())
        val days = parseAmount(binding.etDays.text?.toString().orEmpty())
        val type = selectedType()

        // اعتبارسنجی: مبلغ برای همه انواع، روز تأخیر فقط برای penalty
        val daysInvalid = type == TYPE_PENALTY && (days == null || days <= 0L)
        if (amount == null || amount <= 0L || daysInvalid) {
            binding.resultSection.isVisible = false
            binding.tvState.text = getString(
                if (daysInvalid) R.string.calc_days_error else R.string.calc_field_error
            )
            binding.tvState.isVisible = true
            return
        }

        val request = when (type) {
            TYPE_SALARY -> CalculationRequest(type = type, monthlySalary = amount, year = selectedYear)
            TYPE_VAT -> CalculationRequest(type = type, amount = amount)
            else -> CalculationRequest(type = type, taxAmount = amount, daysLate = days!!.toInt())
        }

        binding.tvState.isVisible = false
        binding.btnLoginNow.isVisible = false
        binding.progress.isVisible = true
        binding.btnCalculate.isEnabled = false
        binding.btnCalculate.text = getString(R.string.calc_calculating)

        lifecycleScope.launch {
            when (type) {
                TYPE_SALARY -> runCalc({ client.api.calculateSalary(request) }) { showSalaryResult(it) }
                TYPE_VAT -> runCalc({ client.api.calculateVat(request) }) { showVatResult(it) }
                else -> runCalc({ client.api.calculatePenalty(request) }) { showPenaltyResult(it) }
            }
            binding.progress.isVisible = false
            binding.btnCalculate.isEnabled = true
            binding.btnCalculate.text = getString(R.string.calc_submit)
        }
    }

    /**
     * اجرای امن فراخوانی محاسبه: پاکت سرور را باز می‌کند و خطاها (از جمله 401
     * با دکمه ورود مستقیم) را یکدست مدیریت می‌کند؛ پاسخ موفق به render داده می‌شود.
     */
    private suspend fun <T> runCalc(
        call: suspend () -> ApiEnvelope<T>,
        render: (T) -> Unit
    ) {
        when (val r = client.call(call)) {
            is ApiResult.Success -> {
                val res = r.data
                if (res == null) {
                    showState(r.message ?: getString(R.string.calc_error))
                } else {
                    render(res)
                }
            }
            is ApiResult.Failure -> {
                if (r.kind == ApiResult.Kind.UNAUTHORIZED) {
                    showState(getString(R.string.login_required_body))
                    binding.btnLoginNow.isVisible = true
                } else {
                    showState(r.message)
                }
            }
        }
    }

    private fun showState(message: String) {
        binding.resultSection.isVisible = false
        binding.tvState.text = message
        binding.tvState.isVisible = true
    }

    /** پاسخ type="salary": معاف / مشمول / مالیات + اقلام ریز محاسبه */
    private fun showSalaryResult(res: SalaryCalculationResult) {
        binding.lblRow1.text = getString(R.string.calc_result_exempt)
        binding.lblRow2.text = getString(R.string.calc_result_taxable)
        binding.lblRow3.text = getString(R.string.calc_result_tax)
        binding.tvExemptVal.text = money(res.exempt ?: 0L)
        binding.tvTaxableVal.text = money(res.taxable ?: 0L)
        binding.tvTaxVal.text = money(res.tax ?: 0L)
        binding.tvNote.text = getString(R.string.calc_note)
        showItems(res.items)
        binding.resultSection.isVisible = true
    }

    /** پاسخ type="vat": مبلغ / ارزش افزوده / جمع کل */
    private fun showVatResult(res: VatCalculationResult) {
        binding.lblRow1.text = getString(R.string.calc_result_amount)
        binding.lblRow2.text = getString(R.string.calc_result_vat)
        binding.lblRow3.text = getString(R.string.calc_result_total)
        binding.tvExemptVal.text = money(res.amount ?: 0L)
        binding.tvTaxableVal.text = money(res.vat ?: 0L)
        binding.tvTaxVal.text = money(res.total ?: 0L)
        binding.tvNote.text = getString(R.string.calc_note)
        showItems(null)
        binding.resultSection.isVisible = true
    }

    /** پاسخ type="penalty": مبلغ مالیات / جریمه / جمع کل (+ توضیح سرور در صورت وجود) */
    private fun showPenaltyResult(res: PenaltyCalculationResult) {
        binding.lblRow1.text = getString(R.string.calc_result_tax_amount)
        binding.lblRow2.text = getString(R.string.calc_result_penalty)
        binding.lblRow3.text = getString(R.string.calc_result_total)
        binding.tvExemptVal.text = money(res.taxAmount ?: 0L)
        binding.tvTaxableVal.text = money(res.penalty ?: 0L)
        binding.tvTaxVal.text = money(res.total ?: 0L)
        binding.tvNote.text = res.notice ?: getString(R.string.calc_note)
        showItems(null)
        binding.resultSection.isVisible = true
    }

    /** اقلام ریز محاسبه (فقط نوع حقوق) — در صورت وجود */
    private fun showItems(items: List<tax.app.mehdighobadi.data.remote.CalculationItem>?) {
        binding.llItems.removeAllViews()
        val list = items.orEmpty()
        binding.tvItemsTitle.isVisible = list.isNotEmpty()
        list.forEach { item ->
            binding.llItems.addView(itemRow(item.title.orEmpty(), item.amount))
        }
    }

    /** یک ردیف «عنوان: مبلغ» برای اقلام محاسبه (ساخته‌شده به‌صورت برنامه‌ای) */
    private fun itemRow(title: String, amount: Long?): TextView {
        return TextView(this).apply {
            text = buildString {
                append("• ").append(title)
                if (amount != null) append(": ").append(money(amount))
            }
            textSize = 13f
            setTextColor(getColor(R.color.text_secondary))
            typeface = ResourcesCompat.getFont(context, R.font.vazirmatn)
        }
    }

    /** پارس عدد ورودی: ارقام فارسی به لاتین + حذف جداکننده‌های هزارگان */
    private fun parseAmount(raw: String): Long? {
        val normalized = raw.trim()
            .map { if (it in '۰'..'۹') ('0' + (it - '۰')) else it }
            .joinToString("")
            .replace(",", "")
            .replace("٬", "")
            .replace("،", "")
        return normalized.toLongOrNull()
    }

    /** قالب‌بندی مبلغ با جداکننده هزارگان و ارقام فارسی + واحد تومان */
    private fun money(v: Long): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val fmt = DecimalFormat("#,###", symbols)
        return fmt.format(v).toFaDigits() + " " + getString(R.string.calc_unit_toman)
    }

    companion object {
        // مقادیر type — قرارداد نهایی سرور (POST /api/v1/calculations)
        private const val TYPE_SALARY = "salary"
        private const val TYPE_VAT = "vat"
        private const val TYPE_PENALTY = "penalty"

        private val YEARS = listOf(1402, 1403, 1404, 1405)
        private const val DEFAULT_YEAR = 1405

        fun intent(context: Context): Intent = Intent(context, CalculatorActivity::class.java)
    }
}
