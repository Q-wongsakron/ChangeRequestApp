package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.NotificationChannel;
import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
public class NotificationSettingDto {
    private NotificationChannel channel;
    private boolean enabled;
    private Map<String, String> config = new LinkedHashMap<>();
}
