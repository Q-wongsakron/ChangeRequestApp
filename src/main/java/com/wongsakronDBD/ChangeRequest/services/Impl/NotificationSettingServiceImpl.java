package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.NotificationSettingDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.NotificationSetting;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.NotificationChannel;
import com.wongsakronDBD.ChangeRequest.repositories.NotificationSettingRepository;
import com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationDispatchService;
import com.wongsakronDBD.ChangeRequest.services.NotificationSettingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationSettingServiceImpl implements NotificationSettingService {

    private final NotificationSettingRepository settingRepository;
    private final NotificationDispatchService dispatchService;

    public NotificationSettingServiceImpl(NotificationSettingRepository settingRepository,
                                          NotificationDispatchService dispatchService) {
        this.settingRepository = settingRepository;
        this.dispatchService = dispatchService;
    }

    @Override
    @Transactional
    public List<NotificationSettingDto> list() {
        ensureDefaults();
        return java.util.Arrays.stream(NotificationChannel.values())
                .map(ch -> toDto(settingRepository.findByChannel(ch).orElseGet(() -> newSetting(ch))))
                .toList();
    }

    @Override
    @Transactional
    public NotificationSettingDto update(NotificationChannel channel, boolean enabled, Map<String, String> config) {
        NotificationSetting setting = settingRepository.findByChannel(channel)
                .orElseGet(() -> newSetting(channel));
        setting.setEnabled(enabled);
        setting.setConfigJson(NotificationDispatchService.serialize(config));
        return toDto(settingRepository.save(setting));
    }

    @Override
    @Transactional
    public void sendTest(NotificationChannel channel, String to) {
        NotificationSetting setting = settingRepository.findByChannel(channel)
                .orElseGet(() -> newSetting(channel));
        Map<String, String> cfg = dispatchService.parse(setting.getConfigJson());
        dispatchService.sendTest(channel, cfg, to, null);
    }

    private void ensureDefaults() {
        for (NotificationChannel ch : NotificationChannel.values()) {
            if (settingRepository.findByChannel(ch).isEmpty()) {
                settingRepository.save(newSetting(ch));
            }
        }
    }

    private NotificationSetting newSetting(NotificationChannel ch) {
        NotificationSetting s = new NotificationSetting();
        s.setChannel(ch);
        s.setEnabled(false);
        s.setConfigJson("");
        return s;
    }

    private NotificationSettingDto toDto(NotificationSetting s) {
        NotificationSettingDto dto = new NotificationSettingDto();
        dto.setChannel(s.getChannel());
        dto.setEnabled(s.isEnabled());
        dto.setConfig(new LinkedHashMap<>(dispatchService.parse(s.getConfigJson())));
        return dto;
    }
}
