package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StandardChangeRecord;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemsOwn;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardAckStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardRecordStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ทดสอบเรนเดอร์ PDF แบบฟอร์ม ISMS-3FM-012 (Standard Change + Roll-back Form)
 * ต้องมีฟอนต์ไทยใน classpath ถ้าไม่มีจะ skip อัตโนมัติ
 */
class Isms3fm012PdfRendererTest {

    @BeforeAll
    static void requireFont() {
        Assumptions.assumeTrue(
                Isms3fm012PdfRendererTest.class.getClassLoader().getResource("fonts/THSarabunNew.ttf") != null,
                "ข้ามการทดสอบ render PDF: ยังไม่มีไฟล์ฟอนต์ไทย");
    }

    private Isms3fm012PdfRenderer renderer() {
        return new Isms3fm012PdfRenderer(
                "classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabunNew-Bold.ttf");
    }

    @Test
    void rendersWithoutRollback() throws Exception {
        byte[] pdf = renderer().render(cr(), record(false, false));
        assertPdf(pdf);
        writeSample("no-rollback", pdf);
    }

    @Test
    void rendersWithRollbackAndAck() throws Exception {
        StandardChangeRecord rec = record(true, true);
        rec.setAckStatus(StandardAckStatus.ACKNOWLEDGED);
        rec.setAcknowledgedBy(user("วิชัย System Owner", "ผู้ดูแลระบบ (Hardware)"));
        rec.setAcknowledgedAt(LocalDateTime.of(2026, 11, 20, 10, 0));
        byte[] pdf = renderer().render(cr(), rec);
        assertPdf(pdf);
        writeSample("with-rollback-acked", pdf);
    }

    /* ---------------- helpers ---------------- */

    private void assertPdf(byte[] pdf) {
        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    private void writeSample(String name, byte[] pdf) throws Exception {
        Path dir = Path.of("target", "export-samples");
        Files.createDirectories(dir);
        Files.write(dir.resolve("ISMS-3FM-012-" + name + ".pdf"), pdf);
    }

    private User user(String name, String position) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername(name);
        u.setFullName(name);
        u.setPosition(position);
        u.setDepartment("ฝ่ายเทคโนโลยีสารสนเทศ");
        return u;
    }

    private ChangeRequest cr() {
        ChangeRequest cr = new ChangeRequest();
        cr.setChangeId(UUID.randomUUID());
        cr.setChangeCode("CR-2026-0100");
        cr.setIncidentId("INC-2569-0100");
        cr.setRequester(user("สมชาย ผู้ดำเนินการ", "นักวิเคราะห์ระบบ"));
        cr.setChangeCategory(ChangeCategory.HARDWARE);
        cr.setStatus(ChangeStatus.IN_PROGRESS);
        cr.setChangeDetails("อัปเดต Windows patch ประจำเดือน และเปลี่ยน harddisk ที่เสื่อมสภาพ");
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        sys.setName("ระบบทะเบียนนิติบุคคล");
        cr.setSystem(sys);
        return cr;
    }

    private StandardChangeRecord record(boolean hasRollback, boolean failTest) {
        StandardChangeRecord r = new StandardChangeRecord();
        r.setChangeRequest(cr());
        r.setOperator(user("สมชาย ผู้ดำเนินการ", "นักวิเคราะห์ระบบ"));
        r.setOperatorAt(LocalDateTime.of(2026, 11, 19, 9, 0));
        r.setRecordStatus(StandardRecordStatus.ACKNOWLEDGED);
        r.setSteps("1) สำรองข้อมูล  2) ปิดบริการชั่วคราว  3) ติดตั้ง patch  4) เปิดบริการ");
        r.setResultDetail("ดำเนินการเรียบร้อย ระบบกลับมาให้บริการปกติ");
        r.setTestResult(failTest ? TestResult.FAILED : TestResult.PASSED);
        if (failTest) {
            r.setTestFailReason("ระบบตอบสนองช้ากว่าปกติหลัง restart");
        }
        r.setTesterName("นางสาวทดสอบ ระบบ");
        r.setHasRollback(hasRollback);
        if (hasRollback) {
            r.setRollbackReason("ผลทดสอบไม่เป็นไปตามที่คาดหวัง");
            r.setRollbackSteps("restore จาก backup snapshot ก่อนหน้า");
            r.setRollbackResult("กู้คืนสำเร็จ ระบบกลับสู่สภาพเดิม");
            r.setRollbackTestResult(TestResult.PASSED);
            r.setRollbackTester("นายกู้คืน ระบบ");
        }
        r.setAckStatus(StandardAckStatus.ACKNOWLEDGED);
        r.setAcknowledgedBy(user("วิชัย System Owner", "ผู้ดูแลระบบ (Hardware)"));
        r.setAcknowledgedAt(LocalDateTime.of(2026, 11, 20, 10, 0));
        return r;
    }
}
