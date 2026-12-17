package com.example.siaga.activities

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.siaga.R
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.DeveloperCatalog
import com.example.siaga.models.DeveloperProfile
import com.example.siaga.models.DeveloperProject
import com.google.android.material.chip.ChipGroup
import kotlin.math.roundToInt

/**
 * Halaman Profil Pengembang bergaya LinkedIn yang menampilkan detail lengkap
 * salah satu anggota tim LAPORMAS (banner teknologi, foto profil bulat, bio,
 * keahlian, pendidikan, pencapaian, proyek, tujuan karier, dan info kontak).
 */
class DeveloperProfileActivity : AppCompatActivity() {

    private lateinit var rootView: View
    private lateinit var topBar: View
    private lateinit var scrollView: View
    private lateinit var contentContainer: LinearLayout
    private lateinit var btnBack: ImageButton

    private lateinit var avatarImage: ImageView
    private lateinit var nameText: TextView
    private lateinit var headlineText: TextView
    private lateinit var headerEduText: TextView
    private lateinit var headerLocText: TextView
    private lateinit var headerEmailRow: View
    private lateinit var headerEmailText: TextView

    private lateinit var aboutBodyText: TextView
    private lateinit var skillsChipGroup: ChipGroup
    private lateinit var eduDegreeText: TextView
    private lateinit var eduInstitutionText: TextView
    private lateinit var eduPeriodText: TextView
    private lateinit var achievementsContainer: LinearLayout
    private lateinit var projectsContainer: LinearLayout
    private lateinit var careerObjectiveText: TextView
    private lateinit var contactEmailRow: View
    private lateinit var contactEmailText: TextView
    private lateinit var contactLocText: TextView

