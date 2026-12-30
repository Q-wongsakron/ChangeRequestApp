package com.wongsakronDBD.ChangeRequest.domain.dtos;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

/** ให้ผู้ดูแลระบบแก้รหัสคำร้อง (change id) — รูปแบบ XXX-YYMM-NNN */
@Getter
@Setter
public class ChangeCodeUpdateDto {

    @NotBlank(message = "กรุณาระบุรหัสคำร้อง")
    private String changeCode;
}
