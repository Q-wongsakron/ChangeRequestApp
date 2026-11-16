package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class UserResponseDto {
    private UUID id;
    private String username;
    private String fullName;
    private String email;
    private String position;
    private String department;
    private String lineUserId;
    private Boolean active;
    private List<String> roles;
}
