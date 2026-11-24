package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RollbackStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class RollbackRequestResponseDto {
    private UUID rollbackId;
    private String rollbackCode;
    private UUID changeRequestId;
    private String reason;
    private String schedule;
    private String responsiblePerson;
    private String procedureSteps;
    private String requiredResources;
    private RollbackStatus status;
    private String requestedByName;
    private LocalDateTime createdAt;
    private LocalDateTime closedAt;

    // ผลการดำเนินการกู้คืน
    private String resultNote;
    private String resultRecordedByName;
    private LocalDateTime resultRecordedAt;
}