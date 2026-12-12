package tax.app.mehdighobadi.ui.exams

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.data.remote.ApiResult
import tax.app.mehdighobadi.data.remote.ExamSummary
import tax.app.mehdighobadi.databinding.ActivityExamsBinding
import tax.app.mehdighobadi.databinding.ItemExamBinding
import tax.app.mehdighobadi.theme.ThemeManager
import tax.app.mehdighobadi.ui.auth.LoginActivity
import tax.app.mehdighobadi.ui.common.toFaDigits

/** لیست آزمون‌های آنلاین از سرور (GET exams) — ورود الزامی است */
class ExamsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExamsBinding
    private val client by lazy { ApiClient.get(this) }
    private val adapter = ExamsAdapter { exam ->
        startActivity(ExamDetailActivity.intent(this, exam.id))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager(this).applyNightMode()
        ThemeManager(this).applyAccent(this)
        super.onCreate(savedInstanceState)
        binding = ActivityExamsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnLoginNow.setOnClickListener { startActivity(LoginActivity.intent(this)) }
        binding.rvExams.layoutManager = LinearLayoutManager(this)
        binding.rvExams.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        if (client.tokenStore.isLoggedIn) load() else showLoginRequired()
    }

    private fun load() {
        binding.progress.visibility = View.VISIBLE
        binding.tvState.visibility = View.GONE
        binding.btnLoginNow.visibility = View.GONE
        binding.rvExams.visibility = View.GONE
        lifecycleScope.launch {
            when (val r = client.call { client.api.exams() }) {
                is ApiResult.Success -> {
                    binding.progress.visibility = View.GONE
                    val items = r.data?.items.orEmpty()
                    if (items.isEmpty()) {
                        showState(getString(R.string.exams_empty))
                    } else {
                        binding.rvExams.visibility = View.VISIBLE
                        adapter.submit(items)
                    }
                }
                is ApiResult.Failure -> {
                    binding.progress.visibility = View.GONE
                    showState(r.message)
                }
            }
        }
    }

    private fun showState(message: String) {
        binding.tvState.text = message
        binding.tvState.visibility = View.VISIBLE
        binding.rvExams.visibility = View.GONE
    }

    private fun showLoginRequired() {
        binding.progress.visibility = View.GONE
        binding.rvExams.visibility = View.GONE
        binding.tvState.text = getString(R.string.login_required_body)
        binding.tvState.visibility = View.VISIBLE
        binding.btnLoginNow.visibility = View.VISIBLE
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, ExamsActivity::class.java)
    }
}

private class ExamsAdapter(private val onClick: (ExamSummary) -> Unit) :
    RecyclerView.Adapter<ExamsAdapter.VH>() {

    private val items = mutableListOf<ExamSummary>()

    fun submit(list: List<ExamSummary>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    class VH(val binding: ItemExamBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemExamBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val exam = items[position]
        val ctx = holder.binding.root.context
        holder.binding.tvTitle.text = exam.title ?: ""
        if (exam.description.isNullOrBlank()) {
            holder.binding.tvDesc.visibility = View.GONE
        } else {
            holder.binding.tvDesc.visibility = View.VISIBLE
            holder.binding.tvDesc.text = exam.description
        }
        holder.binding.tvMetaQuestions.text = ctx.getString(
            R.string.exams_question_count,
            exam.questionCount.toString().toFaDigits()
        )
        val dur = exam.durationMinutes
        if (dur == null) {
            holder.binding.tvMetaDuration.visibility = View.GONE
        } else {
            holder.binding.tvMetaDuration.visibility = View.VISIBLE
            holder.binding.tvMetaDuration.text =
                ctx.getString(R.string.exams_duration, dur.toString().toFaDigits())
        }
        holder.itemView.setOnClickListener { onClick(exam) }
    }
}
