package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ApprovalResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Approvals;
import org.springframework.stereotype.Component;

@Component
public class ApprovalMapper {
    public ApprovalResponseDto toDto(Approvals entity) {
        ApprovalResponseDto dto = new ApprovalResponseDto();
        dto.setApprovalId(entity.getApprovalId());
        dto.setDecision(entity.getDecision());
        dto.setReason(entity.getReason());
        if(entity.getApprover() != null){
            dto.setApproverName(entity.getApprover().getFullName());
        }

        dto.setDecidedAt(entity.getDecidedAt());
        return dto;
    }

}
