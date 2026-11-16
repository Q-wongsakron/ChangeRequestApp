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
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
    void create_throwsWhenChangeRequestNotClosedOrMonitoring() {
        ChangeRequest cr = changeRequest(ChangeStatus.APPROVED);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        assertThatThrownBy(() -> service.create(dto(cr.getChangeId()), user()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Rollback");

        verify(rollbackRequestRepository, never()).save(any());
    }

    @Test
    void create_allowsMonitoringStatus() {
        ChangeRequest cr = changeRequest(ChangeStatus.MONITORING);
        User actor = user();
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(rollbackRequestRepository.count()).thenReturn(0L);
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        RollbackRequestResponseDto expected = new RollbackRequestResponseDto();
        expected.setRollbackCode("RB-2026-0001");
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(expected);

        RollbackRequestResponseDto result = service.create(dto(cr.getChangeId()), actor);

        assertThat(result.getRollbackCode()).startsWith("RB-");
        verify(rollbackRequestRepository).save(any(RollbackRequest.class));
    }

    @Test
    void create_persistsRollbackWhenChangeRequestClosedSuccess() {
        ChangeRequest cr = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        User actor = user();
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(rollbackRequestRepository.count()).thenReturn(0L);
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        RollbackRequestResponseDto expected = new RollbackRequestResponseDto();
        expected.setRollbackCode("RB-2026-0001");
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(expected);

        RollbackRequestResponseDto result = service.create(dto(cr.getChangeId()), actor);

        assertThat(result.getRollbackCode()).startsWith("RB-");
        verify(rollbackRequestRepository).save(any(RollbackRequest.class));
        verify(statusHistoryService).record(eq(cr), eq(ChangeStatus.CLOSED_SUCCESS), eq(ChangeStatus.CLOSED_SUCCESS), eq(actor), anyString());
    }

    @Test
    void updateStatus_completed_setsClosedAt() {
        UUID rbId = UUID.randomUUID();
        RollbackRequest rb = new RollbackRequest();
        rb.setRollbackId(rbId);
        rb.setStatus(RollbackStatus.REQUESTED);
        when(rollbackRequestRepository.findById(rbId)).thenReturn(Optional.of(rb));
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(new RollbackRequestResponseDto());

        service.updateStatus(rbId, RollbackStatus.COMPLETED, user());

        assertThat(rb.getStatus()).isEqualTo(RollbackStatus.COMPLETED);
        assertThat(rb.getClosedAt()).isNotNull();
    }

    @Test
    void updateStatus_inProgress_doesNotSetClosedAt() {
        UUID rbId = UUID.randomUUID();
        RollbackRequest rb = new RollbackRequest();
        rb.setRollbackId(rbId);
        rb.setStatus(RollbackStatus.REQUESTED);
        when(rollbackRequestRepository.findById(rbId)).thenReturn(Optional.of(rb));
        when(rollbackRequestRepository.save(any(RollbackRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(rollbackRequestMapper.toDto(any(RollbackRequest.class))).thenReturn(new RollbackRequestResponseDto());

        service.updateStatus(rbId, RollbackStatus.IN_PROGRESS, user());

        assertThat(rb.getStatus()).isEqualTo(RollbackStatus.IN_PROGRESS);
        assertThat(rb.getClosedAt()).isNull();
    }

    @Test
    void getByChangeRequest_mapsList() {
        ChangeRequest cr = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        RollbackRequest rb = new RollbackRequest();
        rb.setRollbackId(UUID.randomUUID());
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(rollbackRequestRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of(rb));
        when(rollbackRequestMapper.toDto(rb)).thenReturn(new RollbackRequestResponseDto());

        List<RollbackRequestResponseDto> result = service.getByChangeRequest(cr.getChangeId());

        assertThat(result).hasSize(1);
    }
}
