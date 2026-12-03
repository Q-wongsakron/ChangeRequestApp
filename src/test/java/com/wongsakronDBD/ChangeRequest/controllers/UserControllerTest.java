package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.UserResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.UserUpdateDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.mappers.UserMapper;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.UserService;
import com.wongsakronDBD.ChangeRequest.services.UserSignatureService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserService userService;
    @Mock
    private UserSignatureService userSignatureService;

    private final UserMapper userMapper = new UserMapper();

    private UserController userController;

    @BeforeEach
    void setUp() {
        userController = new UserController(userRepository, userService, userMapper, userSignatureService);
    }

    private User buildUser(String username, String fullName, Role... roles) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setUsername(username);
        user.setFullName(fullName);
        user.setEmail(username + "@test.local");
        List<UserRole> userRoles = new ArrayList<>();
        for (Role role : roles) {
            UserRole ur = new UserRole();
            ur.setUser(user);
            ur.setRole(role);
            userRoles.add(ur);
        }
        user.setRoles(userRoles);
        return user;
    }

    private UserDetails principal(String username) {
        return org.springframework.security.core.userdetails.User
                .withUsername(username).password("x").authorities("ROLE_ADMIN").build();
    }

    @Test
    void me_returnsCurrentUserWithMappedRoles() {
        User admin = buildUser("admin", "ผู้ดูแลระบบ", Role.ADMIN, Role.CHANGE_MANAGER);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));

        ResponseEntity<UserResponseDto> response = userController.me(principal("admin"));

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getUsername()).isEqualTo("admin");
        assertThat(response.getBody().getFullName()).isEqualTo("ผู้ดูแลระบบ");
        assertThat(response.getBody().getRoles()).containsExactly("ADMIN", "CHANGE_MANAGER");
        assertThat(response.getBody().getActive()).isTrue();
    }

    @Test
    void list_filtersByRole() {
        User admin = buildUser("admin", "ผู้ดูแลระบบ", Role.ADMIN);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(userRepository.search(eq(Role.ADMIN), eq(""), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(admin)));

        ResponseEntity<Page<UserResponseDto>> response =
                userController.list(Role.ADMIN, null, 0, 10, principal("admin"));

        assertThat(response.getBody().getContent()).hasSize(1);
        assertThat(response.getBody().getContent().get(0).getUsername()).isEqualTo("admin");
    }

    @Test
    void list_redactsLineUserIdForOtherUsersWhenCallerNotAdmin() {
        User caller = buildUser("sysowner", "วิชัย", Role.SYSTEM_OWNER);
        User other = buildUser("assignee", "สมปอง", Role.ASSIGNEE);
        other.setLineUserId("U_other_secret");
        when(userRepository.findByUsername("sysowner")).thenReturn(Optional.of(caller));
        when(userRepository.search(isNull(), eq(""), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(caller, other)));

        ResponseEntity<Page<UserResponseDto>> response =
                userController.list(null, null, 0, 10, principal("sysowner"));

        UserResponseDto otherDto = response.getBody().getContent().stream()
                .filter(d -> d.getUsername().equals("assignee")).findFirst().orElseThrow();
        assertThat(otherDto.getLineUserId()).isNull();
    }

    @Test
    void update_repairsFullNameEmailAndRoles() {
        UUID id = UUID.randomUUID();
        User existing = buildUser("requester", "?????", Role.REQUESTER);
        existing.setId(id);
        when(userRepository.findById(id)).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserUpdateDto dto = new UserUpdateDto();
        dto.setFullName("สมชาย ผู้ขอ");
        dto.setEmail("req@test.local");
        dto.setRoles(List.of(Role.REQUESTER, Role.ASSIGNEE));

        ResponseEntity<UserResponseDto> response = userController.update(id, dto);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getFullName()).isEqualTo("สมชาย ผู้ขอ");
        assertThat(response.getBody().getRoles()).containsExactlyInAnyOrder("REQUESTER", "ASSIGNEE");
    }
}
