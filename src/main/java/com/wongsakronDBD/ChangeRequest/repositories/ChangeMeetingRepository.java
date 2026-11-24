package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeMeeting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ChangeMeetingRepository extends JpaRepository<ChangeMeeting, UUID> {
    Optional<ChangeMeeting> findByChangeRequestChangeId(UUID changeRequestId);
}
