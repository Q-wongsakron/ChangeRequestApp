package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ApprovalDecisionDto {
    @NotNull(message = "กรุณาระบุผลการพิจารณา")
    private ApprovalDecision decision;

    @Size(max = 2000, message = "เหตุผลยาวเกินไป")
    private String reason;
}
