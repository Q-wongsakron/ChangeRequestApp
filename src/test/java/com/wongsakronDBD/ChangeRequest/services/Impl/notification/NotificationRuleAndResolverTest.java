package com.wongsakronDBD.ChangeRequest.services.Impl.notification;

import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.repositories.SystemOwnerAssignmentRepository;
import com.wongsakronDBD.ChangeRequest.repositories.SystemRequestApproverRepository;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationRuleAndResolverTest {

    @Mock private UserRepository userRepository;
    @Mock private SystemOwnerAssignmentRepository systemOwnerAssignmentRepository;
    @Mock private SystemRequestApproverRepository systemRequestApproverRepository;

    private NotificationRecipientResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new NotificationRecipientResolver(userRepository, systemOwnerAssignmentRepository, systemRequestApproverRepository);
    }

    private User user(String name) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername(name);
        u.setFullName(name);
        return u;
    }

    /* ------- NotificationRule mapping ------- */
    @Test
    void rulesMapToOwningRole() {
        // SUBMITTED แจ้ง "ผู้อนุมัติคำร้อง" ของระบบ (ไม่ใช่ System Owner แล้ว)
        assertThat(roleOf(ChangeStatus.SUBMITTED)).containsExactly(NotificationRule.RecipientRole.REQUEST_APPROVER);
        assertThat(roleOf(ChangeStatus.SCREENING)).contains(NotificationRule.RecipientRole.SYSTEM_OWNER);
        assertThat(roleOf(ChangeStatus.PENDING_APPROVAL)).contains(NotificationRule.RecipientRole.APPROVER);
        assertThat(roleOf(ChangeStatus.APPROVED)).contains(NotificationRule.RecipientRole.ASSIGNEE);
        assertThat(roleOf(ChangeStatus.REJECTED)).contains(NotificationRule.RecipientRole.REQUESTER);
        assertThat(roleOf(ChangeStatus.CAB_REVIEW)).contains(NotificationRule.RecipientRole.CAB);
        assertThat(roleOf(ChangeStatus.AWAITING_ACK)).contains(NotificationRule.RecipientRole.SERVICE_OWNER);
        assertThat(roleOf(ChangeStatus.MONITORING)).contains(NotificationRule.RecipientRole.SERVICE_OWNER);
        assertThat(roleOf(ChangeStatus.CLOSED_SUCCESS)).contains(NotificationRule.RecipientRole.REQUESTER);
        assertThat(NotificationRule.rulesFor(ChangeStatus.DRAFT)).isEmpty();
    }

    @Test
    void terminalStatusesArePassive_noNotification() {
        assertThat(NotificationRule.rulesFor(ChangeStatus.REJECTED)).allMatch(r -> !r.requiresAction());
        assertThat(NotificationRule.rulesFor(ChangeStatus.CLOSED_SUCCESS)).allMatch(r -> !r.requiresAction());
        assertThat(NotificationRule.rulesFor(ChangeStatus.CLOSED_FAILED)).allMatch(r -> !r.requiresAction());
        assertThat(NotificationRule.rulesFor(ChangeStatus.CANCELLED)).allMatch(r -> !r.requiresAction());
        assertThat(NotificationRule.rulesFor(ChangeStatus.MONITORING)).allMatch(r -> !r.requiresAction());
        // สถานะที่ต้องทำ → ยังต้องแจ้ง
        assertThat(NotificationRule.rulesFor(ChangeStatus.SUBMITTED)).allMatch(NotificationRule.Rule::requiresAction);
        assertThat(NotificationRule.rulesFor(ChangeStatus.PENDING_APPROVAL)).allMatch(NotificationRule.Rule::requiresAction);
        assertThat(NotificationRule.rulesFor(ChangeStatus.APPROVED)).allMatch(NotificationRule.Rule::requiresAction);
        assertThat(NotificationRule.rulesFor(ChangeStatus.AWAITING_ACK)).allMatch(NotificationRule.Rule::requiresAction);
    }

    @Test
    void renderReplacesCode() {
        ChangeRequest cr = new ChangeRequest();
        cr.setChangeCode("CR-2026-0001");
        assertThat(NotificationRule.render("คำร้อง {code} รออนุมัติ", cr)).isEqualTo("คำร้อง CR-2026-0001 รออนุมัติ");
        assertThat(NotificationRule.render("คำร้อง {code} รออนุมัติ", new ChangeRequest())).contains("ฉบับร่าง");
    }

    private List<NotificationRule.RecipientRole> roleOf(ChangeStatus s) {
        return NotificationRule.rulesFor(s).stream().map(NotificationRule.Rule::role).toList();
    }

    /* ------- Resolver (per-CR) ------- */
    private ChangeRequest crWithOwner() {
        ChangeRequest cr = new ChangeRequest();
        cr.setChangeId(UUID.randomUUID());
        cr.setChangeCode("CR-X");
        cr.setChangeCategory(ChangeCategory.HARDWARE);
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        sys.setSystemOwn(user("so"));
        sys.setServiceOwn(user("vo"));
        cr.setSystem(sys);
        return cr;
    }

    @Test
    void resolvesRequesterAndAssignees() {
        ChangeRequest cr = crWithOwner();
        User req = user("req");
        cr.setRequester(req);
        User asg = user("asg");
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setUser(asg);
        cr.setChangeRequestAssignees(new ArrayList<>(List.of(link)));

        assertThat(resolver.resolve(NotificationRule.RecipientRole.REQUESTER, cr, null)).extracting(User::getUsername).containsExactly("req");
        assertThat(resolver.resolve(NotificationRule.RecipientRole.ASSIGNEE, cr, null)).extracting(User::getUsername).containsExactly("asg");
    }

    @Test
    void resolvesServiceOwnerFromSystem() {
        ChangeRequest cr = crWithOwner();
        assertThat(resolver.resolve(NotificationRule.RecipientRole.SERVICE_OWNER, cr, null))
                .extracting(User::getUsername).containsExactly("vo");
    }

    @Test
    void resolvesSystemOwnerByAssignmentElseSystemOwner() {
        ChangeRequest cr = crWithOwner();
        User assigned = user("so-hw");
        SystemOwnerAssignment a = new SystemOwnerAssignment();
        a.setSystem(cr.getSystem());
        a.setUser(assigned);
        a.setOwnershipType(ChangeCategory.HARDWARE);
        when(systemOwnerAssignmentRepository.findBySystemSystemId(cr.getSystem().getSystemId())).thenReturn(List.of(a));
        assertThat(resolver.resolve(NotificationRule.RecipientRole.SYSTEM_OWNER, cr, null))
                .extracting(User::getUsername).containsExactly("so-hw");
    }

    @Test
    void approverFollowsRequiresCabApproval() {
        ChangeRequest cr = crWithOwner();
        // ไม่ใช้ CAB → Service Owner
        cr.setRequiresCabApproval(false);
        assertThat(resolver.resolve(NotificationRule.RecipientRole.APPROVER, cr, null))
                .extracting(User::getUsername).containsExactly("vo");

        // ใช้ CAB → เฉพาะสมาชิก CAB ที่ระบุในรายชื่อประชุม
        cr.setRequiresCabApproval(true);
        User cabA = user("cab-a");
        ChangeMeeting m = new ChangeMeeting();
        m.setCabAttendees("cab-a, คนอื่น");
        cr.setMeeting(m);
        when(userRepository.search(eq(Role.CAB), eq(""), any(Pageable.class)))
                .thenReturn(page(List.of(cabA, user("cab-b"))));
        assertThat(resolver.resolve(NotificationRule.RecipientRole.APPROVER, cr, null))
                .extracting(User::getUsername).containsExactly("cab-a");
    }

    @Test
    void cabNotBroadcastWhenNoAttendees() {
        ChangeRequest cr = crWithOwner();
        assertThat(resolver.resolve(NotificationRule.RecipientRole.CAB, cr, null)).isEmpty();
    }

    @Test
    void skipsActorAndDeduplicates() {
        ChangeRequest cr = crWithOwner();
        User req = user("req");
        cr.setRequester(req);
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setUser(req); // requester เป็น assignee ด้วย
        cr.setChangeRequestAssignees(new ArrayList<>(List.of(link)));

        // actor = req → ต้องไม่แจ้งตัวเอง
        assertThat(resolver.resolve(NotificationRule.RecipientRole.REQUESTER, cr, req)).isEmpty();
        // dedupe: assignee เดียวกันกับ requester → ได้ 1 คน
        assertThat(resolver.resolve(NotificationRule.RecipientRole.ASSIGNEE, cr, null)).hasSize(1);
    }

    @Test
    void resolvesRequestApproversWithFallbackToSystemOwner() {
        ChangeRequest cr = crWithOwner();
        // มีการตั้งผู้อนุมัติคำร้อง → ส่งหาผู้อนุมัติ
        User appr = user("approver");
        SystemRequestApprover a = new SystemRequestApprover();
        a.setSystem(cr.getSystem());
        a.setUser(appr);
        when(systemRequestApproverRepository.findBySystemSystemId(cr.getSystem().getSystemId())).thenReturn(List.of(a));
        assertThat(resolver.resolve(NotificationRule.RecipientRole.REQUEST_APPROVER, cr, null))
                .extracting(User::getUsername).containsExactly("approver");

        // ยังไม่ตั้งผู้อนุมัติ → fallback System Owner เดิม
        when(systemRequestApproverRepository.findBySystemSystemId(cr.getSystem().getSystemId())).thenReturn(List.of());
        assertThat(resolver.resolve(NotificationRule.RecipientRole.REQUEST_APPROVER, cr, null))
                .extracting(User::getUsername).containsExactly("so");
    }

    private <T> Page<T> page(List<T> list) {
        return new PageImpl<>(list);
    }
}
