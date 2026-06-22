package com.leavemgmt.service.impl;

import com.leavemgmt.dto.request.ApplyLeaveRequest;
import com.leavemgmt.dto.response.LeaveBalanceResponse;
import com.leavemgmt.dto.response.LeaveResponse;
import com.leavemgmt.entity.LeaveBalance;
import com.leavemgmt.entity.LeaveRequest;
import com.leavemgmt.entity.User;
import com.leavemgmt.entity.enums.LeaveStatus;
import com.leavemgmt.entity.enums.Role;
import com.leavemgmt.event.LeaveStatusChangedEvent;
import com.leavemgmt.exception.InvalidLeaveRequestException;
import com.leavemgmt.exception.ResourceNotFoundException;
import com.leavemgmt.exception.UnauthorizedActionException;
import com.leavemgmt.mapper.LeaveMapper;
import com.leavemgmt.repository.LeaveBalanceRepository;
import com.leavemgmt.repository.LeaveRequestRepository;
import com.leavemgmt.repository.LeaveRequestSpecifications;
import com.leavemgmt.repository.UserRepository;
import com.leavemgmt.service.LeaveService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * All the leave business rules live here, not in the controller. Two
 * authorization decisions worth calling out, both inside approveLeave/
 * rejectLeave rather than left to @PreAuthorize alone:
 *
 * 1. Role check (@PreAuthorize on the controller) only proves "this caller
 *    is SOME manager". It says nothing about whether they manage THIS
 *    employee. validateManagerOwnsRequest() is the resource-level check -
 *    manager A approving manager B's direct report's leave is a real bug
 *    class (IDOR/broken object-level authorization) that role checks alone
 *    never catch.
 * 2. Re-checking leave.status == PENDING before mutating guards against a
 *    double-approve race (two browser tabs, retried request, etc.) turning
 *    into double-counted balance deductions.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveServiceImpl implements LeaveService {

    private final UserRepository userRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public LeaveResponse applyLeave(String userEmail, ApplyLeaveRequest request) {
        User user = getUserOrThrow(userEmail);

        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new InvalidLeaveRequestException("End date cannot be before start date");
        }

        long numberOfDays = ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate()) + 1;
        int year = request.getStartDate().getYear();

        LeaveBalance balance = leaveBalanceRepository
                .findByUser_IdAndLeaveTypeAndYear(user.getId(), request.getLeaveType(), year)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No leave balance configured for " + request.getLeaveType() + " in " + year));

        int remaining = balance.getTotalDays() - balance.getUsedDays();
        if (numberOfDays > remaining) {
            throw new InvalidLeaveRequestException(
                    "Insufficient leave balance. Requested: " + numberOfDays + " day(s), remaining: " + remaining);
        }

        boolean overlaps = leaveRequestRepository.existsOverlappingLeave(
                user.getId(), request.getStartDate(), request.getEndDate());
        if (overlaps) {
            throw new InvalidLeaveRequestException(
                    "An existing pending or approved leave request already overlaps with these dates");
        }

        LeaveRequest leave = LeaveRequest.builder()
                .user(user)
                .leaveType(request.getLeaveType())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .numberOfDays(numberOfDays)
                .reason(request.getReason())
                .status(LeaveStatus.PENDING)
                .appliedAt(LocalDateTime.now())
                .build();

        leave = leaveRequestRepository.save(leave);
        log.info("Leave request {} created by {} for {} day(s) ({})",
                leave.getId(), userEmail, numberOfDays, request.getLeaveType());
        return LeaveMapper.toResponse(leave);
    }

    @Override
    public Page<LeaveResponse> getMyLeaves(String userEmail, LeaveStatus status, LocalDate from, LocalDate to,
                                            Pageable pageable) {
        User user = getUserOrThrow(userEmail);
        Specification<LeaveRequest> spec = Specification
                .where(LeaveRequestSpecifications.belongsToUser(user.getId()))
                .and(LeaveRequestSpecifications.hasStatus(status))
                .and(LeaveRequestSpecifications.dateRangeOverlaps(from, to));
        return leaveRequestRepository.findAll(spec, pageable).map(LeaveMapper::toResponse);
    }

    @Override
    public Page<LeaveResponse> getPendingApprovals(String managerEmail, Pageable pageable) {
        User manager = getUserOrThrow(managerEmail);
        return leaveRequestRepository
                .findByUser_Manager_IdAndStatus(manager.getId(), LeaveStatus.PENDING, pageable)
                .map(LeaveMapper::toResponse);
    }

    @Override
    @Transactional
    public LeaveResponse approveLeave(String managerEmail, Long leaveId) {
        User manager = getUserOrThrow(managerEmail);
        LeaveRequest leave = getLeaveOrThrow(leaveId);

        validateManagerOwnsRequest(manager, leave);
        validatePending(leave);

        LeaveBalance balance = leaveBalanceRepository
                .findByUser_IdAndLeaveTypeAndYear(leave.getUser().getId(), leave.getLeaveType(), leave.getStartDate().getYear())
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance record missing for this employee"));
        balance.setUsedDays(balance.getUsedDays() + (int) leave.getNumberOfDays());
        leaveBalanceRepository.save(balance);

        leave.setStatus(LeaveStatus.APPROVED);
        leave.setActionBy(manager);
        leave.setActionAt(LocalDateTime.now());
        leaveRequestRepository.save(leave);

        log.info("Leave {} approved by {}", leaveId, managerEmail);
        publishStatusChangeEvent(leave);
        return LeaveMapper.toResponse(leave);
    }

    @Override
    @Transactional
    public LeaveResponse rejectLeave(String managerEmail, Long leaveId, String remarks) {
        User manager = getUserOrThrow(managerEmail);
        LeaveRequest leave = getLeaveOrThrow(leaveId);

        validateManagerOwnsRequest(manager, leave);
        validatePending(leave);

        leave.setStatus(LeaveStatus.REJECTED);
        leave.setActionBy(manager);
        leave.setActionAt(LocalDateTime.now());
        leave.setActionRemarks(remarks);
        leaveRequestRepository.save(leave);

        log.info("Leave {} rejected by {}", leaveId, managerEmail);
        publishStatusChangeEvent(leave);
        return LeaveMapper.toResponse(leave);
    }

    @Override
    public List<LeaveBalanceResponse> getBalance(String userEmail, Integer year) {
        User user = getUserOrThrow(userEmail);
        int targetYear = year != null ? year : LocalDate.now().getYear();
        return leaveBalanceRepository.findByUser_IdAndYear(user.getId(), targetYear)
                .stream()
                .map(LeaveMapper::toBalanceResponse)
                .toList();
    }

    private void validateManagerOwnsRequest(User manager, LeaveRequest leave) {
        User employeesManager = leave.getUser().getManager();
        boolean isDirectManager = employeesManager != null && employeesManager.getId().equals(manager.getId());
        boolean isAdmin = manager.getRole() == Role.ADMIN;
        if (!isDirectManager && !isAdmin) {
            throw new UnauthorizedActionException("You are not authorized to act on this leave request");
        }
    }

    private void validatePending(LeaveRequest leave) {
        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new InvalidLeaveRequestException(
                    "Leave request has already been " + leave.getStatus().name().toLowerCase());
        }
    }

    private void publishStatusChangeEvent(LeaveRequest leave) {
        eventPublisher.publishEvent(new LeaveStatusChangedEvent(
                leave.getUser().getEmail(),
                leave.getUser().getName(),
                leave.getLeaveType(),
                leave.getStartDate(),
                leave.getEndDate(),
                leave.getStatus(),
                leave.getActionRemarks()
        ));
    }

    private User getUserOrThrow(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }

    private LeaveRequest getLeaveOrThrow(Long id) {
        return leaveRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with id: " + id));
    }
}
