package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.*;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ทดสอบการเรนเดอร์ PDF จริงจากแบบฟอร์มต้นฉบับ
 *
 * ต้องมีฟอนต์ไทยใน classpath (src/main/resources/fonts/) ถ้าไม่มีจะถูก "skip" อัตโนมัติ
 * เมื่อรันจะสร้างไฟล์ตัวอย่างไว้ที่ target/export-samples/ เพื่อเปิดตรวจด้วยตา
 */
class Isms3fm011PdfRendererTest {

    private static final String[] FONT_CANDIDATES = {
            "fonts/THSarabunNew.ttf", "fonts/THSarabun.ttf", "fonts/Sarabun-Regular.ttf"
    };

    private static boolean fontAvailable() {
        ClassLoader cl = Isms3fm011PdfRendererTest.class.getClassLoader();
        for (String f : FONT_CANDIDATES) {
            if (cl.getResource(f) != null) return true;
        }
        return false;
    }

    @BeforeAll
    static void requireFont() {
        Assumptions.assumeTrue(fontAvailable(),
                "ข้ามการทดสอบ render PDF: ยังไม่มีไฟล์ฟอนต์ไทยใน src/main/resources/fonts/");
    }

    private Isms3fm011PdfRenderer renderer() {
        return new Isms3fm011PdfRenderer(
                "classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabunNew-Bold.ttf");
    }

    @Test
    void rendersDraft_withWatermark() throws Exception {
        byte[] pdf = renderer().render(sample(ChangeStatus.DRAFT));
        assertPdf(pdf);
        writeSample("draft", pdf);
    }

    @Test
    void rendersClosedSuccess() throws Exception {
        byte[] pdf = renderer().render(sample(ChangeStatus.CLOSED_SUCCESS));
        assertPdf(pdf);
        writeSample("closed-success", pdf);
    }

    @Test
    void rendersRejected_withWatermark() throws Exception {
        byte[] pdf = renderer().render(sample(ChangeStatus.REJECTED));
        assertPdf(pdf);
        writeSample("rejected", pdf);
    }

    @Test
    void veryLongDetails_truncatesAndContinuesInAppendix() throws Exception {
        ChangeRequest cr = sample(ChangeStatus.SUBMITTED);
        cr.setChangeDetails("รายละเอียดการเปลี่ยนแปลงที่ยาวมาก ".repeat(200));
        byte[] pdf = renderer().render(cr);
        assertPdf(pdf);
        writeSample("long-details", pdf);
        try (org.apache.pdfbox.pdmodel.PDDocument doc =
                     org.apache.pdfbox.Loader.loadPDF(pdf)) {
            // 3 หน้าฟอร์ม + หน้าภาคผนวก (รายละเอียดยาวแน่นอนว่าล้นหน้า 1)
            assertThat(doc.getNumberOfPages()).isGreaterThan(3);
        }
    }

    @Test
    void longThaiText_isWrappedIntoMultipleLines() {
        org.apache.pdfbox.pdmodel.PDDocument doc = new org.apache.pdfbox.pdmodel.PDDocument();
        try {
            org.apache.pdfbox.pdmodel.font.PDType0Font font =
                    org.apache.pdfbox.pdmodel.font.PDType0Font.load(doc,
                            getClass().getClassLoader().getResourceAsStream(FONT_CANDIDATES[0]));
            List<String> lines = Isms3fm011PdfRenderer.wrap(font, 12f,
                    "ผู้ดูแลระบบ ที่ได้รับผลกระทบ ".repeat(12), 46f, 549f);
            assertThat(lines).hasSizeGreaterThan(1);
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            try { doc.close(); } catch (Exception ignored) { }
        }
    }

    /* ---------------- helpers ---------------- */

    private void assertPdf(byte[] pdf) {
        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    private void writeSample(String name, byte[] pdf) throws Exception {
        Path dir = Path.of("target", "export-samples");
        Files.createDirectories(dir);
        Path out = dir.resolve("ISMS-3FM-011-" + name + ".pdf");
        Files.write(out, pdf);
    }

    private User user(String name, String position) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername(name);
        u.setFullName(name);
        u.setPosition(position);
        u.setPhone("0812345678");
        u.setEmail("user@test.local");
        u.setDepartment("ฝ่ายเทคโนโลยีสารสนเทศ");
        return u;
    }

