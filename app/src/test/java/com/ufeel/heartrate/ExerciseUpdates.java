package com.ufeel.heartrate;

import android.os.Bundle;
import androidx.health.services.client.data.DataPoint;
import androidx.health.services.client.data.DataPointContainer;
import androidx.health.services.client.data.DataType;
import androidx.health.services.client.data.ExerciseEndReason;
import androidx.health.services.client.data.ExerciseState;
import androidx.health.services.client.data.ExerciseStateInfo;
import androidx.health.services.client.data.ExerciseUpdate;
import androidx.health.services.client.data.SampleDataPoint;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// In Java because Kotlin cannot call the internal constructor of ExerciseUpdate.
final class ExerciseUpdates {

    static ExerciseUpdate create(ExerciseState state, double... heartRates) {
        List<DataPoint<?>> points = new ArrayList<>();
        for (double bpm : heartRates)
            points.add(new SampleDataPoint<>(
                    DataType.HEART_RATE_BPM, bpm, Duration.ofSeconds(points.size()), new Bundle(), null));

        return new ExerciseUpdate(
                new DataPointContainer(points), Set.of(), Set.of(),
                new ExerciseStateInfo(state, ExerciseEndReason.UNKNOWN),
                null, null, Duration.ZERO, null, Duration.ZERO, Set.of());
    }
}
