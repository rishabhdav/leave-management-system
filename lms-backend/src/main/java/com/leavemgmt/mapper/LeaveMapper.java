package com.leavemgmt.mapper;

import com.leavemgmt.dto.response.LeaveBalanceResponse;
import com.leavemgmt.dto.response.LeaveResponse;
import com.leavemgmt.entity.LeaveBalance;
import com.leavemgmt.entity.LeaveRequest;

/**
 * Manual mapper, on purpose. For two entities with a handful of fields,
 * MapStruct's annotation-processing setup (extra build plugin config, fully
 * generated impl classes to reason about when something doesn't map as
 * expected) costs more than it saves here. It pays off once you have dozens
 * of DTOs or nested/conditional mapping rules - revisit then.
 */
public final class LeaveMapper {

    private LeaveMapper() {
    }

    public static LeaveResponse toResponse(LeaveRequest leave) {
        return LeaveResponse.builder()
                .id(leave.getId())
                .employeeName(leave.getUser().getName())
                .leaveType(leave.getLeaveType())
                .startDate(leave.getStartDate())
                .endDate(leave.getEndDate())
                .numberOfDays(leave.getNumberOfDays())
                .reason(leave.getReason())
                .status(leave.getStatus())
                .appliedAt(leave.getAppliedAt())
                .actionByName(leave.getActionBy() != null ? leave.getActionBy().getName() : null)
                .actionAt(leave.getActionAt())
                .actionRemarks(leave.getActionRemarks())
                .build();
    }

    public static LeaveBalanceResponse toBalanceResponse(LeaveBalance balance) {
        return LeaveBalanceResponse.builder()
                .leaveType(balance.getLeaveType())
                .totalDays(balance.getTotalDays())
                .usedDays(balance.getUsedDays())
                .remainingDays(balance.getTotalDays() - balance.getUsedDays())
                .year(balance.getYear())
                .build();
    }
}
