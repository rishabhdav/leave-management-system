package com.leavemgmt.event;

import com.leavemgmt.entity.enums.LeaveStatus;
import com.leavemgmt.entity.enums.LeaveType;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDate;

/**
 * Deliberately holds plain fields, not the LeaveRequest/User entities
 * themselves. By the time the @Async listener picks this up (after commit,
 * on a different thread), the original Hibernate session is gone - touching
 * a lazy entity reference there would throw LazyInitializationException.
 * Extracting the needed values up front avoids that class of bug entirely.
 */
@Getter
@AllArgsConstructor
public class LeaveStatusChangedEvent {
    private final String recipientEmail;
    private final String employeeName;
    private final LeaveType leaveType;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final LeaveStatus status;
    private final String remarks;
}
