package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StatusHistory;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;
import com.wongsakronDBD.ChangeRequest.services.NotificationService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRecipientResolver;
import com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRule;
import org.springframework.stereotype.Service;

/**
 * บันทึกประวัติสถานะ + ยิงการแจ้งเตือนตามกฎ (NotificationRule)
 * ทุกครั้งที่สถานะเปลี่ยน: lookup rule ของสถานะใหม่ → ถ้า requiresAction → resolve ผู้รับ "รายคำร้อง" → ส่ง
 */
@Service
public class StatusHistoryServiceImpl implements StatusHistoryService {

    private final StatusHistoryRepository statusHistoryRepository;
    private final NotificationService notificationService;
    private final NotificationRecipientResolver recipientResolver;

    public StatusHistoryServiceImpl(StatusHistoryRepository statusHistoryRepository,
                                    NotificationService notificationService,
                                    NotificationRecipientResolver recipientResolver) {
        this.statusHistoryRepository = statusHistoryRepository;
        this.notificationService = notificationService;
        this.recipientResolver = recipientResolver;
    }

    @Override
    public void record(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy, String note) {
        record(cr, oldStatus, newStatus, changedBy, note, java.time.LocalDateTime.now());
    }

    @Override
    public void record(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy, String note,
                       java.time.LocalDateTime at) {
        saveHistory(cr, oldStatus, newStatus, changedBy, note, at);
        if (cr == null || newStatus == null || newStatus == oldStatus) {
            return; // แจ้งเตือนเฉพาะเมื่อ "สถานะเปลี่ยนจริง" (กันยิงซ้ำตอนบันทึกที่เป็น same-status)
        }
        notifyFor(cr, newStatus, changedBy, at);
    }

    @Override
    public void recordNotifying(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy, String note) {
        java.time.LocalDateTime at = java.time.LocalDateTime.now();
        saveHistory(cr, oldStatus, newStatus, changedBy, note, at);
        if (cr == null || newStatus == null) {
            return;
        }
        notifyFor(cr, newStatus, changedBy, at);
    }

    private void saveHistory(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy,
                             String note, java.time.LocalDateTime at) {
        StatusHistory history = new StatusHistory();
        history.setChangeRequest(cr);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(changedBy);
        history.setNote(note);
        history.setChangedAt(at != null ? at : java.time.LocalDateTime.now());
        statusHistoryRepository.save(history);
    }

    // แจ้งเตือนตามกฎ: ส่งเฉพาะ role ที่มี "งานที่ต้องทำ" (requiresAction) ของสถานะนั้น
    // และ resolve ผู้รับเป็น "รายคำร้อง" (ไม่ query role แบบ global) — ตัดคนที่ลงมือเอง/ตัดซ้ำใน resolver
    private void notifyFor(ChangeRequest cr, ChangeStatus newStatus, User changedBy, java.time.LocalDateTime at) {
        for (NotificationRule.Rule rule : NotificationRule.rulesFor(newStatus)) {
            if (!rule.requiresAction()) {
                continue;
            }
            String message = NotificationRule.render(rule.messageTemplate(), cr);
            for (User recipient : recipientResolver.resolve(rule.role(), cr, changedBy)) {
                notificationService.notify(recipient, cr, message, at);
            }
        }
    }
}
