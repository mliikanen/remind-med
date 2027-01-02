package com.mikonoma.remindmed.meds

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Saves a value as the text that [parse] reads back. */
abstract class TextSerializer<T>(name: String, private val parse: (String) -> T) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor(name, PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): T = parse(decoder.decodeString())
}

object LocalDateSerializer : TextSerializer<LocalDate>("remindmed.LocalDate", LocalDate::parse)

object YearMonthSerializer : TextSerializer<YearMonth>("remindmed.YearMonth", YearMonth::parse)

object LocalTimeSerializer : TextSerializer<LocalTime>("remindmed.LocalTime", LocalTime::parse)
