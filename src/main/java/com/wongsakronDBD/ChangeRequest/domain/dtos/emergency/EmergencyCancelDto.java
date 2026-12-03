package com.wongsakronDBD.ChangeRequest.domain.dtos.emergency;

import lombok.Getter;
import lombok.Setter;

/** ยกเลิกคำร้อง Emergency ก่อนเข้า IMPLEMENTING (ผู้ร้องขอ + ต้องมีเหตุผล) */
@Getter
@Setter
public class EmergencyCancelDto {
    private String reason;
}
