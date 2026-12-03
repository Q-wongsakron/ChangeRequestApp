package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardAckStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardRecordStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** แบบบันทึก ISMS-3FM-012 (Standard Change) — request/response */
@Getter
@Setter
public class StandardChangeRecordDto {

    // meta (สำหรับ response / auto-fill)
    private UUID changeRequestId;
    private String changeCode;
    private String systemName;
    private String changeDomain;
    private String changeDetails;
    private String incidentId;

    private StandardRecordStatus recordStatus;
    private UUID operatorId;
    private String operatorName;
    private LocalDateTime operatorAt;

    // ส่วนหลัก
    private String steps;
    private String resultDetail;
    private TestResult testResult;
    private String testFailReason;
    private String testerName;

    // ส่วนกู้คืนระบบ
    private boolean hasRollback;
    private String rollbackReason;
    private String rollbackSteps;
    private String rollbackResult;
    private TestResult rollbackTestResult;
    private String rollbackTestFailReason;
    private String rollbackTester;

    // การรับทราบ
    private StandardAckStatus ackStatus;
    private UUID acknowledgedById;
    private String acknowledgedByName;
    private LocalDateTime acknowledgedAt;

    // meta เชิงสิทธิ์/บริบท (สำหรับ UI)
    private Boolean editable;          // ผู้ร้องขอแก้ไขได้หรือไม่ (ยังไม่ถูกรับทราบ + CR อยู่ระหว่างดำเนินการ)
    private Boolean canAcknowledge;    // ผู้ใช้ปัจจุบันรับทราบได้หรือไม่ (System Owner สายตรง / Change Manager)
    private String operatorPosition;   // ตำแหน่งผู้ดำเนินการ (auto-fill)
    private String operatorDepartment; // หน่วยงานผู้ดำเนินการ (auto-fill)
}
