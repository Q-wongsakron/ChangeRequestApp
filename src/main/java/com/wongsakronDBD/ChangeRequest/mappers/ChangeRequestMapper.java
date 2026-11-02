package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestCreateDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import org.springframework.stereotype.Component;

@Component
public class ChangeRequestMapper {
    public ChangeRequestResponseDto toDto(ChangeRequest entity){
        ChangeRequestResponseDto dto = new ChangeRequestResponseDto();
        dto.setChangeId(entity.getChangeId());
        dto.setChangeCode(entity.getChangeCode());
        dto.setChangeDetails(entity.getChangeDetails());
        dto.setUrgency(entity.getUrgencyLevel());
        dto.setImpactLevel(entity.getImpactLevel());
        dto.setChangeType(entity.getChangeType());
        dto.setStatus(entity.getStatus());

        if (entity.getRequester() != null) {
            dto.setRequesterName(entity.getRequester().getFullName());
        }
        if (entity.getSystem() != null) {
            dto.setSystemName(entity.getSystem().getName());
        }
        if (entity.getAssignee() != null) {
            dto.setAssigneeName(entity.getAssignee().getFullName());
        }

        dto.setExpectedCompletionDate(entity.getExpectedCompletionData());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setSubmittedAt(entity.getSubmittedAt());

        return dto;
    }

    public ChangeRequest toEntity(ChangeRequestCreateDto dto, User requester){
        ChangeRequest entity = new ChangeRequest();
        entity.setRequester(requester);
        entity.setChangeDetails(dto.getChangeDetails());
        entity.setUrgencyLevel(dto.getUrgency());

        return entity;
    }


}
