package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.SystemCategory;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class ImpactAnalysisResponseDto {
    private UUID impactId;
    private SystemCategory systemCategory;
    private String affectedSystems;
    private String risks;
    private String mitigationMeasures;
    private Boolean hasChangePlan;
    private Boolean hasBackupPlan;
    private Boolean hasRollbackPlan;
    private String changePlanDetail;
    private String rollbackPlanDetail;
    private String backupDetail;
    private String otherDetail;
    private String analyzedByName;
    private LocalDateTime analyzedAt;

    // Change Manager ลงนาม (หน้า 2)
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private String reviewNote;
}
