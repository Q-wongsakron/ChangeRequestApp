package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCodePrefix;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/**
 * DTO สำหรับสร้าง/แก้ไขคำร้อง (หน้า 1 ส่วน ก.)
 * ทุก field เป็น optional เพื่อรองรับ Progressive Save (บันทึกร่างได้ทีละส่วน)
 */
@Getter
@Setter
public class ChangeRequestCreateDto {

    // ประเภทการเปลี่ยนแปลง (Hardware/Application) — ผู้ร้องขอเลือก (บังคับตอน submit)
    private ChangeCategory changeCategory;
    private Boolean standardPreApproved;

    // คำนำหน้ารหัส 3 ตัวแรก (CHI/CHS/CHN/CHM) — ผู้ร้องขอเลือก (ไม่มีผลต่อ workflow)
    private ChangeCodePrefix codePrefix;

    @Size(max = 5000, message = "รายละเอียดการเปลี่ยนแปลงยาวเกินไป")
    private String changeDetails;

    // เหตุผลการเปลี่ยนแปลง (ฟอร์มระบุ "รายละเอียด พร้อมด้วยเหตุผล")
    @Size(max = 5000, message = "เหตุผลการเปลี่ยนแปลงยาวเกินไป")
    private String changeReason;

    private UrgencyLevel urgency;

    // เลขอ้างอิงเหตุการณ์ (Incident ID)
    @Size(max = 50)
    private String incidentId;

    // ----- ผู้ร้องขอเป็นบุคคลภายนอก -----
    private Boolean externalRequester = false;

    @Size(max = 150)
    private String externalRequesterName;

    @Size(max = 150)
    private String externalRequesterPosition;

    @Size(max = 50)
    private String externalRequesterPhone;

    @Email(message = "รูปแบบอีเมลไม่ถูกต้อง")
    @Size(max = 150)
    private String externalRequesterEmail;

    @Size(max = 150)
    private String externalRequesterDepartment;

    // ผู้ดูแลระบบ จนท. DBD ที่ลงนามกำกับ (บังคับเมื่อ externalRequester = true ตอน submit)
    private UUID sponsorSystemAdminId;
}
