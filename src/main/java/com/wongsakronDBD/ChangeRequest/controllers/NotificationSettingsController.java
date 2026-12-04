package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.NotificationSettingDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.NotificationChannel;
import com.wongsakronDBD.ChangeRequest.services.NotificationSettingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** จัดการช่องทางแจ้งเตือนภายนอก (Email/LINE/Telegram/Discord) — เฉพาะ ADMIN */
@RestController
@RequestMapping("/admin/notifications")
@PreAuthorize("hasRole('ADMIN')")
public class NotificationSettingsController {

    private final NotificationSettingService settingService;

    public NotificationSettingsController(NotificationSettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping
    public List<NotificationSettingDto> list() {
        return settingService.list();
    }

    @PutMapping("/{channel}")
    public NotificationSettingDto update(@PathVariable NotificationChannel channel,
                                         @RequestBody NotificationSettingDto dto) {
        return settingService.update(channel, dto.isEnabled(), dto.getConfig());
    }

    @PostMapping("/{channel}/test")
    public Map<String, Object> test(@PathVariable NotificationChannel channel,
                                    @RequestParam(required = false) String to) {
        settingService.sendTest(channel, to);
        return Map.of("ok", true, "message", "ส่งข้อความทดสอบแล้ว");
    }
}
