package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.MonthlySummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.MonthlySummaryRowDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Approvals;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequestAssignee;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;
import com.wongsakronDBD.ChangeRequest.services.AppSettingService;
import com.wongsakronDBD.ChangeRequest.services.MonthlySummaryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MonthlySummaryServiceImpl implements MonthlySummaryService {

    private static final String[] MONTHS_TH = {"มกราคม", "กุมภาพันธ์", "มีนาคม", "เมษายน", "พฤษภาคม", "มิถุนายน",
            "กรกฎาคม", "สิงหาคม", "กันยายน", "ตุลาคม", "พฤศจิกายน", "ธันวาคม"};
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<ChangeStatus> CLOSED = List.of(ChangeStatus.CLOSED_SUCCESS, ChangeStatus.CLOSED_FAILED);

    private final ChangeRequestRepository changeRequestRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final AppSettingService appSettingService;

    public MonthlySummaryServiceImpl(ChangeRequestRepository changeRequestRepository,
                                     StatusHistoryRepository statusHistoryRepository,
                                     AppSettingService appSettingService) {
        this.changeRequestRepository = changeRequestRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.appSettingService = appSettingService;
    }

    @Override
    @Transactional(readOnly = true)
    public MonthlySummaryDto build(int ceYear, int month) {
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("เดือนไม่ถูกต้อง");
        }
        LocalDate ytdStart = LocalDate.of(ceYear, 1, 1);
        LocalDate monthStart = LocalDate.of(ceYear, month, 1);
        LocalDate monthEnd = monthStart.withDayOfMonth(monthStart.lengthOfMonth());

        // ดึง CR ที่ "รับเรื่อง" ตั้งแต่ 1 ม.ค. ถึงสิ้นเดือนที่เลือก (ใช้ทั้ง YTD และรายการของเดือน)
        List<ChangeRequest> crs = changeRequestRepository.findBySubmittedAtBetweenOrderBySubmittedAtAsc(
                ytdStart.atStartOfDay(), monthEnd.plusDays(1).atStartOfDay());
        Map<UUID, LocalDateTime> closedAt = closedAtMap(crs);

        MonthlySummaryDto dto = new MonthlySummaryDto();
        dto.setCeYear(ceYear);
        dto.setBeYear(ceYear + 543);
        dto.setMonth(month);
        dto.setMonthNameTh(MONTHS_TH[month - 1]);
        dto.setTitle("ตารางสรุปเหตุการณ์การเปลี่ยนแปลง ประจำเดือน " + dto.getMonthNameTh() + " " + dto.getBeYear());

        int inYtd = 0, outYtd = 0;
        for (ChangeRequest cr : crs) {
            // Standard (Pre-Approved) ไม่นับในรายงาน "ตารางสรุปการเปลี่ยนแปลงรายเดือน"
            if (cr.isStandardPreApproved()) {
                continue;
            }
            boolean inScope = isInScope(cr);
            if (inScope) {
                inYtd++;
            } else {
                outYtd++;
            }
            LocalDate sub = cr.getSubmittedAt() != null ? cr.getSubmittedAt().toLocalDate() : null;
            if (sub != null && sub.getMonthValue() == month && !sub.isBefore(monthStart) && !sub.isAfter(monthEnd)) {
                (inScope ? dto.getInScope() : dto.getOutScope()).add(toRow(cr, closedAt.get(cr.getChangeId())));
            }
        }
        dto.setInScopeYtd(inYtd);
        dto.setOutScopeYtd(outYtd);

        var signers = appSettingService.getReportSetting();
        dto.setSigner1Name(signers.getSigner1Name());
        dto.setSigner1Position(signers.getSigner1Position());
        dto.setSigner2Name(signers.getSigner2Name());
        dto.setSigner2Position(signers.getSigner2Position());
        return dto;
    }

    private boolean isInScope(ChangeRequest cr) {
        return cr.getSystem() == null || cr.getSystem().getInScope() == null
                || Boolean.TRUE.equals(cr.getSystem().getInScope());
    }

    private Map<UUID, LocalDateTime> closedAtMap(List<ChangeRequest> crs) {
        if (crs.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = crs.stream().map(ChangeRequest::getChangeId).toList();
        Map<UUID, LocalDateTime> map = new HashMap<>();
        for (Object[] row : statusHistoryRepository.findClosedAtByChangeIds(ids, CLOSED)) {
            map.put((UUID) row[0], (LocalDateTime) row[1]);
        }
        return map;
    }

    private MonthlySummaryRowDto toRow(ChangeRequest cr, LocalDateTime closedAt) {
        MonthlySummaryRowDto r = new MonthlySummaryRowDto();
        r.setReceivedDate(fmt(cr.getSubmittedAt()));
        r.setChangeId(cr.getMonthlyReportCode() != null ? cr.getMonthlyReportCode() : cr.getChangeCode());
        r.setApprovedDate(fmt(approvalDate(cr)));
        r.setCompletedDate(fmt(closedAt));
        r.setAssignee(assigneeNames(cr));
        r.setDetail(detail(cr));
        return r;
    }

    /** วันที่อนุมัติ: CR ทั่วไป = approval ที่ APPROVED ล่าสุด · Standard (ไม่มีขั้นอนุมัติ) = วันที่รับทราบ (acknowledgedAt) */
    private LocalDateTime approvalDate(ChangeRequest cr) {
        if (cr.isStandardPreApproved()) {
            return cr.getAcknowledgedAt();
        }
        LocalDateTime approved = null;
        if (cr.getApprovals() != null) {
            for (Approvals ap : cr.getApprovals()) {
                if (ap.getDecision() == ApprovalDecision.APPROVED && ap.getDecidedAt() != null
                        && (approved == null || ap.getDecidedAt().isAfter(approved))) {
                    approved = ap.getDecidedAt();
                }
            }
        }
        return approved;
    }

    private String assigneeNames(ChangeRequest cr) {
        if (cr.getChangeRequestAssignees() == null) {
            return "";
        }
        List<String> names = new ArrayList<>();
        for (ChangeRequestAssignee a : cr.getChangeRequestAssignees()) {
            if (a.getUser() != null && a.getUser().getFullName() != null) {
                names.add(a.getUser().getFullName());
            }
        }
        return String.join(", ", names);
    }

    /** รายละเอียด: ใช้หัวข้อ (title) เป็นหลัก · ถ้าสั้นเกินไปให้ต่อท้ายด้วยเหตุผลสั้น ๆ */
    private String detail(ChangeRequest cr) {
        String title = cr.getChangeDetails() == null ? "" : cr.getChangeDetails().trim();
        String reason = cr.getChangeReason() == null ? "" : cr.getChangeReason().trim();
        if (title.isEmpty()) {
            return reason;
        }
        if (title.length() < 25 && !reason.isEmpty()) {
            String shortReason = reason.length() > 60 ? reason.substring(0, 60) + "…" : reason;
            return title + " (" + shortReason + ")";
        }
        return title;
    }

    private String fmt(LocalDateTime dt) {
        return dt == null ? "" : dt.toLocalDate().format(DF);
    }
}
