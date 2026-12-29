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

    // ล็อกรายเดือน (advisory lock — ปลดเมื่อจบ transaction) กันรหัสคำร้องชนกันเมื่อสร้างพร้อมกัน
    @Query(value = "select pg_advisory_xact_lock(hashtext(?1)) is null", nativeQuery = true)
    Boolean lockChangeCodePrefix(String prefix);

    // เลขรันสูงสุดของเดือนนั้น (จากรหัส CHN-{yymm}-NNN)
    @Query(value = "select coalesce(max(cast(substr(change_code, ?2) as integer)), 0) from change_requests where change_code like concat(?1, '%')", nativeQuery = true)
    Long maxChangeSeqForPrefix(String prefix, int startPos);

    // เลขรันสูงสุด "รายเดือน" — นับรวมทุกคำนำหน้า (รูปแบบ XXX-YYMM-NNN; YYMM อยู่ตำแหน่งที่ 5, เลขรัน 3 หลักตำแหน่งที่ 10)
    @Query(value = "select coalesce(max(cast(substr(change_code, 10, 3) as integer)), 0) "
            + "from change_requests where substr(change_code, 5, 4) = ?1 and length(change_code) >= 12", nativeQuery = true)
    Long maxChangeSeqForMonth(String yymm);

    // คำร้องที่รับเรื่องในช่วงวันที่ (เรียงตามวันรับเรื่อง) — ใช้กับรายงานรายเดือน/YTD
    List<ChangeRequest> findBySubmittedAtBetweenOrderBySubmittedAtAsc(java.time.LocalDateTime from, java.time.LocalDateTime to);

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
