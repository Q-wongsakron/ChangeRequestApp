package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemOwnerAssignmentRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemOwnerAssignmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;

import java.util.List;
import java.util.UUID;

public interface SystemOwnerAssignmentService {

    List<SystemOwnerAssignmentResponseDto> listBySystem(UUID systemId);

    /** รายการมอบหมายทั้งหมด (ADMIN) — ใช้แสดงเจ้าของครบทุกสายในหน้าระบบ */
    List<SystemOwnerAssignmentResponseDto> listAll();

    List<SystemOwnerAssignmentResponseDto> listMine(User currentUser);

    SystemOwnerAssignmentResponseDto create(SystemOwnerAssignmentRequestDto dto);

    void delete(UUID assignmentId);

    /** มี assignment ของ (user, system, สาย) หรือไม่ — ใช้ในการ routing/สิทธิ์ */
    boolean isAssigned(UUID userId, UUID systemId, ChangeCategory ownershipType);

    /** มี System Owner ผูกกับ (ระบบ + สาย) นี้อยู่หรือไม่ (ใช้ตรวจตอนส่งคำร้อง) */
    boolean hasOwner(UUID systemId, ChangeCategory ownershipType);

    /** มี assignment ของ (user, system) สายใดก็ได้ หรือไม่ — ใช้ในหน้าติดตาม */
    boolean isAssignedToSystem(UUID userId, UUID systemId);

    /** ระบบทั้งหมดที่ user นี้ถูก assign (สายใดก็ได้) */
    List<UUID> assignedSystemIds(UUID userId);
}
