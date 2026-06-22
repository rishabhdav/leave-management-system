package com.leavemgmt.service;

import com.leavemgmt.dto.request.ApplyLeaveRequest;
import com.leavemgmt.dto.response.LeaveResponse;
import com.leavemgmt.entity.LeaveBalance;
import com.leavemgmt.entity.LeaveRequest;
import com.leavemgmt.entity.User;
import com.leavemgmt.entity.enums.LeaveStatus;
import com.leavemgmt.entity.enums.LeaveType;
import com.leavemgmt.entity.enums.Role;
import com.leavemgmt.event.LeaveStatusChangedEvent;
import com.leavemgmt.exception.InvalidLeaveRequestException;
import com.leavemgmt.exception.UnauthorizedActionException;
import com.leavemgmt.repository.LeaveBalanceRepository;
import com.leavemgmt.repository.LeaveRequestRepository;
import com.leavemgmt.repository.UserRepository;
import com.leavemgmt.service.impl.LeaveServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LeaveServiceImplTest {

    @Mock private UserRepository userRepository;
    @Mock private LeaveRequestRepository leaveRequestRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private LeaveServiceImpl leaveService;

    private User manager;
    private User employee;

    @BeforeEach
    void setUp() {
        manager = User.builder()
                .id(1L).name("Manager One").email("manager@test.com")
                .role(Role.MANAGER).active(true).build();

        employee = User.builder()
                .id(2L).name("Employee One").email("employee@test.com")
                .role(Role.EMPLOYEE).manager(manager).active(true).build();
    }

    @Test
    void applyLeave_happyPath_createsPendingRequest() {
        ApplyLeaveRequest request = new ApplyLeaveRequest(
                LeaveType.CASUAL, LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 12), "Family trip");
        LeaveBalance balance = LeaveBalance.builder()
                .id(1L).user(employee).leaveType(LeaveType.CASUAL).totalDays(12).usedDays(0).year(2026).build();

        when(userRepository.findByEmail("employee@test.com")).thenReturn(Optional.of(employee));
        when(leaveBalanceRepository.findByUser_IdAndLeaveTypeAndYear(2L, LeaveType.CASUAL, 2026))
                .thenReturn(Optional.of(balance));
        when(leaveRequestRepository.existsOverlappingLeave(2L, request.getStartDate(), request.getEndDate()))
                .thenReturn(false);
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> {
            LeaveRequest lr = invocation.getArgument(0);
            lr.setId(100L);
            return lr;
        });

        LeaveResponse response = leaveService.applyLeave("employee@test.com", request);

        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getStatus()).isEqualTo(LeaveStatus.PENDING);
        assertThat(response.getNumberOfDays()).isEqualTo(3); // inclusive of both endpoints
        verify(leaveRequestRepository).save(any(LeaveRequest.class));
    }

    @Test
    void applyLeave_insufficientBalance_throwsInvalidLeaveRequestException() {
        ApplyLeaveRequest request = new ApplyLeaveRequest(
                LeaveType.CASUAL, LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 20), "Long trip");
        LeaveBalance balance = LeaveBalance.builder()
                .id(1L).user(employee).leaveType(LeaveType.CASUAL).totalDays(5).usedDays(3).year(2026).build();

        when(userRepository.findByEmail("employee@test.com")).thenReturn(Optional.of(employee));
        when(leaveBalanceRepository.findByUser_IdAndLeaveTypeAndYear(2L, LeaveType.CASUAL, 2026))
                .thenReturn(Optional.of(balance));

        assertThatThrownBy(() -> leaveService.applyLeave("employee@test.com", request))
                .isInstanceOf(InvalidLeaveRequestException.class)
                .hasMessageContaining("Insufficient leave balance");

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void applyLeave_overlappingDates_throwsInvalidLeaveRequestException() {
        ApplyLeaveRequest request = new ApplyLeaveRequest(
                LeaveType.CASUAL, LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 12), "Trip");
        LeaveBalance balance = LeaveBalance.builder()
                .id(1L).user(employee).leaveType(LeaveType.CASUAL).totalDays(12).usedDays(0).year(2026).build();

        when(userRepository.findByEmail("employee@test.com")).thenReturn(Optional.of(employee));
        when(leaveBalanceRepository.findByUser_IdAndLeaveTypeAndYear(2L, LeaveType.CASUAL, 2026))
                .thenReturn(Optional.of(balance));
        when(leaveRequestRepository.existsOverlappingLeave(2L, request.getStartDate(), request.getEndDate()))
                .thenReturn(true);

        assertThatThrownBy(() -> leaveService.applyLeave("employee@test.com", request))
                .isInstanceOf(InvalidLeaveRequestException.class)
                .hasMessageContaining("overlaps");

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void approveLeave_byDirectManager_updatesStatusAndDeductsBalance() {
        LeaveRequest leave = LeaveRequest.builder()
                .id(50L).user(employee).leaveType(LeaveType.CASUAL)
                .startDate(LocalDate.of(2026, 8, 10)).endDate(LocalDate.of(2026, 8, 12))
                .numberOfDays(3).status(LeaveStatus.PENDING).appliedAt(LocalDateTime.now()).build();
        LeaveBalance balance = LeaveBalance.builder()
                .id(1L).user(employee).leaveType(LeaveType.CASUAL).totalDays(12).usedDays(0).year(2026).build();

        when(userRepository.findByEmail("manager@test.com")).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findById(50L)).thenReturn(Optional.of(leave));
        when(leaveBalanceRepository.findByUser_IdAndLeaveTypeAndYear(2L, LeaveType.CASUAL, 2026))
                .thenReturn(Optional.of(balance));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenReturn(leave);

        LeaveResponse response = leaveService.approveLeave("manager@test.com", 50L);

        assertThat(response.getStatus()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(balance.getUsedDays()).isEqualTo(3);
        verify(eventPublisher).publishEvent(any(LeaveStatusChangedEvent.class));
    }

    @Test
    void approveLeave_byManagerWhoDoesNotOwnTheEmployee_throwsUnauthorized() {
        User unrelatedManager = User.builder()
                .id(99L).name("Other Manager").email("other@test.com").role(Role.MANAGER).active(true).build();
        LeaveRequest leave = LeaveRequest.builder()
                .id(50L).user(employee).leaveType(LeaveType.CASUAL)
                .startDate(LocalDate.of(2026, 8, 10)).endDate(LocalDate.of(2026, 8, 12))
                .numberOfDays(3).status(LeaveStatus.PENDING).build();

        when(userRepository.findByEmail("other@test.com")).thenReturn(Optional.of(unrelatedManager));
        when(leaveRequestRepository.findById(50L)).thenReturn(Optional.of(leave));

        assertThatThrownBy(() -> leaveService.approveLeave("other@test.com", 50L))
                .isInstanceOf(UnauthorizedActionException.class);

        verify(leaveRequestRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void approveLeave_onAlreadyActionedRequest_throwsInvalidLeaveRequestException() {
        LeaveRequest leave = LeaveRequest.builder()
                .id(50L).user(employee).leaveType(LeaveType.CASUAL)
                .startDate(LocalDate.of(2026, 8, 10)).endDate(LocalDate.of(2026, 8, 12))
                .numberOfDays(3).status(LeaveStatus.APPROVED).build(); // already actioned

        when(userRepository.findByEmail("manager@test.com")).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findById(50L)).thenReturn(Optional.of(leave));

        assertThatThrownBy(() -> leaveService.approveLeave("manager@test.com", 50L))
                .isInstanceOf(InvalidLeaveRequestException.class)
                .hasMessageContaining("already been approved");

        verify(leaveBalanceRepository, never()).save(any());
    }
}
