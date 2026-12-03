package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;

/**
 * ลายเซ็นผู้ใช้ (อัปโหลด/อ่าน/ลบ) — เก็บไฟล์ใต้ upload-dir/signatures/<userId>.<ext>
 */
public interface UserSignatureService {

    /** บันทึก/แทนที่ลายเซ็นของผู้ใช้ — คืน path ที่เก็บ */
    String save(User user, MultipartFile file) throws IOException;

    /** อ่านไฟล์ลายเซ็น (null ถ้าไม่มี) */
    Optional<byte[]> get(User user);

    /** ลบลายเซ็น (ไฟล์ + ค่าใน entity) */
    void delete(User user);
}
