package com.wongsakronDBD.ChangeRequest.domain.dtos.major;

import lombok.Getter;
import lombok.Setter;

/** ขั้น 4: แผนการดำเนินงาน (Change Plan) + แผนกู้คืนระบบ (Roll Back Plan) — เฉพาะ Major */
@Getter
@Setter
public class MajorPlanDto {
    private String changePlanDetail;    // สาเหตุ/กำหนดการ/ผู้เกี่ยวข้อง+ช่องทาง/แผนทดสอบ/ทรัพยากร
    private boolean hasChangePlan;
    private String rollbackPlanDetail;
    private boolean hasRollbackPlan;
    private boolean hasBackupPlan;
    private String backupDetail;
    private String otherDetail;
}
