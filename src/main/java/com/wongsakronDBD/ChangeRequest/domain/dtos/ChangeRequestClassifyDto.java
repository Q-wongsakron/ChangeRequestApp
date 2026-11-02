package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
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

}
