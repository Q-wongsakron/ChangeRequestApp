package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.FormDraft;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FormDraftRepository extends JpaRepository<FormDraft, UUID> {
    Optional<FormDraft> findByChangeRequestIdAndStepKeyAndUserId(UUID changeRequestId, String stepKey, UUID userId);

    void deleteByChangeRequestIdAndStepKeyAndUserId(UUID changeRequestId, String stepKey, UUID userId);
}
