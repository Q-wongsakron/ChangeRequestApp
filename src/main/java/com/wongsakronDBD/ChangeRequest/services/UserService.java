package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.RegisterRequest;
import com.wongsakronDBD.ChangeRequest.domain.dtos.UserResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;

import java.util.List;
import java.util.UUID;

public interface UserService {

    /** สร้างผู้ใช้ด้วยบทบาทที่กำหนด (ผู้เรียกเป็นคนตัดสินสิทธิ์) */
    UserResponseDto create(RegisterRequest request, List<Role> roles);

    UserResponseDto setActive(UUID userId, boolean active);

    /** ตั้ง/รีเซ็ตรหัสผ่านของผู้ใช้ (เฉพาะ ADMIN) */
    void resetPassword(UUID userId, String newPassword);

    /** ลบผู้ใช้ (เฉพาะ ADMIN) — ลบไม่ได้ถ้ามีข้อมูลอ้างอิง หรือเป็น ADMIN คนสุดท้าย/ตัวเอง */
    void delete(UUID userId, com.wongsakronDBD.ChangeRequest.domain.entities.User currentUser);

    /** true เมื่อยังไม่มีผู้ใช้ในระบบเลย (อนุญาตให้สมัครคนแรกเพื่อ bootstrap) */
    boolean isBootstrap();
}
