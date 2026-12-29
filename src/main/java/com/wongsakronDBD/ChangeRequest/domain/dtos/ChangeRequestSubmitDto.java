package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCodePrefix;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
public class ChangeRequestSubmitDto {

    // ประเภทการเปลี่ยนแปลง (Hardware/Application) — ผู้ร้องขอเลือก (บังคับ)
    @NotNull(message = "กรุณาเลือกประเภทการเปลี่ยนแปลง (Hardware/Application)")
    private ChangeCategory changeCategory;

    // Standard (Pre-Approved): เปิดงานได้ทันที ไม่ผ่านขั้นอนุมัติ
    private Boolean standardPreApproved;

    // คำนำหน้ารหัส 3 ตัวแรก (CHI/CHS/CHN/CHM) — ผู้ร้องขอเลือก (ไม่มีผลต่อ workflow)
    private ChangeCodePrefix codePrefix;

    @NotBlank(message = "กรุณาระบุรายละเอียดการเปลี่ยนแปลง")
    @Size(max = 5000, message = "รายละเอียดการเปลี่ยนแปลงยาวเกินไป")
    private String changeDetails;

    // ฟอร์มกำหนดให้กรอก "รายละเอียด พร้อมด้วยเหตุผล"
    @NotBlank(message = "กรุณาระบุเหตุผลการเปลี่ยนแปลง")
    @Size(max = 5000, message = "เหตุผลการเปลี่ยนแปลงยาวเกินไป")
    private String changeReason;

    @NotNull(message = "กรุณาระบุความเร่งด่วน")
    private UrgencyLevel urgency;

    @NotNull(message = "กรุณาระบุระบบที่เกี่ยวข้อง")
    private UUID systemId;

    // วันที่คาดว่าจะเสร็จสิ้น (optional)
    private LocalDate expectedCompletionDate;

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

    // บังคับเมื่อ externalRequester = true (ผู้ดูแลระบบ จนท. DBD ที่ลงนามกำกับ)
    private UUID sponsorSystemAdminId;
}
