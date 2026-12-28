package com.wongsakronDBD.ChangeRequest.services;

import java.util.UUID;

public interface FormDraftService {

    /** คืน JSON ของฉบับร่าง (null ถ้าไม่มี) */
    String getPayload(UUID changeRequestId, String stepKey, UUID userId);

    /** บันทึก/แทนที่ฉบับร่าง แล้วคืนค่าเดิม */
    String savePayload(UUID changeRequestId, String stepKey, UUID userId, String payload);

    /** ลบฉบับร่าง (เช่น หลังส่งฟอร์มสำเร็จ) */
    void delete(UUID changeRequestId, String stepKey, UUID userId);
}
