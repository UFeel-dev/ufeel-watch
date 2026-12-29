package com.ufeel.heartrate

import androidx.health.services.client.ExerciseClient
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.data.BatchingMode
import androidx.health.services.client.data.ExerciseCapabilities
import androidx.health.services.client.data.ExerciseConfig
import androidx.health.services.client.data.ExerciseState
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.lang.reflect.Proxy

class FakeExercise(batching: Set<BatchingMode> = emptySet()) {
    var capabilities: ListenableFuture<ExerciseCapabilities> =
        Futures.immediateFuture(ExerciseCapabilities(emptyMap(), batching))
    var startResult: ListenableFuture<Void?> = Futures.immediateVoidFuture()
    var config: ExerciseConfig? = null
    var callback: ExerciseUpdateCallback? = null
    var ended = false

    val client = Proxy.newProxyInstance(
        ExerciseClient::class.java.classLoader, arrayOf(ExerciseClient::class.java)
    ) { _, method, arguments ->
        when (method.name) {
            "setUpdateCallback" -> callback = arguments.last() as ExerciseUpdateCallback
            "getCapabilitiesAsync" -> return@newProxyInstance capabilities
            "startExerciseAsync" -> {
                config = arguments[0] as ExerciseConfig
                return@newProxyInstance startResult
            }
            "endExerciseAsync" -> ended = true
            "clearUpdateCallbackAsync" -> callback = null
            else -> error("Unexpected call to ${method.name}")
        }
        if (method.returnType == Void.TYPE) null else Futures.immediateVoidFuture()
    } as ExerciseClient

    fun update(vararg heartRates: Double, state: ExerciseState = ExerciseState.ACTIVE) =
        callback!!.onExerciseUpdateReceived(ExerciseUpdates.create(state, *heartRates))
}
