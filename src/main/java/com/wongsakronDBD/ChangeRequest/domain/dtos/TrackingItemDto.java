package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * รายการสำหรับหน้า "ติดตามการดำเนินงาน" (read-only)
 * รวมคำร้องที่ผู้ใช้ "เคยดำเนินการ/อนุมัติ/ลงนาม" หรือ "เคยถูกมอบหมายเป็นผู้รับผิดชอบ"
 * พร้อมระบุบทบาทที่ผู้ใช้เคยมีในคำร้องนั้น (myRoles) เพื่อใช้จัดกลุ่ม/กรองฝั่งหน้าเว็บ
 */
@Getter
@Setter
public class TrackingItemDto {

    private UUID changeId;
    private String changeCode;
    private ChangeStatus status;
    private ChangeType changeType;
    private ChangeCategory changeCategory;
    private ImpactLevel impactLevel;
    private UrgencyLevel urgency;

    private String systemName;
    private String requesterName;
    private String changeDetails;

    private LocalDate expectedCompletionDate;
    private LocalDateTime createdAt;

    /** บทบาทที่ผู้ใช้เคยมีในคำร้องนี้: ANALYZER / REVIEWER / APPROVER / EXECUTOR / ACKNOWLEDGER / ASSIGNEE */
    private List<String> myRoles;

    /** เวลาที่ผู้ใช้กระทำล่าสุดในคำร้องนี้ (ใช้เรียงลำดับ) */
    private LocalDateTime myLastActionAt;
}
