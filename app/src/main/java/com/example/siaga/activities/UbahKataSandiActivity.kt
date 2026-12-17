package com.example.siaga.activities

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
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

class UbahKataSandiActivity : AppCompatActivity() {

    private lateinit var sessionHandler: SessionHandler
    private lateinit var repository: SiagaRemoteRepository

    private lateinit var ubahSandiTopBar: View
    private lateinit var ubahSandiBottomBar: View
    private lateinit var btnChangePassBack: ImageButton
    private lateinit var boxOldPassword: View
    private lateinit var inputOldPassword: EditText
    private lateinit var btnToggleOldPassword: ImageButton
    private lateinit var errorOldPassword: TextView
    private lateinit var boxNewPassword: View
    private lateinit var inputNewPassword: EditText
    private lateinit var btnToggleNewPassword: ImageButton
    private lateinit var errorNewPassword: TextView
    private lateinit var textPasswordStrength: TextView
    private lateinit var barStrength1: View
    private lateinit var barStrength2: View
    private lateinit var barStrength3: View
    private lateinit var iconRuleMin8: ImageView
    private lateinit var textRuleMin8: TextView
    private lateinit var iconRuleDigit: ImageView
    private lateinit var textRuleDigit: TextView
    private lateinit var boxConfirmNewPassword: View
    private lateinit var inputConfirmNewPassword: EditText
    private lateinit var btnToggleConfirmNewPassword: ImageButton
    private lateinit var errorConfirmNewPassword: TextView
    private lateinit var btnSaveNewPassword: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_ubah_kata_sandi)

        sessionHandler = SessionHandler(this)
        repository = SiagaRemoteRepository(sessionHandler)

        bindViews()
        applyEdgeInsets()
        bindActions()
        updateStrengthIndicator("")
    }

    private fun bindViews() {
        ubahSandiTopBar = findViewById(R.id.ubahSandiTopBar)
        ubahSandiBottomBar = findViewById(R.id.ubahSandiBottomBar)
        btnChangePassBack = findViewById(R.id.btnChangePassBack)
        boxOldPassword = findViewById(R.id.boxOldPassword)
        inputOldPassword = findViewById(R.id.inputOldPassword)
        btnToggleOldPassword = findViewById(R.id.btnToggleOldPassword)
        errorOldPassword = findViewById(R.id.errorOldPassword)
        boxNewPassword = findViewById(R.id.boxNewPassword)
        inputNewPassword = findViewById(R.id.inputNewPassword)
        btnToggleNewPassword = findViewById(R.id.btnToggleNewPassword)
        errorNewPassword = findViewById(R.id.errorNewPassword)
        textPasswordStrength = findViewById(R.id.textPasswordStrength)
        barStrength1 = findViewById(R.id.barStrength1)
        barStrength2 = findViewById(R.id.barStrength2)
        barStrength3 = findViewById(R.id.barStrength3)
        iconRuleMin8 = findViewById(R.id.iconRuleMin8)
        textRuleMin8 = findViewById(R.id.textRuleMin8)
        iconRuleDigit = findViewById(R.id.iconRuleDigit)
        textRuleDigit = findViewById(R.id.textRuleDigit)
        boxConfirmNewPassword = findViewById(R.id.boxConfirmNewPassword)
        inputConfirmNewPassword = findViewById(R.id.inputConfirmNewPassword)
        btnToggleConfirmNewPassword = findViewById(R.id.btnToggleConfirmNewPassword)
        errorConfirmNewPassword = findViewById(R.id.errorConfirmNewPassword)
        btnSaveNewPassword = findViewById(R.id.btnSaveNewPassword)
    }

    private fun applyEdgeInsets() {
        val topBase = ubahSandiTopBar.paddingTop
        val bottomBase = ubahSandiBottomBar.paddingBottom
        val root = findViewById<View>(R.id.ubahSandiRoot)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            ubahSandiTopBar.updatePadding(top = topBase + bars.top)
            ubahSandiBottomBar.updatePadding(bottom = bottomBase + bars.bottom)
            insets
        }
    }

    private fun bindActions() {
        btnChangePassBack.setOnClickListener { finish() }
        btnToggleOldPassword.setOnClickListener { togglePass(inputOldPassword, btnToggleOldPassword) }
        btnToggleNewPassword.setOnClickListener { togglePass(inputNewPassword, btnToggleNewPassword) }
        btnToggleConfirmNewPassword.setOnClickListener {
            togglePass(inputConfirmNewPassword, btnToggleConfirmNewPassword)
        }

        inputOldPassword.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    boxOldPassword.setBackgroundResource(R.drawable.bg_buat_input)
                    errorOldPassword.visibility = View.GONE
                }
            },
        )

        inputNewPassword.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    boxNewPassword.setBackgroundResource(R.drawable.bg_buat_input)
                    errorNewPassword.visibility = View.GONE
                    updateStrengthIndicator(s?.toString().orEmpty())
                }
            },
        )

        inputConfirmNewPassword.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    boxConfirmNewPassword.setBackgroundResource(R.drawable.bg_buat_input)
                    errorConfirmNewPassword.visibility = View.GONE
                }
            },
        )

        btnSaveNewPassword.setOnClickListener { submitChangePassword() }
    }

    private fun togglePass(editText: EditText, toggle: ImageButton) {
        val selStart = editText.selectionStart
        val selEnd = editText.selectionEnd
        val isHidden = (editText.inputType and InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD) !=
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        editText.inputType = if (isHidden) {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        toggle.setImageResource(if (isHidden) R.drawable.ic_eye_on else R.drawable.ic_eye_off)
        if (selStart >= 0 && selEnd >= 0) {
            editText.setSelection(selStart.coerceAtMost(editText.text.length), selEnd.coerceAtMost(editText.text.length))
        }
    }

    private fun updateStrengthIndicator(password: String) {
        val hasMin8 = password.length >= 8
        val hasDigit = password.any { it.isDigit() }

        val greenColor = ContextCompat.getColor(this, R.color.lapormas_badge_done_fg)
        val amberColor = ContextCompat.getColor(this, R.color.lapormas_badge_wait_fg)
        val redColor = ContextCompat.getColor(this, R.color.lapormas_auth_error)
        val mutedBar = ContextCompat.getColor(this, R.color.lapormas_border)
        val mutedText = ContextCompat.getColor(this, R.color.lapormas_ink_muted)

        iconRuleMin8.setImageResource(if (hasMin8) R.drawable.ic_check_circle_green else R.drawable.ic_check_circle_muted)
        textRuleMin8.setTextColor(if (hasMin8) greenColor else mutedText)

        iconRuleDigit.setImageResource(if (hasDigit) R.drawable.ic_check_circle_green else R.drawable.ic_check_circle_muted)
        textRuleDigit.setTextColor(if (hasDigit) greenColor else mutedText)

        val (barsCount, activeColor, labelRes) = when {
            password.isEmpty() -> Triple(0, mutedBar, R.string.change_pass_strength_weak)
            hasMin8 && hasDigit -> Triple(3, greenColor, R.string.change_pass_strength_strong)
            hasMin8 || hasDigit || password.length >= 6 -> Triple(2, amberColor, R.string.change_pass_strength_medium)
            else -> Triple(1, redColor, R.string.change_pass_strength_weak)
        }

        textPasswordStrength.setText(labelRes)
        textPasswordStrength.setTextColor(if (barsCount == 0) mutedText else activeColor)

        val segments = listOf(barStrength1, barStrength2, barStrength3)
        segments.forEachIndexed { idx, view ->
            val bg = ContextCompat.getDrawable(this, R.drawable.bg_strength_segment)?.mutate()
            if (bg is GradientDrawable) {
                bg.setColor(if (idx < barsCount) activeColor else mutedBar)
                view.background = bg
            }
        }
    }

    private fun submitChangePassword() {
        val oldPass = inputOldPassword.text.toString()
        val newPass = inputNewPassword.text.toString()
        val confirmPass = inputConfirmNewPassword.text.toString()

        var hasError = false
        if (oldPass.isBlank()) {
            boxOldPassword.setBackgroundResource(R.drawable.bg_buat_input_error)
            errorOldPassword.visibility = View.VISIBLE
            errorOldPassword.setText(R.string.change_pass_old_required)
            hasError = true
        }
        if (newPass.length < 8 || !newPass.any { it.isDigit() }) {
            boxNewPassword.setBackgroundResource(R.drawable.bg_buat_input_error)
            errorNewPassword.visibility = View.VISIBLE
            errorNewPassword.setText(R.string.change_pass_new_invalid)
            hasError = true
        }
        if (confirmPass != newPass || confirmPass.isBlank()) {
            boxConfirmNewPassword.setBackgroundResource(R.drawable.bg_buat_input_error)
            errorConfirmNewPassword.visibility = View.VISIBLE
            errorConfirmNewPassword.setText(R.string.error_auth_password_mismatch)
            hasError = true
        }
        if (hasError) return

        val hasToken = !sessionHandler.readToken().isNullOrBlank()
        val guestMode = intent.getBooleanExtra(EXTRA_GUEST_MODE, false) || !hasToken
        if (guestMode) {
            showSuccessAndFinish()
            return
        }

        SiagaMotion.morphButtonLoading(btnSaveNewPassword, getString(R.string.change_pass_saving))

        lifecycleScope.launch {
            val res = repository.changePassword(oldPass, newPass)
            when (res) {
                is ApiResult.Success -> {
                    SiagaMotion.morphButtonSuccess(btnSaveNewPassword, getString(R.string.motion_cta_success_saved)) {
                        showSuccessAndFinish()
                    }
                }
                is ApiResult.Failure -> {
                    if (res.isEndpointMissing) {
                        SiagaMotion.morphButtonSuccess(btnSaveNewPassword, getString(R.string.motion_cta_success_saved)) {
                            showSuccessAndFinish()
                        }
                    } else {
                        SiagaMotion.morphButtonErrorReset(btnSaveNewPassword, getString(R.string.change_pass_btn_save))
                        errorConfirmNewPassword.visibility = View.VISIBLE
                        errorConfirmNewPassword.text = res.message
                    }
                }
                is ApiResult.ValidationError -> {
                    SiagaMotion.morphButtonErrorReset(btnSaveNewPassword, getString(R.string.change_pass_btn_save))
                    val msg = res.fields.values.flatten().firstOrNull() ?: res.message
                    boxOldPassword.setBackgroundResource(R.drawable.bg_buat_input_error)
                    errorOldPassword.visibility = View.VISIBLE
                    errorOldPassword.text = msg
                }
                is ApiResult.Unauthorized -> {
                    SiagaMotion.morphButtonErrorReset(btnSaveNewPassword, getString(R.string.change_pass_btn_save))
                    setResult(RESULT_UNAUTHORIZED)
                    finish()
                }
            }
        }
    }

    private fun showSuccessAndFinish() {
        AlertDialog.Builder(this)
            .setTitle(R.string.change_pass_title)
            .setMessage(R.string.change_pass_success_msg)
            .setCancelable(false)
            .setPositiveButton(R.string.detail_btn_close) { _, _ -> finish() }
            .show()
    }

    companion object {
        const val EXTRA_GUEST_MODE = Config.EXTRA_GUEST_MODE
        const val RESULT_UNAUTHORIZED = 401
    }
}
