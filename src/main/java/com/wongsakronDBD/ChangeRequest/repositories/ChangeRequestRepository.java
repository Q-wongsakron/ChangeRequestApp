package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;


public interface ChangeRequestRepository extends JpaRepository<ChangeRequest, UUID>, JpaSpecificationExecutor<ChangeRequest> {
    List<ChangeRequest> findByRequester(User requester);
    List<ChangeRequest> findByChangeRequestAssigneesUserId(UUID userId);
    List<ChangeRequest> findByStatus(ChangeStatus status);

    // ออกเลขรันรหัสคำร้องแบบ atomic จาก sequence (กันรหัสชนกันเมื่อส่งพร้อมกัน)
    @Query(value = "select nextval('change_request_code_seq')", nativeQuery = true)
    Long nextChangeCodeSequence();

    // แบบแบ่งหน้า (paging) สำหรับหน้าลิสต์ของผู้ใช้
    Page<ChangeRequest> findByRequester(User requester, Pageable pageable);
    Page<ChangeRequest> findByRequesterAndStatus(User requester, ChangeStatus status, Pageable pageable);

    // คำร้องที่ปิดแล้วแต่ยังไม่ได้รับการลงนามรับทราบ (งานค้างของ Service Owner)
    List<ChangeRequest> findByStatusAndAcknowledgedByIsNull(ChangeStatus status);

    // งานตามขอบเขตของเจ้าของระบบ (System Owner / Service Owner เห็นเฉพาะระบบที่ตัวเองดูแล)
    List<ChangeRequest> findByStatusAndSystemServiceOwn(ChangeStatus status, User serviceOwn);
    List<ChangeRequest> findByStatusAndAcknowledgedByIsNullAndSystemServiceOwn(ChangeStatus status, User serviceOwn);

    // งานรออนุมัติของ Service Owner — ต้องผ่านการลงนามทบทวนโดย Change Manager แล้วเท่านั้น
    List<ChangeRequest> findByStatusAndSystemServiceOwnAndImpactAnalysisReviewedByIsNotNull(ChangeStatus status, User serviceOwn);

    // คำร้องทั้งหมดของระบบที่ผู้ใช้เป็นเจ้าของระบบ (ทุกสถานะ) — ให้ยังเห็นรายการที่เคยดำเนินการ/อนุมัติไปแล้ว
    List<ChangeRequest> findBySystemSystemOwn(User systemOwn);
    List<ChangeRequest> findBySystemServiceOwn(User serviceOwn);

    // งานของ CAB (คำร้องที่ต้องอนุมัติโดย CAB)
    List<ChangeRequest> findByStatusAndRequiresCabApprovalTrue(ChangeStatus status);

    // คำร้องที่ผู้ใช้เคยลงนามรับทราบ (สำหรับหน้าติดตามการดำเนินงาน)
    List<ChangeRequest> findByAcknowledgedById(UUID userId);

    // คำร้องของระบบที่กำหนด (สำหรับหน้าติดตามการดำเนินงานของ System Owner ที่ถูกมอบหมาย)
    List<ChangeRequest> findBySystemSystemIdIn(List<UUID> systemIds);
}
