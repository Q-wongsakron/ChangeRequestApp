package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;


public interface ChangeRequestRepository extends JpaRepository<ChangeRequest, UUID> {
    List<ChangeRequest> findByRequester(User requester);
    List<ChangeRequest> findByChangeRequestAssigneesUserId(UUID userId);
    List<ChangeRequest> findByStatus(ChangeStatus status);

    // แบบแบ่งหน้า (paging) สำหรับหน้าลิสต์ของผู้ใช้
    Page<ChangeRequest> findByRequester(User requester, Pageable pageable);
    Page<ChangeRequest> findByRequesterAndStatus(User requester, ChangeStatus status, Pageable pageable);

    // คำร้องที่ปิดแล้วแต่ยังไม่ได้รับการลงนามรับทราบ (งานค้างของ Service Owner)
    List<ChangeRequest> findByStatusAndAcknowledgedByIsNull(ChangeStatus status);

    // งานตามขอบเขตของเจ้าของระบบ (System Owner / Service Owner เห็นเฉพาะระบบที่ตัวเองดูแล)
    List<ChangeRequest> findByStatusAndSystemSystemOwn(ChangeStatus status, User systemOwn);
    List<ChangeRequest> findByStatusAndSystemServiceOwn(ChangeStatus status, User serviceOwn);
    List<ChangeRequest> findByStatusAndAcknowledgedByIsNullAndSystemServiceOwn(ChangeStatus status, User serviceOwn);

    // งานของ CAB (คำร้องที่ต้องอนุมัติโดย CAB)
    List<ChangeRequest> findByStatusAndRequiresCabApprovalTrue(ChangeStatus status);
}
