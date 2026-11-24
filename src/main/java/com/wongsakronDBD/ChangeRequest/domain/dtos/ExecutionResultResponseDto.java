package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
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
    private LocalDate executionDate;
    private String notes;
    private String executionByName;
    private LocalDateTime executedAt;

    // ----- เจ้าของระบบ -----
    private Boolean testByOwnerPerformed;
    private TestResult testByOwnerTestResult;
    private String testByOwnerTesterName;
    private LocalDate testByOwnerTestDate;
    private String testByOwnerCondition;

    // ----- ผู้ใช้ -----
    private Boolean testByUserPerformed;
    private TestResult testByUserTestResult;
    private String testByUserTesterName;
    private LocalDate testByUserTestDate;
    private String testByUserCondition;

    // ----- Security -----
    private Boolean testSecurityPerformed;
    private TestResult testSecurityTestResult;
    private String testSecurityTesterName;
    private LocalDate testSecurityTestDate;
    private String testSecurityCondition;

}
