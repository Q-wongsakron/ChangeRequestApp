package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.Approvals;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ApprovalRepository extends JpaRepository<Approvals, UUID> {
    List<Approvals> findByChangeRequest(ChangeRequest changeRequest);
    List<Approvals> findByChangeRequestChangeId(UUID changeId);

    // เรียงตามเวลาที่พิจารณา (เก่า → ใหม่)
    List<Approvals> findByChangeRequestChangeIdOrderByDecidedAtAsc(UUID changeId);

    List<Approvals> findByApprovalId(UUID approvalId);

    // คำร้องที่ผู้ใช้เคยพิจารณาอนุมัติ/ไม่อนุมัติ (สำหรับหน้าติดตามการดำเนินงาน)
    List<Approvals> findByApproverId(UUID approverId);
}

