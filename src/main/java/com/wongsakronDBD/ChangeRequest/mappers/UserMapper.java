package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.UserResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponseDto toDto(User user) {
        UserResponseDto dto = new UserResponseDto();
        dto.setId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setFullName(user.getFullName());
        dto.setEmail(user.getEmail());
        dto.setPosition(user.getPosition());
        dto.setDepartment(user.getDepartment());
        dto.setPhone(user.getPhone());
        dto.setLineUserId(user.getLineUserId());
        dto.setDiscordUserId(user.getDiscordUserId());
        dto.setActive(user.isActive());
        dto.setProfileComplete(notBlank(user.getPosition()) && notBlank(user.getPhone()) && notBlank(user.getDepartment()));
        dto.setRoles(user.getRoles() == null ? java.util.List.of()
                : user.getRoles().stream().map(r -> r.getRole().name()).toList());
        return dto;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
