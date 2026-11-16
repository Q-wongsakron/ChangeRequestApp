package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnCreateDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemsOwn;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.mappers.SystemsOwnMapper;
import com.wongsakronDBD.ChangeRequest.repositories.SystemsOwnRepository;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemOwnServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private SystemsOwnRepository systemsOwnRepository;
    @Mock
    private SystemsOwnMapper systemsOwnMapper;

    @InjectMocks
    private SystemOwnServiceImpl systemOwnService;

    private User user(UUID id, String name, Role role) {
        User u = new User();
        u.setId(id);
        u.setFullName(name);
        UserRole ur = new UserRole();
        ur.setUser(u);
        ur.setRole(role);
        u.setRoles(List.of(ur));
        return u;
    }

    private SystemsOwnCreateDto dto(UUID systemOwnerId, UUID serviceOwnerId) {
        SystemsOwnCreateDto dto = new SystemsOwnCreateDto();
        dto.setName("ระบบทดสอบ");
        dto.setDescription("คำอธิบาย");
        dto.setSystemOwnerId(systemOwnerId);
        dto.setServiceOwnerId(serviceOwnerId);
        return dto;
    }

    @Test
    void create_throwsWhenSystemOwnerLacksRole() {
        UUID soId = UUID.randomUUID();
        UUID voId = UUID.randomUUID();
        when(userRepository.findById(soId)).thenReturn(Optional.of(user(soId, "ไม่ใช่ System Owner", Role.REQUESTER)));
        when(userRepository.findById(voId)).thenReturn(Optional.of(user(voId, "Service Owner", Role.SERVICE_OWNER)));

        assertThatThrownBy(() -> systemOwnService.create(dto(soId, voId)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("System Owner");

        verify(systemsOwnRepository, never()).save(any());
    }

    @Test
    void create_throwsWhenServiceOwnerLacksRole() {
        UUID soId = UUID.randomUUID();
        UUID voId = UUID.randomUUID();
        when(userRepository.findById(soId)).thenReturn(Optional.of(user(soId, "System Owner", Role.SYSTEM_OWNER)));
        when(userRepository.findById(voId)).thenReturn(Optional.of(user(voId, "ไม่ใช่ Service Owner", Role.REQUESTER)));

        assertThatThrownBy(() -> systemOwnService.create(dto(soId, voId)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Service Owner");

        verify(systemsOwnRepository, never()).save(any());
    }

    @Test
    void create_persistsSystemAndReturnsDto() {
        UUID soId = UUID.randomUUID();
        UUID voId = UUID.randomUUID();
        when(userRepository.findById(soId)).thenReturn(Optional.of(user(soId, "System Owner", Role.SYSTEM_OWNER)));
        when(userRepository.findById(voId)).thenReturn(Optional.of(user(voId, "Service Owner", Role.SERVICE_OWNER)));
        when(systemsOwnRepository.save(any(SystemsOwn.class))).thenAnswer(inv -> inv.getArgument(0));

        SystemsOwnResponseDto expected = new SystemsOwnResponseDto();
        expected.setName("ระบบทดสอบ");
        when(systemsOwnMapper.toDto(any(SystemsOwn.class))).thenReturn(expected);

        SystemsOwnResponseDto result = systemOwnService.create(dto(soId, voId));

        assertThat(result.getName()).isEqualTo("ระบบทดสอบ");

        ArgumentCaptor<SystemsOwn> captor = ArgumentCaptor.forClass(SystemsOwn.class);
        verify(systemsOwnRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("ระบบทดสอบ");
        assertThat(captor.getValue().getSystemOwn().getId()).isEqualTo(soId);
        assertThat(captor.getValue().getServiceOwn().getId()).isEqualTo(voId);
    }

    @Test
    void update_repairsNameAndOwners() {
        UUID systemId = UUID.randomUUID();
        UUID soId = UUID.randomUUID();
        UUID voId = UUID.randomUUID();

        SystemsOwn existing = new SystemsOwn();
        existing.setSystemId(systemId);
        existing.setName("?????");
        when(systemsOwnRepository.findById(systemId)).thenReturn(Optional.of(existing));
        when(userRepository.findById(soId)).thenReturn(Optional.of(user(soId, "System Owner", Role.SYSTEM_OWNER)));
        when(userRepository.findById(voId)).thenReturn(Optional.of(user(voId, "Service Owner", Role.SERVICE_OWNER)));
        when(systemsOwnRepository.save(any(SystemsOwn.class))).thenAnswer(inv -> inv.getArgument(0));

        SystemsOwnResponseDto expected = new SystemsOwnResponseDto();
        expected.setName("ระบบทดสอบ");
        when(systemsOwnMapper.toDto(any(SystemsOwn.class))).thenReturn(expected);

        SystemsOwnResponseDto result = systemOwnService.update(systemId, dto(soId, voId));

        assertThat(result.getName()).isEqualTo("ระบบทดสอบ");
        ArgumentCaptor<SystemsOwn> captor = ArgumentCaptor.forClass(SystemsOwn.class);
        verify(systemsOwnRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("ระบบทดสอบ");
        assertThat(captor.getValue().getSystemOwn().getId()).isEqualTo(soId);
        assertThat(captor.getValue().getServiceOwn().getId()).isEqualTo(voId);
    }

    @Test
    void update_throwsWhenSystemOwnerLacksRole() {
        UUID systemId = UUID.randomUUID();
        UUID soId = UUID.randomUUID();
        UUID voId = UUID.randomUUID();

        SystemsOwn existing = new SystemsOwn();
        existing.setSystemId(systemId);
        when(systemsOwnRepository.findById(systemId)).thenReturn(Optional.of(existing));
        when(userRepository.findById(soId)).thenReturn(Optional.of(user(soId, "ไม่ใช่ System Owner", Role.REQUESTER)));

        assertThatThrownBy(() -> systemOwnService.update(systemId, dto(soId, voId)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("System Owner");

        verify(systemsOwnRepository, never()).save(any());
    }
}
