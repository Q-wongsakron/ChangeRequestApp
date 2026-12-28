package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.*;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * สร้าง PDF ตัวอย่างฟอร์ม ISMS-3FM-011 ที่มีลายเซ็นครบทุกบทบาท (พื้นหลังขาวจะถูกลบ)
 * ผลลัพธ์: target/export-samples/ISMS-3FM-011_SIGNED_SAMPLE.pdf
 */
class Isms3fm011SignatureSampleTest {

    private final Isms3fm011PdfRenderer renderer = new Isms3fm011PdfRenderer(
            "classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabunNew-Bold.ttf");

    @Test
    void renderSignedSample() throws Exception {
        Path sigDir = Paths.get("uploads", "signatures");
        Files.createDirectories(sigDir);

        User requester = user("สมชาย ผู้ขอ (Requester)", "นักวิเคราะห์ระบบ", makeSignature(sigDir, "t-req.png", "สมชาย"));
        User so = user("อรุณ System Owner", "ผู้ดูแลระบบ", makeSignature(sigDir, "t-so.png", "อรุณ"));
        User cm = user("ประธาน Change Manager", "ผู้จัดการเปลี่ยนแปลง", makeSignature(sigDir, "t-cm.png", "CM"));
        User approver = user("มานี Service Owner", "เจ้าของบริการ", makeSignature(sigDir, "t-svc.png", "มานี"));
        User ack = user("กิตติ ผู้รับทราบ", "ผู้อำนวยการ", makeSignature(sigDir, "t-ack.png", "กิตติ"));

        ChangeRequest cr = new ChangeRequest();
        cr.setChangeCode("CR-2026-9001");
        cr.setStatus(ChangeStatus.CLOSED_SUCCESS);
        cr.setRequester(requester);
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(java.util.UUID.randomUUID());
        sys.setName("ระบบทดสอบ");
        sys.setSystemOwn(so);
        sys.setServiceOwn(approver);
        cr.setSystem(sys);
        cr.setChangeCategory(ChangeCategory.APPLICATION);
        // ผลพิจารณารับคำร้องเบื้องต้น (เพื่อให้ช่อง "ผู้อนุมัติคำร้อง" มีค่า — ว่างถ้าไม่ตั้ง)
        cr.setInitialDecision(InitialDecision.APPROVED);
        cr.setInitialDecidedBy(so);
        cr.setInitialDecidedAt(LocalDateTime.now().minusDays(7));
        cr.setSystemOwnerUrgency(UrgencyLevel.NON_URGENT);
        cr.setRequesterUrgency(UrgencyLevel.NON_URGENT);
        cr.setImpactLevel(ImpactLevel.MEDIUM);
        cr.setChangeType(ChangeType.MINOR);
        cr.setChangeDetails("ตัวอย่าง: ปรับปรุงระบบเพื่อทดสอบลายเซ็นในฟอร์ม ISMS-3FM-011");
        cr.setChangeReason("ใช้ทดสอบการวางลายเซ็น");
        cr.setExpectedCompletionData(LocalDate.now().plusDays(7));
        cr.setSubmittedAt(LocalDateTime.now().minusDays(10));
        cr.setStatusHistories(new ArrayList<>());

        ImpactAnalyses ia = new ImpactAnalyses();
        ia.setChangeRequest(cr);
        ia.setSystemCategory(SystemCategory.APPLICATION);
        ia.setAffectedSystems("ระบบทดสอบ");
        ia.setRisks("ความเสี่ยง (mock)");
        ia.setMitigationMeasures("มาตรการ (mock)");
        ia.setHasChangePlan(true);
        ia.setHasBackupPlan(false);
        ia.setHasRollbackPlan(true);
        ia.setChangePlanDetail("แผน (mock)");
        ia.setRollbackPlanDetail("กู้คืน (mock)");
        ia.setAnalyzedBy(so);
        ia.setReviewedBy(cm);
        ia.setReviewedAt(LocalDateTime.now().minusDays(6));
        cr.setImpactAnalysis(ia);

        Approvals ap = new Approvals();
        ap.setChangeRequest(cr);
        ap.setApprover(approver);
        ap.setDecision(ApprovalDecision.APPROVED);
        ap.setDecidedAt(LocalDateTime.now().minusDays(5));
        cr.setApprovals(new ArrayList<>(List.of(ap)));

        cr.setAcknowledgedBy(ack);
        cr.setAcknowledgedAt(LocalDateTime.now().minusDays(2));
        cr.setAttachments(new ArrayList<>());
        cr.setExecutionResults(new ArrayList<>());
        cr.setRollbackRequests(new ArrayList<>());

        // ผู้รับผิดชอบ (Assignee) 2 คน — มี "หน้าที่"
        User a1 = user("สมปอง ผู้ดำเนินการ", "วิศวกรระบบ", null);
        User a2 = user("วิภา ทดสอบระบบ", "นักทดสอบ", null);
        ChangeRequestAssignee l1 = new ChangeRequestAssignee();
        l1.setChangeRequest(cr); l1.setUser(a1); l1.setDuty("ผู้ดำเนินการและทดสอบระบบ");
        l1.setAssignedBy("system"); l1.setAssignedAt(LocalDateTime.now().minusDays(6));
        ChangeRequestAssignee l2 = new ChangeRequestAssignee();
        l2.setChangeRequest(cr); l2.setUser(a2); l2.setDuty("ผู้ทดสอบความถูกต้อง (User)");
        l2.setAssignedBy("system"); l2.setAssignedAt(LocalDateTime.now().minusDays(5));
        cr.setChangeRequestAssignees(new ArrayList<>(List.of(l1, l2)));

        byte[] pdf = renderer.render(cr);

        Path out = Paths.get("target", "export-samples", "ISMS-3FM-011_SIGNED_SAMPLE.pdf");
        Files.createDirectories(out.getParent());
        Files.write(out, pdf);

        assertThat(pdf.length).isGreaterThan(1000);
        System.out.println("[signed-sample] " + out.toAbsolutePath());
    }

    private User user(String fullName, String position, String signaturePath) {
        User u = new User();
        u.setId(java.util.UUID.randomUUID());
        u.setUsername(fullName.replaceAll("\\s+", "").toLowerCase());
        u.setFullName(fullName);
        u.setPosition(position);
        u.setEmail(u.getUsername() + "@test.local");
        u.setSignaturePath(signaturePath);
        u.setRoles(new ArrayList<>());
        return u;
    }

    /** ลายเซ็นจำลอง: พื้นหลังขาว + เส้นดำ (เพื่อทดสอบ remove white background) */
    private String makeSignature(Path dir, String fileName, String seed) throws Exception {
        BufferedImage img = new BufferedImage(420, 160, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 420, 160);
        g.setColor(new Color(0x1E, 0x29, 0x3B));
        g.setStroke(new BasicStroke(3f));
        int h = Math.abs(seed.hashCode());
        g.drawLine(40, 120, 380, 60 + h % 40);
        g.drawArc(120, 40, 180, 80, 0, 200);
        g.drawLine(60, 60, 360, 110);
        g.dispose();
        Path f = dir.resolve(fileName);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bos);
        Files.write(f, bos.toByteArray());
        return Paths.get("uploads", "signatures", fileName).toString();
    }
}
