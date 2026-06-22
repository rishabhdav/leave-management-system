package com.leavemgmt.controller;

import com.leavemgmt.dto.request.ApplyLeaveRequest;
import com.leavemgmt.dto.request.RejectLeaveRequest;
import com.leavemgmt.dto.response.LeaveBalanceResponse;
import com.leavemgmt.dto.response.LeaveResponse;
import com.leavemgmt.entity.enums.LeaveStatus;
import com.leavemgmt.security.SecurityUser;
import com.leavemgmt.service.LeaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/leaves")
@RequiredArgsConstructor
@Tag(name = "Leave Management")
@SecurityRequirement(name = "bearerAuth")
public class LeaveController {

    private final LeaveService leaveService;

    @PostMapping("/apply")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Apply for leave")
    public ResponseEntity<LeaveResponse> applyLeave(@AuthenticationPrincipal SecurityUser currentUser,
                                                      @Valid @RequestBody ApplyLeaveRequest request) {
        LeaveResponse response = leaveService.applyLeave(currentUser.getUsername(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Get my own leave history, paginated and optionally filtered by status/date range")
    public ResponseEntity<Page<LeaveResponse>> getMyLeaves(
            @AuthenticationPrincipal SecurityUser currentUser,
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @PageableDefault(size = 10, sort = "appliedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(leaveService.getMyLeaves(currentUser.getUsername(), status, from, to, pageable));
    }

    @GetMapping("/pending")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Get pending leave requests from my direct reports, paginated")
    public ResponseEntity<Page<LeaveResponse>> getPendingApprovals(
            @AuthenticationPrincipal SecurityUser currentUser,
            @PageableDefault(size = 10, sort = "appliedAt", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(leaveService.getPendingApprovals(currentUser.getUsername(), pageable));
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Approve a pending leave request belonging to one of my direct reports")
    public ResponseEntity<LeaveResponse> approveLeave(@AuthenticationPrincipal SecurityUser currentUser,
                                                        @PathVariable Long id) {
        return ResponseEntity.ok(leaveService.approveLeave(currentUser.getUsername(), id));
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Reject a pending leave request, with a mandatory reason")
    public ResponseEntity<LeaveResponse> rejectLeave(@AuthenticationPrincipal SecurityUser currentUser,
                                                       @PathVariable Long id,
                                                       @Valid @RequestBody RejectLeaveRequest request) {
        return ResponseEntity.ok(leaveService.rejectLeave(currentUser.getUsername(), id, request.getRemarks()));
    }

    @GetMapping("/balance")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Get my leave balance, broken down by leave type, for a given year (defaults to current year)")
    public ResponseEntity<List<LeaveBalanceResponse>> getBalance(
            @AuthenticationPrincipal SecurityUser currentUser,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(leaveService.getBalance(currentUser.getUsername(), year));
    }
}
