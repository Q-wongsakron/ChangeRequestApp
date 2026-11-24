package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

/**
 * มอบหมายผู้รับผิดชอบ (หน้า 3 ส่วนบน)
 * รองรับ 2 รูปแบบเพื่อความเข้ากันได้กับ frontend เดิม:
 *  - {@code assigneeId}: รายชื่อ id เท่านั้น (แบบเดิม)
 *  - {@code assignees}: รายการ {@code { assigneeId, duty }} (แบบใหม่ มีหน้าที่)
 * ถ้าส่งมาทั้งคู่ ระบบจะรวมรายชื่อและใช้ duty จาก {@code assignees}
 */
@Getter
@Setter
public class AssignAssigneeDto {

    private List<UUID> assigneeId;

    private List<AssigneeItem> assignees;

    @Getter
    @Setter
    public static class AssigneeItem {
        private UUID assigneeId;
        private String duty;
    }
}
