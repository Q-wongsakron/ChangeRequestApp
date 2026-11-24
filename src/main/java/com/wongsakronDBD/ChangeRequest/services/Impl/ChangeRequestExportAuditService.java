package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StatusHistory;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * บันทึก audit การดาวน์โหลดเอกสาร PDF ใน transaction แยก (เขียนได้)
 * เพื่อให้ขั้นตอนโหลด/เรนเดอร์ PDF ทำงานใน transaction แบบ readOnly ได้ตามข้อกำหนด
 */
@Service
public class ChangeRequestExportAuditService {

    private final ChangeRequestRepository changeRequestRepository;
    private final UserRepository userRepository;
    private final StatusHistoryRepository statusHistoryRepository;

    public ChangeRequestExportAuditService(ChangeRequestRepository changeRequestRepository,
                                           UserRepository userRepository,
                                           StatusHistoryRepository statusHistoryRepository) {
        this.changeRequestRepository = changeRequestRepository;
        this.userRepository = userRepository;
        this.statusHistoryRepository = statusHistoryRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDownload(UUID changeRequestId, UUID actorId) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElse(null);
        User actor = actorId == null ? null : userRepository.findById(actorId).orElse(null);
        if (cr == null || actor == null) {
            return;
        }
        StatusHistory history = new StatusHistory();
        history.setChangeRequest(cr);
        history.setOldStatus(cr.getStatus());
        history.setNewStatus(cr.getStatus());   // ไม่เปลี่ยนสถานะ — บันทึกเป็น log เท่านั้น
        history.setChangedBy(actor);
        history.setNote("ดาวน์โหลดเอกสาร PDF (ISMS-3FM-011)");
        statusHistoryRepository.save(history);
    }
}
