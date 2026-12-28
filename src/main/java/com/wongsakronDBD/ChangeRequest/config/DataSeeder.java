package com.wongsakronDBD.ChangeRequest.config;

import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Seeder สำหรับ DEV/TEST เท่านั้น — ล้างข้อมูลธุรกรรมทั้งหมดแล้วสร้างข้อมูล mock ใหม่
 * ทำงานเฉพาะเมื่อ: profile "seed" + app.seed.enabled=true + env SEED_CONFIRM=YES
 * ห้ามรันบน production (ต้องเปิดครบทั้ง 3 เงื่อนไข)
 */
@Component
@Profile("seed")
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final String DEFAULT_PASSWORD = "Password123!";

    @PersistenceContext
    private EntityManager em;
    private final PasswordEncoder encoder;
    private final String uploadDir;

    public DataSeeder(PasswordEncoder encoder,
                      @Value("${app.upload-dir:uploads/}") String uploadDir) {
        this.encoder = encoder;
        this.uploadDir = uploadDir;
    }

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (!"YES".equalsIgnoreCase(System.getenv("SEED_CONFIRM"))) {
            log.error("ยกเลิกการ seed: ต้องตั้ง env SEED_CONFIRM=YES (กันการลบข้อมูลโดยไม่ตั้งใจ)");
            return;
        }
        log.warn("=== Seed (DEV/TEST): ล้างข้อมูลธุรกรรม + สร้างข้อมูล mock ใหม่ ===");

        wipe();

        Map<String, User> users = seedUsers();
        Map<String, SystemsOwn> systems = seedSystems(users);
        seedAssignments(users, systems);
        seedChangeRequests(users, systems);
        em.flush();
        backdate();

        em.flush();
        em.clear();
        printSummary();
        log.warn("=== Seed เสร็จสิ้น (รหัสผ่านทุกคน: {}) ===", DEFAULT_PASSWORD);
    }

    /* ===================== wipe (FK order) ===================== */
    private void wipe() {
        String[] tables = {
                "notifications", "attachments", "status_history", "approvals", "execution_results",
                "impact_analyses", "change_request_assignee", "change_meetings", "rollback_requests",
                "change_requests", "system_owner_assignment"
        };
        for (String t : tables) {
            int n = em.createNativeQuery("delete from " + t).executeUpdate();
            log.info("  [wipe] {} -> {} rows", t, n);
        }
        // users: ต้องเคลียร์ FK จาก systems ก่อน
        em.createNativeQuery("update systems set system_owner_id = null, service_owner_id = null").executeUpdate();
        em.createNativeQuery("delete from user_roles").executeUpdate();
        em.createNativeQuery("delete from users").executeUpdate();
        em.flush();
        em.clear();
    }

    /* ===================== users ===================== */
    private Map<String, User> seedUsers() {
        Map<String, User> u = new LinkedHashMap<>();
        u.put("admin", user("admin", "ผู้ดูแลระบบ (Admin)", "admin@seed.test", Role.ADMIN));
        u.put("req1", user("req1", "สมชาย ผู้ขอ (Requester 1)", "req1@seed.test", Role.REQUESTER));
        u.put("req2", user("req2", "สมหญิง ผู้ขอ (Requester 2)", "req2@seed.test", Role.REQUESTER));
        u.put("req3", user("req3", "ประเสริฐ ผู้ขอ (Requester 3)", "req3@seed.test", Role.REQUESTER));
        u.put("so_hw_a", user("so_hw_a", "อรุณ System Owner (Hardware)", "so_hw_a@seed.test", Role.SYSTEM_OWNER));
        u.put("so_app_a", user("so_app_a", "กิตติ System Owner (Application)", "so_app_a@seed.test", Role.SYSTEM_OWNER));
        u.put("so_hw_b", user("so_hw_b", "วิชัย System Owner (Hardware B)", "so_hw_b@seed.test", Role.SYSTEM_OWNER));
        u.put("cm1", user("cm1", "ประธาน Change Manager 1", "cm1@seed.test", Role.CHANGE_MANAGER));
        u.put("cm2", user("cm2", "รอง Change Manager 2", "cm2@seed.test", Role.CHANGE_MANAGER));
        u.put("svc1", user("svc1", "มานี Service Owner 1", "svc1@seed.test", Role.SERVICE_OWNER));
        u.put("svc2", user("svc2", "ปิยะ Service Owner 2", "svc2@seed.test", Role.SERVICE_OWNER));
        u.put("asg1", user("asg1", "สมปอง ผู้ดำเนินการ 1", "asg1@seed.test", Role.ASSIGNEE));
        u.put("asg2", user("asg2", "วิภา ผู้ดำเนินการ 2", "asg2@seed.test", Role.ASSIGNEE));
        u.put("asg3", user("asg3", "ธนา ผู้ดำเนินการ 3", "asg3@seed.test", Role.ASSIGNEE));
        return u;
    }

    private User user(String username, String fullName, String email, Role... roles) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(encoder.encode(DEFAULT_PASSWORD));
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPosition("ทดสอบระบบ");
        u.setDepartment("ฝ่ายทดสอบ (Mock)");
        u.setPhone("0800000000");
        u.setActive(true);
        for (Role r : roles) {
            UserRole ur = new UserRole();
            ur.setUser(u);
            ur.setRole(r);
            u.getRoles().add(ur);
        }
        em.persist(u);
        return u;
    }

    /* ===================== systems (master: keep) ===================== */
    private Map<String, SystemsOwn> seedSystems(Map<String, User> u) {
        Map<String, SystemsOwn> systems = new HashMap<>();
        systems.put("ระบบ A", ensureSystem("ระบบ A", "ระบบตัวอย่าง A (ทดสอบ)", u.get("so_hw_a"), u.get("svc1")));
        systems.put("ระบบ B", ensureSystem("ระบบ B", "ระบบตัวอย่าง B (ทดสอบ)", u.get("so_hw_b"), u.get("svc1")));
        systems.put("ระบบ C", ensureSystem("ระบบ C", "ระบบตัวอย่าง C (ทดสอบ)", u.get("so_app_a"), u.get("svc2")));
        return systems;
    }

    private SystemsOwn ensureSystem(String name, String desc, User systemOwn, User serviceOwn) {
        List<SystemsOwn> found = em.createQuery("select s from SystemsOwn s where s.name = :n", SystemsOwn.class)
                .setParameter("n", name).getResultList();
        SystemsOwn s = found.isEmpty() ? new SystemsOwn() : found.get(0);
        s.setName(name);
        s.setDescription(desc);
        s.setSystemOwn(systemOwn);
        s.setServiceOwn(serviceOwn);
        if (s.getSystemId() == null) {
            em.persist(s);
        } else {
            em.merge(s);
        }
        return s;
    }

    /* ===================== assignments ===================== */
    private void seedAssignments(Map<String, User> u, Map<String, SystemsOwn> systems) {
        assign(u.get("so_hw_a"), systems.get("ระบบ A"), ChangeCategory.HARDWARE);
        assign(u.get("so_app_a"), systems.get("ระบบ A"), ChangeCategory.APPLICATION);
        assign(u.get("so_hw_b"), systems.get("ระบบ B"), ChangeCategory.HARDWARE);
        assign(u.get("so_app_a"), systems.get("ระบบ B"), ChangeCategory.APPLICATION);
        assign(u.get("so_hw_a"), systems.get("ระบบ B"), ChangeCategory.HARDWARE); // multi-system
        // ระบบ C: ไม่มี assignment (ทดสอบเคส Admin คิวกลาง)
    }

    private void assign(User user, SystemsOwn system, ChangeCategory type) {
        SystemOwnerAssignment a = new SystemOwnerAssignment();
        a.setUser(user);
        a.setSystem(system);
        a.setOwnershipType(type);
        em.persist(a);
    }

    /* ===================== change requests ===================== */
    private final List<Object[]> created = new ArrayList<>(); // [changeId, daysAgo, closedFlag]

    private void seedChangeRequests(Map<String, User> u, Map<String, SystemsOwn> systems) throws Exception {
        int seq = 0;
        // DRAFT
        cr(++seq, u.get("req1"), systems.get("ระบบ A"), ChangeCategory.HARDWARE, UrgencyLevel.NON_URGENT, null, null,
                ChangeStatus.DRAFT, "ร่าง: ปรับปรุงอุปกรณ์จัดเก็บข้อมูล", "ยังกรอกไม่ครบ", 210, false, null, null, null, false, null, null, false);
        cr(++seq, u.get("req2"), systems.get("ระบบ B"), ChangeCategory.APPLICATION, UrgencyLevel.URGENT, null, null,
                ChangeStatus.DRAFT, "ร่าง: แก้ไขข้อผิดพลาดระบบรายงาน", "อยู่ระหว่างรวบรวมข้อมูล", 200, false, null, null, null, false, null, null, false);
        // SUBMITTED
        cr(++seq, u.get("req1"), systems.get("ระบบ A"), ChangeCategory.HARDWARE, UrgencyLevel.URGENT, null, null,
                ChangeStatus.SUBMITTED, "ปรับเพิ่มหน่วยความจำเซิร์ฟเวอร์", "ระบบหน่วงในช่วงพีค", 150, false, null, null, null, false, null, null, false);
        cr(++seq, u.get("req2"), systems.get("ระบบ B"), ChangeCategory.APPLICATION, UrgencyLevel.NON_URGENT, null, null,
                ChangeStatus.SUBMITTED, "ปรับปรุงหน้าจอรายงานผู้บริหาร", "ผู้บริหารขอรูปแบบใหม่", 120, false, null, null, null, false, null, null, false);
        // SCREENING
        cr(++seq, u.get("req3"), systems.get("ระบบ A"), ChangeCategory.APPLICATION, UrgencyLevel.NON_URGENT, ImpactLevel.MEDIUM, ChangeType.MINOR,
                ChangeStatus.SCREENING, "ปรับปรุงขั้นตอนนำเข้าข้อมูล", "ลดเวลาการทำงาน", 95, false, u.get("so_app_a"), null, null, false, null, null, false);
        // PENDING_REVIEW
        cr(++seq, u.get("req1"), systems.get("ระบบ B"), ChangeCategory.HARDWARE, UrgencyLevel.URGENT, ImpactLevel.HIGH, ChangeType.MAJOR,
                ChangeStatus.PENDING_REVIEW, "เปลี่ยนอุปกรณ์เครือข่ายหลัก", "อุปกรณ์เริ่มเสื่อมสภาพ", 85, true, u.get("so_hw_b"), null, null, false, null, null, false);
        // PENDING_APPROVAL (CAB + normal)
        cr(++seq, u.get("req2"), systems.get("ระบบ A"), ChangeCategory.HARDWARE, UrgencyLevel.URGENT, ImpactLevel.HIGH, ChangeType.EMERGENCY,
                ChangeStatus.PENDING_APPROVAL, "อัปเกรดระบบจัดเก็บด่วน", "ต้องเสร็จก่อนปิดงบ", 70, true, u.get("so_hw_a"), u.get("cm1"), null, false, null, null, false);
        cr(++seq, u.get("req3"), systems.get("ระบบ C"), ChangeCategory.APPLICATION, UrgencyLevel.NON_URGENT, ImpactLevel.MEDIUM, ChangeType.STANDARD,
                ChangeStatus.PENDING_APPROVAL, "ปรับข้อความบนหน้าเว็บ", "ปรับปรุงการสื่อสาร", 60, false, u.get("so_app_a"), u.get("cm2"), null, false, null, null, false);
        // APPROVED
        cr(++seq, u.get("req1"), systems.get("ระบบ A"), ChangeCategory.HARDWARE, UrgencyLevel.NON_URGENT, ImpactLevel.MEDIUM, ChangeType.MINOR,
                ChangeStatus.APPROVED, "เพิ่มดิสก์สำรองข้อมูล", "สำรองข้อมูลไม่พอ", 45, false, u.get("so_hw_a"), u.get("cm1"), u.get("svc1"), false, u.get("asg1"), null, false);
        // REJECTED
        cr(++seq, u.get("req2"), systems.get("ระบบ B"), ChangeCategory.APPLICATION, UrgencyLevel.NON_URGENT, ImpactLevel.MEDIUM, ChangeType.STANDARD,
                ChangeStatus.REJECTED, "ขอเพิ่มฟีเจอร์ส่งออก Excel", "ไม่สอดคล้องนโยบาย", 40, false, u.get("so_app_a"), u.get("cm2"), u.get("svc1"), true, null, null, false);
        // IN_PROGRESS
        cr(++seq, u.get("req3"), systems.get("ระบบ B"), ChangeCategory.HARDWARE, UrgencyLevel.URGENT, ImpactLevel.MEDIUM, ChangeType.MINOR,
                ChangeStatus.IN_PROGRESS, "เปลี่ยนเครื่องพิมพ์สำนักงาน", "เครื่องเก่าเสียบ่อย", 30, false, u.get("so_hw_b"), u.get("cm1"), u.get("svc1"), false, u.get("asg2"), null, false);
        // EXECUTION_FAILED
        cr(++seq, u.get("req1"), systems.get("ระบบ C"), ChangeCategory.APPLICATION, UrgencyLevel.URGENT, ImpactLevel.HIGH, ChangeType.MAJOR,
                ChangeStatus.EXECUTION_FAILED, "ย้ายระบบไปเครื่องใหม่", "ทรัพยากรไม่พอ", 25, false, u.get("so_app_a"), u.get("cm2"), u.get("svc2"), false, u.get("asg3"), false, false);
        // MONITORING (เพิ่งเข้าเฝ้าระวังไม่นาน → ยังไม่ครบกำหนดปิดอัตโนมัติ)
        cr(++seq, u.get("req2"), systems.get("ระบบ A"), ChangeCategory.HARDWARE, UrgencyLevel.NON_URGENT, ImpactLevel.MEDIUM, ChangeType.MINOR,
                ChangeStatus.MONITORING, "อัปเดตเฟิร์มแวร์การ์ดเครือข่าย", "เพิ่มความเสถียร", 1, false, u.get("so_hw_a"), u.get("cm1"), u.get("svc1"), false, u.get("asg1"), true, false);
        // CLOSED_SUCCESS x2 (มีประวัติ/วันที่ครบ)
        cr(++seq, u.get("req1"), systems.get("ระบบ A"), ChangeCategory.HARDWARE, UrgencyLevel.URGENT, ImpactLevel.HIGH, ChangeType.MAJOR,
                ChangeStatus.CLOSED_SUCCESS, "เปลี่ยนเซิร์ฟเวอร์ฐานข้อมูล", "เครื่องเก่าหมดประกัน", 380, true, u.get("so_hw_a"), u.get("cm1"), u.get("svc1"), false, u.get("asg1"), true, true);
        cr(++seq, u.get("req3"), systems.get("ระบบ B"), ChangeCategory.APPLICATION, UrgencyLevel.NON_URGENT, ImpactLevel.MEDIUM, ChangeType.STANDARD,
                ChangeStatus.CLOSED_SUCCESS, "ปรับปรุงเมนูรายงาน", "จัดระเบียบเมนู", 300, false, u.get("so_app_a"), u.get("cm2"), u.get("svc1"), false, u.get("asg2"), true, true);
        // CLOSED_FAILED (มี rollback)
        cr(++seq, u.get("req2"), systems.get("ระบบ C"), ChangeCategory.APPLICATION, UrgencyLevel.URGENT, ImpactLevel.HIGH, ChangeType.MAJOR,
                ChangeStatus.CLOSED_FAILED, "เพิ่มบริการใหม่ (ล้มเหลว)", "ไม่ผ่านการทดสอบ", 250, false, u.get("so_app_a"), u.get("cm2"), u.get("svc2"), false, u.get("asg3"), false, false);
        // CANCELLED
        cr(++seq, u.get("req3"), systems.get("ระบบ A"), ChangeCategory.APPLICATION, UrgencyLevel.NON_URGENT, ImpactLevel.MEDIUM, ChangeType.STANDARD,
                ChangeStatus.CANCELLED, "ปรับแก้ที่ไม่จำเป็น (ยกเลิก)", "ผู้ร้องขอยกเลิกเอง", 180, false, u.get("so_app_a"), null, null, false, null, null, false);

        // ไฟล์แนบ mock + rollback + notifications สำหรับบางรายการ
        attachSample(created.get(2), "seed-requester.txt", AttachmentCategory.GENERAL, u.get("req1"));
        attachSample(created.get(5), "seed-impact.png", AttachmentCategory.IMPACT_ANALYSIS, u.get("so_hw_b"));
        attachSample(created.get(12), "seed-result.txt", AttachmentCategory.EXECUTION_RESULT, u.get("asg1"));
        rollbackFor(created.get(15), u.get("asg3"));
        notifySample(created.get(3), u.get("so_hw_a"), "มีคำร้องใหม่รอจัดประเภท: ปรับเพิ่มหน่วยความจำเซิร์ฟเวอร์");
    }

    /** สร้าง CR + ลูกที่เกี่ยวข้องตามสถานะ แล้วบันทึก (changeId, daysAgo, closed?) เพื่อ backdate */
    private void cr(int seq, User requester, SystemsOwn system, ChangeCategory cat, UrgencyLevel urg, ImpactLevel imp,
                    ChangeType type, ChangeStatus status, String details, String reason, int daysAgo, boolean cab,
                    User analyzer, User reviewer, User approver, boolean rejected, User assignee, Boolean execSuccess, boolean acknowledged) {

        ChangeRequest cr = new ChangeRequest();
        LocalDate base = LocalDate.now().minusDays(daysAgo);
        cr.setChangeCode("CHN-" + String.format("%02d%02d-", (base.getYear() + 543) % 100, base.getMonthValue()) + String.format("%03d", seq));
        cr.setMonthlyReportCode(cr.getChangeCode());
        cr.setRequester(requester);
        cr.setSystem(system);
        cr.setChangeCategory(cat);
        cr.setSystemOwnerUrgency(urg);
        cr.setRequesterUrgency(urg);
        cr.setImpactLevel(imp);
        cr.setChangeType(type);
        cr.setRequiresCabApproval(cab);
        cr.setStatus(status);
        cr.setChangeDetails(details);
        cr.setChangeReason(reason);
        cr.setIncidentId("INC-" + (100000 + seq));
        cr.setExpectedCompletionData(base.plusDays(14));
        cr.setExternalRequester(false);
        if (status != ChangeStatus.DRAFT) {
            cr.setSubmittedAt(LocalDateTime.now().minusDays(daysAgo));
        }
        if (acknowledged) {
            cr.setAcknowledgedBy(approver);
            cr.setAcknowledgedAt(LocalDateTime.now().minusDays(Math.max(1, daysAgo - 5)));
        }
        em.persist(cr);

        // ประวัติสถานะ (chain ตามลำดับจนถึงสถานะปัจจุบัน)
        if (status == ChangeStatus.DRAFT) {
            history(cr, null, ChangeStatus.DRAFT, requester, "สร้างคำร้อง");
        } else {
            for (Chain ch : orderChain(status)) {
                User actor;
                switch (ch.actor()) {
                    case "so" -> actor = analyzer != null ? analyzer : requester;
                    case "cm" -> actor = reviewer != null ? reviewer : (analyzer != null ? analyzer : requester);
                    case "svc" -> actor = approver != null ? approver : requester;
                    case "asg" -> actor = assignee != null ? assignee : requester;
                    default -> actor = requester;
                }
                history(cr, ch.from(), ch.to(), actor, ch.note());
            }
        }

        // impact analysis (ตั้งแต่ SCREENING ขึ้นไป)
        if (analyzer != null) {
            ImpactAnalyses ia = new ImpactAnalyses();
            ia.setChangeRequest(cr);
            ia.setSystemCategory(cat == ChangeCategory.HARDWARE ? SystemCategory.HARDWARE : SystemCategory.APPLICATION);
            ia.setAffectedSystems("ระบบที่เกี่ยวข้อง: " + (system != null ? system.getName() : "-"));
            ia.setRisks("ความเสี่ยงที่ประเมินได้ (mock)");
            ia.setMitigationMeasures("มาตรการลดผลกระทบ (mock)");
            ia.setHasChangePlan(true);
            ia.setHasBackupPlan(true);
            ia.setHasRollbackPlan(true);
            ia.setChangePlanDetail("แผนดำเนินงาน (mock)");
            ia.setRollbackPlanDetail("แผนกู้คืน (mock)");
            ia.setAnalyzedBy(analyzer);
            if (reviewer != null) {
                ia.setReviewedBy(reviewer);
                ia.setReviewNote("ทบทวนแล้ว เห็นชอบ (mock)");
            }
            em.persist(ia);
        }

        // assignee
        if (assignee != null) {
            ChangeRequestAssignee a = new ChangeRequestAssignee();
            a.setChangeRequest(cr);
            a.setUser(assignee);
            a.setDuty("ผู้ดำเนินการและทดสอบ (mock)");
            a.setAssignedBy(analyzer != null ? analyzer.getFullName() : "system");
            em.persist(a);
        }

        // อนุมัติ
        if (approver != null) {
            Approvals ap = new Approvals();
            ap.setChangeRequest(cr);
            ap.setApprover(approver);
            if (status == ChangeStatus.PENDING_APPROVAL) {
                // ยังไม่ตัดสิน (รออนุมัติ) — สร้างrecord ผู้ที่รออนุมัติ? ไม่ต้อง; ข้าม
                // จึงไม่สร้าง approvals ในสถานะนี้
            } else if (rejected) {
                ap.setDecision(ApprovalDecision.REJECTED);
                ap.setReason("ไม่อนุมัติ (mock)");
                em.persist(ap);
            } else {
                ap.setDecision(ApprovalDecision.APPROVED);
                ap.setReason("อนุมัติ (mock)");
                em.persist(ap);
            }
        }

        // execution results
        if (execSuccess != null) {
            ExecutionResults ex = new ExecutionResults();
            ex.setChangeRequest(cr);
            ex.setExecutedBy(assignee != null ? assignee : requester);
            ex.setSuccess(execSuccess);
            ex.setExecutionDate(base.plusDays(5));
            ex.setRollbackPerformed(false);
            ex.setTestByOwnerPerformed(true);
            ex.setTestByOwnerTestResult(execSuccess ? TestResult.PASSED : TestResult.FAILED);
            ex.setNotes(execSuccess ? "ดำเนินการสำเร็จ (mock)" : "ดำเนินการไม่สำเร็จ (mock)");
            if (!execSuccess) {
                ex.setFailureReason("ทรัพยากรไม่เพียงพอ (mock)");
            }
            em.persist(ex);
        }

        created.add(new Object[]{cr.getChangeId(), daysAgo, status == ChangeStatus.CLOSED_SUCCESS || status == ChangeStatus.CLOSED_FAILED});
    }

    private record Chain(ChangeStatus from, ChangeStatus to, String actor, String note) {
    }

    /** ลำดับ transition (ตาม state machine) พร้อมผู้ลงมือ (คีย์): requester/so/cm/svc/asg */
    private List<Chain> orderChain(ChangeStatus status) {
        List<Chain> c = new ArrayList<>();
        if (status == ChangeStatus.DRAFT) {
            return c;
        }
        c.add(new Chain(null, ChangeStatus.SUBMITTED, "requester", "ยืนยันส่งคำร้อง"));
        if (status == ChangeStatus.SUBMITTED) return c;
        c.add(new Chain(ChangeStatus.SUBMITTED, ChangeStatus.SCREENING, "so", "จัดประเภท & จัดระดับ"));
        if (status == ChangeStatus.SCREENING) return c;
        c.add(new Chain(ChangeStatus.SCREENING, ChangeStatus.PENDING_REVIEW, "so", "วิเคราะห์ผลกระทบ + มอบหมาย"));
        if (status == ChangeStatus.PENDING_REVIEW) return c;
        c.add(new Chain(ChangeStatus.PENDING_REVIEW, ChangeStatus.PENDING_APPROVAL, "cm", "ลงนามทบทวนผลวิเคราะห์"));
        if (status == ChangeStatus.PENDING_APPROVAL) return c;
        if (status == ChangeStatus.REJECTED) {
            c.add(new Chain(ChangeStatus.PENDING_APPROVAL, ChangeStatus.REJECTED, "svc", "ไม่อนุมัติ"));
            return c;
        }
        if (status == ChangeStatus.CANCELLED) {
            c.add(new Chain(ChangeStatus.PENDING_REVIEW, ChangeStatus.CANCELLED, "requester", "ยกเลิกโดยผู้ร้องขอ"));
            return c;
        }
        c.add(new Chain(ChangeStatus.PENDING_APPROVAL, ChangeStatus.APPROVED, "svc", "อนุมัติ"));
        if (status == ChangeStatus.APPROVED) return c;
        c.add(new Chain(ChangeStatus.APPROVED, ChangeStatus.IN_PROGRESS, "asg", "เริ่มดำเนินการ"));
        if (status == ChangeStatus.IN_PROGRESS) return c;
        if (status == ChangeStatus.EXECUTION_FAILED) {
            c.add(new Chain(ChangeStatus.IN_PROGRESS, ChangeStatus.EXECUTION_FAILED, "asg", "ดำเนินการไม่สำเร็จ"));
            return c;
        }
        c.add(new Chain(ChangeStatus.IN_PROGRESS, ChangeStatus.MONITORING, "asg", "ดำเนินการเสร็จ เฝ้าระวังผลกระทบ"));
        if (status == ChangeStatus.MONITORING) return c;
        c.add(new Chain(ChangeStatus.MONITORING, status, "asg",
                status == ChangeStatus.CLOSED_SUCCESS ? "ปิดคำร้อง" : "ยุติโดยไม่สำเร็จ"));
        return c;
    }

    private void history(ChangeRequest cr, ChangeStatus from, ChangeStatus to, User by, String note) {
        StatusHistory h = new StatusHistory();
        h.setChangeRequest(cr);
        h.setOldStatus(from);
        h.setNewStatus(to);
        h.setChangedBy(by);
        h.setNote(note);
        em.persist(h);
    }

    private void attachSample(Object[] crRef, String fileName, AttachmentCategory cat, User uploader) throws Exception {
        UUID crId = (UUID) crRef[0];
        ChangeRequest cr = em.find(ChangeRequest.class, crId);
        Path dir = Paths.get(uploadDir);
        Files.createDirectories(dir);
        Path file = dir.resolve(fileName);
        if (fileName.endsWith(".png")) {
            BufferedImage img = new BufferedImage(200, 120, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setColor(new Color(0x4F, 0x46, 0xE5));
            g.fillRect(0, 0, 200, 120);
            g.dispose();
            ImageIO.write(img, "png", file.toFile());
        } else {
            Files.writeString(file, "ไฟล์แนบตัวอย่าง (mock seed): " + fileName);
        }
        Attachments a = new Attachments();
        a.setOwnerType(AttachmentType.CHANGE_REQUEST);
        a.setChangeRequest(cr);
        a.setCategory(cat);
        a.setFileName(fileName);
        a.setFilePath(dir.resolve(fileName).toString());
        a.setUploadedBy(uploader);
        em.persist(a);
    }

    private void rollbackFor(Object[] crRef, User requestedBy) {
        UUID crId = (UUID) crRef[0];
        ChangeRequest cr = em.find(ChangeRequest.class, crId);
        RollbackRequest rb = new RollbackRequest();
        rb.setRollbackCode("RB-" + cr.getChangeCode());
        rb.setChangeRequest(cr);
        rb.setRequestedBy(requestedBy);
        rb.setReason("พบปัญหาหลังดำเนินการ ต้องกู้คืนระบบ (mock)");
        rb.setStatus(RollbackStatus.REQUESTED);
        em.persist(rb);
    }

    private void notifySample(Object[] crRef, User to, String message) {
        UUID crId = (UUID) crRef[0];
        ChangeRequest cr = em.find(ChangeRequest.class, crId);
        Notifications n = new Notifications();
        n.setUser(to);
        n.setChangeRequest(cr);
        n.setMessage(message);
        n.setIsRead(false);
        em.persist(n);
    }

    /* ===================== backdate (เพราะ @PrePersist ตั้งเวลา = now) ===================== */
    private void backdate() {
        for (Object[] row : created) {
            UUID id = (UUID) row[0];
            int days = (Integer) row[1];
            boolean closed = Boolean.TRUE.equals(row[2]);
            LocalDateTime base = LocalDateTime.now().minusDays(days);
            LocalDate date = base.toLocalDate();

            em.createNativeQuery("update change_requests set created_at = :c, updated_at = :c, "
                            + "submitted_at = case when status = 'DRAFT' then null else :c end, "
                            + "acknowledged_at = case when :closed then :ack else null end where change_id = :id")
                    .setParameter("c", base)
                    .setParameter("closed", closed)
                    .setParameter("ack", base.plusDays(2))
                    .setParameter("id", id)
                    .executeUpdate();
            em.createNativeQuery("update status_history set changed_at = :c where change_request_id = :id")
                    .setParameter("c", base).setParameter("id", id).executeUpdate();
            em.createNativeQuery("update impact_analyses set analyzed_at = :c, "
                            + "reviewed_at = case when reviewed_by is null then null else :c end where change_request_id = :id")
                    .setParameter("c", base).setParameter("id", id).executeUpdate();
            em.createNativeQuery("update approvals set decided_at = :c where change_request_id = :id")
                    .setParameter("c", base).setParameter("id", id).executeUpdate();
            em.createNativeQuery("update execution_results set executed_at = :c, execution_date = :d where change_request_id = :id")
                    .setParameter("c", base).setParameter("d", date).setParameter("id", id).executeUpdate();
            em.createNativeQuery("update attachments set uploaded_at = :c where change_request_id = :id")
                    .setParameter("c", base).setParameter("id", id).executeUpdate();
            em.createNativeQuery("update notifications set created_at = :c where change_request_id = :id")
                    .setParameter("c", base).setParameter("id", id).executeUpdate();
            em.createNativeQuery("update rollback_requests set created_at = :c where change_request_id = :id")
                    .setParameter("c", base).setParameter("id", id).executeUpdate();
        }
        em.flush();
        em.clear();
    }

    /* ===================== summary ===================== */
    private void printSummary() {
        log.info("--- สรุปข้อมูลที่ seed ---");
        log.info("  users: {}", em.createNativeQuery("select count(*) from users").getSingleResult());
        log.info("  change_requests: {}", em.createNativeQuery("select count(*) from change_requests").getSingleResult());
        log.info("  system_owner_assignment: {}", em.createNativeQuery("select count(*) from system_owner_assignment").getSingleResult());
        @SuppressWarnings("unchecked")
        List<Object[]> byStatus = em.createNativeQuery("select status, count(*) from change_requests group by status order by status").getResultList();
        byStatus.forEach(r -> log.info("    - {} : {}", r[0], r[1]));
    }
}
