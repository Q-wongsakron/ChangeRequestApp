package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class ChangeRequestResponseDto {

    private UUID changeId;
    private String changeCode;
    private String changeDetails;
    private UrgencyLevel urgency;
    private ImpactLevel impactLevel;
    private ChangeType changeType;
    private ChangeStatus status;
    private Boolean requiresCabApproval;

    private String requesterName;
    private String systemName;
    private String assigneeName;
    private List<String> assignees;

    private String acknowledgedByName;
    private LocalDateTime acknowledgedAt;

    private LocalDate expectedCompletionDate;
    private LocalDateTime createdAt;
    private LocalDateTime submittedAt;
}
