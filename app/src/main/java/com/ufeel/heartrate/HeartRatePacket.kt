package com.ufeel.heartrate

fun heartRatePacket(code: String, bpm: Int): ByteArray =
    (if (code.isEmpty()) "$bpm" else "$code:$bpm").toByteArray()
