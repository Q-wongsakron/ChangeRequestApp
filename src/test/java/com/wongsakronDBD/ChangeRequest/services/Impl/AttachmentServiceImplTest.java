package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentUpdateDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentType;
import com.wongsakronDBD.ChangeRequest.mappers.AttachmentMapper;
import com.wongsakronDBD.ChangeRequest.repositories.AttachmentRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.RollbackRequestRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttachmentServiceImplTest {

    private AttachmentRepository attachmentRepository;
    private ChangeRequestRepository changeRequestRepository;
    private RollbackRequestRepository rollbackRequestRepository;
    private ChangeRequestService changeRequestService;
    private AttachmentMapper mapper;
    private AttachmentServiceImpl service;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        attachmentRepository = mock(AttachmentRepository.class);
        changeRequestRepository = mock(ChangeRequestRepository.class);
        rollbackRequestRepository = mock(RollbackRequestRepository.class);
        changeRequestService = mock(ChangeRequestService.class);
        mapper = mock(AttachmentMapper.class);
        service = new AttachmentServiceImpl(attachmentRepository, changeRequestRepository,
                rollbackRequestRepository, changeRequestService, mapper, tempDir.toString(),
                "pdf,docx,xlsx,png,jpg,jpeg", 26214400L);
    }

    private User user() {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setFullName("ผู้ใช้ทดสอบ");
        return u;
    }

    @Test
    void upload_rejectsNonPdfOrImageFile() {
        MockMultipartFile file = new MockMultipartFile("file", "malware.exe", "application/octet-stream", "x".getBytes());

        assertThatThrownBy(() -> service.upload(AttachmentType.CHANGE_REQUEST, UUID.randomUUID(), AttachmentCategory.GENERAL, file, user()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("รองรับเฉพาะไฟล์");
    }

    @Test
    void upload_acceptsPdfAndKeepsCategory() throws Exception {
        UUID crId = UUID.randomUUID();
        ChangeRequest cr = new ChangeRequest();
        cr.setChangeId(crId);
        when(changeRequestRepository.findById(crId)).thenReturn(Optional.of(cr));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(attachmentRepository.save(any(Attachments.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toDto(any(Attachments.class))).thenReturn(new AttachmentResponseDto());

        MockMultipartFile file = new MockMultipartFile("file", "rollback-plan.pdf", "application/pdf", "pdf".getBytes());

        service.upload(AttachmentType.CHANGE_REQUEST, crId, AttachmentCategory.ROLLBACK_PLAN, file, user());

        ArgumentCaptor<Attachments> captor = ArgumentCaptor.forClass(Attachments.class);
        verify(attachmentRepository).save(captor.capture());
        assertThat(captor.getValue().getCategory()).isEqualTo(AttachmentCategory.ROLLBACK_PLAN);
        assertThat(captor.getValue().getFileName()).isEqualTo("rollback-plan.pdf");
        assertThat(captor.getValue().getChangeRequest()).isEqualTo(cr);
    }

    @Test
    void upload_acceptsImageWithOctetStreamContentType() throws Exception {
        UUID crId = UUID.randomUUID();
        when(changeRequestRepository.findById(crId)).thenReturn(Optional.of(new ChangeRequest()));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(attachmentRepository.save(any(Attachments.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toDto(any(Attachments.class))).thenReturn(new AttachmentResponseDto());

        MockMultipartFile file = new MockMultipartFile("file", "screenshot.png", "application/octet-stream", "img".getBytes());

        service.upload(AttachmentType.CHANGE_REQUEST, crId, AttachmentCategory.EXECUTION_RESULT, file, user());

        ArgumentCaptor<Attachments> captor = ArgumentCaptor.forClass(Attachments.class);
        verify(attachmentRepository).save(captor.capture());
        assertThat(captor.getValue().getCategory()).isEqualTo(AttachmentCategory.EXECUTION_RESULT);
    }

    @Test
    void upload_defaultsCategoryToGeneralWhenNull() throws Exception {
        UUID crId = UUID.randomUUID();
        when(changeRequestRepository.findById(crId)).thenReturn(Optional.of(new ChangeRequest()));
        when(changeRequestService.canView(any(), any())).thenReturn(true);
        when(attachmentRepository.save(any(Attachments.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toDto(any(Attachments.class))).thenReturn(new AttachmentResponseDto());

        MockMultipartFile file = new MockMultipartFile("file", "note.pdf", "application/pdf", "pdf".getBytes());

        service.upload(AttachmentType.CHANGE_REQUEST, crId, null, file, user());

        ArgumentCaptor<Attachments> captor = ArgumentCaptor.forClass(Attachments.class);
        verify(attachmentRepository).save(captor.capture());
        assertThat(captor.getValue().getCategory()).isEqualTo(AttachmentCategory.GENERAL);
    }

    @Test
    void upload_rejectsEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);

        assertThatThrownBy(() -> service.upload(AttachmentType.CHANGE_REQUEST, UUID.randomUUID(), AttachmentCategory.GENERAL, file, user()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("แนบไฟล์");
    }

    @Test
    void updateAttachment_changesCategoryAndName() {
        UUID id = UUID.randomUUID();
        Attachments att = new Attachments();
        att.setAttachmentId(id);
        att.setCategory(AttachmentCategory.GENERAL);
        att.setFileName("old.pdf");
        when(attachmentRepository.findById(id)).thenReturn(Optional.of(att));
        when(attachmentRepository.save(any(Attachments.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toDto(any(Attachments.class))).thenReturn(new AttachmentResponseDto());

        AttachmentUpdateDto dto = new AttachmentUpdateDto();
        dto.setCategory(AttachmentCategory.ROLLBACK_PLAN);
        dto.setFileName("new.pdf");

        service.updateAttachment(id, dto);

        assertThat(att.getCategory()).isEqualTo(AttachmentCategory.ROLLBACK_PLAN);
        assertThat(att.getFileName()).isEqualTo("new.pdf");
    }

    @Test
    void deleteAttachment_removesRecordAndFile() {
        UUID id = UUID.randomUUID();
        Attachments att = new Attachments();
        att.setAttachmentId(id);
        att.setFilePath(tempDir.resolve("does-not-exist.pdf").toString());
        when(attachmentRepository.findById(id)).thenReturn(Optional.of(att));

        service.deleteAttachment(id);

        verify(attachmentRepository).delete(att);
    }

    @Test
    void upload_byNonViewer_isRejected() {
        // D6: ผู้ที่ดูคำร้องไม่ได้ ต้องอัปโหลดไฟล์แนบไม่ได้
        UUID crId = UUID.randomUUID();
        when(changeRequestRepository.findById(crId)).thenReturn(Optional.of(new ChangeRequest()));
        when(changeRequestService.canView(any(), any())).thenReturn(false);

        MockMultipartFile file = new MockMultipartFile("file", "x.pdf", "application/pdf", "pdf".getBytes());

        assertThatThrownBy(() -> service.upload(AttachmentType.CHANGE_REQUEST, crId, AttachmentCategory.GENERAL, file, user()))
                .isInstanceOf(AccessDeniedException.class);
        verify(attachmentRepository, never()).save(any());
    }

    @Test
    void getByChangeRequestId_byNonViewer_isRejected() {
        UUID crId = UUID.randomUUID();
        when(changeRequestRepository.findById(crId)).thenReturn(Optional.of(new ChangeRequest()));
        when(changeRequestService.canView(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.getByChangeRequestId(crId, user()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getByRollbackRequest_byNonViewer_isRejected() {
        UUID rbId = UUID.randomUUID();
        RollbackRequest rb = new RollbackRequest();
        rb.setRollbackId(rbId);
        rb.setChangeRequest(new ChangeRequest());
        when(rollbackRequestRepository.findById(rbId)).thenReturn(Optional.of(rb));
        when(changeRequestService.canView(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.getByRollbackRequest(rbId, user()))
                .isInstanceOf(AccessDeniedException.class);
    }
}
