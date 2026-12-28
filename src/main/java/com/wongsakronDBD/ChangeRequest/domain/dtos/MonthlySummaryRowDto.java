package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

/** 1 แถวในตารางรายงานรายเดือน (ภายใน/ภายนอกขอบเขต) */
@Getter
@Setter
public class MonthlySummaryRowDto {
    private String receivedDate;    // รับเรื่อง (dd/MM/yyyy — ค.ศ.)
    private String changeId;        // Change ID (monthly_report_code)
    private String approvedDate;    // อนุมัติ (dd/MM/yyyy)
    private String completedDate;   // ดำเนินการแล้วเสร็จ (dd/MM/yyyy)
    private String assignee;        // ผู้ดำเนินการเปลี่ยนแปลง
    private String detail;          // รายละเอียด
}
