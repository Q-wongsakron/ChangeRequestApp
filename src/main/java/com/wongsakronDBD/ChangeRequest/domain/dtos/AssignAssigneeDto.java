package com.wongsakronDBD.ChangeRequest.domain.dtos;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class AssignAssigneeDto {

    @NotNull(message = "กรุณาเลือกผู้รับผิดชอบดำเนินงานอย่างน้อย 1 คน")
    private List<UUID> assigneeId;
}
