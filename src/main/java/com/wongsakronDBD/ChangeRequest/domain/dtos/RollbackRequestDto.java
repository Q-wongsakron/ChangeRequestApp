package com.wongsakronDBD.ChangeRequest.domain.dtos;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class RollbackRequestDto {

    @NotNull(message = "กรุณาระบุคำร้องที่ต้องการกู้คืน")
    private UUID changeId;

    @NotNull(message = "กรุณาระบุเหตุผลในการกู้คืน")
    private String reason;

    private String schedule;

    private String responsiblePerson;

    private String procedureSteps;

    private String requiredResource;

}
