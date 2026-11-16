package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.AttachmentService;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttachmentControllerTest {

    @Mock
    private AttachmentService attachmentService;
    @Mock
    private ChangeRequestService changeRequestService;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AttachmentController controller;

    private User user(String username) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername(username);
        u.setFullName(username);
        return u;
    }

    private UserDetails principal(String username) {
        return org.springframework.security.core.userdetails.User
                .withUsername(username).password("x").authorities("ROLE_REQUESTER").build();
    }

    @Test
    void download_deniesWhenUserCannotViewRelatedChangeRequest() {
        User u = user("outsider");
        UUID attId = UUID.randomUUID();
        UUID changeId = UUID.randomUUID();
        when(userRepository.findByUsername("outsider")).thenReturn(Optional.of(u));
        when(attachmentService.getRelatedChangeRequestId(attId)).thenReturn(changeId);
        when(changeRequestService.canView(changeId, u)).thenReturn(false);

        assertThatThrownBy(() -> controller.download(attId, principal("outsider")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void download_deniesWhenAttachmentHasNoRelatedChangeRequest() {
        UUID attId = UUID.randomUUID();
        when(userRepository.findByUsername("member")).thenReturn(Optional.of(user("member")));
        when(attachmentService.getRelatedChangeRequestId(attId)).thenReturn(null);

        assertThatThrownBy(() -> controller.download(attId, principal("member")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void download_allowsWhenUserCanViewRelatedChangeRequest() {
        User u = user("member");
        UUID attId = UUID.randomUUID();
        UUID changeId = UUID.randomUUID();
        when(userRepository.findByUsername("member")).thenReturn(Optional.of(u));
        when(attachmentService.getRelatedChangeRequestId(attId)).thenReturn(changeId);
        when(changeRequestService.canView(changeId, u)).thenReturn(true);

        Attachments attachment = new Attachments();
        attachment.setFileName("spec.pdf");
        attachment.setFilePath("uploads/spec.pdf");
        when(attachmentService.getFileForDownload(attId)).thenReturn(attachment);

        ResponseEntity<?> resp = controller.download(attId, principal("member"));

        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
    }
}
