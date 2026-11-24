package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangeRequestClassifyDto {

        // System Owner/Change Manager กำหนดประเภท
        @NotNull(message = "กรุณาระบุระดับผลกระทบ")
        private ImpactLevel impactLevel;

        @NotNull(message = "กรุณาระบุประเภทการเปลี่ยนแปลง")
        private ChangeType changeType;

        // ระดับความเร่งด่วน (หน้า 2) — ถ้าไม่ส่งมาจะคงค่าเดิมของผู้ร้องขอ
        private UrgencyLevel urgency;
}
