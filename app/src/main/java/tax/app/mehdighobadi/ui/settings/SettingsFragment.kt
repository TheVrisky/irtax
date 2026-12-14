package tax.app.mehdighobadi.ui.settings

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import tax.app.mehdighobadi.BuildConfig
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.databinding.FragmentSettingsBinding
import tax.app.mehdighobadi.theme.ThemeManager
import tax.app.mehdighobadi.ui.auth.LoginActivity
import tax.app.mehdighobadi.ui.common.addPressScale
import tax.app.mehdighobadi.ui.common.enterStaggered
import tax.app.mehdighobadi.ui.common.toFaDigits

/**
 * تنظیمات بازطراحی‌شده: فقط «مدیریت حساب کاربری» (ورود/خروج)
 * + «راهنمای برنامه» + فوتر (کانال تلگرام سازنده و نسخهٔ برنامه)
 */
class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val themeManager by lazy { ThemeManager(requireContext()) }

    private val loginLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshAccountUi()
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val motion = themeManager.reduceMotion

        binding.accountSection.enterStaggered(0, motion)
        binding.guideSection.enterStaggered(1, motion)

        setupAccount()
        setupGuide()
        setupFooter()
    }

    override fun onResume() {
        super.onResume()
        refreshAccountUi()
    }

    // ---------- حساب کاربری ----------

    private fun setupAccount() {
        refreshAccountUi()
        binding.btnAccount.addPressScale(themeManager.reduceMotion)
        binding.btnAccount.setOnClickListener {
            if (ApiClient.get(requireContext()).tokenStore.isLoggedIn) logout() else openLogin()
        }
    }

    private fun openLogin() {
        loginLauncher.launch(Intent(requireContext(), LoginActivity::class.java))
    }

    private fun logout() {
        val context = context ?: return
        val client = ApiClient.get(context)
        val appContext = context.applicationContext
        binding.btnAccount.isEnabled = false
        lifecycleScope.launch {
            client.call { client.api.logout() }
            client.tokenStore.clear()
            if (_binding != null) {
                binding.btnAccount.isEnabled = true
                refreshAccountUi()
            }
            Toast.makeText(appContext, R.string.account_logged_out, Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshAccountUi() {
        val context = context ?: return
        val store = ApiClient.get(context).tokenStore
        if (store.isLoggedIn) {
            val name = store.userName
            binding.tvAccountStatus.text =
                if (name.isNullOrBlank()) getString(R.string.account_logged_generic)
                else getString(R.string.account_logged_in_as, name)
            binding.btnAccount.text = getString(R.string.account_logout)
        } else {
            binding.tvAccountStatus.text = getString(R.string.account_not_logged)
            binding.btnAccount.text = getString(R.string.account_login)
        }
    }

    // ---------- راهنمای برنامه ----------

    private fun setupGuide() {
        binding.guideSection.addPressScale(themeManager.reduceMotion)
        binding.guideSection.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_guide_title)
                .setMessage(R.string.guide_body)
                .setPositiveButton(R.string.back, null)
                .show()
        }
    }

    // ---------- فوتر ----------

    private fun setupFooter() {
        // نسخهٔ برنامه از BuildConfig (فعلاً ۲٫۰٫۰) — با ارقام فارسی
        binding.tvFooterVersion.text =
            getString(R.string.footer_version, BuildConfig.VERSION_NAME.toFaDigits())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
