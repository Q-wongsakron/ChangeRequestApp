package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.StandardChangeRecordDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StandardChangeRecord;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardAckStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardRecordStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.StandardChangeRecordRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRecipientResolver;
import com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRule;
import com.wongsakronDBD.ChangeRequest.services.NotificationService;
import com.wongsakronDBD.ChangeRequest.services.StandardChangeRecordService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class StandardChangeRecordServiceImpl implements StandardChangeRecordService {

    private final StandardChangeRecordRepository recordRepository;
    private final ChangeRequestRepository changeRequestRepository;
    private final ChangeRequestService changeRequestService;
    private final StatusHistoryService statusHistoryService;
    private final NotificationService notificationService;
    private final NotificationRecipientResolver notificationRecipientResolver;

    public StandardChangeRecordServiceImpl(StandardChangeRecordRepository recordRepository,
                                           ChangeRequestRepository changeRequestRepository,
                                           ChangeRequestService changeRequestService,
                                           StatusHistoryService statusHistoryService,
                                           NotificationService notificationService,
                                           NotificationRecipientResolver notificationRecipientResolver) {
        this.recordRepository = recordRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.changeRequestService = changeRequestService;
        this.statusHistoryService = statusHistoryService;
        this.notificationService = notificationService;
        this.notificationRecipientResolver = notificationRecipientResolver;
    }

    /* ==================== helpers ==================== */

    private ChangeRequest requireStandardCr(UUID crId, User user) {
        ChangeRequest cr = changeRequestRepository.findById(crId).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        if (!cr.isStandardPreApproved()) {
            throw new IllegalStateException("คำร้องนี้ไม่ใช่ประเภท Standard (Pre-Approved)");
        }
        if (!changeRequestService.canView(crId, user)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์เข้าถึงคำร้องนี้");
        }
        return cr;
    }

    /** แบบบันทึก 1:1 — สร้างอัตโนมัติถ้ายังไม่มี โดยผู้ดำเนินการ (operator) = ผู้ร้องขอเสมอ */
    private StandardChangeRecord getOrCreate(ChangeRequest cr) {
        return recordRepository.findByChangeRequestChangeId(cr.getChangeId()).orElseGet(() -> {
            StandardChangeRecord r = new StandardChangeRecord();
            r.setChangeRequest(cr);
            r.setOperator(cr.getRequester());
            r.setOperatorAt(LocalDateTime.now());
            r.setRecordStatus(StandardRecordStatus.IN_PROGRESS);
            return recordRepository.save(r);
        });
    }

    private boolean hasRole(User user, Role role) {
        return user != null && user.getRoles() != null
                && user.getRoles().stream().anyMatch(ur -> ur.getRole() == role);
    }

    private boolean isRequester(ChangeRequest cr, User user) {
        return user != null && cr.getRequester() != null
                && cr.getRequester().getId().equals(user.getId());
    }

    /** ผู้รับทราบที่ถูกต้อง: System Owner สายตรง (ระบบ+changeDomain) หรือ Change Manager หรือ ADMIN */
    private boolean canAcknowledge(ChangeRequest cr, User user) {
        return changeRequestService.isAssignedSystemOwner(cr.getChangeId(), user)
                || hasRole(user, Role.CHANGE_MANAGER)
                || hasRole(user, Role.ADMIN);
    }

    private void requireRequesterEditable(ChangeRequest cr, User user) {
        if (!isRequester(cr, user) && !hasRole(user, Role.ADMIN)) {
            throw new AccessDeniedException("เฉพาะผู้ร้องขอ (ผู้ดำเนินการเปลี่ยนแปลง) หรือผู้ดูแลระบบ เท่านั้นที่กรอกแบบบันทึกนี้ได้");
        }
        if (!hasRole(user, Role.ADMIN) && cr.getStatus() != ChangeStatus.IN_PROGRESS) {
            throw new IllegalStateException("กรอกแบบบันทึกได้เฉพาะคำร้องที่อยู่ระหว่างดำเนินการเท่านั้น");
        }
    }

    /* ==================== actions ==================== */

    @Override
    @Transactional
    public StandardChangeRecordDto get(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireStandardCr(changeRequestId, currentUser);
        return toDto(getOrCreate(cr), cr, currentUser);
    }

    @Override
    @Transactional
    public StandardChangeRecordDto save(UUID changeRequestId, StandardChangeRecordDto dto, User currentUser) {
        ChangeRequest cr = requireStandardCr(changeRequestId, currentUser);
        StandardChangeRecord r = getOrCreate(cr);

        if (r.getAckStatus() == StandardAckStatus.ACKNOWLEDGED) {
            throw new IllegalStateException("แบบบันทึกนี้ถูกรับทราบแล้ว ไม่สามารถแก้ไขได้");
        }
        requireRequesterEditable(cr, currentUser);
        validate(dto);

        r.setOperator(cr.getRequester());
        if (r.getOperatorAt() == null) {
            r.setOperatorAt(LocalDateTime.now());
        }
        r.setSteps(dto.getSteps());
        r.setResultDetail(dto.getResultDetail());
        r.setTestResult(dto.getTestResult());
        r.setTestFailReason(dto.getTestResult() == TestResult.FAILED ? dto.getTestFailReason() : null);
        r.setTesterName(dto.getTesterName());
        r.setHasRollback(dto.isHasRollback());
        if (dto.isHasRollback()) {
            r.setRollbackReason(dto.getRollbackReason());
            r.setRollbackSteps(dto.getRollbackSteps());
            r.setRollbackResult(dto.getRollbackResult());
            r.setRollbackTestResult(dto.getRollbackTestResult());
            r.setRollbackTestFailReason(dto.getRollbackTestResult() == TestResult.FAILED ? dto.getRollbackTestFailReason() : null);
            r.setRollbackTester(dto.getRollbackTester());
        } else {
            r.setRollbackReason(null);
            r.setRollbackSteps(null);
            r.setRollbackResult(null);
            r.setRollbackTestResult(null);
            r.setRollbackTestFailReason(null);
            r.setRollbackTester(null);
        }
        // แก้ไขหลังส่งเพื่อรับทราบ → กลับเป็นกำลังกรอก (ยังแก้ได้จนกว่าจะถูกรับทราบ)
        if (r.getRecordStatus() == StandardRecordStatus.AWAITING_ACK) {
            r.setRecordStatus(StandardRecordStatus.IN_PROGRESS);
        }
        return toDto(recordRepository.save(r), cr, currentUser);
    }

    @Override
    @Transactional
    public StandardChangeRecordDto submitForAcknowledgement(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireStandardCr(changeRequestId, currentUser);
        StandardChangeRecord r = getOrCreate(cr);
        if (r.getAckStatus() == StandardAckStatus.ACKNOWLEDGED) {
            throw new IllegalStateException("แบบบันทึกนี้ถูกรับทราบแล้ว");
        }
        requireRequesterEditable(cr, currentUser);

        StandardChangeRecordDto dto = toDto(r, cr, currentUser); // validate ค่าที่บันทึกไว้
        validate(dto);
        r.setRecordStatus(StandardRecordStatus.AWAITING_ACK);
        recordRepository.save(r);

        statusHistoryService.record(cr, cr.getStatus(), cr.getStatus(), currentUser,
                "ส่งแบบบันทึก Standard Change (ISMS-3FM-012) ให้ผู้ดูแลระบบรับทราบ");

        // แจ้งเตือน System Owner (ผู้ดูแลระบบของระบบ+สายนี้) ให้ลงนามรับทราบแบบบันทึก
        for (User owner : notificationRecipientResolver.resolve(NotificationRule.RecipientRole.SYSTEM_OWNER, cr, currentUser)) {
            notificationService.notify(owner, cr,
                    "คำร้อง " + cr.getChangeCode() + " — แบบบันทึก Standard Change (ISMS-3FM-012) รอคุณลงนามรับทราบ");
        }
        return toDto(r, cr, currentUser);
    }

    @Override
    @Transactional
    public StandardChangeRecordDto acknowledge(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireStandardCr(changeRequestId, currentUser);
        if (!canAcknowledge(cr, currentUser)) {
            throw new AccessDeniedException("เฉพาะ System Owner ของระบบ+สายนี้ หรือ Change Manager เท่านั้นที่รับทราบได้");
        }
        StandardChangeRecord r = getOrCreate(cr);
        if (r.getAckStatus() == StandardAckStatus.ACKNOWLEDGED) {
            throw new IllegalStateException("แบบบันทึกนี้ถูกรับทราบแล้ว");
        }
        if (r.getRecordStatus() != StandardRecordStatus.AWAITING_ACK) {
            throw new IllegalStateException("ต้องให้ผู้ดำเนินการส่งแบบบันทึกเพื่อรับทราบก่อน");
        }

        r.setAckStatus(StandardAckStatus.ACKNOWLEDGED);
        r.setAcknowledgedBy(currentUser);
        r.setAcknowledgedAt(LocalDateTime.now());
        r.setRecordStatus(StandardRecordStatus.ACKNOWLEDGED);
        recordRepository.save(r);

        boolean failed = r.getTestResult() == TestResult.FAILED
                || (r.isHasRollback() && r.getRollbackTestResult() == TestResult.FAILED);
        ChangeStatus old = cr.getStatus();
        ChangeStatus next = failed ? ChangeStatus.CLOSED_FAILED : ChangeStatus.CLOSED_SUCCESS;
        cr.setStatus(next);
        changeRequestRepository.save(cr);
        statusHistoryService.record(cr, old, next, currentUser,
                "รับทราบแบบบันทึก Standard Change (ISMS-3FM-012) — " + (failed ? "ปิดโดยไม่สำเร็จ" : "ปิดสำเร็จ"));
        return toDto(r, cr, currentUser);
    }

    /* ==================== validate/map ==================== */

    private void validate(StandardChangeRecordDto d) {
        if (d == null) {
            throw new IllegalArgumentException("ไม่พบข้อมูลแบบบันทึก");
        }
        requireText(d.getSteps(), "กรุณากรอกขั้นตอนแนวทางการดำเนินการ");
        requireText(d.getResultDetail(), "กรุณากรอกผลการดำเนินงาน");
        if (d.getTestResult() == null) {
            throw new IllegalArgumentException("กรุณาระบุผลการทดสอบ");
        }
        if (d.getTestResult() == TestResult.NOT_TESTED || d.getTestResult() == TestResult.PASSED_WITH_CONDITIONS) {
            throw new IllegalArgumentException("ผลการทดสอบต้องเป็น ผ่าน หรือ ไม่ผ่าน เท่านั้น");
        }
        if (d.getTestResult() == TestResult.FAILED && isBlank(d.getTestFailReason())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลที่ทดสอบไม่ผ่าน");
        }
        requireText(d.getTesterName(), "กรุณาระบุชื่อผู้ทดสอบระบบ");
        if (d.isHasRollback()) {
            requireText(d.getRollbackReason(), "กรุณาระบุสาเหตุที่ต้องกู้คืนระบบ");
            requireText(d.getRollbackSteps(), "กรุณาระบุขั้นตอนกู้คืนระบบ");
            requireText(d.getRollbackResult(), "กรุณาระบุผลการดำเนินงานกู้คืน");
            if (d.getRollbackTestResult() == null) {
                throw new IllegalArgumentException("กรุณาระบุผลการทดสอบการกู้คืน");
            }
            if (d.getRollbackTestResult() == TestResult.FAILED && isBlank(d.getRollbackTestFailReason())) {
                throw new IllegalArgumentException("กรุณาระบุเหตุผลที่ทดสอบการกู้คืนไม่ผ่าน");
            }
            requireTesterName(d.getRollbackTester(), "กรุณาระบุชื่อผู้ทดสอบการกู้คืน");
        }
    }

    private void requireText(String v, String msg) {
        if (isBlank(v)) {
            throw new IllegalArgumentException(msg);
        }
    }

    private void requireTesterName(String v, String msg) {
        requireText(v, msg);
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private StandardChangeRecordDto toDto(StandardChangeRecord r, ChangeRequest cr, User currentUser) {
        StandardChangeRecordDto d = new StandardChangeRecordDto();
        d.setChangeRequestId(cr != null ? cr.getChangeId() : null);
        if (cr != null) {
            d.setChangeCode(cr.getChangeCode());
            d.setSystemName(cr.getSystem() != null ? cr.getSystem().getName() : null);
            d.setChangeDomain(cr.getChangeCategory() != null ? cr.getChangeCategory().name() : null);
            d.setChangeDetails(cr.getChangeDetails());
            d.setIncidentId(cr.getIncidentId());
        }
        d.setRecordStatus(r.getRecordStatus());
        User op = r.getOperator() != null ? r.getOperator() : (cr != null ? cr.getRequester() : null);
        d.setOperatorId(op != null ? op.getId() : null);
        d.setOperatorName(op != null ? op.getFullName() : null);
        d.setOperatorPosition(op != null ? op.getPosition() : null);
        d.setOperatorDepartment(op != null ? op.getDepartment() : null);
        d.setOperatorAt(r.getOperatorAt());
        d.setSteps(r.getSteps());
        d.setResultDetail(r.getResultDetail());
        d.setTestResult(r.getTestResult());
        d.setTestFailReason(r.getTestFailReason());
        d.setTesterName(r.getTesterName());
        d.setHasRollback(r.isHasRollback());
        d.setRollbackReason(r.getRollbackReason());
        d.setRollbackSteps(r.getRollbackSteps());
        d.setRollbackResult(r.getRollbackResult());
        d.setRollbackTestResult(r.getRollbackTestResult());
        d.setRollbackTestFailReason(r.getRollbackTestFailReason());
        d.setRollbackTester(r.getRollbackTester());
        d.setAckStatus(r.getAckStatus());
        d.setAcknowledgedById(r.getAcknowledgedBy() != null ? r.getAcknowledgedBy().getId() : null);
        d.setAcknowledgedByName(r.getAcknowledgedBy() != null ? r.getAcknowledgedBy().getFullName() : null);
        d.setAcknowledgedAt(r.getAcknowledgedAt());

        boolean acked = r.getAckStatus() == StandardAckStatus.ACKNOWLEDGED;
        boolean crInProgress = cr != null && cr.getStatus() == ChangeStatus.IN_PROGRESS;
        d.setEditable(!acked && crInProgress && cr != null
                && (isRequester(cr, currentUser) || hasRole(currentUser, Role.ADMIN)));
        d.setCanAcknowledge(!acked && crInProgress
                && r.getRecordStatus() == StandardRecordStatus.AWAITING_ACK
                && cr != null && canAcknowledge(cr, currentUser));
        return d;
    }
}
