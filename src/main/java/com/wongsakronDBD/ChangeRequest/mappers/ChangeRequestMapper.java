package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AssigneeInfoDto;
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
      dto.setMonthlyReportCode(entity.getMonthlyReportCode());
        dto.setIncidentId(entity.getIncidentId());
        dto.setChangeDetails(entity.getChangeDetails());
        dto.setChangeReason(entity.getChangeReason());
        dto.setRequesterUrgency(entity.getRequesterUrgency());
        dto.setSystemOwnerUrgency(entity.getSystemOwnerUrgency());
        // ค่าที่มีผลใช้จริง: ความเร่งด่วนทางการของ System Owner ถ้ามี ไม่งั้นใช้ของผู้ยื่น
        dto.setUrgency(entity.getSystemOwnerUrgency() != null ? entity.getSystemOwnerUrgency() : entity.getRequesterUrgency());
        dto.setImpactLevel(entity.getImpactLevel());
        dto.setChangeType(entity.getChangeType());
        dto.setChangeCategory(entity.getChangeCategory());
        dto.setCodePrefix(entity.getCodePrefix() != null ? entity.getCodePrefix().name() : null);
        dto.setStatus(entity.getStatus());
        dto.setRequiresCabApproval(entity.getRequiresCabApproval());

        // ผู้ร้องขอบุคคลภายนอก (ฟอร์มหน้า 1 ส่วน ก.)
        dto.setExternalRequester(entity.getExternalRequester());
        dto.setExternalRequesterName(entity.getExternalRequesterName());
        dto.setExternalRequesterPosition(entity.getExternalRequesterPosition());
        dto.setExternalRequesterPhone(entity.getExternalRequesterPhone());
        dto.setExternalRequesterEmail(entity.getExternalRequesterEmail());
        dto.setExternalRequesterDepartment(entity.getExternalRequesterDepartment());
        if (entity.getSponsorSystemAdmin() != null) {
            dto.setSponsorSystemAdminName(entity.getSponsorSystemAdmin().getFullName());
        }
        dto.setSponsorSignedAt(entity.getSponsorSignedAt());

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

            List<AssigneeInfoDto> details = entity.getChangeRequestAssignees().stream()
                    .filter(link -> link.getUser() != null)
                    .map(link -> new AssigneeInfoDto(
                            link.getAssigneeId(),
                            link.getUser().getId(),
                            link.getUser().getFullName(),
                            link.getDuty()))
                    .toList();
            dto.setAssigneeDetails(details);
        }
        if (entity.getAcknowledgedBy() != null) {
            dto.setAcknowledgedByName(entity.getAcknowledgedBy().getFullName());
            dto.setAcknowledgedByPosition(entity.getAcknowledgedBy().getPosition());
            dto.setAcknowledgedAt(entity.getAcknowledgedAt());
        }

        dto.setExpectedCompletionDate(entity.getExpectedCompletionData());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setSubmittedAt(entity.getSubmittedAt());
        dto.setExecutionResultEvidence(entity.getExecutionResultEvidence());
        dto.setTestResultEvidence(entity.getTestResultEvidence());

        return dto;
    }

    public ChangeRequest toEntity(ChangeRequestCreateDto dto, User requester){
        ChangeRequest entity = new ChangeRequest();
        entity.setRequester(requester);
        entity.setChangeDetails(dto.getChangeDetails());
        entity.setChangeReason(dto.getChangeReason());
        entity.setIncidentId(dto.getIncidentId());
        entity.setRequesterUrgency(dto.getUrgency());
        entity.setChangeCategory(dto.getChangeCategory());
        entity.setCodePrefix(dto.getCodePrefix());
        entity.setExternalRequester(Boolean.TRUE.equals(dto.getExternalRequester()));
        entity.setExternalRequesterName(dto.getExternalRequesterName());
        entity.setExternalRequesterPosition(dto.getExternalRequesterPosition());
        entity.setExternalRequesterPhone(dto.getExternalRequesterPhone());
        entity.setExternalRequesterEmail(dto.getExternalRequesterEmail());
        entity.setExternalRequesterDepartment(dto.getExternalRequesterDepartment());

        return entity;
    }


}
