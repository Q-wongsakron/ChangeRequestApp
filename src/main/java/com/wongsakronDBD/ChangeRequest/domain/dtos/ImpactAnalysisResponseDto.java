package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class ImpactAnalysisResponseDto {
    private UUID impactId;
    private String affectedSystems;
    private String risks;
    private String mitigationMeasures;
    private Boolean hasChangePlan;
    private Boolean hasBackupPlan;
    private Boolean hasRollbackPlan;
    private String changePlanDetail;
    private String rollbackPlanDetail;
    private String analyzedByName;
    private LocalDateTime analyzedAt;
}
