package com.istiqamah.family.data

import com.istiqamah.family.di.FileSettingsStore
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KidModeLockTest {
    @Test fun fileStoreRoundTripsAcrossInstances() {
        val file = Files.createTempDirectory("settings").resolve("settings.properties").toFile()
        FileSettingsStore(file).putLong("k", 42)
        val reopened = FileSettingsStore(file)
        assertEquals(42, reopened.getLong("k"), "survives a new instance, as after a restart")
        reopened.remove("k")
        assertNull(FileSettingsStore(file).getLong("k"))
        assertNull(FileSettingsStore(file).getLong("missing"))
    }

    @Test fun lockedChildWhoExistsReopensInKidMode() = runTest {
        val lock = KidModeLock(InMemorySettingsStore())
        lock.enter(7)
        assertEquals(7, lock.startChild { it == 7L })
        assertEquals(7, lock.lockedChildId, "still locked until the PIN")
    }

    @Test fun missingChildOpensTheDashboardAndClearsTheLock() = runTest {
        val lock = KidModeLock(InMemorySettingsStore())
        lock.enter(7)
        assertNull(lock.startChild { false })
        assertNull(lock.lockedChildId)
    }

    @Test fun noLockOpensTheDashboard() = runTest {
        assertNull(KidModeLock(InMemorySettingsStore()).startChild { true })
    }

    @Test fun leavingWithThePinClearsTheLock() = runTest {
        val lock = KidModeLock(InMemorySettingsStore())
        lock.enter(3)
        lock.leave()
        assertNull(lock.startChild { true })
    }
}
