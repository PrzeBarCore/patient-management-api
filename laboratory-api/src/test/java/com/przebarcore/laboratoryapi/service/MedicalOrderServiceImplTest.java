package com.przebarcore.laboratoryapi.service;

import com.przebarcore.laboratoryapi.dto.request.CreateMedicalOrderRequest;
import com.przebarcore.laboratoryapi.dto.response.MedicalOrderResponse;
import com.przebarcore.laboratoryapi.entity.MedicalOrder;
import com.przebarcore.laboratoryapi.entity.Patient;
import com.przebarcore.laboratoryapi.exception.InvalidOrderStatusTransitionException;
import com.przebarcore.laboratoryapi.exception.MedicalOrderNotFoundException;
import com.przebarcore.laboratoryapi.exception.PatientNotFoundException;
import com.przebarcore.laboratoryapi.global.OrderStatus;
import com.przebarcore.laboratoryapi.observability.LaboratoryMetrics;
import com.przebarcore.laboratoryapi.repository.MedicalOrderRepository;
import com.przebarcore.laboratoryapi.repository.OutboxEventRepository;
import com.przebarcore.laboratoryapi.repository.PatientRepository;
import com.przebarcore.laboratoryapi.service.impl.MedicalOrderServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicalOrderServiceImplTest {
    @Mock
    private MedicalOrderRepository orderRepository;
    @Mock
    private PatientRepository patientRepository;
    @Mock
    private OutboxEventRepository eventRepository;
    @Mock
    private LaboratoryMetrics metrics;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private MedicalOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = JsonMapper.builder()
                .findAndAddModules()
                .build();

        service = new MedicalOrderServiceImpl(
                orderRepository,
                patientRepository,
                eventRepository,
                objectMapper,
                eventPublisher,
                metrics);
    }
    
    @Test
    void shouldCreateOrderWhenPatientExists() {
        // Arrange
        Long patientId = 1L;

        Patient patient = new Patient();
        patient.setId(patientId);

        CreateMedicalOrderRequest request =
                new CreateMedicalOrderRequest(patientId);

        MedicalOrder savedOrder = new MedicalOrder();
        savedOrder.setId(10L);
        savedOrder.setPatient(patient);
        savedOrder.setStatus(OrderStatus.NEW);
        savedOrder.setRegistrationDateTime(LocalDateTime.now());

        when(patientRepository.findById(patientId))
                .thenReturn(Optional.of(patient));
        when(orderRepository.save(any(MedicalOrder.class)))
                .thenReturn(savedOrder);

        // Act
        MedicalOrderResponse response = service.create(request);
        // Assert
        ArgumentCaptor<MedicalOrder> orderCaptor = ArgumentCaptor.forClass(MedicalOrder.class);
        verify(orderRepository).save(orderCaptor.capture());
        MedicalOrder capturedOrder = orderCaptor.getValue();

        assertThat(capturedOrder.getPatient()).isEqualTo(patient);
        assertThat(capturedOrder.getStatus()).isEqualTo(OrderStatus.NEW);
        assertThat(capturedOrder.getRegistrationDateTime()).isNotNull();

        assertThat(response.patientId()).isEqualTo(patientId);
        verify(patientRepository).findById(patientId);
    }

    @Test
    void shouldThrowExceptionWhenPatientForOrderDoesNotExist() {
        // Arrange
        Long patientId = 1L;

        CreateMedicalOrderRequest request =
                new CreateMedicalOrderRequest(patientId);

        when(patientRepository.findById(patientId)).thenReturn(Optional.empty());

        // Act
        PatientNotFoundException exception = assertThrows(PatientNotFoundException.class, () -> service.create(request));

        // Assert
        assertThat(exception.getMessage()).isEqualTo("Patient with ID " + patientId + " not found");

        verify(patientRepository).findById(patientId);
        verify(orderRepository, never()).save(ArgumentMatchers.any(MedicalOrder.class));
    }

    @Test
    void shouldReturnExistingMedicalOrder() {
        // Arrange
        Long orderId = 10L;
        Long patientId = 1L;
        OrderStatus status = OrderStatus.NEW;
        LocalDateTime registrationDate = LocalDateTime.now();

        Patient patient = new Patient();
        patient.setId(patientId);

        MedicalOrder savedOrder = new MedicalOrder();
        savedOrder.setId(orderId);
        savedOrder.setPatient(patient);
        savedOrder.setStatus(status);
        savedOrder.setRegistrationDateTime(registrationDate);

        MedicalOrderResponse expectedResponse = new MedicalOrderResponse(orderId,registrationDate,status,patientId);

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(savedOrder));
        // Act
        MedicalOrderResponse response = service.findById(orderId);
        // Assert
        assertThat(response).isEqualTo(expectedResponse);
        verify(orderRepository).findById(orderId);
    }

    @Test
    void shouldThrowExceptionWhenMedicalOrderDoesNotExist() {
        // Arrange
        Long orderId = 10L;

        when(orderRepository.findById(orderId)).thenReturn(Optional.empty());
        // Act
        MedicalOrderNotFoundException exception = assertThrows(MedicalOrderNotFoundException.class, () -> service.findById(orderId));
        // Assert
        assertThat(exception.getMessage()).isEqualTo("Order with ID " +orderId + " not found");
        verify(orderRepository).findById(orderId);
    }

    @Test
    void shouldReturnListOfOrders() {
        // Arrange
        Long patientId = 1L;
        Patient patient = new Patient();
        patient.setId(patientId);

        Long orderId1 = 10L;
        OrderStatus status1 = OrderStatus.NEW;
        LocalDateTime registrationDate1 = LocalDateTime.now();

        Long orderId2 = 11L;
        OrderStatus status2 = OrderStatus.IN_PROCESS;
        LocalDateTime registrationDate2 = LocalDateTime.now();


        MedicalOrder repositoryOrder1 = new MedicalOrder();
        repositoryOrder1.setId(orderId1);
        repositoryOrder1.setPatient(patient);
        repositoryOrder1.setStatus(status1);
        repositoryOrder1.setRegistrationDateTime(registrationDate1);
        MedicalOrderResponse expectedResponse1 = new MedicalOrderResponse(orderId1,registrationDate1, status1, patientId);

        MedicalOrder repositoryOrder2 = new MedicalOrder();
        repositoryOrder2.setId(orderId2);
        repositoryOrder2.setPatient(patient);
        repositoryOrder2.setStatus(status2);
        repositoryOrder2.setRegistrationDateTime(registrationDate2);
        MedicalOrderResponse expectedResponse2 = new MedicalOrderResponse(orderId2,registrationDate2, status2, patientId);

        when(orderRepository.findAll()).thenReturn(List.of(repositoryOrder1,repositoryOrder2));
        // Act
        List<MedicalOrderResponse> result = service.findAll();
        // Assert
        assertThat(result).containsExactly(expectedResponse1, expectedResponse2);

        verify(orderRepository).findAll();
    }

    @Test
    void shouldReturnEmptyList() {
        // Arrange
        when(orderRepository.findAll()).thenReturn(List.of());
        // Act
        List<MedicalOrderResponse> result = service.findAll();
        // Assert
        assertThat(result).isEmpty();

        verify(orderRepository).findAll();
    }

    @Test
    void shouldDeleteExistingOrder() {
        // Arrange
        Patient patient = new Patient();
        patient.setId(1L);

        Long orderId = 10L;
        MedicalOrder order = new MedicalOrder();
        order.setId(orderId);
        order.setPatient(patient);
        order.setStatus(OrderStatus.NEW);
        order.setRegistrationDateTime(LocalDateTime.now());

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        // Act
        service.delete(orderId);
        // Assert

        verify(orderRepository).findById(orderId);
        verify(orderRepository).delete(order);
    }

    @Test
    void shouldThrowExceptionWhenOrderToDeleteDoesNotExist() {
        // Arrange
        Long orderId = 10L;

        when(orderRepository.findById(orderId)).thenReturn(Optional.empty());
        // Act
        MedicalOrderNotFoundException exception = assertThrows(MedicalOrderNotFoundException.class, () -> service.delete(orderId));
        // Assert
        assertThat(exception.getMessage()).isEqualTo("Order with ID " +orderId + " not found");

        verify(orderRepository).findById(orderId);
        verify(orderRepository, never()).delete(ArgumentMatchers.any());
    }

    @Test
    void shouldUpdateStatusFromNewToInProcess(){
        //Arrange
        Patient patient = new Patient();
        patient.setId(2L);

        MedicalOrder order = new MedicalOrder();
        Long orderId = 1L;
        OrderStatus statusToUpdate = OrderStatus.IN_PROCESS;

        order.setId(orderId);
        order.setStatus(OrderStatus.NEW);
        order.setPatient(patient);
        order.setRegistrationDateTime(LocalDateTime.now());

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        //Act
        MedicalOrderResponse response = service.updateStatus(orderId, statusToUpdate);
        //Assert
        assertThat(response.status()).isEqualTo(statusToUpdate);
        assertThat(order.getStatus()).isEqualTo(statusToUpdate);

        verify(orderRepository).findById(orderId);
        verify(orderRepository, never()).save(ArgumentMatchers.any(MedicalOrder.class));
    }

    @Test
    void shouldThrowExceptionWhenUpdatingStatusFromNewToCompleted(){
        //Arrange
        Patient patient = new Patient();
        patient.setId(2L);

        MedicalOrder order = new MedicalOrder();
        Long orderId = 1L;
        OrderStatus statusToUpdate = OrderStatus.COMPLETED;

        order.setId(orderId);
        order.setStatus(OrderStatus.NEW);
        order.setPatient(patient);
        order.setRegistrationDateTime(LocalDateTime.now());

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        //Act
        var exception = assertThrows(InvalidOrderStatusTransitionException.class, () -> service.updateStatus(orderId, statusToUpdate));
        //Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.NEW);
        assertThat(exception.getMessage()).isEqualTo("Cannot change order status from " + OrderStatus.NEW + " to " + statusToUpdate);

        verify(orderRepository).findById(orderId);
        verify(orderRepository, never()).save(ArgumentMatchers.any(MedicalOrder.class));
    }

    @Test
    void shouldUpdateStatusFromInProcessToCompleted(){
        //Arrange
        Patient patient = new Patient();
        patient.setId(2L);

        MedicalOrder order = new MedicalOrder();
        Long orderId = 1L;
        OrderStatus statusToUpdate = OrderStatus.COMPLETED;

        order.setId(orderId);
        order.setStatus(OrderStatus.IN_PROCESS);
        order.setPatient(patient);
        order.setRegistrationDateTime(LocalDateTime.now());

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        //Act
        MedicalOrderResponse response = service.updateStatus(orderId, statusToUpdate);
        //Assert
        assertThat(response.status()).isEqualTo(statusToUpdate);
        assertThat(order.getStatus()).isEqualTo(statusToUpdate);

        verify(orderRepository).findById(orderId);
        verify(orderRepository, never()).save(ArgumentMatchers.any(MedicalOrder.class));
    }

    @Test
    void shouldThrowExceptionWhenUpdatingStatusFromCompletedToNew(){
        //Arrange
        Patient patient = new Patient();
        patient.setId(2L);

        MedicalOrder order = new MedicalOrder();
        Long orderId = 1L;
        OrderStatus statusToUpdate = OrderStatus.NEW;

        order.setId(orderId);
        order.setStatus(OrderStatus.COMPLETED);
        order.setPatient(patient);
        order.setRegistrationDateTime(LocalDateTime.now());

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        //Act
        var exception = assertThrows(InvalidOrderStatusTransitionException.class, () -> service.updateStatus(orderId, statusToUpdate));
        //Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(exception.getMessage()).isEqualTo("Cannot change order status from " + OrderStatus.COMPLETED + " to " + statusToUpdate);

        verify(orderRepository).findById(orderId);
        verify(orderRepository, never()).save(ArgumentMatchers.any(MedicalOrder.class));
    }

    @Test
    void shouldThrowExceptionWhenUpdatingStatusFromCanceledToInProcess(){
        //Arrange
        Patient patient = new Patient();
        patient.setId(2L);

        MedicalOrder order = new MedicalOrder();
        Long orderId = 1L;
        OrderStatus statusToUpdate = OrderStatus.IN_PROCESS;

        order.setId(orderId);
        order.setStatus(OrderStatus.CANCELED);
        order.setPatient(patient);
        order.setRegistrationDateTime(LocalDateTime.now());

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        //Act
        var exception = assertThrows(InvalidOrderStatusTransitionException.class, () -> service.updateStatus(orderId, statusToUpdate));
        //Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELED);
        assertThat(exception.getMessage()).isEqualTo("Cannot change order status from " + OrderStatus.CANCELED + " to " + statusToUpdate);

        verify(orderRepository).findById(orderId);
        verify(orderRepository, never()).save(ArgumentMatchers.any(MedicalOrder.class));
    }
}
