package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.entities.FormDraft;
import com.wongsakronDBD.ChangeRequest.repositories.FormDraftRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FormDraftServiceImplTest {

    private final FormDraftRepository repository = mock(FormDraftRepository.class);
    private final FormDraftServiceImpl service = new FormDraftServiceImpl(repository);

    private final UUID cr = UUID.randomUUID();
    private final UUID user = UUID.randomUUID();

    @Test
    void getPayload_returnsNullWhenNoDraft() {
        when(repository.findByChangeRequestIdAndStepKeyAndUserId(cr, "impact", user)).thenReturn(Optional.empty());
        assertThat(service.getPayload(cr, "impact", user)).isNull();
    }

    @Test
    void getPayload_returnsSavedValue() {
        FormDraft d = new FormDraft();
        d.setPayload("{\"risks\":\"x\"}");
        when(repository.findByChangeRequestIdAndStepKeyAndUserId(cr, "impact", user)).thenReturn(Optional.of(d));
        assertThat(service.getPayload(cr, "impact", user)).isEqualTo("{\"risks\":\"x\"}");
    }

    @Test
    void savePayload_createsNewDraftWithContext() {
        when(repository.findByChangeRequestIdAndStepKeyAndUserId(cr, "review", user)).thenReturn(Optional.empty());
        when(repository.save(any(FormDraft.class))).thenAnswer(inv -> inv.getArgument(0));

        String saved = service.savePayload(cr, "review", user, "{\"note\":\"ok\"}");

        assertThat(saved).isEqualTo("{\"note\":\"ok\"}");
        org.mockito.ArgumentCaptor<FormDraft> captor = org.mockito.ArgumentCaptor.forClass(FormDraft.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getChangeRequestId()).isEqualTo(cr);
        assertThat(captor.getValue().getStepKey()).isEqualTo("review");
        assertThat(captor.getValue().getUserId()).isEqualTo(user);
    }

    @Test
    void savePayload_updatesExistingDraft() {
        FormDraft existing = new FormDraft();
        existing.setPayload("old");
        when(repository.findByChangeRequestIdAndStepKeyAndUserId(cr, "review", user)).thenReturn(Optional.of(existing));
        when(repository.save(any(FormDraft.class))).thenAnswer(inv -> inv.getArgument(0));

        service.savePayload(cr, "review", user, "new");

        assertThat(existing.getPayload()).isEqualTo("new");
    }

    @Test
    void delete_delegatesToRepository() {
        service.delete(cr, "close", user);
        verify(repository).deleteByChangeRequestIdAndStepKeyAndUserId(cr, "close", user);
    }
}
