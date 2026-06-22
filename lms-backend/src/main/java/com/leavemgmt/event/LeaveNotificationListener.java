package com.leavemgmt.event;

import com.leavemgmt.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * DECISION: @TransactionalEventListener(AFTER_COMMIT), not a plain @Async
 * method called directly from LeaveServiceImpl. If the email send were
 * invoked inline inside the @Transactional approve/reject method, a
 * subsequent rollback (e.g. the balance save fails) would still have fired
 * the email - the user gets a "your leave was approved" notification for a
 * leave that was never actually persisted. Listening AFTER_COMMIT guarantees
 * the email only goes out once the DB change is durable, and @Async keeps
 * SMTP latency off the request thread either way.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LeaveNotificationListener {

    private final EmailService emailService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLeaveStatusChanged(LeaveStatusChangedEvent event) {
        try {
            emailService.sendLeaveStatusEmail(event);
        } catch (Exception ex) {
            // A failed notification email should never surface as a failed
            // approval/rejection to the end user - it already succeeded.
            log.error("Failed to send leave status email to {}", event.getRecipientEmail(), ex);
        }
    }
}
