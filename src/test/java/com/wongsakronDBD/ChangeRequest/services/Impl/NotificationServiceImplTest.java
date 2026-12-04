package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.NotificationResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.Notifications;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.NotificationRepository;
import com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationDispatchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private NotificationDispatchService notificationDispatchService;

    @InjectMocks
    private NotificationServiceImpl service;

    private User user(String name) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername(name);
        u.setFullName(name);
        return u;
    }

    private ChangeRequest changeRequest() {
        ChangeRequest cr = new ChangeRequest();
        cr.setChangeId(UUID.randomUUID());
        cr.setChangeCode("CR-2026-0001");
        return cr;
    }

    @Test
    void notify_savesUnreadNotification() {
        User recipient = user("requester");
        ChangeRequest cr = changeRequest();

        service.notify(recipient, cr, "มีการอัปเดตสถานะ");

        ArgumentCaptor<Notifications> captor = ArgumentCaptor.forClass(Notifications.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getUser()).isEqualTo(recipient);
        assertThat(captor.getValue().getMessage()).isEqualTo("มีการอัปเดตสถานะ");
        assertThat(captor.getValue().getIsRead()).isFalse();
    }

    @Test
    void notify_ignoresBlankMessage() {
        service.notify(user("requester"), changeRequest(), "   ");
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void notify_dispatchesToExternalChannelsForRealtime() {
        User recipient = user("requester");
        recipient.setLineUserId("U1234567890");
        ChangeRequest cr = changeRequest();

        service.notify(recipient, cr, "สถานะเปลี่ยนเป็น MONITORING");

        verify(notificationRepository).save(any(Notifications.class));
        verify(notificationDispatchService).dispatch(recipient, "สถานะเปลี่ยนเป็น MONITORING");
    }

    @Test
    void notify_withoutLineUserId_stillDispatches() {
        User recipient = user("requester");
        recipient.setLineUserId(null);

        service.notify(recipient, changeRequest(), "อัปเดตสถานะ");

        // dispatch ตัดสินใจเองต่อช่องทางว่าจะข้ามหรือใช้ target เริ่มต้น
        verify(notificationDispatchService).dispatch(recipient, "อัปเดตสถานะ");
    }

    @Test
    void countUnread_delegatesToRepository() {
        User u = user("requester");
        when(notificationRepository.countUnread(u)).thenReturn(3L);

        assertThat(service.countUnread(u)).isEqualTo(3L);
    }

    @Test
    void markRead_deniesWhenNotificationBelongsToAnotherUser() {
        UUID id = UUID.randomUUID();
        Notifications n = new Notifications();
        n.setNotificationId(id);
        n.setUser(user("someone-else"));
        when(notificationRepository.findById(id)).thenReturn(Optional.of(n));

        assertThatThrownBy(() -> service.markRead(id, user("me")))
                .isInstanceOf(AccessDeniedException.class);
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void markRead_marksOwnNotificationRead() {
        UUID id = UUID.randomUUID();
        User owner = user("requester");
        Notifications n = new Notifications();
        n.setNotificationId(id);
        n.setUser(owner);
        n.setIsRead(false);
        when(notificationRepository.findById(id)).thenReturn(Optional.of(n));
        when(notificationRepository.save(any(Notifications.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationResponseDto dto = service.markRead(id, owner);

        assertThat(n.getIsRead()).isTrue();
        assertThat(dto.getNotificationId()).isEqualTo(id);
    }
}
