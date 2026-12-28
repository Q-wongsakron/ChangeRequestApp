package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.MonthlySummaryDto;

public interface MonthlySummaryService {

    /**
     * สร้างข้อมูลรายงานรายเดือน "ตารางสรุปเหตุการณ์การเปลี่ยนแปลง ประจำเดือน"
     * @param ceYear ปี ค.ศ. ที่เลือก (ค.ศ. — หัวเรื่องจะแสดงเป็น พ.ศ.)
     * @param month  เดือน 1-12
     */
    MonthlySummaryDto build(int ceYear, int month);
}
