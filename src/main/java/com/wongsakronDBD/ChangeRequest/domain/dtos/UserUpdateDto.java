package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class UserUpdateDto {
    private String username;
    private String fullName;
    private String email;
    private String position;
    private String department;
    private String phone;
    private String lineUserId;
    private String discordUserId;
    private Boolean active;
    private List<Role> roles;
}
