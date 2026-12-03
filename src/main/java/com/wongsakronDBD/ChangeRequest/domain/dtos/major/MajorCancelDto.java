package com.wongsakronDBD.ChangeRequest.domain.dtos.major;

import lombok.Getter;
import lombok.Setter;

/** ยกเลิกคำร้อง Major ก่อนเข้า IMPLEMENTING (Change Manager หรือผู้ร้องขอ) */
@Getter
@Setter
public class MajorCancelDto {
    private String reason;
}
