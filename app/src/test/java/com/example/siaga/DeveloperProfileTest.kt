package com.example.siaga

import com.example.siaga.models.DeveloperCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeveloperProfileTest {

    @Test
    fun teamMembers_containsThreeMembersWithExactNamesAndRoles() {
        val members = DeveloperCatalog.teamMembers()
        assertEquals(3, members.size)

        assertEquals("Aidil Aifi Syahri", members[0].name)
        assertEquals("6304240024", members[0].nim)
        assertEquals("alfisyahrisecond@gmail.com", members[0].email)
        assertEquals("Frontend Developer", members[0].role)
        assertEquals(R.drawable.dev_aidil, members[0].photoRes)

        assertEquals("Zikri Yohanda Chairi", members[1].name)
        assertEquals("6304240015", members[1].nim)
        assertEquals("zikri052026@gmail.com", members[1].email)
        assertEquals("Backend Developer", members[1].role)
        assertEquals(R.drawable.dev_zikri, members[1].photoRes)

        assertEquals("Muhammad Firdaus", members[2].name)
        assertEquals("6304240018", members[2].nim)
        assertEquals("muhammadfirdausbks30@gmail.com", members[2].email)
        assertEquals("Documentation", members[2].role)
        assertEquals(R.drawable.dev_firdaus, members[2].photoRes)
    }

    @Test
    fun teamMembers_allProfilesHaveCompleteLinkedInFields() {
        val members = DeveloperCatalog.teamMembers()
        members.forEach { dev ->
            assertTrue("NIM missing for ${dev.name}", dev.nim.isNotBlank())
            assertTrue("Headline missing for ${dev.name}", dev.headline.isNotBlank())
            assertEquals(4, dev.responsibilities.size)
            assertTrue("About missing for ${dev.name}", dev.aboutSummary.isNotBlank())
            assertTrue("Skills missing for ${dev.name}", dev.skills.isNotEmpty())
            assertTrue("Education missing for ${dev.name}", dev.educationDegree.isNotBlank())
            assertTrue("Achievements missing for ${dev.name}", dev.achievements.isNotEmpty())
            assertTrue("Projects missing for ${dev.name}", dev.projects.isNotEmpty())
            assertTrue("Career objective missing for ${dev.name}", dev.careerObjective.isNotBlank())
            assertTrue("Email invalid for ${dev.name}", dev.email.contains("@"))
        }
    }

    @Test
    fun findById_returnsExpectedDeveloperOrNull() {
        assertNotNull(DeveloperCatalog.findById(DeveloperCatalog.ID_AIDIL))
        assertNotNull(DeveloperCatalog.findById(DeveloperCatalog.ID_ZIKRI))
        assertNotNull(DeveloperCatalog.findById(DeveloperCatalog.ID_FIRDAUS))
        assertNull(DeveloperCatalog.findById("unknown"))
        assertNull(DeveloperCatalog.findById(null))
    }
}
