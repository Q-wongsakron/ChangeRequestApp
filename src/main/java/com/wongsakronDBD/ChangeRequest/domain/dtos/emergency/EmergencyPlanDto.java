package com.wongsakronDBD.ChangeRequest.domain.dtos.emergency;

import lombok.Getter;
import lombok.Setter;

/** ผลวิเคราะห์ผลกระทบ + แผนการดำเนินงาน/กู้คืน ของ Emergency (กรอกได้ทั้งก่อนและย้อนหลัง) */
@Getter
@Setter
public class EmergencyPlanDto {
    private String affectedSystems;
    private String risks;
    private String mitigationMeasures;
    private String changePlanDetail;
    private boolean hasChangePlan;
    private String rollbackPlanDetail;
    private boolean hasRollbackPlan;
}
