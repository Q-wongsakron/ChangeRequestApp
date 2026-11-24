package com.wongsakronDBD.ChangeRequest.domain.dtos;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangeRequestCloseDto {

    @NotNull(message = "กรุณาระบุว่าพบผลกระทบหลังดำเนินการหรือไม่")
    private Boolean impactFound;

    private Boolean giveUp = false;   // ใหม่: true = ตัดสินใจเลิกทำต่อ ปิดเป็น CLOSED_FAILED

    // ปิดงานทันที: true = ข้ามการเฝ้าระวังครบกำหนด (ไม่ต้องรอ 3 วันทำการ)
    private Boolean immediate = false;

    @Size(max = 2000, message = "รายละเอียดยาวเกินไป")
    private String note;

}

