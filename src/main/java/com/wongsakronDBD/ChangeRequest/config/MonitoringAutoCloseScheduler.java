package com.wongsakronDBD.ChangeRequest.config;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StatusHistory;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import com.wongsakronDBD.ChangeRequest.util.BusinessDays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * ปิดคำร้องอัตโนมัติ เมื่ออยู่ในช่วง MONITORING ครบ N วันทำการ
 * - ใช้ System Owner ของระบบนั้นเป็น "ผู้ลงมือ" แล้วบันทึกประวัติ (statusHistory)
 * - การบันทึกประวัติจะยิงการแจ้งเตือนให้เจ้าของคำร้อง + ผู้รับผิดชอบโดยอัตโนมัติ (ดู StatusHistoryServiceImpl)
 */
@Component
public class MonitoringAutoCloseScheduler {

    private static final Logger log = LoggerFactory.getLogger(MonitoringAutoCloseScheduler.class);

    private final ChangeRequestRepository changeRequestRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final StatusHistoryService statusHistoryService;
    private final boolean enabled;
    private final int businessDays;

    public MonitoringAutoCloseScheduler(
            ChangeRequestRepository changeRequestRepository,
            StatusHistoryRepository statusHistoryRepository,
            StatusHistoryService statusHistoryService,
            @Value("${app.monitoring.auto-close.enabled:true}") boolean enabled,
            @Value("${app.monitoring.business-days:3}") int businessDays) {
        this.changeRequestRepository = changeRequestRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.statusHistoryService = statusHistoryService;
        this.enabled = enabled;
        this.businessDays = businessDays;
    }

    @Scheduled(
            fixedDelayString = "${app.monitoring.auto-close.interval-ms:3600000}",
            initialDelayString = "${app.monitoring.auto-close.initial-delay-ms:30000}")
    @Transactional
    public void autoCloseMonitoring() {
        if (!enabled) {
            return;
        }
        List<ChangeRequest> monitoring = changeRequestRepository.findByStatus(ChangeStatus.MONITORING);
        if (monitoring.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        for (ChangeRequest cr : monitoring) {
            try {
                LocalDateTime startedAt = lastMonitoringEnteredAt(cr);
                if (startedAt == null) {
                    continue;
                }
                long passed = BusinessDays.between(startedAt, now);
                if (passed < businessDays) {
                    continue;
                }

                User actor = resolveActor(cr);
                if (actor == null) {
                    log.warn("ข้ามการปิดอัตโนมัติ {} : ไม่พบผู้ลงมือ (System Owner/Requester)", cr.getChangeCode());
                    continue;
                }

                cr.setStatus(ChangeStatus.CLOSED_SUCCESS);
                ChangeRequest saved = changeRequestRepository.save(cr);
                statusHistoryService.record(saved, ChangeStatus.MONITORING, ChangeStatus.CLOSED_SUCCESS, actor,
                        "ปิดคำร้องอัตโนมัติ หลังเฝ้าระวังครบ " + businessDays + " วันทำการ");
                log.info("ปิดคำร้องอัตโนมัติ {} (เฝ้าระวังมา {} วันทำการ)", saved.getChangeCode(), passed);
            } catch (Exception ex) {
                log.warn("ปิดอัตโนมัติล้มเหลว {} : {}", cr.getChangeId(), ex.getMessage());
            }
        }
    }

    private LocalDateTime lastMonitoringEnteredAt(ChangeRequest cr) {
        // ใช้ "จุดที่เข้า MONITORING ครั้งแรก" เท่านั้น (oldStatus != MONITORING)
        // เพราะการบันทึกผลเฝ้าระวังจะเพิ่ม history newStatus=MONITORING ซ้ำซึ่งไม่ควรใช้รีเซ็ตวันเริ่ม
        return statusHistoryRepository.findByChangeRequestOrderByChangedAtAsc(cr).stream()
                .filter(h -> h.getNewStatus() == ChangeStatus.MONITORING
                        && h.getOldStatus() != ChangeStatus.MONITORING)
                .map(StatusHistory::getChangedAt)
                .findFirst()
                .orElse(null);
    }

    private User resolveActor(ChangeRequest cr) {
        if (cr.getSystem() != null && cr.getSystem().getSystemOwn() != null) {
            return cr.getSystem().getSystemOwn();
        }
        return cr.getRequester();
    }
}
