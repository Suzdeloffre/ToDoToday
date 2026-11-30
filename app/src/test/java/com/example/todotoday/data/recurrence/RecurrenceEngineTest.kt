package com.example.todotoday.data.recurrence

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Runs the shared cases (copy of LifeQuest/shared/recurrence/vectors.json).
 * If you change the cases, change them in LifeQuest first, then copy the file here.
 */
class RecurrenceEngineTest {

    private val cases: List<JsonObject> = run {
        val text = javaClass.classLoader!!.getResource("recurrence-vectors.json")!!.readText()
        Json.parseToJsonElement(text).jsonObject["cases"]!!.jsonArray.map { it.jsonObject }
    }

    @Test
    fun allSharedCasesPass() {
        assertTrue("no test case loaded", cases.size >= 20)
        val failures = cases.mapNotNull { case ->
            val name = case["name"]!!.jsonPrimitive.content
            val rule = RecurrenceRule.fromJson(case["rule"].toString())
                ?: return@mapNotNull "$name: unreadable rule"
            val expected = case["expected"].let { if (it == null || it is JsonNull) null else LocalDate.parse(it.jsonPrimitive.content) }
            val actual = RecurrenceEngine.next(
                rule,
                seed = LocalDate.parse(case["seed"]!!.jsonPrimitive.content),
                previousDue = LocalDate.parse(case["previousDue"]!!.jsonPrimitive.content),
                completedOn = LocalDate.parse(case["completedOn"]!!.jsonPrimitive.content)
            )
            if (actual == expected) null else "$name: expected $expected, got $actual"
        }
        assertEquals("Failing cases:\n" + failures.joinToString("\n"), 0, failures.size)
    }

    @Test
    fun ruleSurvivesJsonRoundTrip() {
        val rule = RecurrenceRule.monthlyNthWeekday(position = 2, weekday = 2)
        assertEquals(rule, RecurrenceRule.fromJson(rule.toJson()))
    }

    @Test
    fun unreadableRuleIsTreatedAsNoRecurrence() {
        assertEquals(null, RecurrenceRule.fromJson("{\"type\":\"Daily\"}"))
        assertEquals(null, RecurrenceRule.fromJson(null))
    }
}
