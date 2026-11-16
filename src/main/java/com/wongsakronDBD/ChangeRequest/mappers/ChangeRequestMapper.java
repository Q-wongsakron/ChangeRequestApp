package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestCreateDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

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
        dto.setRequiresCabApproval(entity.getRequiresCabApproval());

        if (entity.getRequester() != null) {
            dto.setRequesterName(entity.getRequester().getFullName());
        }
        if (entity.getSystem() != null) {
            dto.setSystemName(entity.getSystem().getName());
        }
        if (entity.getChangeRequestAssignees() != null) {
            List<String> assignees = entity.getChangeRequestAssignees().stream()
                    .map(link -> link.getUser() != null ? link.getUser().getFullName() : null)
                    .filter(Objects::nonNull)
                    .toList();
            dto.setAssignees(assignees);
            dto.setAssigneeName(assignees.isEmpty() ? null : String.join(", ", assignees));
        }
        if (entity.getAcknowledgedBy() != null) {
            dto.setAcknowledgedByName(entity.getAcknowledgedBy().getFullName());
            dto.setAcknowledgedAt(entity.getAcknowledgedAt());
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
