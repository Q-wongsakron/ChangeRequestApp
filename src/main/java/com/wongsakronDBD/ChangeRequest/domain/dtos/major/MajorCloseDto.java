package com.wongsakronDBD.ChangeRequest.domain.dtos.major;

import lombok.Getter;
import lombok.Setter;

/** ขั้น 8-9: ปิดงานหลังเฝ้าระวัง + CAB ลงนามรับทราบผล */
@Getter
@Setter
public class MajorCloseDto {
    /** ตรวจพบผลกระทบระหว่างเฝ้าระวังหรือไม่ (true = วนกลับไปปรับแผน) */
    private boolean impactFound = false;
    private String note;
    /** สำหรับ CAB ack */
    private String ackNote;
}
