package com.wongsakronDBD.ChangeRequest.config;

import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.*;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * Mock Data Seeder (เสมือนจริง 24 เดือน) — สำหรับ DEV/TEST
 *
 * เปิดใช้: profile "mockseed" + app.seed.mock=true + env SEED_CONFIRM=YES
 *   mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=mockseed --app.seed.mock=true"
 *
 * ทำ: (1) ล้างข้อมูลเดิมตามลำดับ FK  (2) seed 24 เดือน เดือนละ 10–15 คำร้อง กระจายครบ 4 ประเภท
 *     (3) ไล่สถานะผ่าน StatusHistoryService เพื่อให้การแจ้งเตือนถูกสร้างจริงตามกฎ
 *     (4) backdate เวลา (createdAt / submittedAt / notification / status history) ให้สอดคล้อง
 *     (5) เหลือคำร้อง "ยังไม่ปิด" 12 รายการล่าสุด (ครบทั้ง 4 flow) ที่เหลือปิดแล้วทั้งหมด
 */
@Component
@Profile("mockseed")
@ConditionalOnProperty(name = "app.seed.mock", havingValue = "true")
public class MockDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(MockDataSeeder.class);
    private static final String PASSWORD = "Password123!";
    private static final int MONTHS = 24;

    @PersistenceContext
    private EntityManager em;
    private final PasswordEncoder encoder;
    private final StatusHistoryService statusHistoryService;
    private final Random rnd = new Random();
    private final List<Object[]> created = new ArrayList<>(); // [cr, closed]
    private final Map<UUID, User> hwOwnerBySystem = new HashMap<>();  // ระบบ → System Owner (HARDWARE)
    private final Map<UUID, User> appOwnerBySystem = new HashMap<>(); // ระบบ → System Owner (APPLICATION)
    private int seq = 0;

    public MockDataSeeder(PasswordEncoder encoder,
                          StatusHistoryService statusHistoryService,
                          @Value("${app.upload-dir:uploads/}") String uploadDir) {
        this.encoder = encoder;
        this.statusHistoryService = statusHistoryService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!"YES".equalsIgnoreCase(System.getenv("SEED_CONFIRM"))) {
            log.error("ยกเลิก seed: ต้องตั้ง env SEED_CONFIRM=YES");
            return;
        }
        log.warn("=== Mock seed: ล้างข้อมูลเดิม + สร้างข้อมูลย้อนหลัง {} เดือน ===", MONTHS);

        wipe();
        Map<String, User> users = seedUsers();
        List<SystemsOwn> systems = seedSystems(users);
        seedAssignments(users, systems);
        em.flush();

        seedChangeRequests(users, systems);
        em.flush();
        em.clear();
        log.warn("=== Mock seed เสร็จ: {} คำร้อง (รหัสผ่านทุกคน: {}) ===", created.size(), PASSWORD);
    }

    /* ===================== wipe (FK order) ===================== */
    private void wipe() {
        String[] tables = {
                "notifications", "attachments", "status_history", "approvals", "execution_results",
                "major_plans", "emergency_plans", "standard_change_records",
                "impact_analyses", "change_request_assignee", "change_meetings", "rollback_requests",
                "change_requests", "system_owner_assignment", "systems"
        };
        for (String t : tables) {
            try {
                int n = em.createNativeQuery("delete from " + t).executeUpdate();
                log.info("  [wipe] {} -> {} rows", t, n);
            } catch (Exception ex) {
                log.warn("  [wipe] {} ข้าม ({})", t, ex.getMessage());
            }
        }
        em.createNativeQuery("update systems set system_owner_id = null, service_owner_id = null").executeUpdate();
        em.createNativeQuery("delete from user_roles").executeUpdate();
        em.createNativeQuery("delete from users").executeUpdate();
        try {
            em.createNativeQuery("alter sequence change_request_code_seq restart with 1").executeUpdate();
        } catch (Exception ignored) {
            // ไม่มี sequence ก็ข้าม
        }
        em.flush();
        em.clear();
    }

    /* ===================== users ===================== */
    private Map<String, User> seedUsers() {
        Map<String, User> u = new LinkedHashMap<>();
        // ---- ชุดมาตรฐาน (รหัสเดิม) ----
        u.put("admin", userP("admin", "ผู้ดูแลระบบ", "admin1234", Role.ADMIN, Role.CHANGE_MANAGER));
        u.put("requester", userP("requester", "สมชาย ผู้ขอ", "requester123", Role.REQUESTER));
        u.put("svcowner", userP("svcowner", "มานี Service Owner", "svcowner123", Role.SERVICE_OWNER));
        u.put("assignee", userP("assignee", "สมปอง ผู้ดำเนินการ", "assignee123", Role.ASSIGNEE));
        u.put("changemanager", userP("changemanager", "ประธาน Change Manager", "cm123456", Role.CHANGE_MANAGER));
        u.put("cab1", userP("cab1", "ประธาน CAB", "cab112345", Role.CAB));

        // ---- System Owner 4 คน (Hardware 2 / Application 2) ----
        u.put("so_hw1", userP("so_hw1", "อรุณ System Owner (Hardware 1)", "Password123!", Role.SYSTEM_OWNER));
        u.put("so_hw2", userP("so_hw2", "วิชัย System Owner (Hardware 2)", "Password123!", Role.SYSTEM_OWNER));
        u.put("so_app1", userP("so_app1", "กิตติ System Owner (Application 1)", "Password123!", Role.SYSTEM_OWNER));
        u.put("so_app2", userP("so_app2", "สมหญิง System Owner (Application 2)", "Password123!", Role.SYSTEM_OWNER));

        // ---- mock เพิ่มเติม (ความหลากหลาย) ----
        u.put("cm1", user("cm1", "ประธาน Change Manager 1", Role.CHANGE_MANAGER));
        u.put("cm2", user("cm2", "รอง Change Manager 2", Role.CHANGE_MANAGER));
        u.put("cab2", user("cab2", "กรรมการ CAB (Security)", Role.CAB));
        u.put("asg1", user("asg1", "สมปอง ผู้ดำเนินการ 1", Role.ASSIGNEE));
        u.put("asg2", user("asg2", "วิภา ผู้ดำเนินการ 2", Role.ASSIGNEE));
        u.put("asg3", user("asg3", "ธนา ผู้ดำเนินการ 3", Role.ASSIGNEE));
        u.put("req1", user("req1", "สมชาย ผู้ร้องขอ 1", Role.REQUESTER));
        u.put("req2", user("req2", "สมหญิง ผู้ร้องขอ 2", Role.REQUESTER));
        u.put("req3", user("req3", "ประเสริฐ ผู้ร้องขอ 3", Role.REQUESTER));
        return u;
    }

    private User user(String username, String fullName, Role... roles) {
        return userP(username, fullName, PASSWORD, roles);
    }

    private User userP(String username, String fullName, String password, Role... roles) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(encoder.encode(password));
        u.setFullName(fullName);
        u.setEmail(username + "@seed.test");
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

    /* ===================== systems ===================== */
    private List<SystemsOwn> seedSystems(Map<String, User> u) {
        String[] names = {"ระบบทะเบียนนิติบุคคล", "ระบบจดทะเบียนพาณิชย์", "ระบบ e-Service",
                "ระบบบัญชีและการเงิน", "ระบบฐานข้อมูลกลาง", "ระบบเครือข่ายและความมั่นคงปลอดภัย",
                "ระบบจดหมายอิเล็กทรอนิกส์", "ระบบรายงานผู้บริหาร", "ระบบจัดเก็บเอกสาร", "ระบบศูนย์บริการข้อมูล"};
        List<SystemsOwn> list = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            SystemsOwn s = new SystemsOwn();
            s.setName(names[i]);
            s.setDescription("ระบบตัวอย่าง (Mock)");
            User h = u.get("so_hw" + (i % 2 == 0 ? "1" : "2"));
            User a = u.get("so_app" + (i % 2 == 0 ? "1" : "2"));
            s.setSystemOwn(i % 2 == 0 ? h : a);          // legacy owner (สลับ HW/App)
            s.setServiceOwn(u.get("svcowner"));          // Service Owner มี 1 คน
            em.persist(s);
            list.add(s);
        }
        return list;
    }

    private void seedAssignments(Map<String, User> u, List<SystemsOwn> systems) {
        int i = 0;
        for (SystemsOwn s : systems) {
            // กระจาย System Owner ให้แต่ละระบบ (HW สลับ so_hw1/so_hw2, App สลับ so_app1/so_app2)
            User h = u.get("so_hw" + (i % 2 == 0 ? "1" : "2"));
            User a = u.get("so_app" + (i % 2 == 0 ? "1" : "2"));
            hwOwnerBySystem.put(s.getSystemId(), h);
            appOwnerBySystem.put(s.getSystemId(), a);
            assign(h, s, ChangeCategory.HARDWARE);
            assign(a, s, ChangeCategory.APPLICATION);
            i++;
        }
    }

    private void assign(User user, SystemsOwn system, ChangeCategory type) {
        SystemOwnerAssignment a = new SystemOwnerAssignment();
        a.setUser(user);
        a.setSystem(system);
        a.setOwnershipType(type);
        em.persist(a);
    }

    /* ===================== change requests ===================== */
    // FULL = เส้นทางที่จบด้วย CLOSED_SUCCESS (ใช้กับคำร้องที่ปิดแล้วเป็นส่วนใหญ่)
    private static final Map<ChangeType, ChangeStatus[]> FULL = new EnumMap<>(ChangeType.class);
    // ACTIVE = เส้นทางที่ "ยังไม่ปิด" (จบด้วยสถานะกำลังดำเนินการ)
    private static final Map<ChangeType, ChangeStatus[][]> ACTIVE = new EnumMap<>(ChangeType.class);
    // TERMINAL_ALT = เส้นทาง terminal อื่น ๆ (ล้มเหลว/ถูกปฏิเสธ/ยกเลิก)
    private static final Map<ChangeType, ChangeStatus[][]> TERMINAL_ALT = new EnumMap<>(ChangeType.class);
    static {
        FULL.put(ChangeType.STANDARD, new ChangeStatus[]{ChangeStatus.IN_PROGRESS, ChangeStatus.CLOSED_SUCCESS});
        FULL.put(ChangeType.MINOR, new ChangeStatus[]{ChangeStatus.SUBMITTED, ChangeStatus.SCREENING,
                ChangeStatus.PENDING_REVIEW, ChangeStatus.PENDING_APPROVAL, ChangeStatus.APPROVED,
                ChangeStatus.IN_PROGRESS, ChangeStatus.MONITORING, ChangeStatus.CLOSED_SUCCESS});
        FULL.put(ChangeType.MAJOR, new ChangeStatus[]{ChangeStatus.SUBMITTED, ChangeStatus.CAB_MEETING_SCHEDULED,
                ChangeStatus.CAB_ANALYZING, ChangeStatus.PLAN_PREPARATION, ChangeStatus.CAB_REVIEW,
                ChangeStatus.IMPLEMENTING, ChangeStatus.MONITORING, ChangeStatus.AWAITING_CAB_ACK,
                ChangeStatus.CLOSED_SUCCESS});
        FULL.put(ChangeType.EMERGENCY, new ChangeStatus[]{ChangeStatus.SUBMITTED, ChangeStatus.EMERGENCY_ASSIGNED,
                ChangeStatus.IMPLEMENTING, ChangeStatus.MONITORING, ChangeStatus.AWAITING_ACK,
                ChangeStatus.CLOSED_SUCCESS});

        ACTIVE.put(ChangeType.STANDARD, new ChangeStatus[][]{
                {ChangeStatus.DRAFT},
                {ChangeStatus.IN_PROGRESS}});
        ACTIVE.put(ChangeType.MINOR, new ChangeStatus[][]{
                {ChangeStatus.SUBMITTED, ChangeStatus.SCREENING, ChangeStatus.PENDING_REVIEW},
                {ChangeStatus.SUBMITTED, ChangeStatus.SCREENING, ChangeStatus.PENDING_REVIEW,
                        ChangeStatus.PENDING_APPROVAL, ChangeStatus.APPROVED, ChangeStatus.IN_PROGRESS}});
        ACTIVE.put(ChangeType.MAJOR, new ChangeStatus[][]{
                {ChangeStatus.SUBMITTED, ChangeStatus.CAB_MEETING_SCHEDULED, ChangeStatus.CAB_ANALYZING,
                        ChangeStatus.PLAN_PREPARATION, ChangeStatus.CAB_REVIEW},
                {ChangeStatus.SUBMITTED, ChangeStatus.CAB_MEETING_SCHEDULED, ChangeStatus.CAB_ANALYZING,
                        ChangeStatus.PLAN_PREPARATION, ChangeStatus.IMPLEMENTING,
                        ChangeStatus.ROLLED_BACK, ChangeStatus.PLAN_PREPARATION}});
        ACTIVE.put(ChangeType.EMERGENCY, new ChangeStatus[][]{
                {ChangeStatus.SUBMITTED, ChangeStatus.EMERGENCY_ASSIGNED, ChangeStatus.IMPLEMENTING,
                        ChangeStatus.MONITORING, ChangeStatus.AWAITING_ACK}});

        TERMINAL_ALT.put(ChangeType.STANDARD, new ChangeStatus[][]{
                {ChangeStatus.IN_PROGRESS, ChangeStatus.CLOSED_FAILED}});
        TERMINAL_ALT.put(ChangeType.MINOR, new ChangeStatus[][]{
                {ChangeStatus.SUBMITTED, ChangeStatus.SCREENING, ChangeStatus.PENDING_REVIEW,
                        ChangeStatus.PENDING_APPROVAL, ChangeStatus.REJECTED}});
        TERMINAL_ALT.put(ChangeType.MAJOR, new ChangeStatus[][]{
                {ChangeStatus.SUBMITTED, ChangeStatus.CAB_MEETING_SCHEDULED, ChangeStatus.CAB_ANALYZING,
                        ChangeStatus.PLAN_PREPARATION, ChangeStatus.CAB_REVIEW, ChangeStatus.REJECTED},
                {ChangeStatus.SUBMITTED, ChangeStatus.CAB_MEETING_SCHEDULED, ChangeStatus.CAB_ANALYZING,
                        ChangeStatus.CANCELLED}});
        TERMINAL_ALT.put(ChangeType.EMERGENCY, new ChangeStatus[][]{
                {ChangeStatus.SUBMITTED, ChangeStatus.EMERGENCY_ASSIGNED, ChangeStatus.IMPLEMENTING,
                        ChangeStatus.CLOSED_FAILED}});
    }

    /** จำนวนคำร้องที่ต้อง "ยังไม่ปิด" ทั้งชุดข้อมูล */
    private static final int OPEN_TARGET = 12;

    /** แผนคำร้อง 1 ใบ (ตัดสินใจตอนสร้างแผน แล้วค่อย seed) */
    private static final class CrPlan {
        final ChangeType type;
        final LocalDateTime createdAt;
        boolean open;
        CrPlan(ChangeType type, LocalDateTime createdAt) {
            this.type = type;
            this.createdAt = createdAt;
        }
    }

    private void seedChangeRequests(Map<String, User> u, List<SystemsOwn> systems) {
        LocalDate today = LocalDate.now();
        // ---- เฟส 1: สร้างแผนคำร้องทั้งหมด (24 เดือน, เดือนละ 10-15 + อย่างน้อย 1 emergency/เดือน) ----
        List<CrPlan> plans = new ArrayList<>();
        for (int m = MONTHS - 1; m >= 0; m--) {   // m=23 (เก่าสุด) .. m=0 (เดือนนี้)
            LocalDate monthStart = today.minusMonths(m).withDayOfMonth(1);
            LocalDate monthEnd = monthStart.withDayOfMonth(monthStart.lengthOfMonth());
            if (monthEnd.isAfter(today)) monthEnd = today;
            int count = 10 + rnd.nextInt(6);       // 10..15 ต่อเดือน
            // ให้ครบ 4 flow ทุกเดือน แล้วเติมที่เหลือแบบถ่วงน้ำหนัก (จำนวนคงอยู่ในช่วง 10-15)
            List<ChangeType> monthTypes = new ArrayList<>(Arrays.asList(ChangeType.values()));
            while (monthTypes.size() < count) monthTypes.add(pickType());
            Collections.shuffle(monthTypes, rnd);
            for (ChangeType type : monthTypes) {
                plans.add(new CrPlan(type, randomDateTime(monthStart, monthEnd)));
            }
        }

        // ---- เฟส 2: เลือก 12 รายการล่าสุดให้ "ยังไม่ปิด" โดยให้มีครบทั้ง 4 flow ----
        List<CrPlan> desc = new ArrayList<>(plans);
        desc.sort(Comparator.comparing((CrPlan p) -> p.createdAt).reversed());
        LinkedHashSet<CrPlan> openSet = new LinkedHashSet<>();
        for (ChangeType t : ChangeType.values()) {   // ของล่าสุดของแต่ละ flow
            for (CrPlan p : desc) {
                if (p.type == t) { openSet.add(p); break; }
            }
        }
        for (CrPlan p : desc) {                       // เติมให้ครบ 12
            if (openSet.size() >= OPEN_TARGET) break;
            openSet.add(p);
        }
        for (CrPlan p : openSet) p.open = true;

        // ---- เฟส 3: seed เก่า → ใหม่ (ให้รหัส CR เรียงตามเวลา) ----
        plans.sort(Comparator.comparing(p -> p.createdAt));
        for (CrPlan p : plans) {
            seedOne(p.type, p.createdAt, p.open, u, systems);
        }
    }

    private LocalDateTime randomDateTime(LocalDate from, LocalDate to) {
        long days = to.toEpochDay() - from.toEpochDay();
        LocalDate d = from.plusDays(days <= 0 ? 0 : rnd.nextInt((int) days + 1));
        return d.atTime(8 + rnd.nextInt(10), rnd.nextInt(60));
    }

    private ChangeType pickType() {
        int r = rnd.nextInt(100);
        if (r < 40) return ChangeType.STANDARD;
        if (r < 75) return ChangeType.MINOR;
        if (r < 93) return ChangeType.MAJOR;
        return ChangeType.EMERGENCY;
    }

    private void seedOne(ChangeType type, LocalDateTime createdAt, boolean open,
                         Map<String, User> u, List<SystemsOwn> systems) {
        ChangeStatus[] flow;
        if (open) {
            ChangeStatus[][] active = ACTIVE.get(type);
            flow = active[rnd.nextInt(active.length)];
        } else {
            int r = rnd.nextInt(100);
            ChangeStatus[][] alt = TERMINAL_ALT.get(type);
            flow = (r < 85 || alt == null || alt.length == 0) ? FULL.get(type) : alt[rnd.nextInt(alt.length)];
        }

        User requester = u.get("req" + (1 + rnd.nextInt(3)));
        SystemsOwn system = systems.get(rnd.nextInt(systems.size()));
        ChangeCategory cat = rnd.nextBoolean() ? ChangeCategory.HARDWARE : ChangeCategory.APPLICATION;
        User systemOwner = cat == ChangeCategory.HARDWARE
                ? hwOwnerBySystem.getOrDefault(system.getSystemId(), u.get("so_hw1"))
                : appOwnerBySystem.getOrDefault(system.getSystemId(), u.get("so_app1"));
        User assignee = u.get("asg" + (1 + rnd.nextInt(3)));
        User cm = u.get(rnd.nextBoolean() ? "cm1" : "cm2");
        User svc = system.getServiceOwn();
        User cab = u.get(rnd.nextBoolean() ? "cab1" : "cab2");

        ChangeRequest cr = new ChangeRequest();
        cr.setChangeCode("CHN-" + String.format("%02d%02d-", (createdAt.getYear() + 543) % 100, createdAt.getMonthValue()) + String.format("%03d", ++seq));
        cr.setMonthlyReportCode(cr.getChangeCode());
        cr.setRequester(requester);
        cr.setSystem(system);
        cr.setChangeCategory(cat);
        cr.setChangeType(type);
        cr.setRequesterUrgency(type == ChangeType.EMERGENCY ? UrgencyLevel.URGENT
                : (rnd.nextInt(100) < 30 ? UrgencyLevel.URGENT : UrgencyLevel.NON_URGENT));
        cr.setSystemOwnerUrgency(cr.getRequesterUrgency());
        cr.setImpactLevel(impactFor(type));
        cr.setRequiresCabApproval(type == ChangeType.MAJOR);
        cr.setStandardPreApproved(type == ChangeType.STANDARD);
        cr.setStatus(ChangeStatus.DRAFT);
        cr.setChangeDetails(titleFor(type));
        cr.setChangeReason("เหตุผล: " + titleFor(type));
        cr.setIncidentId(type == ChangeType.EMERGENCY ? "INC-" + (100000 + seq) : null);
        cr.setExternalRequester(false);
        cr.setExpectedCompletionData(createdAt.toLocalDate().plusDays(expectedDays(type)));
        cr.setLastEditedBy(requester);
        cr.setCreatedAt(createdAt);
        cr.setUpdatedAt(createdAt);
        em.persist(cr);

        // assignee — ต้องใส่เข้า collection ของ cr ด้วย ไม่งั้น NotificationRecipientResolver (ASSIGNEE)
        // ซึ่งอ่าน cr.getChangeRequestAssignees() ในหน่วยความจำ จะไม่เห็นผู้รับ → ไม่มี notification
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(cr);
        link.setUser(assignee);
        link.setDuty("ผู้ดำเนินการ");
        link.setAssignedBy(requester.getUsername());
        link.setAssignedAt(createdAt.plusHours(1));
        cr.getChangeRequestAssignees().add(link);
        em.persist(link);

        // CAB attendees (เฉพาะ Major) — ให้ resolver แจ้ง CAB ได้ตรงคำร้อง
        if (type == ChangeType.MAJOR) {
            ChangeMeeting meeting = new ChangeMeeting();
            meeting.setChangeRequest(cr);
            meeting.setMeetingDate(createdAt.plusDays(3).toLocalDate());
            meeting.setMeetingTime(java.time.LocalTime.of(10, 0));
            meeting.setLocation("ห้องประชุม CAB อาคาร IT");
            meeting.setCabAttendees(u.get("cab1").getFullName() + ", " + u.get("cab2").getFullName());
            em.persist(meeting);
            cr.setMeeting(meeting);
        }
        em.flush();

        // ไล่สถานะ + trigger notification (backdated)
        ChangeStatus prev = null;
        LocalDateTime t = createdAt;
        for (ChangeStatus st : flow) {
            if (prev == null) {
                t = createdAt;
            } else {
                t = t.plusHours(stepHours(type));
            }
            if (st == ChangeStatus.SUBMITTED || (st == ChangeStatus.IN_PROGRESS && cr.getSubmittedAt() == null)) {
                cr.setSubmittedAt(t);
            }
            if ((st == ChangeStatus.IMPLEMENTING || st == ChangeStatus.IN_PROGRESS) && cr.getImplementationStartedAt() == null) {
                cr.setImplementationStartedAt(t);
            }
            User actor = actorFor(st, type, requester, systemOwner, cm, svc, cab, assignee);
            cr.setStatus(st);
            cr.setUpdatedAt(t);
            statusHistoryService.record(cr, prev, st, actor, "เปลี่ยนสถานะเป็น " + st, t);
            prev = st;
        }
        boolean closed = prev == ChangeStatus.CLOSED_SUCCESS || prev == ChangeStatus.CLOSED_FAILED;
        addSupportingData(cr, type, flow, prev, createdAt, t, requester, systemOwner, cm, svc, cab, assignee);
        created.add(new Object[]{cr.getChangeId(), closed});
        em.flush();
    }

    /** สร้างข้อมูลเชิงธุรกิจให้ครบตามประเภท/สถานะสุดท้าย (record / approval / execution / plan) */
    private void addSupportingData(ChangeRequest cr, ChangeType type, ChangeStatus[] flow, ChangeStatus finalStatus,
                                   LocalDateTime created, LocalDateTime end, User requester, User systemOwner,
                                   User cm, User svc, User cab, User assignee) {
        if (finalStatus == ChangeStatus.DRAFT) {
            return; // ร่าง — ยังไม่มีข้อมูลขั้นถัดไป
        }
        Set<ChangeStatus> set = new HashSet<>(Arrays.asList(flow));
        boolean closed = finalStatus == ChangeStatus.CLOSED_SUCCESS || finalStatus == ChangeStatus.CLOSED_FAILED;
        boolean failed = finalStatus == ChangeStatus.CLOSED_FAILED;
        boolean rejected = finalStatus == ChangeStatus.REJECTED;
        boolean decided = rejected || closed
                || finalStatus == ChangeStatus.APPROVED || finalStatus == ChangeStatus.IN_PROGRESS
                || finalStatus == ChangeStatus.MONITORING || finalStatus == ChangeStatus.AWAITING_ACK
                || finalStatus == ChangeStatus.AWAITING_CAB_ACK || finalStatus == ChangeStatus.ROLLED_BACK;
        boolean executed = closed || finalStatus == ChangeStatus.MONITORING
                || finalStatus == ChangeStatus.AWAITING_ACK || finalStatus == ChangeStatus.AWAITING_CAB_ACK
                || finalStatus == ChangeStatus.ROLLED_BACK
                || (type == ChangeType.MINOR && finalStatus == ChangeStatus.IN_PROGRESS);
        boolean success = !rejected && !failed
                && finalStatus != ChangeStatus.ROLLED_BACK
                && !(type == ChangeType.MINOR && finalStatus == ChangeStatus.IN_PROGRESS);
        boolean analyzed = set.contains(ChangeStatus.SCREENING) || set.contains(ChangeStatus.CAB_ANALYZING);
        SystemCategory sysCat = cr.getChangeCategory() == ChangeCategory.HARDWARE
                ? SystemCategory.HARDWARE : SystemCategory.APPLICATION;

        // ผู้อนุมัติรับคำร้อง (initial decision) + ผู้แก้ไขล่าสุด + วันที่คาดว่าจะเสร็จสิ้น
        if (finalStatus != ChangeStatus.SUBMITTED) {
            cr.setInitialDecision(InitialDecision.APPROVED);
            cr.setInitialDecidedBy(cm);
            cr.setInitialDecidedAt(created.plusHours(6));
            cr.setInitialDecisionNote("รับเรื่องและจัดประเภทแล้ว");
        }
        cr.setLastEditedBy(assignee);
        em.merge(cr);

        // ---- ImpactAnalyses (ทุกประเภทที่ถึงขั้นวิเคราะห์/ดำเนินการ) ----
        boolean analysisDone = set.contains(ChangeStatus.SCREENING) || set.contains(ChangeStatus.CAB_ANALYZING)
                || type == ChangeType.STANDARD || set.contains(ChangeStatus.EMERGENCY_ASSIGNED);
        if (analysisDone) {
            ImpactAnalyses ia = new ImpactAnalyses();
            ia.setChangeRequest(cr);
            ia.setSystemCategory(sysCat);
            ia.setAffectedSystems(cr.getSystem() != null ? cr.getSystem().getName() : "-");
            ia.setRisks("ความเสี่ยงระดับ " + (cr.getImpactLevel() != null ? cr.getImpactLevel() : ImpactLevel.MEDIUM));
            ia.setPotentialImpact("ผู้ใช้ได้รับผลกระทบชั่วคราวระหว่างดำเนินการ");
            ia.setMitigationMeasures("สำรองข้อมูลและทดสอบก่อนใช้งานจริง");
            ia.setAnalyzedBy(type == ChangeType.EMERGENCY ? assignee : systemOwner);
            ia.setAnalyzedAt(created.plusDays(1));
            boolean reviewed = decided || finalStatus == ChangeStatus.PENDING_APPROVAL
                    || finalStatus == ChangeStatus.CAB_REVIEW
                    || type == ChangeType.STANDARD || type == ChangeType.EMERGENCY;
            if (reviewed) {
                ia.setReviewedBy(cm);
                ia.setReviewedAt(created.plusDays(2));
            }
            ia.setHasChangePlan(true);
            ia.setChangePlanDetail("แผนการดำเนินงาน (Change Plan)");
            ia.setHasRollbackPlan(true);
            ia.setRollbackPlanDetail("แผนกู้คืนระบบ (Roll Back Plan)");
            em.persist(ia);
        }

        // ---- Standard (ISMS-3FM-012) พร้อมการรับทราบจริง ----
        if (type == ChangeType.STANDARD) {
            StandardChangeRecord r = new StandardChangeRecord();
            r.setChangeRequest(cr);
            r.setOperator(requester);
            r.setOperatorAt(created.plusDays(1));
            r.setSteps("1) สำรองข้อมูล  2) ปิดบริการชั่วคราว  3) ดำเนินการ  4) ทดสอบ  5) เปิดบริการ");
            r.setResultDetail(failed ? "ดำเนินการแล้วแต่ผลทดสอบไม่ผ่าน" : "ดำเนินการเรียบร้อย ระบบกลับมาให้บริการปกติ");
            r.setTestResult(failed ? TestResult.FAILED : TestResult.PASSED);
            if (failed) r.setTestFailReason("ผลทดสอบไม่เป็นไปตามที่คาดหวัง");
            r.setTesterName(assignee.getFullName());
            r.setHasRollback(false);
            if (closed) {
                r.setRecordStatus(StandardRecordStatus.ACKNOWLEDGED);
                r.setAckStatus(StandardAckStatus.ACKNOWLEDGED);
                r.setAcknowledgedBy(systemOwner);   // System Owner สายตรงเป็นผู้รับทราบ
                r.setAcknowledgedAt(end);
            } else {
                boolean awaitingAck = rnd.nextBoolean();
                r.setRecordStatus(awaitingAck ? StandardRecordStatus.AWAITING_ACK : StandardRecordStatus.IN_PROGRESS);
                r.setAckStatus(StandardAckStatus.PENDING);
            }
            em.persist(r);
            // Standard = Pre-Approved → มีบันทึกผลการพิจารณาเสมอ (ปิดงาน = ผู้ดูแลระบบรับทราบ / ยังไม่ปิด = อนุมัติล่วงหน้า)
            Approvals ap = new Approvals();
            ap.setChangeRequest(cr);
            ap.setApprover(closed ? systemOwner : cm);
            ap.setDecision(ApprovalDecision.APPROVED);
            ap.setReason(closed
                    ? "Standard (Pre-Approved) — ผู้ดูแลระบบรับทราบผลการดำเนินการ"
                    : "Standard (Pre-Approved) — อนุมัติล่วงหน้าตามระเบียบ");
            ap.setRound(1);
            ap.setDecidedAt(closed ? end : created.plusHours(6));
            em.persist(ap);
            if (closed) {
                cr.setAcknowledgedBy(systemOwner);
                cr.setAcknowledgedAt(end);
                em.merge(cr);
            }
            return;
        }

        // ---- MajorPlan (Major) ----
        if (type == ChangeType.MAJOR && analyzed) {
            MajorPlan p = new MajorPlan();
            p.setChangeRequest(cr);
            p.setRound(1);
            p.setHasChangePlan(true);
            p.setChangePlanDetail("Change Plan (Major) — สาเหตุ/กำหนดการ/ผู้เกี่ยวข้อง/แผนทดสอบ/ทรัพยากร");
            p.setHasRollbackPlan(true);
            p.setRollbackPlanDetail("Roll Back Plan (Major)");
            p.setHasBackupPlan(true);
            p.setBackupDetail("สำรองข้อมูลก่อนดำเนินการ");
            p.setCreatedBy(cm);
            p.setCreatedAt(created.plusDays(3));
            em.persist(p);
        }

        // ---- EmergencyPlan (Emergency) ----
        if (type == ChangeType.EMERGENCY && set.contains(ChangeStatus.EMERGENCY_ASSIGNED)) {
            EmergencyPlan p = new EmergencyPlan();
            p.setChangeRequest(cr);
            p.setRound(1);
            p.setAffectedSystems(cr.getSystem() != null ? cr.getSystem().getName() : "-");
            p.setRisks("ความเสี่ยงสูง (Emergency)");
            p.setMitigationMeasures("ดำเนินการทันทีและสำรองข้อมูล");
            p.setHasChangePlan(true);
            p.setChangePlanDetail("แผนเร่งด่วน (Emergency)");
            p.setHasRollbackPlan(true);
            p.setRollbackPlanDetail("แผนกู้คืน (Emergency)");
            p.setCreatedBy(assignee);
            p.setCreatedAt(created.plusHours(1));
            em.persist(p);
        }

        // ---- Approvals ----
        if (type == ChangeType.MAJOR
                && (set.contains(ChangeStatus.IMPLEMENTING) || finalStatus == ChangeStatus.REJECTED)) {
            boolean approvedMajor = set.contains(ChangeStatus.IMPLEMENTING);
            Approvals ap = new Approvals();
            ap.setChangeRequest(cr);
            ap.setApprover(cab);
            ap.setDecision(approvedMajor ? ApprovalDecision.APPROVED : ApprovalDecision.REJECTED);
            ap.setReason(approvedMajor ? "CAB อนุมัติแผน" : "CAB ไม่อนุมัติ — ปรับแผนใหม่");
            ap.setRound(1);
            ap.setDecidedAt(created.plusDays(4));
            em.persist(ap);
            if (closed && finalStatus == ChangeStatus.CLOSED_SUCCESS) {
                Approvals ack = new Approvals();
                ack.setChangeRequest(cr);
                ack.setApprover(cab);
                ack.setDecision(ApprovalDecision.APPROVED);
                ack.setReason("CAB ลงนามรับทราบผลการเปลี่ยนแปลง");
                ack.setRound(1);
                ack.setDecidedAt(end);
                em.persist(ack);
            }
        } else if (type == ChangeType.MINOR && decided) {
            boolean dec = !rejected && !failed;
            Approvals ap = new Approvals();
            ap.setChangeRequest(cr);
            ap.setApprover(svc);
            ap.setDecision(dec ? ApprovalDecision.APPROVED : ApprovalDecision.REJECTED);
            ap.setReason(dec ? "Service Owner อนุมัติ" : "Service Owner ไม่อนุมัติ");
            ap.setRound(1);
            ap.setDecidedAt(created.plusDays(2));
            em.persist(ap);
        } else if (type == ChangeType.EMERGENCY && set.contains(ChangeStatus.EMERGENCY_ASSIGNED)) {
            Approvals ap = new Approvals();
            ap.setChangeRequest(cr);
            ap.setApprover(svc);
            ap.setDecision(ApprovalDecision.APPROVED);
            ap.setReason("Service Owner อนุมัติ (Emergency)");
            ap.setRound(1);
            ap.setDecidedAt(created.plusHours(2));
            ap.setRetroactive(false);
            em.persist(ap);
        }

        // ---- ExecutionResults (Minor/Major/Emergency) — เฉพาะเมื่อ "ดำเนินการแล้ว" เท่านั้น ----
        if (executed) {
            ExecutionResults er = new ExecutionResults();
            er.setChangeRequest(cr);
            er.setExecutedBy(assignee);
            er.setSuccess(success);
            if (!success) er.setFailureReason("เกิดข้อขัดข้องระหว่างดำเนินการ");
            er.setRollbackPerformed(!success);
            if (!success) er.setRollbackNotes("กู้คืนระบบจาก backup");
            er.setExecutionDate(end.toLocalDate());
            er.setNotes(success ? "ดำเนินการสำเร็จ" : "ดำเนินการไม่สำเร็จ (กู้คืนแล้ว รอดำเนินการใหม่)");
            er.setTestByOwnerPerformed(true);
            er.setTestByUserPerformed(false);
            er.setTestSecurityPerformed(false);
            er.setTestByOwnerTestResult(success ? TestResult.PASSED : TestResult.FAILED);
            er.setTestByUserTestResult(TestResult.NOT_TESTED);
            er.setTestSecurityTestResult(TestResult.NOT_TESTED);
            er.setRound(1);
            em.persist(er);
        }

        // ---- ผู้รับทราบของ CR (Minor/Emergency = Service Owner; Major = CAB) ----
        if (closed) {
            cr.setAcknowledgedBy(type == ChangeType.MAJOR ? cab : svc);
            cr.setAcknowledgedAt(end);
            em.merge(cr);
        }
    }

    private int expectedDays(ChangeType type) {
        return switch (type) {
            case EMERGENCY -> 1 + rnd.nextInt(2);
            case MAJOR -> 30 + rnd.nextInt(60);
            default -> 7 + rnd.nextInt(14);
        };
    }

    private long stepHours(ChangeType type) {
        return switch (type) {
            case EMERGENCY -> 1 + rnd.nextInt(6);      // ชั่วโมง
            case MAJOR -> 24L * (2 + rnd.nextInt(6));  // หลายวัน
            default -> 12 + rnd.nextInt(36);
        };
    }

    private ImpactLevel impactFor(ChangeType type) {
        return switch (type) {
            case MAJOR, EMERGENCY -> rnd.nextInt(100) < 70 ? ImpactLevel.HIGH : ImpactLevel.MEDIUM;
            default -> ImpactLevel.MEDIUM; // MINOR/STANDARD — ตัด LOW ออก
        };
    }

    private User actorFor(ChangeStatus st, ChangeType type, User requester, User so, User cm, User svc, User cab, User assignee) {
        return switch (st) {
            case SUBMITTED, CANCELLED, DRAFT -> requester;
            case SCREENING -> so;
            case PENDING_REVIEW, APPROVED, CAB_MEETING_SCHEDULED, CAB_ANALYZING, CAB_REVIEW, PLAN_PREPARATION -> cm;
            case PENDING_APPROVAL, AWAITING_CAB_ACK -> type == ChangeType.MAJOR ? cab : svc;
            default -> assignee;
        };
    }

    private String titleFor(ChangeType type) {
        String[] std = {"อัปเดต virus definition", "ติดตั้ง Windows patch", "เปลี่ยน harddisk ที่เสื่อมสภาพ", "สร้าง VM เพิ่ม"};
        String[] min = {"ปรับ config ระบบ", "แก้บั๊กหน้าจอรายงาน", "ปรับปรุงขั้นตอนนำเข้าข้อมูล"};
        String[] maj = {"เปลี่ยนผังเครือข่ายหลัก", "อัปเกรดเวอร์ชันอุปกรณ์สำคัญ", "ย้ายศูนย์ข้อมูล"};
        String[] emg = {"แก้เหตุขัดข้องเร่งด่วน", "กู้คืนระบบจากเหตุฉุกเฉิน", "patch ช่องโหว่ระดับวิกฤต"};
        String[] arr = switch (type) {
            case STANDARD -> std;
            case MINOR -> min;
            case MAJOR -> maj;
            case EMERGENCY -> emg;
        };
        return arr[rnd.nextInt(arr.length)];
    }
}
