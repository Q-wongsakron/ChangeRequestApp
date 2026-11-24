package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import org.springframework.stereotype.Component;

@Component
public class RollbackRequestMapper {

    public RollbackRequestResponseDto toDto(RollbackRequest entity) {
        RollbackRequestResponseDto dto = new RollbackRequestResponseDto();
        dto.setRollbackId(entity.getRollbackId());
        dto.setRollbackCode(entity.getRollbackCode());
        dto.setReason(entity.getReason());
        dto.setSchedule(entity.getSchedule());
        dto.setResponsiblePerson(entity.getResponsiblePerson());
        dto.setProcedureSteps(entity.getProcedureSteps());
        dto.setRequiredResources(entity.getRequiredResources());
        dto.setStatus(entity.getStatus());
        if (entity.getRequestedBy() != null) {
            dto.setRequestedByName(entity.getRequestedBy().getFullName());
        }
        if (entity.getChangeRequest() != null) {
            dto.setChangeRequestId(entity.getChangeRequest().getChangeId());
        }
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setClosedAt(entity.getClosedAt());
        dto.setResultNote(entity.getResultNote());
        if (entity.getResultRecordedBy() != null) {
            dto.setResultRecordedByName(entity.getResultRecordedBy().getFullName());
        }
        dto.setResultRecordedAt(entity.getResultRecordedAt());
        return dto;
    }
}

