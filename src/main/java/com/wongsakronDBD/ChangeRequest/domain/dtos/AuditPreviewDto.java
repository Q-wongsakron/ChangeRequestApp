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

/**
 * ข้อมูลย่อสำหรับ preview ในหน้ารายงานย้อนหลัง (ไม่ผูกกับ canView แบบเจ้าของระบบ)
 */
@Getter
@Setter
public class AuditPreviewDto {
    private UUID changeId;
    private String changeCode;
    private String changeDetails;
    private String changeReason;
    private String systemName;
    private ChangeStatus status;
    private UrgencyLevel urgency;
    private ImpactLevel impactLevel;
    private ChangeType changeType;
    private String requesterName;
    private LocalDateTime createdAt;
    private LocalDateTime submittedAt;
    private LocalDate expectedCompletionDate;
    private List<String> assigneeNames;
    private List<TimelineItem> timeline;

    @Getter
    @Setter
    public static class TimelineItem {
        private ChangeStatus status;
        private String changedByName;
        private LocalDateTime changedAt;
        private String note;
    }
}
