package com.azimulkabir.actua.data

import com.azimulkabir.actua.data.home.NonWorkingDays
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.RecurConfig
import com.azimulkabir.actua.data.schedules.ScheduleDateCondition
import com.azimulkabir.actua.data.schedules.ScheduleFormFields
import com.azimulkabir.actua.data.schedules.ScheduledAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.util.UUID

/**
 * #1296: a posted occurrence takes the due date shown for the user's weekend days. #1798: posting before
 * the due date pays that occurrence, so the schedule then moves on (or completes), as upstream does.
 */
class ActuaRepositoryScheduleWeekendPostTest {
    private val fridaySaturday = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)

    // 2030-01-25 is a Friday: Actual keeps it, a Friday-Saturday weekend shows Thursday the 24th.
    private fun salary(accountId: String) = ScheduleFormFields(
        name = "Salary",
        accountId = accountId,
        amount = ScheduledAmount.Fixed(500_000),
        date = ScheduleDateCondition.Recurring(
            RecurConfig(RecurConfig.Frequency.MONTHLY, 1, DayDate(2030, 1, 25), skipWeekend = true, weekendSolveMode = "before"),
        ),
    )

    @Test
    fun postingUsesTheShownDateAndMovesAnEarlyScheduleOn()= withRepository { repository ->
        val schedule = createSalary(repository)
        assertEquals(DayDate(2030, 1, 25), schedule.schedule.nextDate)
        assertEquals(DayDate(2030, 1, 24), repository.schedules(nonWorkingDays = NonWorkingDays(fridaySaturday)).single().dueDate)

        assertTrue(repository.postScheduleTransaction(schedule.schedule.id, today = false, nonWorkingDays = NonWorkingDays(fridaySaturday)))

        assertEquals(listOf<DayDate?>(DayDate(2030, 1, 24)), repository.scheduleTransactions(schedule.schedule.id).map { it.date })
        // The 25th is still in the future, so the occurrence is paid and the schedule moves to the next one.
        val after = repository.schedules(nonWorkingDays = NonWorkingDays(fridaySaturday)).single()
        assertEquals(DayDate(2030, 2, 25), after.schedule.nextDate)
        assertEquals(false, after.schedule.completed)
    }

    @Test
    fun postingTodayBeforeTheDueDateMovesTheScheduleOnToo() = withRepository { repository ->
        val schedule = createSalary(repository)

        assertTrue(repository.postScheduleTransaction(schedule.schedule.id, today = true))

        assertEquals(listOf<DayDate?>(DayDate.today()), repository.scheduleTransactions(schedule.schedule.id).map { it.date })
        assertEquals(DayDate(2030, 2, 25), repository.schedules().single().schedule.nextDate)
    }

    @Test
    fun postingEarlyCompletesAOneOffScheduleAndALastOccurrence() = withRepository { repository ->
        assertTrue(repository.createAccount("Checking", offBudget = false, startingBalance = "0"))
        val accountId = repository.accounts().single().id
        val oneOff = salary(accountId).copy(name = "One-off", date = ScheduleDateCondition.Fixed(DayDate(2030, 1, 25)))
        val lastOccurrence = salary(accountId).copy(
            name = "Last", date = ScheduleDateCondition.Recurring(
                RecurConfig(RecurConfig.Frequency.MONTHLY, 1, DayDate(2030, 1, 25), endMode = "on_date", endDate = DayDate(2030, 1, 31)),
            ),
        )
        assertTrue(repository.createSchedule(oneOff, ""))
        assertTrue(repository.createSchedule(lastOccurrence, ""))

        repository.schedules().forEach { assertTrue(repository.postScheduleTransaction(it.schedule.id, today = false)) }

        val after = repository.schedules()
        assertEquals(2, after.size)
        assertTrue(after.all { it.schedule.completed })
        assertTrue(after.all { it.schedule.nextDate == DayDate(2030, 1, 25) })
    }

    @Test
    fun postingADueOccurrenceKeepsTheNextDate() = withRepository { repository ->
        assertTrue(repository.createAccount("Checking", offBudget = false, startingBalance = "0"))
        val today = DayDate.today()
        val due = salary(repository.accounts().single().id).copy(
            name = "Due today",
            date = ScheduleDateCondition.Recurring(RecurConfig(RecurConfig.Frequency.MONTHLY, 1, today)),
        )
        assertTrue(repository.createSchedule(due, ""))
        val schedule = repository.schedules().single()
        assertEquals(today, schedule.schedule.nextDate)

        assertTrue(repository.postScheduleTransaction(schedule.schedule.id, today = false))

        assertEquals(today, repository.schedules().single().schedule.nextDate)
    }

    @Test
    fun postingWithTheDefaultWeekendKeepsActualsDate() = withRepository { repository ->
        val schedule = createSalary(repository)

        assertTrue(repository.postScheduleTransaction(schedule.schedule.id, today = false))

        assertEquals(listOf<DayDate?>(DayDate(2030, 1, 25)), repository.scheduleTransactions(schedule.schedule.id).map { it.date })
    }

    private fun createSalary(repository: ActuaRepository): com.azimulkabir.actua.data.schedules.ScheduleListItem {
        assertTrue(repository.createAccount("Checking", offBudget = false, startingBalance = "0"))
        assertTrue(repository.createSchedule(salary(repository.accounts().single().id), ""))
        return repository.schedules().single()
    }

    private fun withRepository(block: (ActuaRepository) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = BudgetFileManager(context)
        val budget = files.createBudget("Schedule weekend post ${UUID.randomUUID()}")
        val previousBudget = ActiveBudgetStore(context).budgetId
        try {
            ActiveBudgetStore(context).budgetId = budget.id
            val repository = ActuaRepository(context)
            try {
                block(repository)
            } finally {
                repository.close()
            }
        } finally {
            ActiveBudgetStore(context).budgetId = previousBudget
            runCatching { files.deleteBudget(budget.id) }
        }
    }
}
