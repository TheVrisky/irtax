package tax.app.mehdighobadi.ui.support

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.data.remote.ApiResult
import tax.app.mehdighobadi.data.remote.ConversationMessage
import tax.app.mehdighobadi.data.remote.SendMessageRequest
import tax.app.mehdighobadi.databinding.ActivityConversationBinding
import tax.app.mehdighobadi.databinding.ItemMessageBinding
import tax.app.mehdighobadi.theme.ThemeManager

/** گفتگوی پشتیبانی: GET messages + POST sendMessage؛ حباب‌ها بر اساس senderType جدا می‌شوند */
class ConversationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityConversationBinding
    private val client by lazy { ApiClient.get(this) }
    private val adapter = MessagesAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager(this).applyNightMode()
        ThemeManager(this).applyAccent(this)
        super.onCreate(savedInstanceState)
        binding = ActivityConversationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val subject = intent.getStringExtra(EXTRA_SUBJECT)
        binding.tvTitle.text =
            if (subject.isNullOrBlank()) getString(R.string.conversation_title_default) else subject
        binding.btnBack.setOnClickListener { finish() }

        val lm = LinearLayoutManager(this)
        lm.stackFromEnd = true
        binding.rvMessages.layoutManager = lm
        binding.rvMessages.adapter = adapter

        binding.btnSend.setOnClickListener { sendMessage() }
    }

    override fun onResume() {
        super.onResume()
        val conversationId = intent.getStringExtra(EXTRA_ID) ?: ""
        if (conversationId.isBlank()) {
            finish()
        } else {
            load(conversationId)
        }
    }

    private fun load(conversationId: String) {
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            when (val r = client.call { client.api.messages(conversationId) }) {
                is ApiResult.Success -> {
                    binding.progress.visibility = View.GONE
                    val items = r.data?.items.orEmpty()
                    adapter.submit(items)
                    if (items.isNotEmpty()) {
                        binding.rvMessages.post {
                            binding.rvMessages.scrollToPosition(adapter.itemCount - 1)
                        }
                    }
                }
                is ApiResult.Failure -> {
                    binding.progress.visibility = View.GONE
                    Toast.makeText(this@ConversationActivity, r.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun sendMessage() {
        val conversationId = intent.getStringExtra(EXTRA_ID) ?: ""
        if (conversationId.isBlank()) return
        val body = binding.etMessage.text.toString().trim()
        if (body.isEmpty()) return

        binding.btnSend.isEnabled = false
        lifecycleScope.launch {
            when (
                val r = client.call {
                    client.api.sendMessage(conversationId, SendMessageRequest(body))
                }
            ) {
                is ApiResult.Success -> {
                    binding.btnSend.isEnabled = true
                    binding.etMessage.setText("")
                    load(conversationId)
                }
                is ApiResult.Failure -> {
                    binding.btnSend.isEnabled = true
                    Toast.makeText(this@ConversationActivity, r.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    companion object {
        private const val EXTRA_ID = "conversation_id"
        private const val EXTRA_SUBJECT = "conversation_subject"

        fun intent(context: Context, id: String, subject: String): Intent =
            Intent(context, ConversationActivity::class.java)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_SUBJECT, subject)
    }
}

private class MessagesAdapter : RecyclerView.Adapter<MessagesAdapter.VH>() {

    private val items = mutableListOf<ConversationMessage>()

    fun submit(list: List<ConversationMessage>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    class VH(val binding: ItemMessageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemMessageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val msg = items[position]
        val fromUser = msg.senderType != "admin"
        val ctx = holder.binding.root.context

        // جهت حباب: پیام کاربر سمت END (پایان خط در RTL)، پاسخ پشتیبانی سمت START
        val lp = holder.binding.llBubble.layoutParams as FrameLayout.LayoutParams
        lp.gravity = if (fromUser) Gravity.END else Gravity.START
        holder.binding.llBubble.layoutParams = lp

        holder.binding.llBubble.setBackgroundResource(
            if (fromUser) R.drawable.bg_msg_user else R.drawable.bg_msg_admin
        )
        holder.binding.tvSender.text = ctx.getString(
            if (fromUser) R.string.message_from_user else R.string.message_from_admin
        )
        holder.binding.tvSender.setTextColor(
            ContextCompat.getColor(
                ctx,
                if (fromUser) R.color.on_primary else R.color.text_secondary
            )
        )
        holder.binding.tvBody.text = msg.body ?: ""
        holder.binding.tvBody.setTextColor(
            ContextCompat.getColor(
                ctx,
                if (fromUser) R.color.on_primary else R.color.text_primary
            )
        )
    }
}
