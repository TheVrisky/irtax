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
import tax.app.mehdighobadi.data.remote.ApiResult
import tax.app.mehdighobadi.data.remote.CalculationRequest
import tax.app.mehdighobadi.data.remote.CalculationResult
import tax.app.mehdighobadi.databinding.ActivityCalculatorBinding
import tax.app.mehdighobadi.theme.ThemeManager
import tax.app.mehdighobadi.ui.auth.LoginActivity
import tax.app.mehdighobadi.ui.common.toFaDigits
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * محاسبه‌گر مالیاتی (فاز ۵):
 * فرم ورودی (نوع محاسبه: حقوق / درآمد کسب‌وکار، مبلغ به ریال، سال مالی)
 * + نمایش نتیجه (معاف، مشمول، مالیات، اقلام) از POST /api/v1/calculations.
 * endpoint سمت سرور در حال ساخت است؛ تا آماده شدن، خطا با پیام فارسی نمایش داده می‌شود.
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

        // انتخاب سال مالی (پیش‌فرض: سال جاری)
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

        binding.btnCalculate.setOnClickListener { submit() }
        binding.btnLoginNow.setOnClickListener { startActivity(LoginActivity.intent(this)) }
    }

    private fun submit() {
        val amount = parseAmount(binding.etAmount.text?.toString().orEmpty())
        if (amount == null || amount <= 0L) {
            binding.resultSection.isVisible = false
            binding.tvState.text = getString(R.string.calc_field_error)
            binding.tvState.isVisible = true
            return
        }
        val type = if (binding.tgType.checkedButtonId == R.id.btn_type_business) TYPE_BUSINESS else TYPE_SALARY

        binding.tvState.isVisible = false
        binding.btnLoginNow.isVisible = false
        binding.progress.isVisible = true
        binding.btnCalculate.isEnabled = false
        binding.btnCalculate.text = getString(R.string.calc_calculating)

        lifecycleScope.launch {
            when (val r = client.call { client.api.calculate(CalculationRequest(type, amount, selectedYear)) }) {
                is ApiResult.Success -> {
                    val res = r.data
                    if (res == null) {
                        showState(r.message ?: getString(R.string.calc_error))
                    } else {
                        showResult(res)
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
            binding.progress.isVisible = false
            binding.btnCalculate.isEnabled = true
            binding.btnCalculate.text = getString(R.string.calc_submit)
        }
    }

    private fun showState(message: String) {
        binding.resultSection.isVisible = false
        binding.tvState.text = message
        binding.tvState.isVisible = true
    }

    private fun showResult(result: CalculationResult) {
        binding.tvState.isVisible = false
        binding.tvExemptVal.text = money(result.exempt)
        binding.tvTaxableVal.text = money(result.taxable)
        binding.tvTaxVal.text = money(result.tax)

        // اقلام ریز محاسبه (پله‌ها/معافیت‌ها/کسرها) — در صورت وجود
        binding.llItems.removeAllViews()
        val items = result.items.orEmpty()
        binding.tvItemsTitle.isVisible = items.isNotEmpty()
        items.forEach { item ->
            binding.llItems.addView(itemRow(item.title.orEmpty(), item.amount))
        }

        binding.resultSection.isVisible = true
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

    private fun parseAmount(raw: String): Long? {
        val normalized = raw.trim()
            .map { if (it in '۰'..'۹') ('0' + (it - '۰')) else it }
            .joinToString("")
            .replace(",", "")
            .replace("٬", "")
            .replace("،", "")
        return normalized.toLongOrNull()
    }

    /** قالب‌بندی مبلغ با جداکننده هزارگان و ارقام فارسی + واحد ریال */
    private fun money(v: Long): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val fmt = DecimalFormat("#,###", symbols)
        return fmt.format(v).toFaDigits() + " " + getString(R.string.calc_unit_rial)
    }

    companion object {
        // مقادیر type — با قرارداد نهایی endpoint سرور همراستا می‌شود
        private const val TYPE_SALARY = "salary"
        private const val TYPE_BUSINESS = "business"

        private val YEARS = listOf(1402, 1403, 1404, 1405)
        private const val DEFAULT_YEAR = 1405

        fun intent(context: Context): Intent = Intent(context, CalculatorActivity::class.java)
    }
}
