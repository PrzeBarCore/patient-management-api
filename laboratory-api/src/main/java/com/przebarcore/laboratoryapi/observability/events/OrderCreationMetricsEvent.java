package com.przebarcore.laboratoryapi.observability.events;

import io.micrometer.core.instrument.Timer;

public record OrderCreationMetricsEvent(Timer.Sample sample) {
}
