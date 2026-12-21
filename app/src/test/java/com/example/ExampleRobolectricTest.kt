package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.TimelineProject
import com.example.data.db.MeyClipDatabase
import com.example.data.db.ProjectRepository
import com.example.engine.meyclip.KhmerWordSegmenter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app brand and version match MEY-CLIP 1_3_0`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MEY-CLIP", appName)
        assertEquals("1.3.0", BuildConfig.VERSION_NAME)
    }

    @Test
    fun `offline icu khmer segmenter splits unspaced khmer sentences into words`() {
        val words = KhmerWordSegmenter.segmentWords("តើអ្នកធ្លាប់គិតទេ? ផែនដីវិលជុំវិញព្រះអាទិត្យ។")
        assertTrue("Expected segmented Khmer words >= 4, got ${words.size}", words.size >= 4)
        assertTrue(words.all { it.isNotBlank() })
    }

    @Test
    fun `room project database seeds duplicates and deletes offline projects`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MeyClipDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ProjectRepository(db.projectDao())
            repo.ensureSeedProjects()
            val seeded = repo.projects.first()
            assertEquals(2, seeded.size)

            val custom = TimelineProject(id = "test_proj_1", title = "សាកល្បង MEY-CLIP", slug = "test-1")
            repo.saveProject(custom)
            assertEquals(3, repo.projects.first().size)

            val copy = repo.duplicateProject("test_proj_1")
            assertNotNull(copy)
            assertTrue(repo.projects.first().any { it.id == copy!!.id })

            repo.deleteProject("test_proj_1")
            assertEquals(3, repo.projects.first().size)
        } finally {
            db.close()
        }
    }
}
