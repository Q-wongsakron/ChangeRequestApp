package com.wongsakronDBD.ChangeRequest.domain.dtos.major;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import lombok.Getter;
import lombok.Setter;

/** ขั้น 5: มติของ CAB (รายคน) — APPROVED / REJECTED */
@Getter
@Setter
public class MajorDecisionDto {
    private ApprovalDecision decision;
    private String reason;
    /** true = ยุติคำขอเป็น REJECTED ทันที; false = ไม่อนุมัติแต่ให้วนกลับไปปรับแผน (PLAN_PREPARATION) */
    private boolean terminate = false;
}
