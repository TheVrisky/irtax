package tax.app.mehdighobadi.ui.home

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import androidx.fragment.app.Fragment
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.AppRepository
import tax.app.mehdighobadi.data.TaxRepository
import tax.app.mehdighobadi.databinding.FragmentHomeBinding
import tax.app.mehdighobadi.theme.ThemeManager
import tax.app.mehdighobadi.ui.calculator.CalculatorActivity
import tax.app.mehdighobadi.ui.common.addPressScale
import tax.app.mehdighobadi.ui.common.animateCounter
import tax.app.mehdighobadi.ui.common.enterStaggered
import tax.app.mehdighobadi.ui.common.toFaDigits
import tax.app.mehdighobadi.ui.exams.ExamsActivity
import tax.app.mehdighobadi.ui.reader.ReaderActivity
import tax.app.mehdighobadi.ui.support.SupportActivity

/**
 * صفحه‌ی اصلی بازطراحی‌شده:
 * نام «Tax Knowledge» وسط بالا با درخشش طلایی چپ‌به‌راست،
 * کارت Hero + آمار + سرویس‌های آنلاین (آزمون/پشتیبانی).
 * بدون لوگوی چرخ‌دنده، بدون پیشنهاد هوشمند، بدون دسترسی سریع.
 */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val repo by lazy { AppRepository.get(requireContext()) }
    private val tax by lazy { TaxRepository.get(requireContext()) } // منبع قوانین از Repository
    private val themeManager by lazy { ThemeManager(requireContext()) }
    private var shineAnimator: ValueAnimator? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val motion = themeManager.reduceMotion

        startGoldShine()

        binding.btnHeroCta.setOnClickListener { openReader() }
        binding.heroCard.addPressScale(motion)

        // سرویس‌های آنلاین: آزمون‌ها و پشتیبانی روی سرور
        binding.cardExams.setOnClickListener {
            startActivity(ExamsActivity.intent(requireContext()))
        }
        binding.cardSupport.setOnClickListener {
            startActivity(SupportActivity.intent(requireContext()))
        }
        binding.cardExams.addPressScale(motion)
        binding.cardSupport.addPressScale(motion)

        // محاسبه‌گر مالیاتی (فاز ۵)
        binding.cardCalculator.setOnClickListener {
            startActivity(CalculatorActivity.intent(requireContext()))
        }
        binding.cardCalculator.addPressScale(motion)

        binding.header.enterStaggered(0, motion)
        binding.heroCard.enterStaggered(1, motion)
        binding.onlineSection.enterStaggered(2, motion)
        binding.cardCalculator.enterStaggered(3, motion)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val total = repo.totalArticles()
        val read = repo.readCount()
        val progress = repo.overallProgress()
        val motion = themeManager.reduceMotion

        // آمار هوشمند با شمارنده‌ی متحرک
        binding.statArticles.animateCounter(total, motion)
        binding.statRead.animateCounter(read, motion)
        binding.statFavorites.animateCounter(repo.favoriteRefs().size, motion)

        // Hero: ادامه مطالعه یا شروع آزمون
        val lastRef = repo.lastReadRef()
        if (lastRef != null) {
            binding.tvHeroTitle.text = lastRef.chapter()?.title
            binding.tvHeroSubtitle.text =
                "${lastRef.article()?.number ?: ""} • ${getString(R.string.last_read)}"
            binding.btnHeroCta.text = getString(R.string.hero_cta)
        } else {
            binding.tvHeroTitle.text = getString(R.string.hero_cta_start)
            binding.tvHeroSubtitle.text = getString(R.string.bank_subtitle)
            binding.btnHeroCta.text = getString(R.string.hero_cta_start)
        }
        binding.tvHeroPercent.text = "${(progress * 100).toInt().toFaDigits()}٪"
        binding.heroProgress.setProgressCompat((progress * 100).toInt(), true)
    }

    private fun openReader(chapterId: String? = null, index: Int = 0) {
        val ref = repo.lastReadRef()
        val targetChapter = chapterId ?: ref?.chapterId ?: tax.chapters.first().id
        val targetIndex = if (chapterId == null) ref?.articleIndex ?: 0 else index
        startActivity(ReaderActivity.intent(requireContext(), targetChapter, targetIndex))
    }

    /**
     * درخشش طلایی نام برنامه: نوار گرادیان طلایی هر چند ثانیه
     * از چپ به راست روی حروف سبز حرکت می‌کند.
     */
    private fun startGoldShine() {
        if (themeManager.reduceMotion) return // بدون انیمیشن: فقط متن سبز
        val tv = binding.tvAppName
        tv.post {
            if (_binding == null) return@post
            val w = tv.width.toFloat()
            if (w <= 0f) return@post
            val green = Color.parseColor("#35C46A")
            val gold = Color.parseColor("#FFD870")
            val band = w / 2.5f // عرض نوار درخشش

            shineAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 4500 // هر ۴/۵ ثانیه یک بار
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    if (_binding == null) {
                        anim.cancel()
                        return@addUpdateListener
                    }
                    if (anim.animatedFraction <= 0.45f) {
                        // حرکت نوار از بیرون لبه‌ی چپ تا بیرون لبه‌ی راست
                        val p = anim.animatedFraction / 0.45f
                        val x = -band + p * (w + 2 * band)
                        tv.paint.shader = LinearGradient(
                            x, 0f, x + band, 0f,
                            intArrayOf(green, gold, gold, green),
                            floatArrayOf(0f, 0.42f, 0.58f, 1f),
                            Shader.TileMode.CLAMP
                        )
                        tv.invalidate()
                    } else if (tv.paint.shader != null) {
                        tv.paint.shader = null // بین درخشش‌ها: سبز خالص
                        tv.invalidate()
                    }
                }
            }
            shineAnimator?.start()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        shineAnimator?.cancel()
        shineAnimator = null
        _binding = null
    }
}
