package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeMeetingDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeMeeting;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeMeetingRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChangeMeetingServiceImplTest {

    @Mock
    private ChangeRequestRepository changeRequestRepository;
    @Mock
    private ChangeMeetingRepository changeMeetingRepository;
    @Mock
    private ChangeRequestService changeRequestService;

    @InjectMocks
    private ChangeMeetingServiceImpl changeMeetingService;

    private User user(String fullName, Role... roles) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setFullName(fullName);
        List<UserRole> list = new ArrayList<>();
        for (Role r : roles) {
            UserRole ur = new UserRole();
            ur.setUser(u);
            ur.setRole(r);
            list.add(ur);
        }
        u.setRoles(list);
        return u;
    }

    private ChangeRequest changeRequest() {
        ChangeRequest cr = new ChangeRequest();
        cr.setChangeId(UUID.randomUUID());
        return cr;
    }

    @Test
    void upsert_asAdmin_isAllowed() {
        // นโยบาย: ADMIN ทำได้ทุกอย่างตามปกติ
        ChangeRequest cr = changeRequest();
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeMeetingRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.empty());
        when(changeMeetingRepository.save(any(ChangeMeeting.class))).thenAnswer(inv -> inv.getArgument(0));

        User admin = user("Admin", Role.ADMIN);

        assertThat(changeMeetingService.upsert(cr.getChangeId(), new ChangeMeetingDto(), admin)).isNotNull();
    }

    @Test
    void upsert_asChangeManager_isAllowed() {
        ChangeRequest cr = changeRequest();
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeMeetingRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.empty());
        when(changeMeetingRepository.save(any(ChangeMeeting.class))).thenAnswer(inv -> inv.getArgument(0));

        User cm = user("Change Manager", Role.CHANGE_MANAGER);

        assertThat(changeMeetingService.upsert(cr.getChangeId(), new ChangeMeetingDto(), cm)).isNotNull();
    }
}
