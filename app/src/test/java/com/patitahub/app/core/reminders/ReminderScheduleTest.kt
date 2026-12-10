package com.patitahub.app.core.reminders

import com.patitahub.app.testing.FakePetsRepository
import com.patitahub.app.testing.FakeReminderScheduler
import com.patitahub.app.testing.testPet
import com.patitahub.app.testing.testReminder
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderScheduleTest {
    private val now = Instant.parse("2026-12-10T15:00:00Z")

    @Test
    fun `programa solo los futuros con mascota conocida`() {
        val schedule = buildSchedule(
            reminders = listOf(
                testReminder(id = "futuro", dueAt = "2026-12-11T10:00:00Z", title = "Triple"),
                testReminder(id = "pasado", dueAt = "2026-12-09T10:00:00Z"),
                testReminder(id = "huerfano", petId = "otra", dueAt = "2026-12-12T10:00:00Z"),
            ),
            pets = listOf(testPet()),
            now = now,
        )
        assertEquals(listOf("futuro"), schedule.map { it.reminderId })
        assertEquals("Michi", schedule.single().petName)
        assertEquals("Triple", schedule.single().title)
        assertEquals("vacuna", schedule.single().kindDb)
    }

    @Test
    fun `sync baja los datos y reemplaza lo programado`() = runTest {
        val repo = FakePetsRepository(
            pets = listOf(testPet()),
            reminders = listOf(testReminder(dueAt = "2026-12-11T10:00:00Z")),
        )
        val scheduler = FakeReminderScheduler()
        ReminderSync(repo, scheduler, Clock.fixed(now, ZoneOffset.UTC)).sync()
        assertEquals(1, scheduler.scheduled.size)
    }

    @Test
    fun `sync sin red no borra lo programado`() = runTest {
        val repo = FakePetsRepository(pets = listOf(testPet()))
        repo.failWith = com.patitahub.app.core.data.DataError.NETWORK
        val scheduler = FakeReminderScheduler()
        scheduler.scheduled = listOf(ScheduledReminder("x", "Michi", "vacuna", null, now))
        ReminderSync(repo, scheduler, Clock.fixed(now, ZoneOffset.UTC)).sync()
        assertEquals(1, scheduler.scheduled.size)
    }
}
