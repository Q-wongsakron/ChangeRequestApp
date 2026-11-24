package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttachmentRepository extends JpaRepository<Attachments, UUID> {
    List<Attachments> findByChangeRequest(ChangeRequest changeRequest);
    List<Attachments> findByRollbackRequest(RollbackRequest rollbackRequest);

    List<Attachments> findByChangeRequestChangeId(UUID changeId);
    List<Attachments> findByRollbackRequestRollbackId(UUID rollbackId);

    // มีไฟล์แนบหมวดนี้ของคำร้องหรือยัง (ใช้ตรวจ gating ก่อน Change Manager ลงนาม)
    boolean existsByChangeRequestChangeIdAndCategory(UUID changeId, AttachmentCategory category);

    // มีไฟล์แนบในกลุ่มหมวดที่กำหนดหรือยัง (รองรับทั้ง CHANGE_PLAN และ IMPACT_ANALYSIS)
    boolean existsByChangeRequestChangeIdAndCategoryIn(UUID changeId, java.util.Collection<AttachmentCategory> categories);

    // หา ChangeRequest ที่ไฟล์นี้สังกัด (ผ่าน change_request ตรงๆ หรือผ่าน rollback_request)
    // ต้องใช้ LEFT JOIN เพื่อให้ได้ทั้งไฟล์ของ change_request (rollback เป็น null) และไฟล์ของ rollback
    @Query("select coalesce(cr.changeId, rbcr.changeId) " +
            "from Attachments a " +
            "left join a.changeRequest cr " +
            "left join a.rollbackRequest rb " +
            "left join rb.changeRequest rbcr " +
            "where a.attachmentId = :id")
    Optional<UUID> findRelatedChangeRequestId(@Param("id") UUID id);
}