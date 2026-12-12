package tax.app.mehdighobadi.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import tax.app.mehdighobadi.R
import tax.app.mehdighobadi.data.remote.ApiClient
import tax.app.mehdighobadi.data.remote.ApiResult
import tax.app.mehdighobadi.data.remote.LoginRequest
import tax.app.mehdighobadi.databinding.ActivityLoginBinding
import tax.app.mehdighobadi.theme.ThemeManager

/**
 * صفحه ورود: فرم را به POST auth/login وصل می‌کند و توکن را
 * در EncryptedSharedPreferences (TokenStore) ذخیره و به صفحه قبل برمی‌گردد.
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val client by lazy { ApiClient.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager(this).applyNightMode()
        ThemeManager(this).applyAccent(this)
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvError.visibility = View.GONE
        binding.btnLogin.setOnClickListener { submitLogin() }
    }

    private fun submitLogin() {
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString()
        if (email.isEmpty() || password.isEmpty()) {
            showError(getString(R.string.login_field_error))
            return
        }
        setLoading(true)
        binding.tvError.visibility = View.GONE

        lifecycleScope.launch {
            when (val r = client.call { client.api.login(LoginRequest(email, password)) }) {
                is ApiResult.Success -> {
                    val data = r.data
                    if (data == null || data.token.isBlank()) {
                        setLoading(false)
                        showError(getString(R.string.login_field_error))
                    } else {
                        client.tokenStore.token = data.token
                        client.tokenStore.userName = data.user?.name ?: email
                        Toast.makeText(
                            this@LoginActivity,
                            R.string.login_success_msg,
                            Toast.LENGTH_SHORT
                        ).show()
                        setResult(RESULT_OK)
                        finish()
                    }
                }
                is ApiResult.Failure -> {
                    setLoading(false)
                    showError(r.message)
                }
            }
        }
    }

    private fun showError(message: String) {
        binding.tvError.text = message
        binding.tvError.visibility = View.VISIBLE
    }

    private fun setLoading(loading: Boolean) {
        binding.btnLogin.isEnabled = !loading
        binding.btnLogin.text =
            getString(if (loading) R.string.login_loading else R.string.login_submit)
        binding.etEmail.isEnabled = !loading
        binding.etPassword.isEnabled = !loading
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, LoginActivity::class.java)
    }
}
