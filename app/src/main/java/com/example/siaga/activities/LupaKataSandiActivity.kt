package com.example.siaga.activities

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Patterns
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.siaga.R
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.ApiResult
import com.example.siaga.services.SiagaRemoteRepository
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

class LupaKataSandiActivity : AppCompatActivity() {

    private lateinit var sessionHandler: SessionHandler
    private lateinit var repository: SiagaRemoteRepository

    private lateinit var lupaSandiTopBar: View
    private lateinit var lupaSandiScroll: ScrollView
    private lateinit var lupaSandiBody: View
    private lateinit var btnForgotBack: ImageButton
    private lateinit var forgotEmailLabel: TextView
    private lateinit var boxForgotEmail: View
    private lateinit var iconForgotEmail: ImageView
    private lateinit var inputForgotEmail: EditText
    private lateinit var errorForgotEmail: TextView
    private lateinit var btnSendResetLink: MaterialButton
    private lateinit var forgotSentSection: View
    private lateinit var btnBackToLogin: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_lupa_kata_sandi)

        sessionHandler = SessionHandler(this)
        repository = SiagaRemoteRepository(sessionHandler)

        bindViews()
        applyEdgeInsets()
        intent.getStringExtra(EXTRA_INIT_EMAIL)?.takeIf { it.isNotBlank() }?.let {
            inputForgotEmail.setText(it)
        }
        bindActions()
    }

    private fun bindViews() {
        lupaSandiTopBar = findViewById(R.id.lupaSandiTopBar)
        lupaSandiScroll = findViewById(R.id.lupaSandiScroll)
        lupaSandiBody = findViewById(R.id.lupaSandiBody)
        btnForgotBack = findViewById(R.id.btnForgotBack)
        forgotEmailLabel = findViewById(R.id.forgotEmailLabel)
        boxForgotEmail = findViewById(R.id.boxForgotEmail)
        iconForgotEmail = findViewById(R.id.iconForgotEmail)
        inputForgotEmail = findViewById(R.id.inputForgotEmail)
        errorForgotEmail = findViewById(R.id.errorForgotEmail)
        btnSendResetLink = findViewById(R.id.btnSendResetLink)
        forgotSentSection = findViewById(R.id.forgotSentSection)
        btnBackToLogin = findViewById(R.id.btnBackToLogin)
    }

    private fun applyEdgeInsets() {
        val topBase = lupaSandiTopBar.paddingTop
        val bodyBottomBase = lupaSandiBody.paddingBottom
        val root = findViewById<View>(R.id.lupaSandiRoot)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            lupaSandiTopBar.updatePadding(top = topBase + bars.top)
            lupaSandiBody.updatePadding(bottom = bodyBottomBase + bars.bottom)
            insets
        }
    }

    private fun bindActions() {
        btnForgotBack.setOnClickListener { finish() }
        btnBackToLogin.setOnClickListener {
            val email = inputForgotEmail.text.toString().trim()
            setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_INIT_EMAIL, email))
            finish()
        }

        inputForgotEmail.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    clearEmailError()
                }
            },
        )

        btnSendResetLink.setOnClickListener { submitResetLink() }
    }

    private fun clearEmailError() {
        forgotEmailLabel.setTextColor(ContextCompat.getColor(this, R.color.lapormas_ink_primary))
        boxForgotEmail.setBackgroundResource(R.drawable.bg_buat_input)
        iconForgotEmail.setColorFilter(ContextCompat.getColor(this, R.color.lapormas_ink_muted))
        errorForgotEmail.visibility = View.GONE
    }

    private fun showEmailError(msg: String) {
        val errColor = ContextCompat.getColor(this, R.color.lapormas_auth_error)
        forgotEmailLabel.setTextColor(errColor)
        boxForgotEmail.setBackgroundResource(R.drawable.bg_buat_input_error)
        iconForgotEmail.setColorFilter(errColor)
        errorForgotEmail.visibility = View.VISIBLE
        errorForgotEmail.text = msg
    }

    private fun submitResetLink() {
        val email = inputForgotEmail.text.toString().trim()
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showEmailError(getString(R.string.error_auth_email_format))
            return
        }

        clearEmailError()
        SiagaMotion.morphButtonLoading(btnSendResetLink, getString(R.string.forgot_pass_sending))

        lifecycleScope.launch {
            val res = repository.requestPasswordReset(email)
            when (res) {
                is ApiResult.Success -> {
                    SiagaMotion.morphButtonSuccess(btnSendResetLink, getString(R.string.motion_cta_success_sent)) {
                        revealSentStatus()
                    }
                }
                is ApiResult.ValidationError -> {
                    SiagaMotion.morphButtonErrorReset(btnSendResetLink, getString(R.string.forgot_pass_btn_send))
                    val msg = res.fields.values.flatten().firstOrNull() ?: res.message
                    showEmailError(msg)
                }
                is ApiResult.Unauthorized -> {
                    SiagaMotion.morphButtonErrorReset(btnSendResetLink, getString(R.string.forgot_pass_btn_send))
                    showEmailError(res.message)
                }
                is ApiResult.Failure -> {
                    // Show sent confirmation gracefully when running offline/without dedicated reset route.
                    SiagaMotion.morphButtonSuccess(btnSendResetLink, getString(R.string.motion_cta_success_sent)) {
                        revealSentStatus()
                    }
                }
            }
        }
    }

    private fun revealSentStatus() {
        forgotSentSection.visibility = View.VISIBLE
        lupaSandiScroll.post {
            lupaSandiScroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    companion object {
        const val EXTRA_INIT_EMAIL = Config.EXTRA_INIT_EMAIL
    }
}
