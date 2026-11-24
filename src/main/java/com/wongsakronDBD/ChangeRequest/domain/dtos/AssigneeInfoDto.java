package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * รายละเอียดผู้รับผิดชอบ (ชื่อ + หน้าที่) สำหรับ Response DTO
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AssigneeInfoDto {
    private UUID assigneeId;
    private UUID userId;
    private String name;
    private String duty;
}
