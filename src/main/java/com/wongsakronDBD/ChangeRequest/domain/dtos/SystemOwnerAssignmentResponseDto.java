package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class SystemOwnerAssignmentResponseDto {
    private UUID assignmentId;
    private UUID userId;
    private String userName;
    private UUID systemId;
    private String systemName;
    private ChangeCategory ownershipType;
    private LocalDateTime createdAt;
}
