package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * คำขอพิจารณารับคำร้องเบื้องต้น (Initial Approval) — APPROVED / REJECTED
 */
@Getter
@Setter
public class InitialDecisionDto {

    @NotNull(message = "กรุณาระบุผลการพิจารณา (อนุมัติ/ไม่อนุมัติ)")
    private ApprovalDecision decision;

    private String note;
}
