package com.leavemgmt.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RejectLeaveRequest {

    @NotBlank(message = "Remarks are required when rejecting a leave request")
    @Size(min = 5, max = 500, message = "Remarks must be between 5 and 500 characters")
    private String remarks;
}
