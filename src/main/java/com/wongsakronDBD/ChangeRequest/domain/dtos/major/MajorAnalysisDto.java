package com.wongsakronDBD.ChangeRequest.domain.dtos.major;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** ขั้น 2: ผลวิเคราะห์ผลกระทบ 4 หัวข้อ + กำหนดผู้รับผิดชอบ (Assignee) — เฉพาะ Major */
@Getter
@Setter
public class MajorAnalysisDto {
    private String systemCategory;      // HARDWARE / APPLICATION (ตาม ChangeCategory)
    private String affectedSystems;     // ระบบ/กระบวนการที่เกี่ยวข้อง
    private String risks;               // ภาวะเสี่ยง/จุดอ่อน
    private String potentialImpact;     // ผลกระทบที่อาจเกิด
    private String mitigationMeasures;  // มาตรการป้องกัน/ลดผลกระทบ
    private List<Assignee> assignees = new ArrayList<>();

    @Getter
    @Setter
    public static class Assignee {
        private UUID userId;
        private String duty;
    }
}
