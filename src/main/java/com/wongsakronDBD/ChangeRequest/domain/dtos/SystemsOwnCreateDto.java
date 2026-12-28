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

    // ผู้ดูแลระบบ (System Owner) — optional ที่ระดับระบบ (การกำหนดสายใช้ตาราง system_owner_assignment)
    private UUID systemOwnerId;

    @NotNull(message = "กรุณาระบุเจ้าของบริการ (Service Owner)")
    private UUID serviceOwnerId;
    private Boolean inScope;
}
