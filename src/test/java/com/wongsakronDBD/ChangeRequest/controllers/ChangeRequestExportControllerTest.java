package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestExportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UserDetails;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChangeRequestExportControllerTest {

    @Mock
    private ChangeRequestExportService exportService;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ChangeRequestExportController controller;

    private static final byte[] PDF = "%PDF-1.7 sample".getBytes(StandardCharsets.UTF_8);

    private UserDetails principal(String username) {
        return org.springframework.security.core.userdetails.User
                .withUsername(username).password("x").authorities("ROLE_REQUESTER").build();
    }

    private User user(String username) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername(username);
        return u;
    }

    @Test
    void export_returnsPdfWithAttachmentFileName() {
        UUID id = UUID.randomUUID();
        User u = user("requester");
        when(userRepository.findByUsername("requester")).thenReturn(Optional.of(u));
        when(exportService.exportPdf(eq(id), any(User.class)))
                .thenReturn(new ChangeRequestExportService.ExportResult(PDF, "CR-2026-0001.pdf"));

        ResponseEntity<byte[]> resp = controller.exportPdf(id, principal("requester"));

        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        String disposition = resp.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(disposition).contains("attachment");
        assertThat(disposition).contains("filename*=UTF-8''CR-2026-0001.pdf");
        assertThat(new String(resp.getBody(), StandardCharsets.UTF_8)).startsWith("%PDF");
    }

    @Test
    void export_propagatesAccessDeniedWhenNotPermitted() {
        UUID id = UUID.randomUUID();
        User u = user("outsider");
        when(userRepository.findByUsername("outsider")).thenReturn(Optional.of(u));
        when(exportService.exportPdf(eq(id), any(User.class)))
                .thenThrow(new AccessDeniedException("no"));

        assertThatThrownBy(() -> controller.exportPdf(id, principal("outsider")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void export_throwsWhenPrincipalUnknown() {
        UUID id = UUID.randomUUID();
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.exportPdf(id, principal("ghost")))
                .isInstanceOf(RuntimeException.class);
    }
}
