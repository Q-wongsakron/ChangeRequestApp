package com.wongsakronDBD.ChangeRequest.domain.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ImpactAnalysisDto {

    @NotBlank(message = "กรุณาระบุระบบ/บริการที่ได้รับผลกระทบ")
    private String affectSystems;

    @NotBlank(message = "กรุณาระบุความเสี่ยงหรือจุดอ่อน")
    private String risks;

    @NotBlank(message = "กรุณาระบุมาตรการป้องกันผลกระทบ")
    private String mitigationMeasures;

    @NotNull(message = "กรุณาระบุว่ามีแผนดำเนินงานหรือไม่")
    private Boolean hasChangePlan;

    @NotNull(message = "กรุณาระบุว่ามีแผนสำรองข้อมูลหรือไม่")
    private Boolean hasBackupPlan;

    @NotNull(message = "กรุณาระบุว่ามีแผนกู้คืนระบบหรือไม่")
    private Boolean hasRollBackPlan;

    private String chanePlanDetail;

    private String rollbackPlanDetail;

}
