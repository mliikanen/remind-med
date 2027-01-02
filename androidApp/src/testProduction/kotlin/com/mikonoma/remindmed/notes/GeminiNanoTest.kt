package com.mikonoma.remindmed.notes

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GeminiNanoTest {
    @Test
    fun `the answer is found in a block of code, and one that was cut off is none`() {
        assertEquals("""{"a": {}}""", jsonIn("```json\n" + """{"a": {}}""" + "\n```"))
        for (text in listOf("", "{", "```json\n" + """{"a": 1""", "} {", "No answer")) assertNull(jsonIn(text), text)
    }
}
