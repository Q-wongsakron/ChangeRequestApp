package com.wongsakronDBD.ChangeRequest.services.Impl.notification;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequestAssignee;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemOwnerAssignment;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemRequestApprover;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.repositories.SystemOwnerAssignmentRepository;
import com.wongsakronDBD.ChangeRequest.repositories.SystemRequestApproverRepository;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Resolve ผู้รับการแจ้งเตือน "รายคำร้อง" ตาม RecipientRole
 * — ไม่ query role แบบ global เพื่อส่งหาทุกคน ยกเว้น Change Manager (role ส่วนกลางตามการออกแบบ)
 */
@Component
public class NotificationRecipientResolver {

    private final UserRepository userRepository;
    private final SystemOwnerAssignmentRepository systemOwnerAssignmentRepository;
    private final SystemRequestApproverRepository systemRequestApproverRepository;

    public NotificationRecipientResolver(UserRepository userRepository,
                                         SystemOwnerAssignmentRepository systemOwnerAssignmentRepository,
                                         SystemRequestApproverRepository systemRequestApproverRepository) {
        this.userRepository = userRepository;
        this.systemOwnerAssignmentRepository = systemOwnerAssignmentRepository;
        this.systemRequestApproverRepository = systemRequestApproverRepository;
    }

    /** คืนผู้รับ (ตัดคนที่ลงมือเอง + ตัดซ้ำ) */
    public List<User> resolve(NotificationRule.RecipientRole role, ChangeRequest cr, User actor) {
        List<User> out = new ArrayList<>();
        if (role == null || cr == null) {
            return out;
        }
        switch (role) {
            case REQUESTER -> add(out, cr.getRequester());
            case ASSIGNEE -> {
                if (cr.getChangeRequestAssignees() != null) {
                    for (ChangeRequestAssignee link : cr.getChangeRequestAssignees()) {
                        add(out, link.getUser());
                    }
                }
            }
            case SYSTEM_OWNER -> out.addAll(resolveSystemOwners(cr));
            case SERVICE_OWNER -> add(out, cr.getSystem() != null ? cr.getSystem().getServiceOwn() : null);
            case APPROVER -> {
                if (Boolean.TRUE.equals(cr.getRequiresCabApproval())) {
                    out.addAll(resolveCab(cr));
                } else {
                    add(out, cr.getSystem() != null ? cr.getSystem().getServiceOwn() : null);
                }
            }
            case CAB -> out.addAll(resolveCab(cr));
            case CHANGE_MANAGER -> out.addAll(changeManagers());
            case REQUEST_APPROVER -> out.addAll(resolveRequestApprovers(cr));
        }

        // ตัดคนที่ลงมือเอง + ตัดซ้ำ
        List<User> result = new ArrayList<>();
        Set<UUID> ids = new LinkedHashSet<>();
        for (User u : out) {
            if (u == null || u.getId() == null || isSameUser(u, actor)) {
                continue;
            }
            if (ids.add(u.getId())) {
                result.add(u);
            }
        }
        return result;
    }

    /** "ผู้อนุมัติคำร้อง" ของระบบที่ผูกกับคำร้อง; ถ้ายังไม่ตั้งไว้ fallback = System Owner เดิม */
    private List<User> resolveRequestApprovers(ChangeRequest cr) {
        List<User> out = new ArrayList<>();
        if (cr.getSystem() == null) {
            return out;
        }
        try {
            for (SystemRequestApprover a : systemRequestApproverRepository
                    .findBySystemSystemId(cr.getSystem().getSystemId())) {
                add(out, a.getUser());
            }
        } catch (Exception ignored) {
            // fallback ด้านล่าง
        }
        if (out.isEmpty()) {
            // ยังไม่ตั้งผู้อนุมัติคำร้อง → แจ้ง System Owner ของระบบ + Change Manager (ซึ่งมีสิทธิ์อนุมัติแทนได้)
            out.addAll(resolveSystemOwners(cr));
            out.addAll(changeManagers());
        }
        return out;
    }

    /** System Owner ทั้งหมดของ (ระบบ + สาย) ที่ผูกกับคำร้อง; fallback = เจ้าของระบบเดิม */
    private List<User> resolveSystemOwners(ChangeRequest cr) {
        List<User> owners = new ArrayList<>();
        if (cr.getSystem() == null) {
            return owners;
        }
        if (cr.getChangeCategory() != null) {
            try {
                for (SystemOwnerAssignment a : systemOwnerAssignmentRepository
                        .findBySystemSystemId(cr.getSystem().getSystemId())) {
                    if (a.getOwnershipType() == cr.getChangeCategory() && a.getUser() != null) {
                        owners.add(a.getUser());
                    }
                }
            } catch (Exception ignored) {
                // fallback ด้านล่าง
            }
        }
        if (owners.isEmpty()) {
            owners.add(cr.getSystem().getSystemOwn());
        }
        return owners;
    }

    /**
     * สมาชิก CAB "ที่ถูกกำหนดเข้าคำร้องนี้" — ระบุตัวจากรายชื่อผู้เข้าประชุม (ChangeMeeting.cabAttendees)
     * เทียบกับชื่อ-สกุล/username ของผู้ใช้ที่มี role CAB. ถ้าไม่มีการระบุรายชื่อ = ไม่ส่ง (ไม่ broadcast ทั้งคณะ)
     */
    private List<User> resolveCab(ChangeRequest cr) {
        List<User> out = new ArrayList<>();
        String attendees = cr.getMeeting() != null ? cr.getMeeting().getCabAttendees() : null;
        if (attendees == null || attendees.isBlank()) {
            return out;
        }
        for (User u : usersByRole(Role.CAB)) {
            if (u.getFullName() != null && !u.getFullName().isBlank() && attendees.contains(u.getFullName())) {
                add(out, u);
            } else if (u.getUsername() != null && attendees.contains(u.getUsername())) {
                add(out, u);
            }
        }
        return out;
    }

    /** Change Manager = role ส่วนกลาง (ตามการออกแบบปัจจุบัน) */
    private List<User> changeManagers() {
        return usersByRole(Role.CHANGE_MANAGER);
    }

    private List<User> usersByRole(Role role) {
        try {
            return userRepository.search(role, "", Pageable.unpaged()).getContent();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private void add(List<User> out, User u) {
        if (u != null) {
            out.add(u);
        }
    }

    private boolean isSameUser(User a, User b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }
}
