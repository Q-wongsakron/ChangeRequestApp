package com.wongsakronDBD.ChangeRequest.domain.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class SystemsOwnCreateDto {

    @NotBlank(message = "กรุณาระบุชื่อระบบ")
    private String name;

    private String description;

    @NotNull(message = "กรุณาระบุผู้ดูแลระบบ (System Owner)")
    private UUID systemOwnerId;

    @NotNull(message = "กรุณาระบุเจ้าของบริการ (Service Owner)")
    private UUID serviceOwnerId;
}
