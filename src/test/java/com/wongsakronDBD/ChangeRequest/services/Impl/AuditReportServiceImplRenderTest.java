package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditFilterDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditItemDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditSummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import com.wongsakronDBD.ChangeRequest.repositories.RollbackRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.SystemsOwnRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.AuditReportExcelRenderer;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.AuditReportPdfRenderer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * ยิง service path จริง (mock repo/service + renderer จริง) เพื่อยืนยันว่า export ไม่ throw
 * (จำลองว่าไฟล์ถูก gen จริง — ไม่ใช่แค่ renderer เดี่ยว)
 */
class AuditReportServiceImplRenderTest {

    private ChangeRequestService changeRequestService;
    private SystemsOwnRepository systemsOwnRepository;
    private RollbackRequestRepository rollbackRequestRepository;
    private AuditReportServiceImpl service;

    @BeforeEach
    void setUp() {
        changeRequestService = mock(ChangeRequestService.class);
        systemsOwnRepository = mock(SystemsOwnRepository.class);
        rollbackRequestRepository = mock(RollbackRequestRepository.class);
        service = new AuditReportServiceImpl(changeRequestService, systemsOwnRepository, rollbackRequestRepository,
                new AuditReportPdfRenderer("classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabunNew-Bold.ttf"),
                new AuditReportExcelRenderer());
    }

    @Test
    void buildPdf_and_buildExcel_doNotThrow() {
        User user = user();
        when(changeRequestService.canAccessAudit(any())).thenReturn(true);

        AuditSummaryDto s = new AuditSummaryDto();
        s.setTotal(5);
        s.setDraft(1);
        s.setInProgress(2);
        s.setClosedSuccess(1);
        s.setClosedFailed(1);
        s.setPrevFrom(LocalDate.now().minusDays(30));
        s.setPrevTo(LocalDate.now().minusDays(1));
        s.setPrevTotal(4);
        when(changeRequestService.getAuditSummary(any(), any())).thenReturn(s);

        List<AuditGroupDto> groups = new ArrayList<>(List.of(new AuditGroupDto("s1", "ระบบ A", 3)));
        when(changeRequestService.getAuditGroups(any(), anyString(), any())).thenReturn(groups);
        when(changeRequestService.getAllAuditItems(any(), any())).thenReturn(items());
        when(changeRequestService.getAuditExportRows(any(), any())).thenReturn(rows());

        when(rollbackRequestRepository.countByChangeRequestChangeIdIn(any())).thenReturn(2L);
        List<Object[]> rbRows = new ArrayList<>();
        rbRows.add(new Object[]{"ระบบ A", 2L});
        when(rollbackRequestRepository.countBySystemForChangeIds(any())).thenReturn(rbRows);

        byte[] pdf = service.buildPdf(new AuditFilterDto(), user, null).content();
        byte[] xls = service.buildExcel(new AuditFilterDto(), user, null).content();

        assertThat(pdf.length).isGreaterThan(1000);
        assertThat(xls.length).isGreaterThan(1000);
    }

    private List<AuditItemDto> items() {
        List<AuditItemDto> out = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            AuditItemDto it = new AuditItemDto();
            it.setChangeId(UUID.randomUUID());
            it.setChangeCode("CR-2026-" + i);
            it.setTitle("t" + i);
            it.setSystemName("ระบบ " + (i % 4));
            it.setStatus(i % 2 == 0 ? ChangeStatus.CLOSED_SUCCESS : ChangeStatus.IN_PROGRESS);
            it.setCreatedAt(LocalDateTime.now().minusDays(9L * i));
            out.add(it);
        }
        return out;
    }

    private List<AuditExportRow> rows() {
        List<AuditExportRow> out = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            AuditExportRow r = new AuditExportRow();
            r.setChangeCode("CR-2026-" + i);
            r.setTitle("แก้ไขระบบ → ปรับปรุง 🚀 (i=" + i + ")");
            r.setChangeReason("เหตุผล ~ ทดสอบอักขระพิเศษ √ × “quote”");
            r.setSystemName("ระบบ " + (i % 4));
            r.setStatus(i % 4 == 0 ? ChangeStatus.CLOSED_FAILED
                    : (i % 2 == 0 ? ChangeStatus.CLOSED_SUCCESS : ChangeStatus.IN_PROGRESS));
            r.setUrgency(i % 2 == 0 ? UrgencyLevel.URGENT : UrgencyLevel.NON_URGENT);
            r.setImpactLevel(i % 3 == 0 ? ImpactLevel.HIGH : ImpactLevel.MEDIUM);
            r.setRequesterName("ผู้ยื่น → " + (i % 6));
            r.setAssigneeNames("Assignee 🚀 " + (i % 3));
            r.setCreatedAt(LocalDateTime.now().minusDays(9L * i));
            r.setSubmittedAt(LocalDateTime.now().minusDays(9L * i).plusHours(2));
            r.setClassifiedAt(LocalDateTime.now().minusDays(9L * i).plusHours(6));
            r.setAnalyzedAt(LocalDateTime.now().minusDays(9L * i).plusDays(1));
            r.setReviewedAt(LocalDateTime.now().minusDays(9L * i).plusDays(2));
            r.setApprovedAt(LocalDateTime.now().minusDays(9L * i).plusDays(3));
            r.setExecutedAt(LocalDateTime.now().minusDays(9L * i).plusDays(4));
            r.setClosedAt(i % 2 == 0 ? LocalDateTime.now().minusDays(1) : null);
            out.add(r);
        }
        return out;
    }

    private User user() {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setFullName("Admin");
        UserRole ur = new UserRole();
        ur.setUser(u);
        ur.setRole(Role.ADMIN);
        u.setRoles(new ArrayList<>(List.of(ur)));
        return u;
    }
}
