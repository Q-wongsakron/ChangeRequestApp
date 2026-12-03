package com.wongsakronDBD.ChangeRequest.domain.dtos.emergency;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import lombok.Getter;
import lombok.Setter;

/** การพิจารณาของ Service Owner (ทำได้ตลอดหลัง SUBMITTED ก่อน CLOSED_SUCCESS; อนุมัติย้อนหลังได้) */
@Getter
@Setter
public class EmergencyApproveDto {
    private ApprovalDecision decision;
    private String reason;
    /** งานหลังปิด: SO ตรวจสอบการเปลี่ยนแปลง (หมายเหตุ) */
    private String soReviewNote;
}
