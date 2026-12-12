package tax.app.mehdighobadi.ui.exams

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.data.remote.ApiResult
import tax.app.mehdighobadi.data.remote.ExamDetail
import tax.app.mehdighobadi.data.remote.ExamResult
import tax.app.mehdighobadi.data.remote.SubmitExamRequest
import tax.app.mehdighobadi.databinding.ActivityExamDetailBinding
import tax.app.mehdighobadi.databinding.ItemExamQuestionBinding
import tax.app.mehdighobadi.theme.ThemeManager
import tax.app.mehdighobadi.ui.auth.LoginActivity
import tax.app.mehdighobadi.ui.common.toFaDigits

/**
 * صفحه آزمون: GET exams/{id} + انتخاب گزینه‌ها + ثبت پاسخ‌ها با بدنه
 * {"answers": {"<qid>": "<oid>"}} و نمایش نتیجه در دیالوگ.
 */
class ExamDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExamDetailBinding
    private val client by lazy { ApiClient.get(this) }
    private val groups = mutableListOf<QuestionGroup>()
    private var examId: String = ""

    /** نگه‌داشتن RadioGroup هر سؤال برای خواندن گزینه انتخابی هنگام ثبت */
    private data class QuestionGroup(val questionId: String, val group: RadioGroup)

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager(this).applyNightMode()
        ThemeManager(this).applyAccent(this)
        super.onCreate(savedInstanceState)
        binding = ActivityExamDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        examId = intent.getStringExtra(EXTRA_ID) ?: ""
        if (examId.isBlank()) {
            finish()
            return
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSubmit.setOnClickListener { submit() }
        binding.btnLoginNow.setOnClickListener { startActivity(LoginActivity.intent(this)) }

        if (client.tokenStore.isLoggedIn) load() else showLoginRequired()
    }

    private fun load() {
        binding.progress.visibility = View.VISIBLE
        binding.scroll.visibility = View.GONE
        binding.btnSubmit.visibility = View.GONE
        binding.tvState.visibility = View.GONE
        lifecycleScope.launch {
            when (val r = client.call { client.api.exam(examId) }) {
                is ApiResult.Success -> {
                    binding.progress.visibility = View.GONE
                    val detail = r.data
                    if (detail == null) {
                        showState(getString(R.string.exams_empty))
                    } else {
                        render(detail)
                    }
                }
                is ApiResult.Failure -> {
                    binding.progress.visibility = View.GONE
                    showState(r.message)
                }
            }
        }
    }

    private fun render(detail: ExamDetail) {
        binding.tvTitle.text = detail.title ?: getString(R.string.exams_title)
        if (detail.description.isNullOrBlank()) {
            binding.tvDesc.visibility = View.GONE
        } else {
            binding.tvDesc.visibility = View.VISIBLE
            binding.tvDesc.text = detail.description
        }
        val meta = StringBuilder(
            getString(R.string.exams_question_count, detail.questionCount.toString().toFaDigits())
        )
        val dur = detail.durationMinutes
        if (dur != null) {
            meta.append(" • ")
                .append(getString(R.string.exams_duration, dur.toString().toFaDigits()))
        }
        binding.tvMeta.text = meta.toString()

        binding.scroll.visibility = View.VISIBLE
        binding.btnSubmit.visibility = View.VISIBLE
        binding.llQuestions.removeAllViews()
        groups.clear()

        detail.questions.forEachIndexed { index, question ->
            val item = ItemExamQuestionBinding.inflate(layoutInflater, binding.llQuestions, false)
            item.tvQuestion.text =
                (index + 1).toString().toFaDigits() + ". " + (question.text ?: "")
            question.options.forEach { option ->
                val rb = RadioButton(this).apply {
                    text = option.text ?: ""
                    tag = option.id
                    textSize = 14f
                }
                item.rgOptions.addView(rb)
            }
            binding.llQuestions.addView(item.root)
            groups.add(QuestionGroup(question.id, item.rgOptions))
        }
    }

    private fun submit() {
        val answers = HashMap<String, String>()
        for (g in groups) {
            val checkedId = g.group.checkedRadioButtonId
            if (checkedId == -1) {
                Toast.makeText(this, R.string.exam_unanswered, Toast.LENGTH_SHORT).show()
                return
            }
            val optionId = g.group.findViewById<RadioButton>(checkedId).tag as? String
            if (optionId != null) {
                answers[g.questionId] = optionId
            }
        }

        binding.btnSubmit.isEnabled = false
        binding.btnSubmit.text = getString(R.string.exam_submitting)
        lifecycleScope.launch {
            when (
                val r = client.call {
                    client.api.submitExam(examId, SubmitExamRequest(answers))
                }
            ) {
                is ApiResult.Success -> {
                    binding.btnSubmit.isEnabled = true
                    binding.btnSubmit.text = getString(R.string.exam_submit)
                    showResult(r.data)
                }
                is ApiResult.Failure -> {
                    binding.btnSubmit.isEnabled = true
                    binding.btnSubmit.text = getString(R.string.exam_submit)
                    Toast.makeText(this@ExamDetailActivity, r.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showResult(result: ExamResult?) {
        if (result == null) {
            Toast.makeText(this, R.string.exams_empty, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val body = getString(
            R.string.exam_result_body,
            result.score.toString().toFaDigits(),
            result.correctCount.toString().toFaDigits(),
            result.totalQuestions.toString().toFaDigits()
        )
        val extra = result.message
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.exam_result_title)
            .setMessage(if (extra.isNullOrBlank()) body else body + "\n" + extra)
            .setPositiveButton(R.string.exam_back_to_list) { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    private fun showState(message: String) {
        binding.tvState.text = message
        binding.tvState.visibility = View.VISIBLE
        binding.scroll.visibility = View.GONE
        binding.btnSubmit.visibility = View.GONE
    }

    private fun showLoginRequired() {
        binding.progress.visibility = View.GONE
        binding.scroll.visibility = View.GONE
        binding.btnSubmit.visibility = View.GONE
        binding.tvState.text = getString(R.string.login_required_body)
        binding.tvState.visibility = View.VISIBLE
        binding.btnLoginNow.visibility = View.VISIBLE
    }

    companion object {
        private const val EXTRA_ID = "exam_id"

        fun intent(context: Context, examId: String): Intent =
            Intent(context, ExamDetailActivity::class.java).putExtra(EXTRA_ID, examId)
    }
}
