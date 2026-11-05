package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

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

    @NotNull(message = "กรุณาระบุผลทดสอบของเจ้าของระบบ")
    private TestResult testByOwnerTestResult;

    @NotNull(message = "กรุณาระบุผลทดสอบของผู้ใช้งาน")
    private TestResult testByUserTestResult;

    @NotNull(message = "กรุณาระบุผลทดสอบด้านความปลอดภัย")
    private TestResult testSecurityTestResult;

    @Size(max = 2000, message = "ข้อความยาวเกินไป")
    private String notes;
}
