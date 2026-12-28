package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * รายการ Change Request หนึ่งแถวในหน้ารายงานย้อนหลัง (read-only)
 */
@Getter
@Setter
public class AuditItemDto {
    private UUID changeId;
    private String changeCode;
    private String title;
    private String systemName;
    private Boolean systemInScope;
    private ChangeStatus status;
    private UrgencyLevel urgency;
    private ImpactLevel impactLevel;
    private ChangeType changeType;
    private ChangeCategory changeCategory;
    private String requesterName;
    private List<String> assigneeNames;
    private LocalDateTime createdAt;
    private LocalDateTime submittedAt;
    private LocalDateTime closedAt;
}
