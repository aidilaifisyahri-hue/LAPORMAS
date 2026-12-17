package com.example.siaga.activities

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.siaga.BuildConfig
import com.example.siaga.R
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.helpers.readAppVersionName
import com.example.siaga.models.DeveloperCatalog
import com.example.siaga.models.DeveloperProfile
import com.google.android.material.button.MaterialButton
import kotlin.math.roundToInt

/**
 * Halaman About & Tim Pengembang LAPORMAS (SIAGA).
 * Menampilkan daftar anggota tim developer beserta tanggung jawab utama dan ringkasan aplikasi.
 * Setiap kartu anggota dapat diketuk untuk membuka profil lengkap bergaya LinkedIn.
 */
class AboutActivity : AppCompatActivity() {

    private lateinit var rootView: View
    private lateinit var topBar: View
    private lateinit var scrollView: View
    private lateinit var btnBack: ImageButton
    private lateinit var countPill: TextView
    private lateinit var teamContainer: LinearLayout
    private lateinit var appInfoCard: View
    private lateinit var versionPill: TextView

    private lateinit var sessionHandler: SessionHandler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_about)

        sessionHandler = SessionHandler(this)
        bindViews()
        applyWindowInsets()
        bindTeamMembers()
        bindAppInfo()
        setupListeners()
    }

    private fun bindViews() {
        rootView = findViewById(R.id.aboutRoot)
        topBar = findViewById(R.id.aboutTopBar)
        scrollView = findViewById(R.id.aboutScroll)
        btnBack = findViewById(R.id.btnAboutBack)
        countPill = findViewById(R.id.aboutTeamCountPill)
        teamContainer = findViewById(R.id.aboutTeamContainer)
        appInfoCard = findViewById(R.id.aboutAppInfoCard)
        versionPill = findViewById(R.id.aboutVersionPill)
    }

    private fun applyWindowInsets() {
        val topBaseLeft = topBar.paddingLeft
        val topBaseTop = topBar.paddingTop
        val topBaseRight = topBar.paddingRight
        val topBaseBottom = topBar.paddingBottom

        val scrollBaseLeft = scrollView.paddingLeft
        val scrollBaseTop = scrollView.paddingTop
        val scrollBaseRight = scrollView.paddingRight
        val scrollBaseBottom = scrollView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.updatePadding(
                left = topBaseLeft + bars.left,
                top = topBaseTop + bars.top,
                right = topBaseRight + bars.right,
                bottom = topBaseBottom,
            )
            scrollView.updatePadding(
                left = scrollBaseLeft + bars.left,
                top = scrollBaseTop,
                right = scrollBaseRight + bars.right,
                bottom = scrollBaseBottom + bars.bottom,
            )
            insets
        }
    }

    private fun bindTeamMembers() {
        val members = DeveloperCatalog.teamMembers()
        countPill.text = getString(R.string.about_team_count_format, members.size)
        teamContainer.removeAllViews()

        val inflater = LayoutInflater.from(this)
        members.forEach { member ->
            val card = inflater.inflate(R.layout.item_developer_member_card, teamContainer, false)
            val avatar = card.findViewById<ImageView>(R.id.devCardAvatar)
            val nameText = card.findViewById<TextView>(R.id.devCardName)
            val nimText = card.findViewById<TextView>(R.id.devCardNim)
            val roleText = card.findViewById<TextView>(R.id.devCardRole)
            val respContainer = card.findViewById<LinearLayout>(R.id.devCardRespContainer)

            avatar.setImageResource(member.photoRes)
            avatar.contentDescription = member.name
            val transitionName = "shared_dev_avatar_${member.id}"
            ViewCompat.setTransitionName(avatar, transitionName)

            nameText.text = member.name
            nimText.text = getString(R.string.about_nim_format, member.nim)
            roleText.text = member.role

            populateResponsibilities(respContainer, member.responsibilities)

            card.contentDescription = getString(
                R.string.about_card_open_profile_cd,
                member.name,
                member.role,
            )
            card.setOnClickListener {
                SiagaMotion.springPop(card)
                openDeveloperProfile(member, avatar, transitionName)
            }
            teamContainer.addView(card)
        }

        SiagaMotion.staggerRevealChildren(teamContainer)
    }

    private fun populateResponsibilities(container: LinearLayout, items: List<String>) {
        container.removeAllViews()
        val dp = resources.displayMetrics.density
        val dotSize = (6 * dp).roundToInt()
        val dotTopMargin = (6 * dp).roundToInt()
        val textGap = (10 * dp).roundToInt()
        val rowBottom = (5 * dp).roundToInt()

        items.forEachIndexed { index, text ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = if (index < items.lastIndex) rowBottom else 0
                }
            }

            val dot = View(this).apply {
                setBackgroundResource(R.drawable.bg_about_dot_blue)
                layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                    topMargin = dotTopMargin
                }
            }

            val label = TextView(this).apply {
                this.text = text
                textSize = 13f
                setTextColor(0xFF334155.toInt())
                setLineSpacing(2 * dp, 1f)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f,
                ).apply {
                    marginStart = textGap
                }
            }

            row.addView(dot)
            row.addView(label)
            container.addView(row)
        }
    }

    private fun bindAppInfo() {
        val versionName = readAppVersionName(this, BuildConfig.VERSION_NAME)
        versionPill.text = getString(
            R.string.about_app_version_format,
            versionName,
            BuildConfig.VERSION_CODE,
        )
    }

    private fun setupListeners() {
        btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        appInfoCard.setOnClickListener { openServerAndAppDialog() }
    }

    private fun openDeveloperProfile(
        member: DeveloperProfile,
        avatarView: View,
        transitionName: String,
    ) {
        val intent = Intent(this, DeveloperProfileActivity::class.java).apply {
            putExtra(Config.EXTRA_DEVELOPER_PROFILE, member)
        }
        SiagaMotion.launchWithSharedElement(this, intent, avatarView, transitionName)
    }

    private fun openServerAndAppDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_profil_tentang, null)
        val roleText = view.findViewById<TextView>(R.id.dialogAboutRole)
        val versionText = view.findViewById<TextView>(R.id.dialogAboutVersion)
        val adminCard = view.findViewById<View>(R.id.dialogAdminToolsCard)
        val btnCats = view.findViewById<MaterialButton>(R.id.dialogBtnManageCategories)
        val btnUsers = view.findViewById<MaterialButton>(R.id.dialogBtnManageUsers)
        val urlInput = view.findViewById<EditText>(R.id.dialogServerUrlInput)
        val urlStatus = view.findViewById<TextView>(R.id.dialogServerStatus)
        val btnSaveUrl = view.findViewById<MaterialButton>(R.id.dialogSaveServerButton)

        val isGuest = intent.getBooleanExtra(Config.EXTRA_GUEST_MODE, true) ||
            sessionHandler.readToken().isNullOrBlank()
        val profile = sessionHandler.readUserProfile()
        roleText.text = if (isGuest) "tamu" else (profile?.peran ?: "masyarakat")
        versionText.text = getString(
            R.string.splash_version_format,
            readAppVersionName(this, BuildConfig.VERSION_NAME),
        )
        val isAdmin = !isGuest && profile?.peran?.equals("admin", ignoreCase = true) == true
        adminCard.visibility = if (isAdmin) View.VISIBLE else View.GONE
        urlInput.setText(sessionHandler.readBaseUrl())

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.profil_menu_about)
            .setView(view)
            .setPositiveButton(R.string.detail_btn_close, null)
            .create()

        btnCats.setOnClickListener {
            dialog.dismiss()
            setResult(RESULT_OK, Intent().putExtra(Config.EXTRA_ABOUT_ADMIN_ACTION, ADMIN_ACTION_CATEGORIES))
            finish()
        }
        btnUsers.setOnClickListener {
            dialog.dismiss()
            setResult(RESULT_OK, Intent().putExtra(Config.EXTRA_ABOUT_ADMIN_ACTION, ADMIN_ACTION_USERS))
            finish()
        }
        btnSaveUrl.setOnClickListener {
            val saved = sessionHandler.saveBaseUrl(urlInput.text.toString())
            urlInput.setText(saved)
            urlStatus.visibility = View.VISIBLE
            urlStatus.text = getString(R.string.profile_server_saved, saved)
            setResult(RESULT_OK)
        }
        dialog.show()
    }

    companion object {
        const val ADMIN_ACTION_CATEGORIES = "categories"
        const val ADMIN_ACTION_USERS = "users"
    }
}
