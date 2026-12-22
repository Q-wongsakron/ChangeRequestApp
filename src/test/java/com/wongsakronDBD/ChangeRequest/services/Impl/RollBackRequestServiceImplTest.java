package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RollbackStatus;
import com.wongsakronDBD.ChangeRequest.mappers.RollbackRequestMapper;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.RollbackRequestRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RollBackRequestServiceImplTest {

    @Mock
    private RollbackRequestRepository rollbackRequestRepository;
    @Mock
    private ChangeRequestRepository changeRequestRepository;
    @Mock
    private StatusHistoryService statusHistoryService;
    @Mock
    private RollbackRequestMapper rollbackRequestMapper;
    @Mock
    private ChangeRequestService changeRequestService;

    @InjectMocks
    private RollBackRequestServiceImpl service;

    private User user() {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setFullName("สมปอง ผู้ดำเนินการ");
        u.setUsername("assignee");
        return u;
    }

    private ChangeRequest changeRequest(ChangeStatus status) {
        ChangeRequest cr = new ChangeRequest();
        cr.setChangeId(UUID.randomUUID());
        cr.setStatus(status);
        return cr;
    }

    private RollbackRequestDto dto(UUID changeId) {
        RollbackRequestDto dto = new RollbackRequestDto();
        dto.setChangeId(changeId);
        dto.setReason("พบปัญหาหลังปิดคำร้อง");
        return dto;
    }

    @Test
    void create_throwsWhenChangeRequestNotEligible() {
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(any(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.create(dto(cr.getChangeId()), user()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Rollback");

        verify(rollbackRequestRepository, never()).save(any());
    }

    @Test
    void create_allowsApprovedStatus_andClosesChangeRequestAsFailed() {
        ChangeRequest cr = changeRequest(ChangeStatus.APPROVED);
        User actor = user();
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(new RollbackRequestResponseDto());

        service.create(dto(cr.getChangeId()), actor);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.CLOSED_FAILED);
    }

    @Test
    void create_allowsMonitoringStatus() {
        ChangeRequest cr = changeRequest(ChangeStatus.MONITORING);
        User actor = user();
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        RollbackRequestResponseDto expected = new RollbackRequestResponseDto();
        expected.setRollbackCode("RB-2026-0001");
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(expected);

        RollbackRequestResponseDto result = service.create(dto(cr.getChangeId()), actor);

        assertThat(result.getRollbackCode()).startsWith("RB-");
        verify(rollbackRequestRepository).save(any(RollbackRequest.class));
    }

    @Test
    void create_fromClosedSuccess_closesChangeRequestAsFailed() {
        ChangeRequest cr = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        User actor = user();
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        RollbackRequestResponseDto expected = new RollbackRequestResponseDto();
        expected.setRollbackCode("RB-2026-0001");
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(expected);

        RollbackRequestResponseDto result = service.create(dto(cr.getChangeId()), actor);

        assertThat(result.getRollbackCode()).startsWith("RB-");
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.CLOSED_FAILED);
        verify(rollbackRequestRepository).save(any(RollbackRequest.class));
        verify(statusHistoryService).record(eq(cr), eq(ChangeStatus.CLOSED_SUCCESS), eq(ChangeStatus.CLOSED_FAILED), eq(actor), anyString());
    }

    @Test
    void create_allowsMajorImplementingStatus_andClosesAsFailed() {
        ChangeRequest cr = changeRequest(ChangeStatus.IMPLEMENTING);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(new RollbackRequestResponseDto());

        service.create(dto(cr.getChangeId()), user());

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.CLOSED_FAILED);
        verify(statusHistoryService).record(eq(cr), eq(ChangeStatus.IMPLEMENTING), eq(ChangeStatus.CLOSED_FAILED), any(), anyString());
    }

    @Test
    void updateStatus_completed_setsClosedAt() {
        UUID rbId = UUID.randomUUID();
        RollbackRequest rb = new RollbackRequest();
        rb.setRollbackId(rbId);
        rb.setStatus(RollbackStatus.REQUESTED);
        rb.setChangeRequest(changeRequest(ChangeStatus.CLOSED_SUCCESS));
        when(rollbackRequestRepository.findById(rbId)).thenReturn(Optional.of(rb));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(new RollbackRequestResponseDto());

        service.updateStatus(rbId, RollbackStatus.COMPLETED, "กู้คืนสำเร็จ", user());

        assertThat(rb.getStatus()).isEqualTo(RollbackStatus.COMPLETED);
        assertThat(rb.getClosedAt()).isNotNull();
        assertThat(rb.getResultNote()).isEqualTo("กู้คืนสำเร็จ");
    }

    @Test
    void updateStatus_inProgress_doesNotSetClosedAt() {
        UUID rbId = UUID.randomUUID();
        RollbackRequest rb = new RollbackRequest();
        rb.setRollbackId(rbId);
        rb.setStatus(RollbackStatus.REQUESTED);
        rb.setChangeRequest(changeRequest(ChangeStatus.CLOSED_SUCCESS));
        when(rollbackRequestRepository.findById(rbId)).thenReturn(Optional.of(rb));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(new RollbackRequestResponseDto());

        service.updateStatus(rbId, RollbackStatus.IN_PROGRESS, null, user());

        assertThat(rb.getStatus()).isEqualTo(RollbackStatus.IN_PROGRESS);
        assertThat(rb.getClosedAt()).isNull();
    }

    @Test
    void getByChangeRequest_mapsList() {
        ChangeRequest cr = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        RollbackRequest rb = new RollbackRequest();
        rb.setRollbackId(UUID.randomUUID());
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(rollbackRequestRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of(rb));
        when(rollbackRequestMapper.toDto(rb)).thenReturn(new RollbackRequestResponseDto());

        List<RollbackRequestResponseDto> result = service.getByChangeRequest(cr.getChangeId(), user());

        assertThat(result).hasSize(1);
    }

    @Test
    void create_byNonViewer_isRejected() {
        // D7: ASSIGNEE ของระบบอื่น/ผู้ไม่มีสิทธิ์ ต้องเปิด rollback ไม่ได้
        ChangeRequest cr = changeRequest(ChangeStatus.APPROVED);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.create(dto(cr.getChangeId()), user()))
                .isInstanceOf(AccessDeniedException.class);
        verify(rollbackRequestRepository, never()).save(any());
    }

    @Test
    void updateStatus_byNonViewer_isRejected() {
        UUID rbId = UUID.randomUUID();
        RollbackRequest rb = new RollbackRequest();
        rb.setRollbackId(rbId);
        rb.setStatus(RollbackStatus.REQUESTED);
        rb.setChangeRequest(changeRequest(ChangeStatus.CLOSED_SUCCESS));
        when(rollbackRequestRepository.findById(rbId)).thenReturn(Optional.of(rb));
        when(changeRequestService.canView(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.updateStatus(rbId, RollbackStatus.COMPLETED, "x", user()))
                .isInstanceOf(AccessDeniedException.class);
        verify(rollbackRequestRepository, never()).save(any());
    }

    @Test
    void getByChangeRequest_byNonViewer_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.getByChangeRequest(cr.getChangeId(), user()))
                .isInstanceOf(AccessDeniedException.class);
    }
}
