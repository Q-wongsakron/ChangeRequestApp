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
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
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

    public RollBackRequestServiceImpl(RollbackRequestRepository rollbackRequestRepository, ChangeRequestRepository changeRequestRepository, StatusHistoryService statusHistoryService, RollbackRequestMapper rollbackRequestMapper) {
        this.rollbackRequestRepository = rollbackRequestRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.statusHistoryService = statusHistoryService;
        this.rollbackRequestMapper = rollbackRequestMapper;
    }

    @Override
    public RollbackRequestResponseDto create(RollbackRequestDto dto, User currentUser) {

        ChangeRequest cr = changeRequestRepository.findById(dto.getChangeId()).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        // เปิด Rollback แยกได้เมื่อ: อยู่ระหว่างเฝ้าระวัง (พบปัญหา) หรือปิดคำร้องสำเร็จไปแล้ว (พบปัญหาย้อนหลัง)
        if (cr.getStatus() != ChangeStatus.CLOSED_SUCCESS && cr.getStatus() != ChangeStatus.MONITORING) {
            throw new IllegalStateException("เปิดคำร้อง Rollback ได้เฉพาะคำร้องที่อยู่ระหว่างเฝ้าระวัง (MONITORING) หรือปิดสำเร็จแล้วเท่านั้น");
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

        statusHistoryService.record(cr, cr.getStatus(), cr.getStatus(), currentUser, "เปิดคำร้อง Rollback ใหม่ อ้างอิงคำร้องเดิม: " + dto.getReason());

        return rollbackRequestMapper.toDto(saved);

    }

    @Override
    public RollbackRequestResponseDto updateStatus(UUID rollbackId, RollbackStatus newStatus, User currentUser) {

        RollbackRequest rollback = rollbackRequestRepository.findById(rollbackId).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง Rollback นี้"));

        rollback.setStatus(newStatus);

        if(newStatus == RollbackStatus.COMPLETED || newStatus == RollbackStatus.CANCELLED){
            rollback.setClosedAt(LocalDateTime.now());
        }

        RollbackRequest saved = rollbackRequestRepository.save(rollback);

        return rollbackRequestMapper.toDto(saved);
    }

    @Override
    public List<RollbackRequestResponseDto> getByChangeRequest(UUID changeRequestId) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));
        return  rollbackRequestRepository.findByChangeRequestChangeId(changeRequestId).stream()
                .map(rollbackRequestMapper::toDto)
                .toList();
    }

    private String generateRollbackCode() {
        String year = String.valueOf(java.time.Year.now().getValue());
        long count = rollbackRequestRepository.count() + 1;
        return "RB-" + year + "-" + String.format("%04d", count);
    }
}
