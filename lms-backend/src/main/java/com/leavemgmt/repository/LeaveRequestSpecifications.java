package com.leavemgmt.repository;

import com.leavemgmt.entity.LeaveRequest;
import com.leavemgmt.entity.enums.LeaveStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

/**
 * Specification pattern for GET /leaves/my so status/from/to filters are all
 * optional and composable, instead of N overloaded repository methods or a
 * giant hand-rolled JPQL string with conditional fragments. Spring Data's
 * Specification.and()/or() default methods null-check internally, so any
 * predicate here returning null (meaning "no filter") is safely ignored.
 */
public final class LeaveRequestSpecifications {

    private LeaveRequestSpecifications() {
    }

    public static Specification<LeaveRequest> belongsToUser(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    public static Specification<LeaveRequest> hasStatus(LeaveStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<LeaveRequest> dateRangeOverlaps(LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            if (from == null && to == null) {
                return null;
            }
            if (from != null && to != null) {
                return cb.and(
                        cb.lessThanOrEqualTo(root.get("startDate"), to),
                        cb.greaterThanOrEqualTo(root.get("endDate"), from)
                );
            }
            return from != null
                    ? cb.greaterThanOrEqualTo(root.get("endDate"), from)
                    : cb.lessThanOrEqualTo(root.get("startDate"), to);
        };
    }
}
