package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.NotificationSetting;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.NotificationChannel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, UUID> {
    Optional<NotificationSetting> findByChannel(NotificationChannel channel);
}
