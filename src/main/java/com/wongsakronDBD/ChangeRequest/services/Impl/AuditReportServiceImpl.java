package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportOptions;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditFilterDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditItemDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditSummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemsOwn;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import com.wongsakronDBD.ChangeRequest.repositories.RollbackRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.SystemsOwnRepository;
import com.wongsakronDBD.ChangeRequest.services.AuditReportService;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.AuditReportExcelRenderer;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.AuditReportModel;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.AuditReportPdfRenderer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AuditReportServiceImpl implements AuditReportService {

    private static final int PDF_TABLE_LIMIT = 300;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("d/M/yyyy");

    private final ChangeRequestService changeRequestService;
    private final SystemsOwnRepository systemsOwnRepository;
    private final RollbackRequestRepository rollbackRequestRepository;
    private final AuditReportPdfRenderer pdfRenderer;
    private final AuditReportExcelRenderer excelRenderer;

    @Value("${app.audit.toc.enabled:true}")
    private boolean tocEnabled = true;
    @Value("${app.audit.watermark.enabled:true}")
    private boolean watermarkEnabled = true;
    @Value("${app.audit.watermark.text:CONFIDENTIAL - สำหรับผู้บริหาร}")
    private String watermarkText = "CONFIDENTIAL - สำหรับผู้บริหาร";

    @Value("${app.audit.sla.urgent-days:3}")
    private int slaUrgentDays = 3;
    @Value("${app.audit.sla.non-urgent-days:10}")
    private int slaNonUrgentDays = 10;

    @Value("${app.audit.include.requesters:true}")
    private boolean includeRequesters = true;
    @Value("${app.audit.include.assignees:true}")
    private boolean includeAssignees = true;
    @Value("${app.audit.include.heatmap:true}")
    private boolean includeHeatmap = true;
    @Value("${app.audit.include.prev-compare:true}")
    private boolean includePrevCompare = true;
    @Value("${app.audit.include.logo:true}")
    private boolean includeLogo = true;
    @Value("${app.audit.include.qr:true}")
    private boolean includeQr = true;
    @Value("${app.audit.logo-path:}")
    private String logoPath = "";
    @Value("${app.audit.report-url:}")
    private String reportUrl = "";

    public AuditReportServiceImpl(ChangeRequestService changeRequestService,
                                  SystemsOwnRepository systemsOwnRepository,
                                  RollbackRequestRepository rollbackRequestRepository,
                                  AuditReportPdfRenderer pdfRenderer,
                                  AuditReportExcelRenderer excelRenderer) {
        this.changeRequestService = changeRequestService;
        this.systemsOwnRepository = systemsOwnRepository;
        this.rollbackRequestRepository = rollbackRequestRepository;
        this.pdfRenderer = pdfRenderer;
        this.excelRenderer = excelRenderer;
    }

    @Override
    @Transactional(readOnly = true)
    public ExportFile buildPdf(AuditFilterDto filter, User currentUser, AuditExportOptions options) {
        requireAccess(currentUser);
        AuditReportModel m = assemble(filter, currentUser);
        applyOptions(m, options);
        return new ExportFile(pdfRenderer.render(m), fileName(filter, "pdf"));
    }

    @Override
    @Transactional(readOnly = true)
    public ExportFile buildExcel(AuditFilterDto filter, User currentUser, AuditExportOptions options) {
        requireAccess(currentUser);
        AuditReportModel m = assemble(filter, currentUser);
        applyOptions(m, options);
        return new ExportFile(excelRenderer.render(m), fileName(filter, "xlsx"));
    }

    private void applyOptions(AuditReportModel m, AuditExportOptions o) {
        if (o == null) {
            return;
        }
        if (o.getIncludeToc() != null) m.setIncludeToc(o.getIncludeToc());
        if (o.getIncludeWatermark() != null) m.setIncludeWatermark(o.getIncludeWatermark());
        if (o.getIncludeRequesters() != null) m.setIncludeRequesters(o.getIncludeRequesters());
        if (o.getIncludeAssignees() != null) m.setIncludeAssignees(o.getIncludeAssignees());
        if (o.getIncludeHeatmap() != null) m.setIncludeHeatmap(o.getIncludeHeatmap());
        if (o.getIncludePrevCompare() != null) m.setIncludePrevCompare(o.getIncludePrevCompare());
        if (o.getIncludeLogo() != null) m.setIncludeLogo(o.getIncludeLogo());
        if (o.getIncludeQr() != null) m.setIncludeQr(o.getIncludeQr());
    }

    private void requireAccess(User user) {
        if (!changeRequestService.canAccessAudit(user)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ export รายงานย้อนหลัง");
        }
    }

    private AuditReportModel assemble(AuditFilterDto filter, User user) {
        AuditReportModel m = new AuditReportModel();
        m.setGeneratedAt(LocalDateTime.now());

        AuditSummaryDto summary = changeRequestService.getAuditSummary(filter, user);
        m.setSummary(summary);

        List<AuditGroupDto> groups = changeRequestService.getAuditGroups(filter, "system", user);
        List<AuditGroupDto> top = groups.stream()
                .sorted(Comparator.comparingLong(AuditGroupDto::getCount).reversed())
                .limit(10)
                .collect(Collectors.toList());
        m.setTopSystems(top);

        List<AuditItemDto> items = changeRequestService.getAllAuditItems(filter, user);
        List<AuditExportRow> rows = changeRequestService.getAuditExportRows(filter, user);
        m.setRows(rows);

        // ตัดตาราง PDF เมื่อเยอะเกิน
        if (items.size() > PDF_TABLE_LIMIT) {
            m.setItems(items.subList(0, PDF_TABLE_LIMIT));
            m.setTruncatedCount(items.size() - PDF_TABLE_LIMIT);
        } else {
            m.setItems(items);
            m.setTruncatedCount(0);
        }

        // urgency split
        long urgent = rows.stream().filter(r -> r.getUrgency() == UrgencyLevel.URGENT).count();
        long nonUrgent = rows.stream().filter(r -> r.getUrgency() == UrgencyLevel.NON_URGENT).count();
        m.setUrgent(urgent);
        m.setNonUrgent(nonUrgent);

        // ระยะเวลาเฉลี่ยในการปิด CR (วัน)
        double sumDays = 0;
        long closed = 0;
        for (AuditExportRow r : rows) {
            if (r.getCreatedAt() != null && r.getClosedAt() != null) {
                sumDays += java.time.Duration.between(r.getCreatedAt(), r.getClosedAt()).toMinutes() / 1440.0;
                closed++;
            }
        }
        m.setAvgClosureDays(closed == 0 ? 0 : Math.round((sumDays / closed) * 10) / 10.0);

        // success rate
        long denom = Math.max(0, summary.getTotal() - summary.getDraft());
        int rate = denom == 0 ? 0 : (int) Math.round(summary.getClosedSuccess() * 100.0 / denom);
        m.setSuccessRatePct(rate);

        // months
        Map<YearMonth, Long> byMonth = new LinkedHashMap<>();
        for (AuditExportRow r : rows) {
            if (r.getCreatedAt() == null) {
                continue;
            }
            YearMonth ym = YearMonth.from(r.getCreatedAt());
            byMonth.merge(ym, 1L, Long::sum);
        }
        List<AuditReportModel.MonthBucket> months = byMonth.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new AuditReportModel.MonthBucket(e.getKey().getMonthValue() + "/" + e.getKey().getYear(), e.getValue()))
                .collect(Collectors.toList());
        m.setMonths(months);

        m.setRangeLabel(rangeLabel(filter));
        m.setFilterLabel(filterLabel(filter));
        m.setIncludeToc(tocEnabled);
        m.setIncludeWatermark(watermarkEnabled);
        m.setWatermarkText(watermarkText);

        // SLA
        m.setSlaUrgentDays(slaUrgentDays);
        m.setSlaNonUrgentDays(slaNonUrgentDays);
        long evaluated = 0, onTime = 0, overdue = 0;
        for (AuditExportRow r : rows) {
            if (r.getCreatedAt() == null || r.getClosedAt() == null) {
                continue;
            }
            int target = (r.getUrgency() == UrgencyLevel.URGENT) ? slaUrgentDays : slaNonUrgentDays;
            long days = java.time.Duration.between(r.getCreatedAt(), r.getClosedAt()).toMinutes() / 1440;
            evaluated++;
            if (days <= target) {
                onTime++;
            } else {
                overdue++;
            }
        }
        m.setSlaEvaluated(evaluated);
        m.setSlaOnTime(onTime);
        m.setSlaOverdue(overdue);

        // Bottleneck (6 ขั้น) — ใช้ timestamp ที่มี; ขั้นไหนไม่มีข้อมูลจะถูกตัดออก
        List<AuditReportModel.BottleneckPhase> phases = new ArrayList<>();
        addPhase(phases, "ส่งคำขอ -> จัดประเภท",
                r -> r.getSubmittedAt() != null ? r.getSubmittedAt() : r.getCreatedAt(), AuditExportRow::getClassifiedAt, rows);
        addPhase(phases, "จัดประเภท -> วิเคราะห์เสร็จ", AuditExportRow::getClassifiedAt, AuditExportRow::getAnalyzedAt, rows);
        addPhase(phases, "วิเคราะห์ -> ลงนามทบทวน", AuditExportRow::getAnalyzedAt, AuditExportRow::getReviewedAt, rows);
        addPhase(phases, "ลงนามทบทวน -> อนุมัติ", AuditExportRow::getReviewedAt, AuditExportRow::getApprovedAt, rows);
        addPhase(phases, "อนุมัติ -> ดำเนินการเสร็จ", AuditExportRow::getApprovedAt, AuditExportRow::getExecutedAt, rows);
        addPhase(phases, "ดำเนินการ -> ปิดคำร้อง", AuditExportRow::getExecutedAt, AuditExportRow::getClosedAt, rows);
        phases.sort(Comparator.comparingDouble(AuditReportModel.BottleneckPhase::getAvgDays).reversed());
        m.setBottleneck(phases);

        // ---- Top Risk Systems (failure rate) ----
        Map<String, long[]> sysStat = new LinkedHashMap<>();
        for (AuditExportRow r : rows) {
            String name = r.getSystemName() == null ? "ไม่ระบุระบบ" : r.getSystemName();
            long[] st = sysStat.computeIfAbsent(name, k -> new long[2]);
            st[0]++;
            if (isFailure(r.getStatus())) {
                st[1]++;
            }
        }
        List<AuditReportModel.RiskSystem> risks = new ArrayList<>();
        for (Map.Entry<String, long[]> e : sysStat.entrySet()) {
            long tot = e.getValue()[0];
            long fail = e.getValue()[1];
            if (fail > 0) {
                risks.add(new AuditReportModel.RiskSystem(e.getKey(), tot, fail, (int) Math.round(fail * 100.0 / tot)));
            }
        }
        risks.sort(Comparator.comparingInt(AuditReportModel.RiskSystem::getRatePct).reversed());
        if (risks.size() > 5) {
            risks = new ArrayList<>(risks.subList(0, 5));
        }
        m.setRiskSystems(risks);

        // ---- Rollback summary ----
        List<UUID> ids = items.stream().map(AuditItemDto::getChangeId).collect(Collectors.toList());
        if (!ids.isEmpty()) {
            long rbTotal = rollbackRequestRepository.countByChangeRequestChangeIdIn(ids);
            m.setRollbackTotal(rbTotal);
            m.setRollbackRatePct(summary.getTotal() == 0 ? 0 : (int) Math.round(rbTotal * 100.0 / summary.getTotal()));
            List<AuditGroupDto> rbSys = new ArrayList<>();
            for (Object[] row : rollbackRequestRepository.countBySystemForChangeIds(ids)) {
                String nm = row[0] == null ? "ไม่ระบุระบบ" : row[0].toString();
                rbSys.add(new AuditGroupDto(nm, nm, ((Number) row[1]).longValue()));
            }
            m.setRollbackBySystem(rbSys);
        }

        // ---- prev window (ใช้ทั้ง prev-by-status และ prevMonths) ----
        List<AuditExportRow> prevRows = List.of();
        if (filter != null && filter.getFrom() != null && filter.getTo() != null && summary.getPrevFrom() != null) {
            AuditFilterDto prev = copyFilterWithRange(filter, summary.getPrevFrom(), summary.getPrevTo());
            prevRows = changeRequestService.getAuditExportRows(prev, user);
            long pc = 0;
            long pi = 0;
            long pf = 0;
            for (AuditExportRow r : prevRows) {
                if (r.getStatus() == ChangeStatus.CLOSED_SUCCESS) {
                    pc++;
                } else if (isFailure(r.getStatus())) {
                    pf++;
                } else if (r.getStatus() != ChangeStatus.DRAFT) {
                    pi++;
                }
            }
            m.setPrevClosedSuccess(pc);
            m.setPrevInProgress(pi);
            m.setPrevFailed(pf);
        }
        Map<YearMonth, Long> prevByMonth = new LinkedHashMap<>();
        for (AuditExportRow r : prevRows) {
            if (r.getCreatedAt() != null) {
                prevByMonth.merge(YearMonth.from(r.getCreatedAt()), 1L, Long::sum);
            }
        }
        List<AuditReportModel.MonthBucket> prevMonths = new ArrayList<>();
        for (Map.Entry<YearMonth, Long> e : prevByMonth.entrySet()) {
            prevMonths.add(new AuditReportModel.MonthBucket(e.getKey().getMonthValue() + "/" + e.getKey().getYear(), e.getValue()));
        }
        m.setPrevMonths(prevMonths);

        // ---- M4: Top requesters / assignees ----
        m.setTopRequesters(topN(countBy(rows, AuditExportRow::getRequesterName), 5));
        Map<String, Long> asg = new LinkedHashMap<>();
        for (AuditExportRow r : rows) {
            if (r.getAssigneeNames() != null) {
                for (String n : r.getAssigneeNames().split(",")) {
                    String t = n.trim();
                    if (!t.isEmpty()) {
                        asg.merge(t, 1L, Long::sum);
                    }
                }
            }
        }
        m.setTopAssignees(topN(asg, 5));

        // ---- M4: heatmap (จำนวน CR ต่อวัน) ----
        Map<LocalDate, Long> hm = new LinkedHashMap<>();
        for (AuditExportRow r : rows) {
            if (r.getCreatedAt() != null) {
                hm.merge(r.getCreatedAt().toLocalDate(), 1L, Long::sum);
            }
        }
        List<AuditReportModel.HeatmapCell> cells = new ArrayList<>();
        hm.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> cells.add(new AuditReportModel.HeatmapCell(e.getKey(), e.getValue())));
        m.setHeatmap(cells);

        // ---- flags ----
        m.setIncludeRequesters(includeRequesters);
        m.setIncludeAssignees(includeAssignees);
        m.setIncludeHeatmap(includeHeatmap);
        m.setIncludePrevCompare(includePrevCompare);
        m.setIncludeLogo(includeLogo);
        m.setIncludeQr(includeQr);
        m.setLogoPath(logoPath);
        m.setReportUrl(reportUrl);

        // ---- Executive narrative ----
        m.setNarrative(buildNarrative(m, summary));
        return m;
    }

    private AuditFilterDto copyFilterWithRange(AuditFilterDto f, LocalDate from, LocalDate to) {
        AuditFilterDto c = new AuditFilterDto();
        c.setFrom(from);
        c.setTo(to);
        c.setSystemIds(f.getSystemIds());
        c.setStatuses(f.getStatuses());
        c.setChangeCategories(f.getChangeCategories());
        c.setUrgencies(f.getUrgencies());
        c.setImpactLevels(f.getImpactLevels());
        c.setQ(f.getQ());
        return c;
    }

    private Map<String, Long> countBy(List<AuditExportRow> rows, java.util.function.Function<AuditExportRow, String> key) {        Map<String, Long> map = new LinkedHashMap<>();
        for (AuditExportRow r : rows) {
            String k = key.apply(r);
            if (k != null && !k.isBlank()) {
                map.merge(k, 1L, Long::sum);
            }
        }
        return map;
    }

    private List<AuditGroupDto> topN(Map<String, Long> map, int n) {
        return map.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(n)
                .map(e -> new AuditGroupDto(e.getKey(), e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    private boolean isFailure(ChangeStatus s) {
        return s == ChangeStatus.CLOSED_FAILED || s == ChangeStatus.REJECTED || s == ChangeStatus.CANCELLED;
    }

    private List<String> buildNarrative(AuditReportModel m, AuditSummaryDto s) {
        List<String> b = new ArrayList<>();
        if (s != null && s.getTotal() > 0) {
            StringBuilder t = new StringBuilder("ภาพรวม: คำร้องทั้งหมด ").append(s.getTotal()).append(" รายการ");
            if (s.getPrevFrom() != null && s.getPrevTotal() > 0) {
                long d = s.getTotal() - s.getPrevTotal();
                int pct = (int) Math.round(d * 100.0 / s.getPrevTotal());
                t.append(" (").append(d >= 0 ? "+" : "").append(pct).append("% เทียบช่วงก่อนหน้า)");
            }
            b.add(t.toString());
        }
        b.add("อัตราความสำเร็จโดยรวม " + m.getSuccessRatePct() + "%");
        if (m.getSlaEvaluated() > 0) {
            int p = (int) Math.round(m.getSlaOnTime() * 100.0 / m.getSlaEvaluated());
            b.add("ปิดภายใน SLA " + p + "% (" + m.getSlaOverdue() + " รายการเกิน SLA)");
        }
        if (m.getBottleneck() != null && !m.getBottleneck().isEmpty()) {
            AuditReportModel.BottleneckPhase ph = m.getBottleneck().get(0);
            b.add("ขั้นตอนที่ใช้เวลานานที่สุด: " + ph.getLabel() + " เฉลี่ย " + ph.getAvgDays() + " วัน");
        }
        if (m.getRiskSystems() != null && !m.getRiskSystems().isEmpty()) {
            AuditReportModel.RiskSystem rs = m.getRiskSystems().get(0);
            b.add("ระบบที่ควรจับตา: " + rs.getName() + " (ยุติ/ไม่สำเร็จ " + rs.getRatePct() + "%)");
        }
        if (m.getRollbackTotal() > 0) {
            b.add("พบ rollback " + m.getRollbackTotal() + " ครั้ง (" + m.getRollbackRatePct() + "% ของ CR ทั้งหมด)");
        }
        return b.size() > 6 ? new ArrayList<>(b.subList(0, 6)) : b;
    }

    private void addPhase(List<AuditReportModel.BottleneckPhase> out, String label,
                          java.util.function.Function<AuditExportRow, LocalDateTime> from,
                          java.util.function.Function<AuditExportRow, LocalDateTime> to,
                          List<AuditExportRow> rows) {
        double sum = 0;
        long n = 0;
        for (AuditExportRow r : rows) {
            LocalDateTime a = from.apply(r);
            LocalDateTime b = to.apply(r);
            if (a == null || b == null) {
                continue;
            }
            double d = java.time.Duration.between(a, b).toMinutes() / 1440.0;
            if (d >= 0) {
                sum += d;
                n++;
            }
        }
        if (n > 0) {
            out.add(new AuditReportModel.BottleneckPhase(label, Math.round((sum / n) * 10) / 10.0));
        }
    }

    private String rangeLabel(AuditFilterDto f) {
        if (f != null && f.getFrom() != null && f.getTo() != null) {
            return f.getFrom().format(D) + " – " + f.getTo().format(D);
        }
        if (f != null && f.getFrom() != null) {
            return "ตั้งแต่ " + f.getFrom().format(D);
        }
        return "ทั้งหมด";
    }

    private String filterLabel(AuditFilterDto f) {
        if (f == null) {
            return "ทั้งหมด";
        }
        List<String> parts = new ArrayList<>();
        parts.add("ระบบ: " + systemNames(f.getSystemIds()));
        parts.add("สถานะ: " + statusLabels(f.getStatuses()));
        parts.add("ความเร่งด่วน: " + urgencyLabels(f.getUrgencies()));
        parts.add("ระดับผลกระทบ: " + impactLabels(f.getImpactLevels()));
        parts.add("ช่วงเวลา: " + rangeLabel(f));
        if (f.getQ() != null && !f.getQ().isBlank()) {
            parts.add("ค้นหา: " + f.getQ());
        }
        return String.join(" | ", parts);
    }

    private String systemNames(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return "ทั้งหมด";
        }
        List<String> names = systemsOwnRepository.findAllById(ids).stream()
                .map(SystemsOwn::getName)
                .collect(Collectors.toList());
        return names.isEmpty() ? "ทั้งหมด" : String.join(", ", names);
    }

    private String statusLabels(List<ChangeStatus> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return "ทั้งหมด";
        }
        return statuses.stream().map(this::statusLabel).collect(Collectors.joining(", "));
    }

    private String urgencyLabels(List<UrgencyLevel> urgencies) {
        if (urgencies == null || urgencies.isEmpty()) {
            return "ทั้งหมด";
        }
        return urgencies.stream().map(u -> u == UrgencyLevel.URGENT ? "เร่งด่วน" : "ไม่เร่งด่วน").collect(Collectors.joining(", "));
    }

    private String impactLabels(List<ImpactLevel> levels) {
        if (levels == null || levels.isEmpty()) {
            return "ทั้งหมด";
        }
        return levels.stream().map(l -> switch (l) {
            case MEDIUM -> "ปานกลาง";
            case HIGH -> "สูง";
        }).collect(Collectors.joining(", "));
    }

    private String fileName(AuditFilterDto f, String ext) {
        String period = (f != null && f.getFrom() != null && f.getTo() != null)
                ? f.getFrom().format(STAMP) + "-" + f.getTo().format(STAMP)
                : "All";
        String system = "All";
        if (f != null && f.getSystemIds() != null && f.getSystemIds().size() == 1) {
            system = systemsOwnRepository.findById(f.getSystemIds().get(0)).map(SystemsOwn::getName).orElse("All");
        }
        String base = "CR-Report_" + period + "_" + system + "_" + LocalDate.now().format(STAMP);
        return sanitize(base) + "." + ext;
    }

    private String sanitize(String s) {
        return s.replaceAll("[^\\p{L}\\p{N}]+", "_").replaceAll("_+", "_").replaceAll("^_|_$", "");
    }

    private String statusLabel(ChangeStatus s) {
        return switch (s) {
            case DRAFT -> "ร่าง";
            case SUBMITTED -> "ส่งคำขอแล้ว";
            case SCREENING -> "กำลังจัดประเภท";
            case PENDING_REVIEW -> "รอทบทวนผลวิเคราะห์";
            case PENDING_APPROVAL -> "รอการอนุมัติ";
            case APPROVED -> "อนุมัติแล้ว";
            case REJECTED -> "ไม่อนุมัติ";
            case IN_PROGRESS -> "กำลังดำเนินการ";
            case EXECUTION_FAILED -> "ดำเนินการไม่สำเร็จ";
            case MONITORING -> "เฝ้าระวังผลกระทบ";
            case CLOSED_SUCCESS -> "ปิดสำเร็จ";
            case CLOSED_FAILED -> "ยุติโดยไม่สำเร็จ";
            case CANCELLED -> "ยกเลิก";
            // Major (ISMS-3FM-011)
            case CAB_MEETING_SCHEDULED -> "กำหนดประชุม CAB";
            case CAB_ANALYZING -> "ประชุม CAB วิเคราะห์ผลกระทบ";
            case PLAN_PREPARATION -> "จัดทำ/ปรับแผน";
            case CAB_REVIEW -> "รอ CAB พิจารณาแผน";
            case IMPLEMENTING -> "กำลังดำเนินการ (Major)";
            case ROLLED_BACK -> "กู้คืนระบบแล้ว รอปรับแผน";
            case AWAITING_CAB_ACK -> "รอ CAB รับทราบผล";
            // Emergency (ISMS 2569-V1.0)
            case EMERGENCY_ASSIGNED -> "กำหนดผู้รับผิดชอบ (Emergency)";
            case AWAITING_ACK -> "รอ Service Owner รับทราบ";
        };
    }
}