    private ChangeRequest sample(ChangeStatus status) {
        ChangeRequest cr = new ChangeRequest();
        cr.setChangeId(UUID.randomUUID());
        cr.setChangeCode("CR-2026-0001");
        cr.setIncidentId("INC-2569-0042");
        cr.setRequester(user("สมชาย ผู้ขอ", "นักวิเคราะห์ระบบ"));
        cr.setRequesterUrgency(UrgencyLevel.URGENT);
        cr.setSystemOwnerUrgency(UrgencyLevel.URGENT);
        cr.setExpectedCompletionData(LocalDate.of(2026, 12, 1));
        cr.setStatus(status);
        cr.setSubmittedAt(LocalDateTime.of(2026, 11, 17, 9, 15));
        cr.setChangeDetails("ปรับปรุงระบบฐานข้อมูลผู้ใช้งาน ที่ได้รับผลกระทบ เพื่อรองรับการยืนยันตัวตนสองขั้นตอน "
                + "และเพิ่มความปลอดภัยของข้อมูลส่วนบุคคล ตามข้อกำหนด ISMS โดยมีแผนสำรองข้อมูลและแผนกู้คืนระบบ "
                + "พร้อมทดสอบกับผู้ใช้งานจริงก่อนขึ้นระบบจริง ในช่วงเวลานอกเวลาทำการ");
        cr.setImpactLevel(ImpactLevel.HIGH);
        cr.setChangeType(ChangeType.MAJOR);
        cr.setAcknowledgedBy(user("วิชัย ผู้รับทราบ", "หัวหน้าฝ่าย"));
        cr.setAcknowledgedAt(LocalDateTime.of(2026, 11, 18, 16, 0));

        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        sys.setName("ระบบทะเบียนนิติบุคคล");
        sys.setSystemOwn(user("วิชัย System Owner", "ผู้ดูแลระบบ"));
        sys.setServiceOwn(user("มานี Service Owner", "เจ้าของบริการ"));
        cr.setSystem(sys);

        ImpactAnalyses ia = new ImpactAnalyses();
        ia.setSystemCategory(SystemCategory.APPLICATION);
        ia.setAffectedSystems("ระบบทะเบียนนิติบุคคล, ระบบยืนยันตัวตน");
        ia.setRisks("ข้อมูลส่วนบุคคลรั่วไหล / ระบบล่มระหว่างเปลี่ยน");
        ia.setMitigationMeasures("สำรองข้อมูลก่อนเปลี่ยน, ทดสอบใน staging, มีแผน rollback");
        ia.setHasChangePlan(true);
        ia.setHasBackupPlan(true);
        ia.setHasRollbackPlan(true);
        ia.setChangePlanDetail("แผนดำเนินการ: เตรียมสคริปต์, สำรองข้อมูล, เปลี่ยนช่วง 22:00-24:00");
        ia.setRollbackPlanDetail("แผนกู้คืน: restore จาก backup snapshot ล่าสุด");
        ia.setAnalyzedBy(user("วิชัย System Owner", "ผู้ดูแลระบบ"));
        ia.setAnalyzedAt(LocalDateTime.of(2026, 11, 17, 11, 0));
        ia.setReviewedBy(user("ประธาน Change Manager", "Change Manager"));
        ia.setReviewedAt(LocalDateTime.of(2026, 11, 17, 13, 0));
        cr.setImpactAnalysis(ia);

        ChangeMeeting m = new ChangeMeeting();
        m.setMeetingDate(LocalDate.of(2026, 11, 17));
        m.setMeetingTime(LocalTime.of(14, 0));
        m.setLocation("ห้องประชุมชั้น 8");
        m.setOtherNote("ผู้เข้าร่วม: ฝ่าย IT, เจ้าของระบบ");
        cr.setMeeting(m);

        // assignee 4 คน (ทดสอบกรณีเกิน 3)
        List<ChangeRequestAssignee> assignees = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            ChangeRequestAssignee a = new ChangeRequestAssignee();
            a.setUser(user("ผู้ดำเนินการ " + i, "วิศวกรระบบ"));
            a.setAssignedBy("มานี Service Owner");
            a.setDuty("วิศวกรระบบ");
            a.setAssignedAt(LocalDateTime.of(2026, 11, 17, 12, i));
            a.setChangeRequest(cr);
            assignees.add(a);
        }
        cr.setChangeRequestAssignees(assignees);

        Approvals approval = new Approvals();
        approval.setApprover(user("มานี Service Owner", "เจ้าของบริการ"));
        approval.setDecision(status == ChangeStatus.REJECTED ? ApprovalDecision.REJECTED : ApprovalDecision.APPROVED);
        approval.setReason(status == ChangeStatus.REJECTED ? "ยังไม่มีแผนสำรองข้อมูลที่ชัดเจน" : "อนุมัติให้ดำเนินการ");
        approval.setDecidedAt(LocalDateTime.of(2026, 11, 17, 15, 30));
        cr.setApprovals(new ArrayList<>(List.of(approval)));

        ExecutionResults exec = new ExecutionResults();
        exec.setSuccess(status != ChangeStatus.CLOSED_FAILED);
        exec.setExecutedBy(user("ผู้ดำเนินการ 1", "วิศวกรระบบ"));
        exec.setExecutedAt(LocalDateTime.of(2026, 11, 17, 22, 30));
        exec.setNotes("ดำเนินการสำเร็จ ระบบทำงานปกติ ไม่พบผลกระทบ");
        exec.setExecutionDate(LocalDate.of(2026, 11, 17));
        exec.setTestByOwnerPerformed(true);
        exec.setTestByOwnerTestResult(TestResult.PASSED);
        exec.setTestByUserPerformed(true);
        exec.setTestByUserTestResult(TestResult.PASSED_WITH_CONDITIONS);
        exec.setTestByUserCondition("ผ่านแบบมีเงื่อนไข: ตรวจสอบ log เพิ่ม 3 วัน");
        exec.setTestSecurityPerformed(false);
        exec.setTestSecurityTestResult(TestResult.NOT_TESTED);
        exec.setTestByOwnerDate(LocalDate.of(2026, 11, 18));
        exec.setTestByUserDate(LocalDate.of(2026, 11, 18));
        exec.setTestByOwnerTesterName("วิชัย System Owner");
        exec.setTestByUserTesterName("สมชาย ผู้ขอ");
        cr.setExecutionResults(new ArrayList<>(List.of(exec)));

        Attachments plan = new Attachments();
        plan.setCategory(AttachmentCategory.CHANGE_PLAN);
        plan.setFileName("change-plan.pdf");
        Attachments roll = new Attachments();
        roll.setCategory(AttachmentCategory.ROLLBACK_PLAN);
        roll.setFileName("rollback-plan.pdf");
        Attachments result = new Attachments();
        result.setCategory(AttachmentCategory.EXECUTION_RESULT);
        result.setFileName("execution-result.pdf");
        Attachments test = new Attachments();
        test.setCategory(AttachmentCategory.TEST_RESULT);
        test.setFileName("test-result.pdf");
        cr.setAttachments(new ArrayList<>(List.of(plan, roll, result, test)));

        return cr;
    }
}
