package com.leavemgmt.dto.response;

import com.leavemgmt.entity.enums.LeaveStatus;
import com.leavemgmt.entity.enums.LeaveType;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
public class LeaveResponse {
    private Long id;
    private String employeeName;
    private LeaveType leaveType;
    private LocalDate startDate;
    private LocalDate endDate;
    private long numberOfDays;
    private String reason;
    private LeaveStatus status;
    private LocalDateTime appliedAt;
    private String actionByName;
    private LocalDateTime actionAt;
    private String actionRemarks;
}
