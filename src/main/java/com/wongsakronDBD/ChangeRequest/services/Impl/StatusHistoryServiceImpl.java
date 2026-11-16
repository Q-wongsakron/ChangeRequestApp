package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequestAssignee;
import com.wongsakronDBD.ChangeRequest.domain.entities.StatusHistory;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;
import com.wongsakronDBD.ChangeRequest.services.NotificationService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class StatusHistoryServiceImpl implements StatusHistoryService {

    private final StatusHistoryRepository statusHistoryRepository;
    private final NotificationService notificationService;

    public StatusHistoryServiceImpl(StatusHistoryRepository statusHistoryRepository, NotificationService notificationService) {
        this.statusHistoryRepository = statusHistoryRepository;
        this.notificationService = notificationService;
    }

    @Override
    public void record(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy, String note) {
        StatusHistory history = new StatusHistory();
        history.setChangeRequest(cr);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(changedBy);
        history.setNote(note);
        statusHistoryRepository.save(history);

        // นโยบายการแจ้งเตือน: แจ้งเฉพาะ "เจ้าของคำร้อง (requester)" และ "ผู้ได้รับมอบหมาย (assignees)"
        // เท่านั้น — ไม่แจ้งผู้ใช้อื่น (System Owner / Service Owner / CAB ฯลฯ) และไม่แจ้งคนที่ลงมือเอง
        List<User> recipients = new ArrayList<>();
        Set<UUID> recipientIds = new LinkedHashSet<>();

        addRecipient(recipients, recipientIds, cr.getRequester(), changedBy);
        if (cr.getChangeRequestAssignees() != null) {
            for (ChangeRequestAssignee link : cr.getChangeRequestAssignees()) {
                addRecipient(recipients, recipientIds, link.getUser(), changedBy);
            }
        }

        if (recipients.isEmpty()) {
            return;
        }

        String label = (cr.getChangeCode() != null ? cr.getChangeCode() : "ฉบับร่าง");
        String message = "[" + label + "] " + (note != null ? note : "อัปเดตสถานะ")
                + (newStatus != null ? " (" + newStatus + ")" : "");

        for (User recipient : recipients) {
            notificationService.notify(recipient, cr, message);
        }
    }

    private void addRecipient(List<User> recipients, Set<UUID> ids, User user, User actor) {
        if (user == null || user.getId() == null) {
            return;
        }
        if (isSameUser(user, actor)) {          // ไม่แจ้งคนที่ลงมือเอง
            return;
        }
        if (!ids.add(user.getId())) {           // กันซ้ำ (เจ้าของเป็น assignee ด้วย)
            return;
        }
        recipients.add(user);
    }

    private boolean isSameUser(User a, User b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }
}
