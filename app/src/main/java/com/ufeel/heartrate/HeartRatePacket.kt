package com.ufeel.heartrate

fun heartRatePacket(code: String, bpm: Int): ByteArray = "$code:$bpm".toByteArray()
