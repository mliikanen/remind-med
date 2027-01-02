package com.mikonoma.remindmed.notes

import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.UnknownException
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.NoteParser
import kotlinx.serialization.json.jsonObject
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals

class FirebaseGeminiTest {
    /** The library lets only itself create them. */
    private inline fun <reified E : FirebaseAIException> error(cause: Throwable? = null): FirebaseAIException {
        val constructor = E::class.java.declaredConstructors.filter { !it.isSynthetic }.maxBy { it.parameterCount }
        val values = constructor.parameterTypes.map {
            when (it) {
                String::class.java -> ""
                Throwable::class.java -> cause
                else -> emptyList<Any>()
            }
        }
        return constructor.newInstance(*values.toTypedArray()) as E
    }

    @Test
    fun `each error of the library is the failure that the app tells about`() {
        val kinds = mapOf(
            error<UnknownException>(UnknownHostException()) to FailureKind.NO_CONNECTION,
            error<UnknownException>() to FailureKind.OTHER,
            error<QuotaExceededException>() to FailureKind.TOO_MANY_REQUESTS,
            error<RequestTimeoutException>() to FailureKind.TIMED_OUT,
            error<SerializationException>() to FailureKind.UNREADABLE,
            error<ServerException>() to FailureKind.OTHER,
        )
        for ((error, kind) in kinds) assertEquals(kind, error.kind, "$error")
    }

    @Test
    fun `the answer's format can be told to the library, with all its fields`() {
        val schema = NoteParser.question("").schema
        assertEquals(schema.getValue("properties").jsonObject.keys, schema.toSchema().properties?.keys)
    }
}
