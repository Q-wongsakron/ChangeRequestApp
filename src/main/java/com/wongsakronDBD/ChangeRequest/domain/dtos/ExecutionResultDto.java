package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * ผลการดำเนินงาน + ผลการทดสอบ 3 ชุด (หน้า 3 ส่วน ค.)
 *
 * การทดสอบแต่ละชุด (เจ้าของระบบ/ผู้ใช้/Security) มี: performed, testResult, testerName, testDate, condition
 * - ถ้า performed = true ต้องมี testResult, testerName, testDate
 * - ถ้า testResult = PASSED_WITH_CONDITIONS ต้องมี condition
 * - ถ้า performed = false ระบบจะบังคับ testResult = NOT_TESTED
 * (การตรวจละเอียดทำใน service เพื่อให้ performed/testResult เป็น optional ได้)
 */
@Getter
@Setter
public class ExecutionResultDto {

    @NotNull(message = "กรุณาระบุผลการดำเนินงาน (สำเร็จ/ไม่สำเร็จ)")
    private Boolean success;

    @Size(max = 2000, message = "รายละเอียดยาวเกินไป")
    private String failureReason;

    @NotNull(message = "กรุณาระบุว่ามีการกู้คืนระบบหรือไม่")
    private Boolean rollbackPerformed;

    private String rollbackNotes;

    // วันที่ดำเนินการ (LocalDate)
    private LocalDate executionDate;

    // ----- เจ้าของระบบ -----
    private Boolean testByOwnerPerformed;
    private TestResult testByOwnerTestResult;
    private String testByOwnerTesterName;
    private LocalDate testByOwnerTestDate;
    private String testByOwnerCondition;

    // ----- ผู้ใช้ -----
    private Boolean testByUserPerformed;
    private TestResult testByUserTestResult;
    private String testByUserTesterName;
    private LocalDate testByUserTestDate;
    private String testByUserCondition;

    // ----- Security -----
    private Boolean testSecurityPerformed;
    private TestResult testSecurityTestResult;
    private String testSecurityTesterName;
    private LocalDate testSecurityTestDate;
    private String testSecurityCondition;

    @Size(max = 2000, message = "ข้อความยาวเกินไป")
    private String notes;

    /** true = บันทึกแบบ "แก้ไขข้อมูล" ของ ADMIN — ไม่เปลี่ยนสถานะคำร้อง */
    private Boolean keepStatus;
}
