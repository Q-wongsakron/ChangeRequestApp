package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;

import java.time.LocalDateTime;

public interface StatusHistoryService {

    void record(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy, String note);

    /** กำหนดเวลาของการเปลี่ยนสถานะได้ (seeder backdate) — แจ้งเตือนจะใช้เวลาเดียวกัน */
    void record(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy, String note, LocalDateTime at);

    /**
     * เหมือน record แต่ยิงแจ้งเตือนตามกฎของ newStatus "แม้ oldStatus == newStatus"
     * ใช้กับ action ที่คงสถานะเดิมแต่ต้องแจ้ง (เช่น Emergency DECLARE / Major SCHEDULE_MEETING)
     */
    void recordNotifying(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy, String note);
}
