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
    private String phone;
    private String lineUserId;
    private String discordUserId;
    private Boolean active;
    // ข้อมูลโปรไฟล์ครบถ้วนหรือยัง (ตำแหน่ง/เบอร์/หน่วยงาน)
    private Boolean profileComplete;
    private List<String> roles;
}
