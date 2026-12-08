package com.przebarcore.laboratoryapi.observability;

import com.przebarcore.laboratoryapi.observability.events.OrderCreationMetricsEvent;
import com.przebarcore.laboratoryapi.repository.OutboxEventRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Timer.*;
import io.micrometer.core.instrument.binder.MeterBinder;
import io.micrometer.core.instrument.Gauge;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class LaboratoryMetrics implements MeterBinder {
    private final MeterRegistry meterRegistry;
    private final OutboxEventRepository outboxEventRepository;

    LaboratoryMetrics(MeterRegistry meterRegistry, OutboxEventRepository outboxEventRepository){
        this.meterRegistry = meterRegistry;
        this.outboxEventRepository = outboxEventRepository;
    }
    public Sample start(){
        return Timer.start(meterRegistry);
    }


    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("laboratory.outbox.pending", outboxEventRepository::countByProcessedAtIsNull)
                .description("Current number of pending events")
                .register(registry);
    }

    @TransactionalEventListener
    public void registerOrderCreationSuccess(OrderCreationMetricsEvent event){
        event.sample().stop(
                meterRegistry.timer("laboratory.orders.creation.duration", "result", "success")
        );

        meterRegistry.counter("laboratory.orders.creation", "result", "success").increment();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void registerOrderCreationFailure(OrderCreationMetricsEvent event){
        event.sample().stop(
                meterRegistry.timer("laboratory.orders.creation.duration", "result", "failure")
        );

        meterRegistry.counter("laboratory.orders.creation", "result", "failure").increment();
    }
}
