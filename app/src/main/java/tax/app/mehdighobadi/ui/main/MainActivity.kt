package tax.app.mehdighobadi.ui.main

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.TaxRepository
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.databinding.ActivityMainBinding
import tax.app.mehdighobadi.theme.ThemeManager
import tax.app.mehdighobadi.ui.auth.LoginActivity
import tax.app.mehdighobadi.ui.bank.BankFragment
import tax.app.mehdighobadi.ui.exams.ExamsActivity
import tax.app.mehdighobadi.ui.home.HomeFragment
import tax.app.mehdighobadi.ui.settings.SettingsFragment
import tax.app.mehdighobadi.ui.support.SupportActivity
import kotlinx.coroutines.launch

/**
 * میزبان اصلی اپ: پنج تب (خانه، بانک سوالات، آزمون آنلاین، پشتیبانی، تنظیمات)
 * روی یک نوار پایین شناور و شیشه‌ای؛ آزمون و پشتیبانی به‌صورت اکتیویتی باز می‌شوند.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var themeManager: ThemeManager

    override fun onCreate(savedInstanceState: Bundle?) {
        themeManager = ThemeManager(this)
        themeManager.applyNightMode()
        themeManager.applyAccent(this)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyStatusBarContrast()

        if (savedInstanceState == null) {
            switchTo(HomeFragment())
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> { switchTo(HomeFragment()); true }
                R.id.nav_bank -> { switchTo(BankFragment()); true }
                // آزمون آنلاین و پشتیبانی: اکتیویتی مستقل — تب قبلی انتخاب‌شده می‌ماند
                R.id.nav_exams -> { startActivity(ExamsActivity.intent(this)); false }
                R.id.nav_support -> { startActivity(SupportActivity.intent(this)); false }
                R.id.nav_settings -> { switchTo(SettingsFragment()); true }
                else -> false
            }
        }

        // فاز ۲-ب: هر پاسخ 401 (توکن منقضی) توکن را پاک می‌کند و کاربر به صفحه ورود می‌رود
        // نکته: interceptor این callback را فقط یک‌بار در هر نشست و روی Main Thread صدا می‌زند
        val appContext = applicationContext
        ApiClient.get(this).onUnauthorized = {
            Toast.makeText(appContext, R.string.session_expired, Toast.LENGTH_LONG).show()
            appContext.startActivity(
                Intent(appContext, LoginActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        }

        // فاز ۴-ب: sync خودکار در باز شدن اپ
        // اول کش Room در حافظه (UI بلافاصله داده دارد)، بعد اگر اینترنت بود
        // نسخهٔ تازهٔ سرور گرفته و در Room ذخیره می‌شود. اگر شبکه قطع بود
        // بی‌صدا روی کش/دادهٔ آفلاین می‌مانیم — بدون پیام خطا.
        val taxRepo = TaxRepository.get(this)
        lifecycleScope.launch {
            runCatching { taxRepo.syncOnOpen() }
        }
    }

    fun selectTab(itemId: Int) {
        binding.bottomNav.selectedItemId = itemId
    }

    /** بک‌گراند همیشه سورمه‌ای است؛ آیکون‌های نوار وضعیت باید روشن باشند */
    private fun applyStatusBarContrast() {
        WindowCompat.getInsetsController(window, window.decorView)
            .isAppearanceLightStatusBars = false
    }

    private fun switchTo(fragment: Fragment) {
        val motion = themeManager.reduceMotion
        supportFragmentManager.beginTransaction().apply {
            if (!motion) setCustomAnimations(R.anim.anim_slide_up_in, R.anim.anim_fade_out)
            replace(R.id.fragment_container, fragment)
        }.commit()
    }
}
