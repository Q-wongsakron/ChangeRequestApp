package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.MonthlySummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ReportSettingDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;
import com.wongsakronDBD.ChangeRequest.services.AppSettingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** รายงานรายเดือนต้อง "ไม่นับรวม" standard change */
@ExtendWith(MockitoExtension.class)
class MonthlySummaryServiceImplTest {

    @Mock private ChangeRequestRepository changeRequestRepository;
    @Mock private StatusHistoryRepository statusHistoryRepository;
    @Mock private AppSettingService appSettingService;
    @InjectMocks private MonthlySummaryServiceImpl service;

    private ChangeRequest cr(boolean standard, int day) {
        ChangeRequest c = new ChangeRequest();
        c.setChangeId(UUID.randomUUID());
        c.setChangeCode((standard ? "STD-" : "CHN-") + "6912-" + String.format("%03d", day));
        c.setStandardPreApproved(standard);
        c.setSubmittedAt(LocalDateTime.of(2026, 12, day, 10, 0));
        c.setChangeDetails("รายละเอียดทดสอบ");
        return c; // system = null → in-scope
    }

    @Test
    void excludesStandardChangesFromCountsAndRows() {
        when(changeRequestRepository.findBySubmittedAtBetweenOrderBySubmittedAtAsc(any(), any()))
                .thenReturn(List.of(cr(false, 5), cr(false, 6), cr(true, 7)));
        when(statusHistoryRepository.findClosedAtByChangeIds(any(), any())).thenReturn(List.of());
        when(appSettingService.getReportSetting()).thenReturn(new ReportSettingDto());

        MonthlySummaryDto d = service.build(2026, 12);

        // เฉพาะ non-standard 2 รายการ
        assertThat(d.getInScopeYtd()).isEqualTo(2);
        assertThat(d.getInScope()).hasSize(2);
    }
}
