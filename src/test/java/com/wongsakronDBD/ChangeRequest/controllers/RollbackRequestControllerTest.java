package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RollbackStatus;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.RollbackRequestService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RollbackRequestControllerTest {

    @Mock
    private RollbackRequestService rollbackRequestService;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RollbackRequestController controller;

    private User user() {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername("assignee");
        u.setFullName("สมปอง ผู้ดำเนินการ");
        return u;
    }

    private UserDetails principal() {
        return org.springframework.security.core.userdetails.User
                .withUsername("assignee").password("x").authorities("ROLE_ASSIGNEE").build();
    }

    @Test
    void create_delegatesToService() {
        User u = user();
        when(userRepository.findByUsername("assignee")).thenReturn(Optional.of(u));

        RollbackRequestDto dto = new RollbackRequestDto();
        dto.setChangeId(UUID.randomUUID());
        dto.setReason("พบปัญหาหลังปิดคำร้อง");

        RollbackRequestResponseDto out = new RollbackRequestResponseDto();
        out.setRollbackCode("RB-2026-0001");
        when(rollbackRequestService.create(dto, u)).thenReturn(out);

        ResponseEntity<RollbackRequestResponseDto> resp = controller.create(dto, principal());

        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getRollbackCode()).isEqualTo("RB-2026-0001");
    }

    @Test
    void updateStatus_passesEnumAndUser() {
        User u = user();
        UUID id = UUID.randomUUID();
        when(userRepository.findByUsername("assignee")).thenReturn(Optional.of(u));
        when(rollbackRequestService.updateStatus(id, RollbackStatus.COMPLETED, "done", u)).thenReturn(new RollbackRequestResponseDto());

        controller.updateStatus(id, RollbackStatus.COMPLETED, "done", principal());

        verify(rollbackRequestService).updateStatus(id, RollbackStatus.COMPLETED, "done", u);
    }

    @Test
    void getByChangeRequest_returnsList() {
        UUID changeId = UUID.randomUUID();
        User u = user();
        when(userRepository.findByUsername("assignee")).thenReturn(Optional.of(u));
        when(rollbackRequestService.getByChangeRequest(changeId, u)).thenReturn(List.of(new RollbackRequestResponseDto()));

        ResponseEntity<List<RollbackRequestResponseDto>> resp = controller.getByChangeRequest(changeId, principal());

        assertThat(resp.getBody()).hasSize(1);
    }
}
