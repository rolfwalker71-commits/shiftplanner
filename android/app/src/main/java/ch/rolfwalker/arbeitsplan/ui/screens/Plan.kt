package ch.rolfwalker.arbeitsplan.ui.screens

import androidx.compose.runtime.Composable
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.core.Resource
import ch.rolfwalker.arbeitsplan.core.Shift
import ch.rolfwalker.arbeitsplan.core.ShiftType
import ch.rolfwalker.arbeitsplan.core.rememberResource
import kotlinx.serialization.builtins.ListSerializer
import java.time.LocalDate

/** The two resources every plan screen needs: the placed shifts of a range and the catalogue. */
class PlanData(val shifts: Resource<List<Shift>>, val types: Resource<List<ShiftType>>) {
    suspend fun load() {
        types.load()
        shifts.load()
    }

    /** Shifts of one day, in the order the backend returned them. */
    fun on(date: LocalDate): List<Shift> {
        val key = Format.iso(date)
        return shifts.value.orEmpty().filter { it.date == key }
    }

    fun type(date: LocalDate): ShiftType? = on(date).firstOrNull()?.shiftType
}

@Composable
fun rememberPlan(from: LocalDate, to: LocalDate): PlanData {
    val shifts = rememberResource(
        "api/shifts",
        ListSerializer(Shift.serializer()),
        mapOf("from" to Format.iso(from), "to" to Format.iso(to)),
    )
    val types = rememberResource("api/shift-types", ListSerializer(ShiftType.serializer()))
    return PlanData(shifts, types)
}
