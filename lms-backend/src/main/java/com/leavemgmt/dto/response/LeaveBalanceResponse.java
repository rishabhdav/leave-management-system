package com.leavemgmt.dto.response;

import com.leavemgmt.entity.enums.LeaveType;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class LeaveBalanceResponse {
    private LeaveType leaveType;
    private int totalDays;
    private int usedDays;
    private int remainingDays;
    private int year;
}
