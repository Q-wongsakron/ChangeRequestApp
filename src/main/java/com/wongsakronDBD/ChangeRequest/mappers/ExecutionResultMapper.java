package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ExecutionResultDto;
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
        dto.setTestByOwnerTestResult(entity.getTestByOwnerTestResult());
        dto.setTestByUserTestResult(entity.getTestByUserTestResult());
        dto.setTestSecurityTestResult(entity.getTestSecurityTestResult());
        dto.setNotes(entity.getNotes());

        if (entity.getExecutedBy() != null){
            dto.setExecutionByName(entity.getExecutedBy().getFullName());
        }
        dto.setExecutedAt(entity.getExecutedAt());

        return dto;

    }
}
