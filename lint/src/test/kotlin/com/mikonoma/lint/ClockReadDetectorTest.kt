package com.mikonoma.lint

import com.android.tools.lint.checks.infrastructure.TestFiles.kotlin
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import org.junit.Test

class ClockReadDetectorTest {
    private fun check(code: String) = lint().files(kotlin("package test\nimport java.time.*\n$code").indented())
        .issues(ClockReadDetector.ISSUE).allowMissingSdk().run()

    @Test
    fun `reading the clock is found, also as a function or a default`() {
        for (code in listOf(
            "val a = Instant.now()",
            "val a = LocalDate.now(ZoneId.of(\"UTC\"))",
            "val a = System.currentTimeMillis()",
            "val a = Clock.systemUTC()",
            "val a = java.util.Calendar.getInstance()",
            "val a: () -> Instant = Instant::now",
            "class A(private val today: () -> LocalDate = LocalDate::now)",
        )) {
            check(code).expectErrorCount(1)
        }
    }

    @Test
    fun `being given the time is fine`() {
        check("class A(private val now: () -> Instant) { val a = now() }").expectClean()
        check("fun a(clock: Clock) = Instant.now(clock)").expectClean()
    }
}
