package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.entities.FormDraft;
import com.wongsakronDBD.ChangeRequest.repositories.FormDraftRepository;
import com.wongsakronDBD.ChangeRequest.services.FormDraftService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class FormDraftServiceImpl implements FormDraftService {

    private final FormDraftRepository repository;

    public FormDraftServiceImpl(FormDraftRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public String getPayload(UUID changeRequestId, String stepKey, UUID userId) {
        return repository.findByChangeRequestIdAndStepKeyAndUserId(changeRequestId, stepKey, userId)
                .map(FormDraft::getPayload)
                .orElse(null);
    }

    @Override
    @Transactional
    public String savePayload(UUID changeRequestId, String stepKey, UUID userId, String payload) {
        FormDraft draft = repository.findByChangeRequestIdAndStepKeyAndUserId(changeRequestId, stepKey, userId)
                .orElseGet(() -> {
                    FormDraft d = new FormDraft();
                    d.setChangeRequestId(changeRequestId);
                    d.setStepKey(stepKey);
                    d.setUserId(userId);
                    return d;
                });
        draft.setPayload(payload);
        repository.save(draft);
        return payload;
    }

    @Override
    @Transactional
    public void delete(UUID changeRequestId, String stepKey, UUID userId) {
        repository.deleteByChangeRequestIdAndStepKeyAndUserId(changeRequestId, stepKey, userId);
    }
}
