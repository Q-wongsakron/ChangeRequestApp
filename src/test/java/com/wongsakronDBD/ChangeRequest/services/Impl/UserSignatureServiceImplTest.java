package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class UserSignatureServiceImplTest {

    @TempDir
    Path tempDir;

    private UserRepository userRepository;
    private UserSignatureServiceImpl service;
    private User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        service = new UserSignatureServiceImpl(userRepository, tempDir.toString(), 2 * 1024 * 1024);
        user = new User();
        user.setId(UUID.randomUUID());
        user.setUsername("tester");
    }

    @Test
    void save_writesFile_andSetsPath() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "sig.png", "image/png", new byte[]{1, 2, 3, 4});
        String path = service.save(user, file);

        assertThat(path).isNotBlank();
        assertThat(user.getSignaturePath()).isEqualTo(path);
        assertThat(user.getSignatureUpdatedAt()).isNotNull();
        assertThat(Files.exists(Path.of(path))).isTrue();
        assertThat(service.get(user)).contains(new byte[]{1, 2, 3, 4});
    }

    @Test
    void save_rejectsUnsupportedExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "sig.txt", "text/plain", new byte[]{1});
        assertThatThrownBy(() -> service.save(user, file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PNG/JPG");
    }

    @Test
    void save_rejectsTooLarge() {
        byte[] big = new byte[2 * 1024 * 1024 + 10];
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", big);
        assertThatThrownBy(() -> service.save(user, file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ใหญ่เกินไป");
    }

    @Test
    void delete_removesFile_andClearsFields() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "sig.png", "image/png", new byte[]{9});
        service.save(user, file);
        String path = user.getSignaturePath();
        assertThat(Files.exists(Path.of(path))).isTrue();

        service.delete(user);

        assertThat(user.getSignaturePath()).isNull();
        assertThat(user.getSignatureUpdatedAt()).isNull();
        assertThat(Files.exists(Path.of(path))).isFalse();
        assertThat(service.get(user)).isEmpty();
    }

    @Test
    void get_returnsEmpty_whenNoSignature() {
        assertThat(service.get(user)).isEmpty();
    }
}
