package com.przebarcore.laboratoryapi.observability;

import com.przebarcore.laboratoryapi.dto.request.CreateMedicalOrderRequest;
import com.przebarcore.laboratoryapi.entity.Patient;
import com.przebarcore.laboratoryapi.exception.PatientNotFoundException;
import com.przebarcore.laboratoryapi.observability.events.OrderCreationMetricsEvent;
import com.przebarcore.laboratoryapi.outbox.sender.EventSender;
import com.przebarcore.laboratoryapi.repository.MedicalOrderRepository;
import com.przebarcore.laboratoryapi.repository.OutboxEventRepository;
import com.przebarcore.laboratoryapi.repository.PatientRepository;
import com.przebarcore.laboratoryapi.service.MedicalOrderService;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Testcontainers
class LaboratoryMetricsIntegrationTest {
    @ServiceConnection
    @Container
    private static PostgreSQLContainer postgreSQLContainer = new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    @MockitoBean
    private EventSender eventSender;
    @Autowired
    private LaboratoryMetrics laboratoryMetrics;
    @Autowired
    private MeterRegistry meterRegistry;
    @Autowired
    private ApplicationEventPublisher eventPublisher;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MedicalOrderService medicalOrderService;
    @Autowired
    private PatientRepository patientRepository;
    @Autowired
    private OutboxEventRepository outboxEventRepository;
    @Autowired
    private MedicalOrderRepository medicalOrderRepository;

    @BeforeEach
    void setUp(){
        outboxEventRepository.deleteAll();
        medicalOrderRepository.deleteAll();
        patientRepository.deleteAll();
    }

    @Test
    void shouldRegisterFailureAfterRollback() {
        var successCounter = meterRegistry.counter("laboratory.orders.creation", "result", "success");
        var failureCounter = meterRegistry.counter("laboratory.orders.creation", "result", "failure");
        var successTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "success");
        var failureTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "failure");

        double initialSuccessCount = successCounter.count();
        double initialFailureCount = failureCounter.count();
        long initialSuccessTimerCount = successTimer.count();
        long initialFailureTimerCount = failureTimer.count();

        var transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
                var sample = laboratoryMetrics.start();
                eventPublisher.publishEvent(new OrderCreationMetricsEvent(sample));
                assertThat(successCounter.count()).isEqualTo(initialSuccessCount);
                assertThat(failureCounter.count()).isEqualTo(initialFailureCount);
                status.setRollbackOnly();
        });

        assertThat(successCounter.count()).isEqualTo(initialSuccessCount);
        assertThat(successTimer.count()).isEqualTo(initialSuccessTimerCount);
        assertThat(failureCounter.count()).isEqualTo(initialFailureCount + 1);
        assertThat(failureTimer.count()).isEqualTo(initialFailureTimerCount + 1);
    }

    @Test
    void shouldRegisterSuccessAfterCommit() {
        var successCounter = meterRegistry.counter("laboratory.orders.creation", "result", "success");
        var failureCounter = meterRegistry.counter("laboratory.orders.creation", "result", "failure");
        var successTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "success");
        var failureTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "failure");

        double initialSuccessCount = successCounter.count();
        double initialFailureCount = failureCounter.count();
        long initialSuccessTimerCount = successTimer.count();
        long initialFailureTimerCount = failureTimer.count();

        var transactionTemplate = new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {
            var sample = laboratoryMetrics.start();
            eventPublisher.publishEvent(new OrderCreationMetricsEvent(sample));
            assertThat(successCounter.count()).isEqualTo(initialSuccessCount);
            assertThat(failureCounter.count()).isEqualTo(initialFailureCount);
        });

        assertThat(successCounter.count()).isEqualTo(initialSuccessCount + 1);
        assertThat(successTimer.count()).isEqualTo(initialSuccessTimerCount + 1);
        assertThat(failureCounter.count()).isEqualTo(initialFailureCount);
        assertThat(failureTimer.count()).isEqualTo(initialFailureTimerCount);
    }

    @Test
    void shouldNotRegisterMetricsWithoutTransaction() {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();

        var successCounter = meterRegistry.counter("laboratory.orders.creation", "result", "success");
        var failureCounter = meterRegistry.counter("laboratory.orders.creation", "result", "failure");
        var successTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "success");
        var failureTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "failure");

        double initialSuccessCount = successCounter.count();
        double initialFailureCount = failureCounter.count();
        long initialSuccessTimerCount = successTimer.count();
        long initialFailureTimerCount = failureTimer.count();

            var sample = laboratoryMetrics.start();
            eventPublisher.publishEvent(new OrderCreationMetricsEvent(sample));

        assertThat(successCounter.count()).isEqualTo(initialSuccessCount);
        assertThat(successTimer.count()).isEqualTo(initialSuccessTimerCount);
        assertThat(failureCounter.count()).isEqualTo(initialFailureCount);
        assertThat(failureTimer.count()).isEqualTo(initialFailureTimerCount);
    }

    @Test
    void shouldRegisterSuccessWhenMedicalOrderIsCreated(){
        var patient = new Patient();
        patient.setFirstName("Zbyszko");
        patient.setLastName("TrzyCytryny");
        patient.setPesel("12345678910");

        Patient savedPatient = patientRepository.save(patient);

        var successCounter = meterRegistry.counter("laboratory.orders.creation", "result", "success");
        var failureCounter = meterRegistry.counter("laboratory.orders.creation", "result", "failure");
        var successTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "success");
        var failureTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "failure");

        double initialSuccessCount = successCounter.count();
        double initialFailureCount = failureCounter.count();
        long initialSuccessTimerCount = successTimer.count();
        long initialFailureTimerCount = failureTimer.count();

        medicalOrderService.create(new CreateMedicalOrderRequest(savedPatient.getId()));

        assertThat(successCounter.count()).isEqualTo(initialSuccessCount + 1);
        assertThat(failureCounter.count()).isEqualTo(initialFailureCount);
        assertThat(successTimer.count()).isEqualTo(initialSuccessTimerCount + 1);
        assertThat(failureTimer.count()).isEqualTo(initialFailureTimerCount);
    }

    @Test
    void shouldRegisterFailureWhenPatientDoesNotExist(){
        var successCounter = meterRegistry.counter("laboratory.orders.creation", "result", "success");
        var failureCounter = meterRegistry.counter("laboratory.orders.creation", "result", "failure");
        var successTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "success");
        var failureTimer = meterRegistry.timer("laboratory.orders.creation.duration", "result", "failure");

        double initialSuccessCount = successCounter.count();
        double initialFailureCount = failureCounter.count();
        long initialSuccessTimerCount = successTimer.count();
        long initialFailureTimerCount = failureTimer.count();

        assertThrows(PatientNotFoundException.class, () -> {medicalOrderService.create(new CreateMedicalOrderRequest(-1L));});

        assertThat(successCounter.count()).isEqualTo(initialSuccessCount);
        assertThat(failureCounter.count()).isEqualTo(initialFailureCount + 1);
        assertThat(successTimer.count()).isEqualTo(initialSuccessTimerCount);
        assertThat(failureTimer.count()).isEqualTo(initialFailureTimerCount + 1);
    }
}
