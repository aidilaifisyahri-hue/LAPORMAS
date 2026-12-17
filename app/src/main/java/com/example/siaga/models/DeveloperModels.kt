package com.example.siaga.models

import androidx.annotation.DrawableRes
import com.example.siaga.R
import java.io.Serializable

data class DeveloperProject(
    val title: String,
    val bullets: List<String>,
) : Serializable

data class DeveloperProfile(
    val id: String,
    val name: String,
    val nim: String,
    val role: String,
    @param:DrawableRes val photoRes: Int,
    val headline: String,
    val educationDegree: String,
    val educationInstitution: String,
    val educationPeriod: String,
    val location: String,
    val email: String,
    val responsibilities: List<String>,
    val aboutSummary: String,
    val skills: List<String>,
    val achievements: List<String>,
    val projects: List<DeveloperProject>,
    val careerObjective: String,
) : Serializable

/**
 * Static catalog of the LAPORMAS (SIAGA) development team shown in [com.example.siaga.activities.AboutActivity]
 * and expanded inside [com.example.siaga.activities.DeveloperProfileActivity].
 */
object DeveloperCatalog {

    const val ID_AIDIL = "aidil"
    const val ID_ZIKRI = "zikri"
    const val ID_FIRDAUS = "firdaus"

    fun teamMembers(): List<DeveloperProfile> = listOf(
        DeveloperProfile(
            id = ID_AIDIL,
            name = "Aidil Aifi Syahri",
            nim = "6304240024",
            role = "Frontend Developer",
            photoRes = R.drawable.dev_aidil,
            headline = "Frontend Developer | Android Kotlin & UI/UX Engineer | Mahasiswa Rekayasa Perangkat Lunak",
            educationDegree = "D4 Rekayasa Perangkat Lunak",
            educationInstitution = "Politeknik Negeri Bengkalis",
            educationPeriod = "2024 - 2028",
            location = "Bengkalis, Riau, Indonesia",
            email = "alfisyahrisecond@gmail.com",
            responsibilities = listOf(
                "Mengembangkan tampilan antarmuka aplikasi.",
                "Membuat komponen UI/UX.",
                "Mengimplementasikan navigasi aplikasi.",
                "Mengintegrasikan tampilan frontend dengan API backend.",
            ),
            aboutSummary = "Saya merupakan mahasiswa Rekayasa Perangkat Lunak yang berfokus pada pengembangan antarmuka Android menggunakan Kotlin dan XML. Pada proyek LAPORMAS (SIAGA), saya berfokus menerjemahkan desain UI/UX menjadi tampilan yang responsif, konsisten, dan mudah digunakan masyarakat saat melaporkan kejadian darurat.",
            skills = listOf(
                "Kotlin & Android SDK",
                "XML Material Design 3",
                "Retrofit Client Integration",
                "UI/UX Prototyping",
                "Custom Views & Animation",
                "Problem Solving",
                "Teamwork",
            ),
            achievements = listOf(
                "Merancang dan mengimplementasikan seluruh layar utama aplikasi LAPORMAS",
                "Menerapkan komponen peta interaktif, dashboard cuaca BMKG, dan alur pelaporan",
                "Berperan aktif dalam kolaborasi pengembangan aplikasi berbasis mobile",
            ),
            projects = listOf(
                DeveloperProject(
                    title = "Aplikasi Android LAPORMAS (SIAGA)",
                    bullets = listOf(
                        "Membangun antarmuka dashboard, form pelaporan bencana, dan halaman detail",
                        "Mengintegrasikan data real-time dari Laravel REST API dan layanan publik BMKG",
                    ),
                ),
                DeveloperProject(
                    title = "Peta Pemantauan Kejadian & Evakuasi",
                    bullets = listOf(
                        "Mengembangkan tab peta Kejadian, Riwayat, dan Wilayah Rawan dalam satu layar",
                        "Menghadirkan transisi animasi halus dan aksesibilitas antarmuka mobile",
                    ),
                ),
            ),
            careerObjective = "Berperan sebagai Mobile & Frontend Developer yang mampu menghadirkan produk digital yang andal, mudah digunakan, serta berdampak positif bagi keselamatan masyarakat.",
        ),
        DeveloperProfile(
            id = ID_ZIKRI,
            name = "Zikri Yohanda Chairi",
            nim = "6304240015",
            role = "Backend Developer",
            photoRes = R.drawable.dev_zikri,
            headline = "Backend Developer | Laravel REST API & MySQL Engineer | Mahasiswa Rekayasa Perangkat Lunak",
            educationDegree = "D4 Rekayasa Perangkat Lunak",
            educationInstitution = "Politeknik Negeri Bengkalis",
            educationPeriod = "2024 - 2028",
            location = "Bengkalis, Riau, Indonesia",
            email = "zikri052026@gmail.com",
            responsibilities = listOf(
                "Mengembangkan backend menggunakan Laravel.",
                "Mengelola API aplikasi.",
                "Mengembangkan integrasi database MySQL.",
                "Mengelola autentikasi dan pengolahan data aplikasi.",
            ),
            aboutSummary = "Saya berfokus pada perancangan arsitektur backend, pengelolaan database relasional MySQL, dan pembangunan RESTful API menggunakan Laravel. Pada proyek LAPORMAS (SIAGA), saya memastikan pertukaran data laporan masyarakat, autentikasi Sanctum, dan sinkronisasi informasi bencana berjalan aman serta efisien.",
            skills = listOf(
                "Laravel & PHP",
                "RESTful API Design",
                "MySQL Database",
                "Laravel Sanctum Auth",
                "Server & Network Integration",
                "Problem Solving",
                "Backend Architecture",
            ),
            achievements = listOf(
                "Membangun REST API Laravel terintegrasi penuh dengan aplikasi Android LAPORMAS",
                "Merancang skema database pengaduan, wilayah rawan, rute evakuasi, dan peringatan dini",
                "Mengimplementasikan autentikasi berbasis token serta manajemen unggah media",
            ),
            projects = listOf(
                DeveloperProject(
                    title = "Backend REST API LAPORMAS (Laravel & MySQL)",
                    bullets = listOf(
                        "Mengembangkan endpoint autentikasi, CRUD laporan warga, dan panel verifikasi admin",
                        "Mengoptimalkan query database MySQL untuk daftar kejadian dan pemetaan koordinat",
                    ),
                ),
                DeveloperProject(
                    title = "Layanan Sinkronisasi Data Bencana",
                    bullets = listOf(
                        "Menyediakan endpoint peta kejadian, riwayat bencana, dan wilayah rawan",
                        "Mendukung integrasi unggah foto dokumentasi secara multi-part",
                    ),
                ),
            ),
            careerObjective = "Berkarier sebagai Backend Developer yang merancang layanan server berkinerja tinggi, aman, dan mudah dipelihara untuk mendukung aplikasi skala publik.",
        ),
        DeveloperProfile(
            id = ID_FIRDAUS,
            name = "Muhammad Firdaus",
            nim = "6304240018",
            role = "Documentation",
            photoRes = R.drawable.dev_firdaus,
            headline = "Technical Documentation & Quality Assurance | Mahasiswa Rekayasa Perangkat Lunak",
            educationDegree = "D4 Rekayasa Perangkat Lunak",
            educationInstitution = "Politeknik Negeri Bengkalis",
            educationPeriod = "2024 - 2028",
            location = "Bengkalis, Riau, Indonesia",
            email = "muhammadfirdausbks30@gmail.com",
            responsibilities = listOf(
                "Menyusun dokumentasi pengembangan aplikasi.",
                "Membuat dokumentasi fitur dan sistem.",
                "Mendokumentasikan proses pengujian.",
                "Menyusun laporan dan kebutuhan dokumentasi proyek.",
            ),
            aboutSummary = "Saya bertanggung jawab atas penyusunan dokumentasi teknis, pemetaan kebutuhan fungsional, serta pencatatan skenario pengujian pada proyek LAPORMAS (SIAGA). Dokumentasi yang terstruktur membantu seluruh tim pengembang dan pengguna memahami alur aplikasi dengan jelas dan akurat.",
            skills = listOf(
                "Technical Documentation",
                "System Analysis & UML",
                "API & User Manual",
                "Software Testing & QA",
                "Microsoft Office & Excel",
                "Problem Solving",
                "Communication Skills",
            ),
            achievements = listOf(
                "Menyusun dokumen arsitektur, alur pengguna, dan panduan integrasi REST API LAPORMAS",
                "Mendokumentasikan hasil pengujian endpoint backend dan verifikasi fitur mobile",
                "Berperan aktif dalam koordinasi kebutuhan proyek serta pelaporan akhir tim",
            ),
            projects = listOf(
                DeveloperProject(
                    title = "Dokumentasi Teknis & Panduan LAPORMAS",
                    bullets = listOf(
                        "Menyusun spesifikasi fitur aplikasi, struktur database, dan diagram alur kerja",
                        "Membuat panduan penggunaan aplikasi bagi masyarakat dan admin",
                    ),
                ),
                DeveloperProject(
                    title = "Dokumentasi Pengujian & Verifikasi Sistem",
                    bullets = listOf(
                        "Menyusun skenario uji fungsional halaman login, laporan, peta, dan peringatan dini",
                        "Merekam temuan uji perangkat fisik serta memverifikasi perbaikan tim",
                    ),
                ),
            ),
            careerObjective = "Mengembangkan karier di bidang Systems Analysis dan Quality Assurance untuk memastikan setiap sistem terdokumentasi rapi, teruji menyeluruh, dan memenuhi kebutuhan pengguna.",
        ),
    )

    fun findById(id: String?): DeveloperProfile? {
        if (id.isNullOrBlank()) return null
        return teamMembers().firstOrNull { it.id == id }
    }
}
