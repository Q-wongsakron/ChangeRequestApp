package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** ข้อมูลสำหรับ "ตารางสรุปเหตุการณ์การเปลี่ยนแปลง ประจำเดือน" (รายงานรายเดือน) */
@Getter
@Setter
public class MonthlySummaryDto {
    private int ceYear;               // ปี ค.ศ. (ใช้ในตาราง)
    private int beYear;               // ปี พ.ศ. (ใช้ในหัวเรื่อง)
    private int month;                // 1-12
    private String monthNameTh;       // ชื่อเดือนภาษาไทย
    private String title;             // "ตารางสรุปเหตุการณ์การเปลี่ยนแปลง ประจำเดือน {เดือน} {พ.ศ.}"

    private List<MonthlySummaryRowDto> inScope = new ArrayList<>();
    private List<MonthlySummaryRowDto> outScope = new ArrayList<>();

    private int inScopeYtd;           // สะสมภายใน 1 ม.ค. → สิ้นเดือนที่เลือก (ค.ศ. เดียวกัน)
    private int outScopeYtd;          // สะสมภายนอก

    private String signer1Name;
    private String signer1Position;
    private String signer2Name;
    private String signer2Position;
}
