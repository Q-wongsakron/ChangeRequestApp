package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class ApprovalResponseDto {
    private UUID approvalId;
    private ApprovalDecision decision;
    private String reason;
    private String approverName;
    private LocalDateTime decidedAt;

}
