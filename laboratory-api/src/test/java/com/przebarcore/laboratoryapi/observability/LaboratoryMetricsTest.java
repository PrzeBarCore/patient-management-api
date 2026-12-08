package com.przebarcore.laboratoryapi.observability;

import com.przebarcore.laboratoryapi.observability.events.OrderCreationMetricsEvent;
import com.przebarcore.laboratoryapi.repository.OutboxEventRepository;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LaboratoryMetricsTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;
    private SimpleMeterRegistry meterRegistry;
    private LaboratoryMetrics laboratoryMetrics;

    @BeforeEach
    void init(){
        meterRegistry = new SimpleMeterRegistry();
        laboratoryMetrics = new LaboratoryMetrics(meterRegistry, outboxEventRepository);
        laboratoryMetrics.bindTo(meterRegistry);
    }

    @Test
    void shouldRegisterOrderCreationSuccess(){
        Timer.Sample sample= laboratoryMetrics.start();

        laboratoryMetrics.registerOrderCreationSuccess(new OrderCreationMetricsEvent(sample));

        Double count = meterRegistry.get("laboratory.orders.creation").tag("result", "success").counter().count();
        long timerCount = meterRegistry.get("laboratory.orders.creation.duration").tag("result", "success").timer().count();

        assertThat(count).isEqualTo(1.0);
        assertThat(timerCount).isEqualTo(1);
    }
    @Test
    void shouldRegisterOrderCreationFailure(){
        Timer.Sample sample= laboratoryMetrics.start();

        laboratoryMetrics.registerOrderCreationFailure(new OrderCreationMetricsEvent(sample));

        Double count = meterRegistry.get("laboratory.orders.creation").tag("result", "failure").counter().count();
        long timerCount = meterRegistry.get("laboratory.orders.creation.duration").tag("result", "failure").timer().count();

        assertThat(count).isEqualTo(1.0);
        assertThat(timerCount).isEqualTo(1);
    }

    @Test
    void shouldRegisterResultsIndependently(){
        Timer.Sample sample1= laboratoryMetrics.start();
        laboratoryMetrics.registerOrderCreationSuccess(new OrderCreationMetricsEvent(sample1));
        Timer.Sample sample2= laboratoryMetrics.start();
        laboratoryMetrics.registerOrderCreationFailure(new OrderCreationMetricsEvent(sample2));

        Double scount = meterRegistry.get("laboratory.orders.creation").tag("result", "success").counter().count();
        long stimerCount = meterRegistry.get("laboratory.orders.creation.duration").tag("result", "success").timer().count();
        Double fcount = meterRegistry.get("laboratory.orders.creation").tag("result", "failure").counter().count();
        long ftimerCount = meterRegistry.get("laboratory.orders.creation.duration").tag("result", "failure").timer().count();

        assertThat(scount).isEqualTo(1.0);
        assertThat(stimerCount).isEqualTo(1);
        assertThat(fcount).isEqualTo(1.0);
        assertThat(ftimerCount).isEqualTo(1);
    }

    @Test
    void shouldReturnCurrentOutboxBacklog(){

        when(outboxEventRepository.countByProcessedAtIsNull()).thenReturn(3L,5l,7l);

        var gauge = meterRegistry.get("laboratory.outbox.pending").gauge();

        assertThat(gauge.value()).isEqualTo(3.0);
        assertThat(gauge.value()).isEqualTo(5.0);
        assertThat(gauge.value()).isEqualTo(7.0);
    }




}
