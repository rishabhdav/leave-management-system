package com.leavemgmt.service;

import com.leavemgmt.event.LeaveStatusChangedEvent;

public interface EmailService {
    void sendLeaveStatusEmail(LeaveStatusChangedEvent event);
}
