package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class ExecutionResultResponseDto {
    private UUID executionResultId;
    private Boolean success;
    private String failureReason;
    private Boolean rollbackPerformed;
    private String rollbackNotes;
    private TestResult testByOwnerTestResult;
    private TestResult testByUserTestResult;
    private TestResult testSecurityTestResult;
    private String notes;
    private String executionByName;
    private LocalDateTime executedAt;

}
