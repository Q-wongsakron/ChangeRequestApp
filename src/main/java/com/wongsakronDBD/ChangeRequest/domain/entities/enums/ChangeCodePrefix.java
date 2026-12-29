package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

/**
 * คำนำหน้ารหัสคำร้อง 3 ตัวแรก ที่ "ผู้ร้องขอ" เลือกตอนสร้างคำร้อง (ใช้เป็นคำนำหน้ารหัสเท่านั้น)
 * ไม่มีผลต่อ changeCategory / changeType / workflow
 * รูปแบบรหัส: {prefix}-{ปีพ.ศ. 2 หลัก}{เดือน 2 หลัก}-{เลขรัน 3 หลัก}
 *
 * CHI = Change Incident, CHS = Change Application, CHN = Change Hardware, CHM = Major Change
 */
public enum ChangeCodePrefix {
    CHI,
    CHS,
    CHN,
    CHM
}
