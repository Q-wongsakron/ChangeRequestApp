package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ImpactAnalysisResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ImpactAnalyses;
import org.springframework.stereotype.Component;

@Component
public class ImpactAnalysisMapper {
    public ImpactAnalysisResponseDto toDto(ImpactAnalyses entity){
        ImpactAnalysisResponseDto dto = new ImpactAnalysisResponseDto();
        dto.setImpactId(entity.getImpactId());
        dto.setSystemCategory(entity.getSystemCategory());
        dto.setAffectedSystems(entity.getAffectedSystems());
        dto.setRisks(entity.getRisks());
        dto.setMitigationMeasures(entity.getMitigationMeasures());
        dto.setHasChangePlan(entity.isHasChangePlan());
        dto.setHasBackupPlan(entity.isHasBackupPlan());
        dto.setHasRollbackPlan(entity.isHasRollbackPlan());
        dto.setChangePlanDetail(entity.getChangePlanDetail());
        dto.setRollbackPlanDetail(entity.getRollbackPlanDetail());
        dto.setBackupDetail(entity.getBackupDetail());
        dto.setOtherDetail(entity.getOtherDetail());
        if(entity.getAnalyzedBy() != null){
            dto.setAnalyzedByName(entity.getAnalyzedBy().getFullName());
        }
        dto.setAnalyzedAt(entity.getAnalyzedAt());

        // Change Manager ลงนาม
        if (entity.getReviewedBy() != null) {
            dto.setReviewedByName(entity.getReviewedBy().getFullName());
        }
        dto.setReviewedAt(entity.getReviewedAt());
        dto.setReviewNote(entity.getReviewNote());

        return dto;

    }
}
