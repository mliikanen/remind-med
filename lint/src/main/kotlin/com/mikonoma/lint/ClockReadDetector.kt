package com.mikonoma.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UCallableReferenceExpression
import org.jetbrains.uast.UElement

/** Finds code that reads the clock itself, called or passed on as a function, instead of being given the function that tells the time. */
class ClockReadDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> = listOf(UCallExpression::class.java, UCallableReferenceExpression::class.java)

    override fun createUastHandler(context: JavaContext) = object : UElementHandler() {
        /** A constructor's default is visited as the parameter's and as the property's. */
        private val reported = mutableSetOf<PsiElement?>()

        override fun visitCallExpression(node: UCallExpression) = check(node, node.resolve())

        override fun visitCallableReferenceExpression(node: UCallableReferenceExpression) = check(node, node.resolve() as? PsiMethod)

        private fun check(node: UElement, method: PsiMethod?) {
            // With a clock as its parameter, it is told the time.
            if (method == null || method.parameterList.parameters.any { it.type.canonicalText == CLOCK }) return
            if (method.name in READS[method.containingClass?.qualifiedName].orEmpty() && reported.add(node.sourcePsi)) {
                context.report(
                    ISSUE,
                    node,
                    context.getLocation(node),
                    "Don't read the clock here. Take `now: () -> Instant` as a parameter, as `AppGraph` provides it",
                )
            }
        }
    }

    companion object {
        private const val CLOCK = "java.time.Clock"
        private val READS = listOf("Instant", "LocalDate", "LocalTime", "LocalDateTime", "ZonedDateTime", "OffsetDateTime", "OffsetTime", "Year", "YearMonth")
            .associate { "java.time.$it" to setOf("now") } + mapOf(
            CLOCK to setOf("systemUTC", "systemDefaultZone", "system"),
            "java.lang.System" to setOf("currentTimeMillis", "nanoTime"),
            "android.os.SystemClock" to setOf("elapsedRealtime", "elapsedRealtimeNanos", "uptimeMillis"),
            "java.util.Calendar" to setOf("getInstance"),
        )

        val ISSUE = Issue.create(
            id = "ClockRead",
            briefDescription = "Reads the clock itself",
            explanation = """
                Only `RemindMedApp` reads the clock. Every other class is given the function that tells the time, and has no default for it, so that \
                tests decide what time it is, and a forgotten one doesn't compile.
                """,
            category = Category.CORRECTNESS,
            priority = 5,
            severity = Severity.ERROR,
            implementation = Implementation(ClockReadDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )
    }
}
