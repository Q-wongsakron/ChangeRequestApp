package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.StandardChangeRecordDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StandardChangeRecord;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardAckStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardRecordStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.StandardChangeRecordRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRecipientResolver;
import com.wongsakronDBD.ChangeRequest.services.NotificationService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;

import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** Regression: เส้นทาง Standard Change เดินได้เหมือนเดิม (submit → กรอก → รับทราบ → CLOSED_SUCCESS) */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StandardChangeRecordServiceImplTest {

    @Mock private StandardChangeRecordRepository recordRepository;
    @Mock private ChangeRequestRepository changeRequestRepository;
    @Mock private ChangeRequestService changeRequestService;
    @Mock private StatusHistoryService statusHistoryService;
    @Mock private NotificationService notificationService;
    @Mock private NotificationRecipientResolver notificationRecipientResolver;

    private StandardChangeRecordServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new StandardChangeRecordServiceImpl(recordRepository, changeRequestRepository,
                changeRequestService, statusHistoryService, notificationService, notificationRecipientResolver);
    }

    private User user(Role... roles) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername("u" + UUID.randomUUID().toString().substring(0, 4));
        u.setFullName("Test");
        u.setRoles(new ArrayList<>());
        for (Role r : roles) {
            UserRole ur = new UserRole();
            ur.setUser(u);
            ur.setRole(r);
            u.getRoles().add(ur);
        }
        return u;
    }

    private ChangeRequest standardCr(User requester) {
        ChangeRequest c = new ChangeRequest();
        c.setChangeId(UUID.randomUUID());
        c.setStandardPreApproved(true);
        c.setStatus(ChangeStatus.IN_PROGRESS);
        c.setRequester(requester);
        return c;
    }

    private StandardChangeRecordDto validDto() {
        StandardChangeRecordDto d = new StandardChangeRecordDto();
        d.setSteps("ขั้นตอน");
        d.setResultDetail("ผล");
        d.setTestResult(TestResult.PASSED);
        d.setTesterName("ผู้ทดสอบ");
        d.setHasRollback(false);
        return d;
    }

    @Test
    void requesterCanSaveAndSubmitForAck() {
        User requester = user(Role.REQUESTER);
        ChangeRequest cr = standardCr(requester);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(eq(cr.getChangeId()), any())).thenReturn(true);
        final StandardChangeRecord[] holder = new StandardChangeRecord[1];
        when(recordRepository.save(any(StandardChangeRecord.class))).thenAnswer(i -> {
            holder[0] = i.getArgument(0);
            return holder[0];
        });
        when(recordRepository.findByChangeRequestChangeId(cr.getChangeId()))
                .thenAnswer(i -> Optional.ofNullable(holder[0]));

        StandardChangeRecordDto saved = service.save(cr.getChangeId(), validDto(), requester);
        assertThat(saved.getRecordStatus()).isEqualTo(StandardRecordStatus.IN_PROGRESS);

        StandardChangeRecordDto submitted = service.submitForAcknowledgement(cr.getChangeId(), requester);
        assertThat(submitted.getRecordStatus()).isEqualTo(StandardRecordStatus.AWAITING_ACK);
    }

    @Test
    void nonRequesterCannotSave() {
        User requester = user(Role.REQUESTER);
        User other = user(Role.ASSIGNEE);
        ChangeRequest cr = standardCr(requester);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(eq(cr.getChangeId()), any())).thenReturn(true);
        when(recordRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.empty());
        when(recordRepository.save(any(StandardChangeRecord.class))).thenAnswer(i -> i.getArgument(0));

        assertThatThrownBy(() -> service.save(cr.getChangeId(), validDto(), other))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void acknowledge_byAssignedSystemOwner_closesSuccess() {
        User requester = user(Role.REQUESTER);
        User so = user(Role.SYSTEM_OWNER);
        ChangeRequest cr = standardCr(requester);
        StandardChangeRecord rec = new StandardChangeRecord();
        rec.setChangeRequest(cr);
        rec.setOperator(requester);
        rec.setRecordStatus(StandardRecordStatus.AWAITING_ACK);
        rec.setAckStatus(StandardAckStatus.PENDING);
        rec.setTestResult(TestResult.PASSED);

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(eq(cr.getChangeId()), any())).thenReturn(true);
        when(changeRequestService.isAssignedSystemOwner(eq(cr.getChangeId()), eq(so))).thenReturn(true);
        when(recordRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.of(rec));
        when(recordRepository.save(any(StandardChangeRecord.class))).thenAnswer(i -> i.getArgument(0));
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(i -> i.getArgument(0));

        StandardChangeRecordDto dto = service.acknowledge(cr.getChangeId(), so);
        assertThat(dto.getAckStatus()).isEqualTo(StandardAckStatus.ACKNOWLEDGED);
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.CLOSED_SUCCESS);
    }

    @Test
    void acknowledge_wrongUser_denied() {
        User requester = user(Role.REQUESTER);
        User so = user(Role.SYSTEM_OWNER);
        ChangeRequest cr = standardCr(requester);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(eq(cr.getChangeId()), any())).thenReturn(true);
        when(changeRequestService.isAssignedSystemOwner(eq(cr.getChangeId()), eq(so))).thenReturn(false);

        assertThatThrownBy(() -> service.acknowledge(cr.getChangeId(), so))
                .isInstanceOf(AccessDeniedException.class);
    }
}
