package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.DeedDraft
import com.istiqamah.family.domain.DuaStage
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.ReminderSettings
import com.istiqamah.family.domain.TipFrequency
import com.istiqamah.family.domain.TipTime
import com.istiqamah.family.domain.RewardDraft
import com.istiqamah.family.domain.RewardScope
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.SalahStepStage
import com.istiqamah.family.domain.SeerahStep
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.prayer.Cities
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class BackupRepositoryTest {
    private val clock = object : Clock {
        override fun now(): Instant = Instant.parse("2026-12-20T14:00:00Z")
    }
    private val utc = { TimeZone.UTC }

    /** One phone: a database and the small settings store. */
    private inner class Phone {
        val db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        val store = InMemorySettingsStore()
        val family = FamilyRepository(db, clock, utc)
        val reminders = ReminderSettingsRepository(store)
        val seen = GardenSeenStore(store)
        val support = SupportRepository(store, NoSupportStore(), clock)
        val coaching = CoachingRepository(store, clock = clock, timeZone = utc)
        val backups = BackupRepository(db, reminders, seen, support, store, clock, utc, coaching = coaching)
    }

    private val phones = mutableListOf<Phone>()
    private fun phone() = Phone().also { phones += it }

    @AfterTest fun tearDown() = phones.forEach { it.db.close() }

    private suspend fun Phone.setUp(vararg names: String, pin: String = "1234") = family.completeSetup(
        pin,
        Cities.all.first { it.name == "London" },
        names.map { ChildDraft(it, Avatar.STAR, birthYear = 2015) },
    )

    /** A family with at least one row in every table. */
    private suspend fun fullPhone(): Phone = phone().apply {
        setUp("Ali", "Maryam")
        val (ali, maryam) = db.childDao().getAll().map { it.id }
        family.updateChild(maryam, ChildDraft("Maryam", Avatar.FLOWER, birthYear = 2021))
        family.changeStarRules(StarRules(prayed = 20, dailyCap = 100))
        Prayer.entries.forEach { family.logSalah(ali, it, SalahStatus.PRAYED, LoggedBy.PARENT) }
        val quran = QuranRepository(db, clock, utc)
        quran.startRange(ali, 114, 1, 6)
        quran.logHifzPractice(ali)
        quran.saveTeacherNote(ali, "Slow down on “ayah 3”, \"well done\"")
        SeerahRepository(db, SeerahContent { SeerahFixtures.JSON }, clock, utc).markStep(ali, 1, SeerahStep.HEARD)
        GoodDeedRepository(db, clock, utc).run {
            add(ali, DeedDraft("Salam", "👋"))
            tick(ali, db.goodDeedDao().deeds(ali).single().id)
        }
        db.duaDao().upsert(com.istiqamah.family.data.db.DuaProgressEntity(ali, "eating", DuaStage.LEARNING))
        db.salahLearningDao().upsert(com.istiqamah.family.data.db.SalahStepProgressEntity(ali, "wudu-face", SalahStepStage.LEARNT, LocalDate(2026, 12, 1)))
        db.quizDao().upsert(com.istiqamah.family.data.db.QuizProgressEntity(ali, "yunus", LocalDate(2026, 12, 2), best = 4))
        val rewards = RewardsRepository(db, family, clock, utc)
        val shared = rewards.addReward(RewardDraft("Park", "🌳", 40, RewardScope.SHARED))
        rewards.addReward(RewardDraft("Book", "📖", 30, RewardScope.CHILD, childId = maryam))
        val request = db.rewardDao().insertRedemption(
            com.istiqamah.family.data.db.RedemptionEntity(rewardId = shared, childId = ali, price = 40, requestedAt = 5),
        )
        rewards.approve(request)
        reminders.update(ReminderSettings(enabled = true, prayers = setOf(Prayer.FAJR), delayMinutes = ReminderSettings.DELAYS.last(), tips = TipFrequency.DAILY, tipTime = TipTime.MORNING))
        seen.markPlants(ali, 3)
        support.neverAskAgain()
        coaching.markRead(3)
    }

    private val lists = Backup.serializer().descriptor.let { d ->
        (0 until d.elementsCount).map(d::getElementName) - setOf("app", "version", "savedOn", "family", "starValues", "reminders", "support", "coaching")
    }

    @Test fun everyTableComesBackOnANewPhoneWithANewPin() = runTest {
        val old = fullPhone()
        val file = old.backups.export()
        val json = Json.parseToJsonElement(file).jsonObject
        lists.forEach { assertTrue(json.getValue(it).jsonArray.isNotEmpty(), "$it should not be empty in this test") }

        val new = phone()
        new.backups.restore(Backup.parse(file), newPin = "4321")
        assertEquals(file, new.backups.export(), "saving again gives the same file")
        assertTrue(new.family.verifyPin("4321"))
        assertFalse(new.family.verifyPin("1234"))
        assertTrue(new.support.neverAsk)
        assertEquals(setOf(3), new.coaching.progress.value.read)
        assertEquals(TipFrequency.DAILY, new.reminders.settings.value.tips)
        val ali = new.db.childDao().getAll().first { it.name == "Ali" }.id
        assertEquals(old.db.starLedgerDao().balance(ali), new.db.starLedgerDao().balance(ali))
        // New rows don't collide with restored ids.
        new.family.addChild(ChildDraft("Yusuf", Avatar.MOON, birthYear = 2018))
    }

    /** Saved by name in every earlier database and backup file. */
    @Test fun theFirstAvatarsKeepTheirNamesAndPictures() {
        val first = mapOf(
            "LANTERN" to "🏮", "MOON" to "🌙", "STAR" to "⭐", "TREE" to "🌳",
            "CAMEL" to "🐪", "BOOK" to "📖", "FLOWER" to "🌸", "BIRD" to "🐦",
        )
        assertEquals(first, Avatar.entries.associate { it.name to it.emoji }.filterKeys { it in first })
    }

    @Test fun everyAvatarComesBackFromABackup() = runTest {
        val old = phone().apply { setUp("Ali") }
        val child = old.db.childDao().getAll().single()
        val new = phone()
        Avatar.entries.forEach { avatar ->
            old.family.updateChild(child.id, child.toDraft().copy(avatar = avatar))
            new.backups.restore(Backup.parse(old.backups.export()), newPin = "4321")
            assertEquals(avatar, new.db.childDao().getAll().single().avatar)
        }
    }

    @Test fun noTableIsForgotten() {
        val schema = Json.parseToJsonElement(File("schemas/${AppDatabase::class.qualifiedName}/${AppDatabase.VERSION}.json").readText())
        val tables = schema.jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray
            .map { it.jsonObject.getValue("tableName").jsonPrimitive.content }
        // family and star_values are single rows; "seen" isn't a table.
        assertEquals(tables.size, lists.size - 1 + 2, "a table was added or removed: update Backup, BackupRepository and BackupDao. Tables: $tables")
    }

    @Test fun thePinIsNeverInTheFile() = runTest {
        val phone = fullPhone()
        val hash = assertNotNull(phone.db.familyDao().get()).pinHash
        val file = phone.backups.export()
        assertFalse(file.contains("pin", ignoreCase = true))
        assertFalse(file.contains(hash) || file.contains(hash.substringAfter(':')))
    }

    @Test fun restoringReplacesWhatIsOnThePhoneAndKeepsItsPin() = runTest {
        val file = fullPhone().backups.export()
        val phone = phone().apply { setUp("Zayd", "Hana", "Umar", pin = "5555") }
        phone.family.logSalah(3, Prayer.FAJR, SalahStatus.PRAYED, LoggedBy.PARENT)
        phone.backups.restore(Backup.parse(file))
        assertEquals(listOf("Ali", "Maryam"), phone.db.childDao().getAll().map { it.name })
        assertTrue(phone.family.verifyPin("5555"))
        assertEquals(file, phone.backups.export(), "nothing of the old family is left")
    }

    @Test fun aBackupWithDefaultStarValuesResetsThem() = runTest {
        val file = phone().apply { setUp("Ali") }.backups.export()
        val phone = fullPhone()
        phone.backups.restore(Backup.parse(file))
        assertEquals(StarRules(), phone.family.starRules.first())
    }

    @Test fun aFileThatDoesNotFitChangesNothing() = runTest {
        val phone = fullPhone()
        val before = phone.backups.export()
        val backup = Backup.parse(before)
        // A prayer for a child who isn't in the file.
        val broken = backup.copy(salahLogs = backup.salahLogs.map { it.copy(childId = 99) })
        assertFailsWith<BackupProblem> { phone.backups.restore(broken) }
        assertEquals(before, phone.backups.export())
    }

    @Test fun otherFilesAreRefusedWithAReason() = runTest {
        val file = fullPhone().backups.export()
        fun problem(text: String) = assertFailsWith<BackupProblem> { Backup.parse(text) }.message
        val notOurs = problem("")
        assertEquals(notOurs, problem("hello"))
        assertEquals(notOurs, problem("[1,2]"))
        assertEquals(notOurs, problem("""{"app":"something-else","version":1}"""))
        assertEquals(notOurs, problem("""{"app":{"a":1}}"""))
        assertEquals(notOurs, problem(file.dropLast(100)), "cut short")

        val json = Json.parseToJsonElement(file).jsonObject
        fun with(key: String, value: kotlinx.serialization.json.JsonElement) = JsonObject(json + (key to value)).toString()
        val newer = problem(with("version", JsonPrimitive(AppDatabase.VERSION + 1)))
        assertNotEquals(notOurs, newer)
        assertTrue("newer" in newer)
        val damaged = problem(with("children", JsonArray(emptyList())))
        assertTrue("damaged" in damaged)
        val family = json.getValue("family").jsonObject
        assertEquals(damaged, problem(with("family", JsonObject(family + ("timeZoneId" to JsonPrimitive("Mars/Olympus"))))))
        assertEquals(damaged, problem(with("family", JsonObject(family + ("calculationMethod" to JsonPrimitive("NOPE"))))))
        assertEquals(damaged, problem(with("family", JsonObject(family + ("asrTime" to JsonPrimitive("NOPE"))))))
    }

    @Test fun theAsrTimeIsSavedAndOlderFilesKeepTheEarlierOne() = runTest {
        val file = phone().apply { setUp("Ali") }.backups.export()
        assertEquals(AsrTime.HANAFI, Backup.parse(file).family.asrTime)
        val json = Json.parseToJsonElement(file).jsonObject
        val older = JsonObject(json + ("version" to JsonPrimitive(8)) + ("family" to JsonObject(json.getValue("family").jsonObject - "asrTime")))
        val new = phone()
        new.backups.restore(Backup.parse(older.toString()), newPin = "4321")
        assertEquals(AsrTime.EARLIER, new.db.familyDao().get()?.asrTime)
    }

    @Test fun lastSavedIsRememberedOnlyOnceTheFileIsWritten() = runTest {
        val phone = phone().apply { setUp("Ali") }
        phone.backups.export()
        assertNull(phone.backups.lastSaved.value)
        phone.backups.markSaved()
        assertEquals(LocalDate(2026, 12, 20), phone.backups.lastSaved.value)
        assertEquals(LocalDate(2026, 12, 20), BackupRepository(phone.db, phone.reminders, phone.seen, phone.support, phone.store).lastSaved.value)
        assertEquals("istiqamah-family-2026-12-20.json", phone.backups.fileName())
    }
}
