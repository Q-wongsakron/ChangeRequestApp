package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RollbackStatus;
import com.wongsakronDBD.ChangeRequest.mappers.RollbackRequestMapper;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.RollbackRequestRepository;
import com.wongsakronDBD.ChangeRequest.services.RollbackRequestService;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class RollBackRequestServiceImpl implements RollbackRequestService {

    private final RollbackRequestRepository rollbackRequestRepository;
    private final ChangeRequestRepository changeRequestRepository;
    private final StatusHistoryService statusHistoryService;
    private final RollbackRequestMapper rollbackRequestMapper;
    private final ChangeRequestService changeRequestService;

    public RollBackRequestServiceImpl(RollbackRequestRepository rollbackRequestRepository, ChangeRequestRepository changeRequestRepository, StatusHistoryService statusHistoryService, RollbackRequestMapper rollbackRequestMapper, ChangeRequestService changeRequestService) {
        this.rollbackRequestRepository = rollbackRequestRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.statusHistoryService = statusHistoryService;
        this.rollbackRequestMapper = rollbackRequestMapper;
        this.changeRequestService = changeRequestService;
    }

    @Override
    public RollbackRequestResponseDto create(RollbackRequestDto dto, User currentUser) {

        ChangeRequest cr = changeRequestRepository.findById(dto.getChangeId()).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        // D7: ต้องมีสิทธิ์เข้าถึงคำร้องต้นทางก่อน (กันสร้าง rollback ข้ามระบบ/ของผู้อื่น)
        if (!changeRequestService.canView(cr.getChangeId(), currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์เปิดคำร้องกู้คืนสำหรับคำร้องนี้");
        }

        // เปิด Rollback ได้ทุก flow (Minor/Major/Emergency) เมื่ออยู่ช่วงหลังอนุมัติขึ้นไป
        // — Standard (pre-approved) คงเดิม: เปิดได้เฉพาะอนุมัติ/เฝ้าระวัง/ปิดสำเร็จ
        boolean openable = cr.isStandardPreApproved()
                ? (cr.getStatus() == ChangeStatus.APPROVED || cr.getStatus() == ChangeStatus.MONITORING
                    || cr.getStatus() == ChangeStatus.CLOSED_SUCCESS)
                : rollbackOpenable(cr.getStatus());
        if (!openable) {
            throw new IllegalStateException("เปิดคำร้อง Rollback ได้เฉพาะคำร้องที่อนุมัติ/กำลังดำเนินการ/เฝ้าระวัง/ปิดสำเร็จแล้วเท่านั้น");
        }

        RollbackRequest rollback = new RollbackRequest();
        rollback.setChangeRequest(cr);
        rollback.setRequestedBy(currentUser);
        rollback.setReason(dto.getReason());
        rollback.setSchedule(dto.getSchedule());
        rollback.setResponsiblePerson(dto.getResponsiblePerson());
        rollback.setProcedureSteps(dto.getProcedureSteps());
        rollback.setRequiredResources(dto.getRequiredResource());
        rollback.setRollbackCode(generateRollbackCode());

        RollbackRequest saved = rollbackRequestRepository.save(rollback);

        // เปิดกู้คืน = ถือว่าการเปลี่ยนแปลงไม่สำเร็จ → ปิดคำร้องเดิมเป็น CLOSED_FAILED ทันที (ทุก flow)
        // → ทำให้เข้าสู่ขั้น "ลงนามรับทราบ" (Service Owner / System Owner / Admin)
        // — Standard (pre-approved) คงเดิม: ปิดเป็นไม่สำเร็จเฉพาะจาก APPROVED/MONITORING
        boolean closeFailed = cr.isStandardPreApproved()
                ? (cr.getStatus() == ChangeStatus.APPROVED || cr.getStatus() == ChangeStatus.MONITORING)
                : (cr.getStatus() != ChangeStatus.CLOSED_FAILED);
        if (closeFailed) {
            ChangeStatus oldStatus = cr.getStatus();
            cr.setStatus(ChangeStatus.CLOSED_FAILED);
            changeRequestRepository.save(cr);
            statusHistoryService.record(cr, oldStatus, ChangeStatus.CLOSED_FAILED, currentUser,
                    "เปิดคำร้องกู้คืนระบบ (" + saved.getRollbackCode() + ") — ปิดคำร้องเดิมว่าไม่สำเร็จ: " + dto.getReason());
        } else {
            statusHistoryService.record(cr, cr.getStatus(), cr.getStatus(), currentUser,
                    "เปิดคำร้อง Rollback ใหม่ อ้างอิงคำร้องเดิม: " + dto.getReason());
        }

        return rollbackRequestMapper.toDto(saved);

    }

    @Override
    public RollbackRequestResponseDto updateStatus(UUID rollbackId, RollbackStatus newStatus, String resultNote, User currentUser) {

        RollbackRequest rollback = rollbackRequestRepository.findById(rollbackId).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง Rollback นี้"));

        // D7: ต้องมีสิทธิ์เข้าถึงคำร้องต้นทางของ rollback นี้ก่อน
        if (rollback.getChangeRequest() == null
                || !changeRequestService.canView(rollback.getChangeRequest().getChangeId(), currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์แก้ไขคำร้องกู้คืนนี้");
        }

        rollback.setStatus(newStatus);

        // บันทึกผลการดำเนินการกู้คืน (ถ้ามีการส่งมา)
        if (resultNote != null && !resultNote.isBlank()) {
            rollback.setResultNote(resultNote);
        }
        rollback.setResultRecordedBy(currentUser);
        rollback.setResultRecordedAt(LocalDateTime.now());

        if(newStatus == RollbackStatus.COMPLETED || newStatus == RollbackStatus.CANCELLED){
            rollback.setClosedAt(LocalDateTime.now());
        }

        RollbackRequest saved = rollbackRequestRepository.save(rollback);

        return rollbackRequestMapper.toDto(saved);
    }

    @Override
    public List<RollbackRequestResponseDto> getByChangeRequest(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));
        if (!changeRequestService.canView(cr.getChangeId(), currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ดูคำร้องกู้คืนของคำร้องนี้");
        }
        return  rollbackRequestRepository.findByChangeRequestChangeId(changeRequestId).stream()
                .map(rollbackRequestMapper::toDto)
                .toList();
    }

    /** เปิดคำร้องกู้คืนได้หรือไม่ — รองรับทุกประเภท (Minor/Standard/Major/Emergency) */
    private static boolean rollbackOpenable(ChangeStatus s) {
        return switch (s) {
            case APPROVED, IN_PROGRESS, MONITORING, EXECUTION_FAILED, CLOSED_SUCCESS,
                 IMPLEMENTING, ROLLED_BACK, AWAITING_CAB_ACK, EMERGENCY_ASSIGNED, AWAITING_ACK -> true;
            default -> false;
        };
    }

    private String generateRollbackCode() {
        String year = String.valueOf(java.time.Year.now().getValue());
        // ออกเลขจาก DB sequence (atomic) — กันรหัสชนกันเมื่อสร้างพร้อมกัน
        Long seq = rollbackRequestRepository.nextRollbackCodeSequence();
        long next = seq == null ? 1L : seq;
        return "RB-" + year + "-" + String.format("%04d", next);
    }
}