    private lateinit var developer: DeveloperProfile

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_developer_profile)

        developer = readDeveloperExtra()
        bindViews()
        applyWindowInsets()
        bindDeveloperData()
        setupListeners()
    }

    private fun readDeveloperExtra(): DeveloperProfile {
        val extra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(Config.EXTRA_DEVELOPER_PROFILE, DeveloperProfile::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra(Config.EXTRA_DEVELOPER_PROFILE) as? DeveloperProfile
        }
        return extra ?: DeveloperCatalog.teamMembers().first()
    }

    private fun bindViews() {
        rootView = findViewById(R.id.devProfileRoot)
        topBar = findViewById(R.id.devProfileTopBar)
        scrollView = findViewById(R.id.devProfileScroll)
        contentContainer = findViewById(R.id.devProfileContent)
        btnBack = findViewById(R.id.btnDevProfileBack)

        avatarImage = findViewById(R.id.devProfileAvatar)
        nameText = findViewById(R.id.devProfileName)
        headlineText = findViewById(R.id.devProfileHeadline)
        headerEduText = findViewById(R.id.devHeaderEducation)
        headerLocText = findViewById(R.id.devHeaderLocation)
        headerEmailRow = findViewById(R.id.devHeaderEmailRow)
        headerEmailText = findViewById(R.id.devHeaderEmail)

        aboutBodyText = findViewById(R.id.devAboutBody)
        skillsChipGroup = findViewById(R.id.devSkillsChipGroup)
        eduDegreeText = findViewById(R.id.devEduDegree)
        eduInstitutionText = findViewById(R.id.devEduInstitution)
        eduPeriodText = findViewById(R.id.devEduPeriod)
        achievementsContainer = findViewById(R.id.devAchievementsContainer)
        projectsContainer = findViewById(R.id.devProjectsContainer)
        careerObjectiveText = findViewById(R.id.devCareerObjective)
        contactEmailRow = findViewById(R.id.devContactEmailRow)
        contactEmailText = findViewById(R.id.devContactEmail)
        contactLocText = findViewById(R.id.devContactLocation)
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

    private fun bindDeveloperData() {
        SiagaMotion.bindIncomingSharedElement(this, avatarImage)
        avatarImage.setImageResource(developer.photoRes)
        avatarImage.contentDescription = developer.name

        nameText.text = developer.name
        headlineText.text = developer.headline
        headerEduText.text = "${developer.educationDegree} · ${developer.educationInstitution} (${developer.educationPeriod})"
        headerLocText.text = developer.location
        headerEmailText.text = developer.email

        aboutBodyText.text = developer.aboutSummary

        eduDegreeText.text = developer.educationDegree
        eduInstitutionText.text = developer.educationInstitution
        eduPeriodText.text = developer.educationPeriod

        populateSkills(developer.skills)
        populateAchievements(developer.achievements)
        populateProjects(developer.projects)

        careerObjectiveText.text = developer.careerObjective
        contactEmailText.text = developer.email
        contactLocText.text = developer.location

        headerEmailRow.contentDescription = getString(R.string.dev_profile_email_open_cd, developer.email)
        contactEmailRow.contentDescription = getString(R.string.dev_profile_email_open_cd, developer.email)

        SiagaMotion.staggerRevealChildren(contentContainer)
    }

    private fun populateSkills(skills: List<String>) {
        skillsChipGroup.removeAllViews()
        val dp = resources.displayMetrics.density
        val padH = (12 * dp).roundToInt()
        val padV = (7 * dp).roundToInt()

        skills.forEach { skill ->
            val badge = TextView(this).apply {
                text = skill
                textSize = 12.5f
                setTextColor(0xFF1E293B.toInt())
                setBackgroundResource(R.drawable.bg_dev_skill_chip)
                setPadding(padH, padV, padH, padV)
            }
            skillsChipGroup.addView(badge)
        }
    }

    private fun populateAchievements(items: List<String>) {
        achievementsContainer.removeAllViews()
        val dp = resources.displayMetrics.density
        val iconSize = (18 * dp).roundToInt()
        val rowBottom = (10 * dp).roundToInt()

        items.forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = if (index < items.lastIndex) rowBottom else 0
                }
            }

            val icon = ImageView(this).apply {
                setImageResource(R.drawable.ic_dev_check_badge)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                    topMargin = (2 * dp).roundToInt()
                }
            }

            val label = TextView(this).apply {
                text = item
                textSize = 13.5f
                setTextColor(0xFF334155.toInt())
                setLineSpacing(2 * dp, 1f)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f,
                ).apply {
                    marginStart = (10 * dp).roundToInt()
                }
            }

            row.addView(icon)
            row.addView(label)
            achievementsContainer.addView(row)
        }
    }

    private fun populateProjects(projects: List<DeveloperProject>) {
        projectsContainer.removeAllViews()
        val dp = resources.displayMetrics.density
        val dotSize = (5 * dp).roundToInt()

        projects.forEachIndexed { pIndex, project ->
            val projectBlock = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = if (pIndex < projects.lastIndex) (14 * dp).roundToInt() else 0
                }
            }

            val titleView = TextView(this).apply {
                text = project.title
                textSize = 14f
                setTextColor(0xFF111827.toInt())
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            projectBlock.addView(titleView)

            project.bullets.forEach { bullet ->
                val bulletRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply {
                        topMargin = (5 * dp).roundToInt()
                        marginStart = (4 * dp).roundToInt()
                    }
                }

                val dot = View(this).apply {
                    setBackgroundResource(R.drawable.bg_about_dot_blue)
                    layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                        topMargin = (7 * dp).roundToInt()
                    }
                }

                val bulletText = TextView(this).apply {
                    text = bullet
                    textSize = 13f
                    setTextColor(0xFF334155.toInt())
                    setLineSpacing(2 * dp, 1f)
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f,
                    ).apply {
                        marginStart = (9 * dp).roundToInt()
                    }
                }

                bulletRow.addView(dot)
                bulletRow.addView(bulletText)
                projectBlock.addView(bulletRow)
            }

            projectsContainer.addView(projectBlock)
        }
    }

    private fun setupListeners() {
        btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        val openEmail = View.OnClickListener { composeEmail(developer.email) }
        headerEmailRow.setOnClickListener(openEmail)
        contactEmailRow.setOnClickListener(openEmail)
    }

    private fun composeEmail(address: String) {
        if (address.isBlank()) return
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$address")
            putExtra(Intent.EXTRA_SUBJECT, "LAPORMAS - Halo ${developer.name}")
        }
        try {
            startActivity(emailIntent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.dev_profile_no_email_client, Toast.LENGTH_SHORT).show()
        }
    }
}
