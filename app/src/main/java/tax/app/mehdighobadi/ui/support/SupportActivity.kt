package tax.app.mehdighobadi.ui.support

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.data.remote.ApiResult
import tax.app.mehdighobadi.data.remote.Conversation
import tax.app.mehdighobadi.data.remote.CreateConversationRequest
import tax.app.mehdighobadi.databinding.ActivitySupportBinding
import tax.app.mehdighobadi.databinding.DialogNewConversationBinding
import tax.app.mehdighobadi.databinding.ItemConversationBinding
import tax.app.mehdighobadi.theme.ThemeManager
import tax.app.mehdighobadi.ui.auth.LoginActivity

/** پشتیبانی آنلاین: لیست مکالمه‌ها + ایجاد موضوع جدید */
class SupportActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySupportBinding
    private val client by lazy { ApiClient.get(this) }
    private val adapter = ConversationsAdapter { conversation ->
        startActivity(
            ConversationActivity.intent(this, conversation.id, conversation.subject ?: "")
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager(this).applyNightMode()
        ThemeManager(this).applyAccent(this)
        super.onCreate(savedInstanceState)
        binding = ActivitySupportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnNewTopic.setOnClickListener { openNewTopicDialog() }
        binding.btnLoginNow.setOnClickListener { startActivity(LoginActivity.intent(this)) }
        binding.rvConversations.layoutManager = LinearLayoutManager(this)
        binding.rvConversations.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        if (client.tokenStore.isLoggedIn) load() else showLoginRequired()
    }

    private fun load() {
        binding.progress.visibility = View.VISIBLE
        binding.tvState.visibility = View.GONE
        binding.btnLoginNow.visibility = View.GONE
        binding.rvConversations.visibility = View.GONE
        lifecycleScope.launch {
            when (val r = client.call { client.api.conversations() }) {
                is ApiResult.Success -> {
                    binding.progress.visibility = View.GONE
                    val items = r.data.orEmpty()
                    if (items.isEmpty()) {
                        showState(getString(R.string.support_empty))
                    } else {
                        binding.rvConversations.visibility = View.VISIBLE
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

    private fun openNewTopicDialog() {
        val dialogBinding = DialogNewConversationBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.support_new_topic)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.support_create, null)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val subject = dialogBinding.etSubject.text.toString().trim()
            val message = dialogBinding.etMessage.text.toString().trim()
            if (subject.isEmpty() || message.isEmpty()) {
                Toast.makeText(this, R.string.support_field_error, Toast.LENGTH_SHORT).show()
            } else {
                dialog.dismiss()
                createConversation(subject, message)
            }
        }
    }

    private fun createConversation(subject: String, message: String) {
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            when (
                val r = client.call {
                    client.api.createConversation(CreateConversationRequest(subject, message))
                }
            ) {
                is ApiResult.Success -> {
                    binding.progress.visibility = View.GONE
                    val created = r.data
                    if (created != null) {
                        startActivity(
                            ConversationActivity.intent(
                                this@SupportActivity,
                                created.id,
                                created.subject ?: subject
                            )
                        )
                    }
                    load()
                }
                is ApiResult.Failure -> {
                    binding.progress.visibility = View.GONE
                    Toast.makeText(this@SupportActivity, r.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showState(message: String) {
        binding.tvState.text = message
        binding.tvState.visibility = View.VISIBLE
        binding.rvConversations.visibility = View.GONE
    }

    private fun showLoginRequired() {
        binding.progress.visibility = View.GONE
        binding.rvConversations.visibility = View.GONE
        binding.tvState.text = getString(R.string.login_required_body)
        binding.tvState.visibility = View.VISIBLE
        binding.btnLoginNow.visibility = View.VISIBLE
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, SupportActivity::class.java)
    }
}

private class ConversationsAdapter(private val onClick: (Conversation) -> Unit) :
    RecyclerView.Adapter<ConversationsAdapter.VH>() {

    private val items = mutableListOf<Conversation>()

    fun submit(list: List<Conversation>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    class VH(val binding: ItemConversationBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemConversationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val conversation = items[position]
        val ctx = holder.binding.root.context
        holder.binding.tvSubject.text = conversation.subject ?: ""
        holder.binding.tvStatus.text = ctx.getString(
            if (conversation.status == "closed") R.string.support_status_closed
            else R.string.support_status_open
        )
        holder.itemView.setOnClickListener { onClick(conversation) }
    }
}
