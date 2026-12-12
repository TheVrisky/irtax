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
import com.google.android.material.button.MaterialButtonToggleGroup
import kotlinx.coroutines.launch
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.databinding.FragmentSettingsBinding
import tax.app.mehdighobadi.theme.Accent
import tax.app.mehdighobadi.theme.DarkMode
import tax.app.mehdighobadi.theme.ThemeManager
import tax.app.mehdighobadi.ui.auth.LoginActivity
import tax.app.mehdighobadi.ui.common.addPressScale
import tax.app.mehdighobadi.ui.common.enterStaggered
import tax.app.mehdighobadi.ui.common.toFaDigits

/** تنظیمات: حساب کاربری، حالت نمایش، رنگ اصلی، اندازه فونت، کاهش انیمیشن، بازنشانی */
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
        binding.progressSection.enterStaggered(1, motion)
        binding.readingSection.enterStaggered(2, motion)

        setupAccount()
        setupDarkMode()
        setupAccent()
        setupReading()
        setupReset()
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

    // ---------- ظاهر ----------

    private fun setupDarkMode() {
        val checkedId = when (themeManager.darkMode) {
            DarkMode.LIGHT -> R.id.btn_mode_light
            DarkMode.DARK -> R.id.btn_mode_dark
            DarkMode.SYSTEM -> R.id.btn_mode_system
        }
        binding.toggleDarkMode.check(checkedId)
        binding.toggleDarkMode.addOnButtonCheckedListener { _: MaterialButtonToggleGroup, id: Int, isChecked: Boolean ->
            if (!isChecked) return@addOnButtonCheckedListener
            val mode = when (id) {
                R.id.btn_mode_light -> DarkMode.LIGHT
                R.id.btn_mode_dark -> DarkMode.DARK
                else -> DarkMode.SYSTEM
            }
            if (mode != themeManager.darkMode) {
                themeManager.darkMode = mode
                themeManager.applyNightMode() // Activityها به‌صورت خودکار بازسازی می‌شوند
            }
        }
    }

    private fun setupAccent() {
        updateAccentSelection()
        binding.swatchIndigo.setOnClickListener { changeAccent(Accent.INDIGO) }
        binding.swatchTeal.setOnClickListener { changeAccent(Accent.TEAL) }
        binding.swatchViolet.setOnClickListener { changeAccent(Accent.VIOLET) }
        listOf(binding.swatchIndigo, binding.swatchTeal, binding.swatchViolet)
            .forEach { it.addPressScale(themeManager.reduceMotion) }
    }

    private fun changeAccent(accent: Accent) {
        if (accent == themeManager.accent) return
        themeManager.accent = accent
        // اعمال رنگ اصلی نیاز به بازسازی Activity دارد
        activity?.recreate()
    }

    private fun updateAccentSelection() {
        binding.swatchIndigoInner.setBackgroundResource(
            if (themeManager.accent == Accent.INDIGO) R.drawable.bg_accent_swatch_selected
            else R.drawable.bg_accent_swatch
        )
        binding.swatchTealInner.setBackgroundResource(
            if (themeManager.accent == Accent.TEAL) R.drawable.bg_accent_swatch_selected
            else R.drawable.bg_accent_swatch
        )
        binding.swatchVioletInner.setBackgroundResource(
            if (themeManager.accent == Accent.VIOLET) R.drawable.bg_accent_swatch_selected
            else R.drawable.bg_accent_swatch
        )
    }

    // ---------- مطالعه ----------

    private fun setupReading() {
        binding.sliderFont.value = themeManager.fontSize.toFloat()
        binding.tvFontValue.text = themeManager.fontSize.toFaDigits()
        binding.sliderFont.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val size = value.toInt()
            themeManager.fontSize = size
            binding.tvFontValue.text = size.toFaDigits()
        }

        binding.switchReduceMotion.isChecked = themeManager.reduceMotion
        binding.switchReduceMotion.setOnCheckedChangeListener { _, checked ->
            themeManager.reduceMotion = checked
        }
    }

    private fun setupReset() {
        binding.btnReset.addPressScale(themeManager.reduceMotion)
        binding.btnReset.setOnClickListener {
            themeManager.resetToDefaults()
            themeManager.applyNightMode()
            Toast.makeText(requireContext(), R.string.settings_reset_done, Toast.LENGTH_SHORT).show()
            activity?.recreate()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
