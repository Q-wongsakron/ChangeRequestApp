package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeMeetingDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeMeetingResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;

import java.util.UUID;

/**
 * การจัดประชุมสรุปผลการเปลี่ยนแปลง (หน้า 3 ของแบบฟอร์ม ISMS-3FM-011 — "ถ้ามี")
 */
public interface ChangeMeetingService {

    /** สร้างหรือแก้ไขข้อมูลการประชุมของคำร้อง (1:1) */
    ChangeMeetingResponseDto upsert(UUID changeRequestId, ChangeMeetingDto dto, User currentUser);

    /** ดูข้อมูลการประชุมของคำร้อง */
    ChangeMeetingResponseDto get(UUID changeRequestId, User currentUser);
}
