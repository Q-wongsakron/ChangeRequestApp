package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.NotificationSettingDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.NotificationChannel;

import java.util.List;
import java.util.Map;

public interface NotificationSettingService {

    /** ค่าตั้งต้นของทุกช่องทาง (สร้างแถวว่างให้ถ้ายังไม่มี) */
    List<NotificationSettingDto> list();

    NotificationSettingDto update(NotificationChannel channel, boolean enabled, Map<String, String> config);

    /** ส่งข้อความทดสอบไปยังช่องทางนั้น (to = ปลายทางที่ต้องการทดสอบ, เว้นว่างได้) */
    void sendTest(NotificationChannel channel, String to);
}
