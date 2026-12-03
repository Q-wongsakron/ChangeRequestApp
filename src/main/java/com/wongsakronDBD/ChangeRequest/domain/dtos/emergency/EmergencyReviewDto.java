package com.wongsakronDBD.ChangeRequest.domain.dtos.emergency;

import lombok.Getter;
import lombok.Setter;

/** งานหลังปิด (post-review): SO ตรวจสอบ / CM รายงานและแจ้ง requester */
@Getter
@Setter
public class EmergencyReviewDto {
    private String note;
    /** CM: แจ้งผู้ร้องขอแล้วหรือไม่ */
    private boolean requesterNotified = false;
}
