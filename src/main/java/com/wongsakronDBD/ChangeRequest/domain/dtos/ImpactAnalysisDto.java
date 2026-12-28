package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.SystemCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class ImpactAnalysisDto {

    // ประเภทระบบงาน — optional เพื่อไม่ให้ frontend เดิมพัง (ฟอร์มแนะนำให้ระบุ)
    private SystemCategory systemCategory;

    /** ระดับผลกระทบ (System Owner จัดระดับในขั้นนี้ — ยุบรวมมาจากขั้น classify เดิม) */
    private ImpactLevel impactLevel;

    /** ความเร่งด่วนที่ System Owner พิจารณา (ค่าทางการ; ฟอร์ม ส่วน ข) */
    private UrgencyLevel urgency;

    /** ประเภทการเปลี่ยนแปลง (SO เลือกในขั้นนี้ก่อนย้ายไปให้ CM ในงานข้อ 5) */
    private ChangeType changeType;

    @NotBlank(message = "กรุณาระบุระบบ/บริการที่ได้รับผลกระทบ")
    private String affectSystems;

    @NotBlank(message = "กรุณาระบุความเสี่ยงหรือจุดอ่อน")
    private String risks;

    @NotBlank(message = "กรุณาระบุมาตรการป้องกันผลกระทบ")
    private String mitigationMeasures;

    @NotNull(message = "กรุณาระบุว่ามีแผนดำเนินงานหรือไม่")
    private Boolean hasChangePlan;

    @NotNull(message = "กรุณาระบุว่ามีแผนสำรองข้อมูลหรือไม่")
    private Boolean hasBackupPlan;

    @NotNull(message = "กรุณาระบุว่ามีแผนกู้คืนระบบหรือไม่")
    private Boolean hasRollBackPlan;

    private String chanePlanDetail;

    private String rollbackPlanDetail;

    // รายละเอียดการสำรองข้อมูล
    private String backupDetail;

    // รายละเอียดช่อง "อื่นๆ"
    private String otherDetail;

    // ผู้รับผิดชอบ (Assignee) ที่มอบหมายพร้อมกับผลวิเคราะห์ — System Owner ทำในขั้นตอนนี้
    private List<AssignAssigneeDto.AssigneeItem> assignees;

    /** true = บันทึกแบบ "แก้ไขข้อมูล" ของ ADMIN — ไม่เปลี่ยนสถานะคำร้อง */
    private Boolean keepStatus;
}
