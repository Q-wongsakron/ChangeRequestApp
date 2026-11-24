package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ExecutionResultResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ExecutionResults;
import org.springframework.stereotype.Component;

@Component
public class ExecutionResultMapper {
    public ExecutionResultResponseDto toDto(ExecutionResults entity) {

        ExecutionResultResponseDto dto = new ExecutionResultResponseDto();
        dto.setExecutionResultId(entity.getExecutionResultId());
        dto.setSuccess(entity.getSuccess());
        dto.setFailureReason(entity.getFailureReason());
        dto.setRollbackPerformed(entity.getRollbackPerformed());
        dto.setRollbackNotes(entity.getRollbackNotes());
        dto.setExecutionDate(entity.getExecutionDate());
        dto.setNotes(entity.getNotes());

        // เจ้าของระบบ
        dto.setTestByOwnerPerformed(entity.getTestByOwnerPerformed());
        dto.setTestByOwnerTestResult(entity.getTestByOwnerTestResult());
        dto.setTestByOwnerTesterName(entity.getTestByOwnerTesterName());
        dto.setTestByOwnerTestDate(entity.getTestByOwnerDate());
        dto.setTestByOwnerCondition(entity.getTestByOwnerCondition());

        // ผู้ใช้
        dto.setTestByUserPerformed(entity.getTestByUserPerformed());
        dto.setTestByUserTestResult(entity.getTestByUserTestResult());
        dto.setTestByUserTesterName(entity.getTestByUserTesterName());
        dto.setTestByUserTestDate(entity.getTestByUserDate());
        dto.setTestByUserCondition(entity.getTestByUserCondition());

        // Security
        dto.setTestSecurityPerformed(entity.getTestSecurityPerformed());
        dto.setTestSecurityTestResult(entity.getTestSecurityTestResult());
        dto.setTestSecurityTesterName(entity.getTestSecurityTesterName());
        dto.setTestSecurityTestDate(entity.getTestSecurityDate());
        dto.setTestSecurityCondition(entity.getTestSecurityCondition());

        if (entity.getExecutedBy() != null){
            dto.setExecutionByName(entity.getExecutedBy().getFullName());
        }
        dto.setExecutedAt(entity.getExecutedAt());

        return dto;

    }
}
