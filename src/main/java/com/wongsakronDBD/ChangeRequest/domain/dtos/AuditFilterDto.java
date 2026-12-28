package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * ตัวกรองของหน้า "รายงานย้อนหลัง" (AND logic ทุกตัว)
 */
@Getter
@Setter
public class AuditFilterDto {
    private LocalDate from;
    private LocalDate to;
    private List<UUID> systemIds;
    private List<ChangeStatus> statuses;
    private List<ChangeCategory> changeCategories;
    private List<UrgencyLevel> urgencies;
    private List<ImpactLevel> impactLevels;
    private String q;
    private Boolean inScope;

    public boolean isEmpty() {
        return from == null && to == null
                && (systemIds == null || systemIds.isEmpty())
                && (statuses == null || statuses.isEmpty())
                && (changeCategories == null || changeCategories.isEmpty())
                && (urgencies == null || urgencies.isEmpty())
                && (impactLevels == null || impactLevels.isEmpty())
                && (q == null || q.isBlank());
    }
}
