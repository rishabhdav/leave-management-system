package com.leavemgmt.service.impl;

import com.leavemgmt.event.LeaveStatusChangedEvent;
import com.leavemgmt.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;

    @Override
    public void sendLeaveStatusEmail(LeaveStatusChangedEvent event) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(event.getRecipientEmail());
        message.setSubject("Leave Request " + event.getStatus());
        message.setText(buildBody(event));
        mailSender.send(message);
        log.info("Leave status email sent to {}", event.getRecipientEmail());
    }

    private String buildBody(LeaveStatusChangedEvent event) {
        StringBuilder sb = new StringBuilder();
        sb.append("Hi ").append(event.getEmployeeName()).append(",\n\n");
        sb.append("Your ").append(event.getLeaveType()).append(" leave from ")
                .append(event.getStartDate()).append(" to ").append(event.getEndDate())
                .append(" has been ").append(event.getStatus().name().toLowerCase()).append(".\n");
        if (event.getRemarks() != null && !event.getRemarks().isBlank()) {
            sb.append("Remarks: ").append(event.getRemarks()).append("\n");
        }
        sb.append("\nRegards,\nLeave Management System");
        return sb.toString();
    }
}
