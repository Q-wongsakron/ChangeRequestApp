package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * สรุปภาพรวม (summary cards) ของหน้ารายงานย้อนหลัง
 */
@Getter
@Setter
public class AuditSummaryDto {
    private long total;

    private long draft;
    private long inProgress;       // SUBMITTED..MONITORING
    private long closedSuccess;    // CLOSED_SUCCESS
    private long closedFailed;     // CLOSED_FAILED
    private long rejected;         // REJECTED
    private long cancelled;        // CANCELLED

    // เปรียบเทียบกับช่วงก่อนหน้า (ความยาวเท่ากัน)
    private long prevTotal;
    private LocalDate prevFrom;
    private LocalDate prevTo;
}
