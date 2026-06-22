package com.leavemgmt.service;

import com.leavemgmt.dto.request.ApplyLeaveRequest;
import com.leavemgmt.dto.response.LeaveBalanceResponse;
import com.leavemgmt.dto.response.LeaveResponse;
import com.leavemgmt.entity.enums.LeaveStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface LeaveService {

    LeaveResponse applyLeave(String userEmail, ApplyLeaveRequest request);

    Page<LeaveResponse> getMyLeaves(String userEmail, LeaveStatus status, LocalDate from, LocalDate to, Pageable pageable);

    Page<LeaveResponse> getPendingApprovals(String managerEmail, Pageable pageable);

    LeaveResponse approveLeave(String managerEmail, Long leaveId);

    LeaveResponse rejectLeave(String managerEmail, Long leaveId, String remarks);

    List<LeaveBalanceResponse> getBalance(String userEmail, Integer year);
}
