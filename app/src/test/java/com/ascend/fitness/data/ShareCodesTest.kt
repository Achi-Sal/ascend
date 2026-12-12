package com.ascend.fitness.data

import com.ascend.fitness.data.db.ProfileEntity
import com.ascend.fitness.data.friends.CloudConfig
import com.ascend.fitness.data.friends.HunterSnapshot
import com.ascend.fitness.data.friends.ShareCodes
import com.ascend.fitness.domain.ExerciseCatalog
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.ProgressEngine
import com.ascend.fitness.domain.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareCodesTest {
    private fun snapshot(): HunterSnapshot {
        val profile = ProfileEntity(name = "Jin", hunterId = "AB12-CD34", bodyweightKg = 80.0, useLbs = false, equipment = "", createdAt = 0)
        val p = ProgressEngine.compute(TestData.history(), ExerciseCatalog.Default, now = TestData.now, zone = TestData.zone)
        return HunterSnapshot.from(profile, p, ExerciseCatalog.Default, TestData.now)
    }

    @Test fun cardRoundTripsInsideSurroundingText() {
        val s = snapshot()
        val code = ShareCodes.encodeCard(s)
        assertTrue(code.startsWith(ShareCodes.CARD_PREFIX))
        val decoded = ShareCodes.decodeCard("Hey, add me!\n\n$code\n\nsee you at the gym")
        assertEquals(s, decoded)
        assertEquals(s.tierOf(Muscle.CHEST), decoded!!.tierOf(Muscle.CHEST))
        assertTrue("card should stay shareable in a chat message", code.length < 1500)
    }

    @Test fun guildInviteRoundTrips() {
        val c = CloudConfig("AIzaFakeKey", "1:123:android:abc", "my-guild")
        assertEquals(c, ShareCodes.decodeGuild("join: " + ShareCodes.encodeGuild(c)))
    }

    @Test fun garbageIsRejected() {
        assertNull(ShareCodes.decodeCard("hello"))
        assertNull(ShareCodes.decodeCard(ShareCodes.CARD_PREFIX + "!!!notbase64"))
        assertNull(ShareCodes.decodeGuild(ShareCodes.CARD_PREFIX + "abc"))
    }

    @Test fun hunterIds() {
        repeat(50) {
            val id = HunterIds.generate()
            assertTrue(id, Regex("[0-9A-HJKMNP-TV-Z]{4}-[0-9A-HJKMNP-TV-Z]{4}").matches(id))
            assertEquals(id, HunterIds.normalize(id.lowercase().replace("-", " ")))
        }
        assertEquals("AB10-CD11", HunterIds.normalize("abio cdil"))
    }
}
