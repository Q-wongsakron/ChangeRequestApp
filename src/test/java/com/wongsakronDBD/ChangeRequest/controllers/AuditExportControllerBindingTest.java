package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.AuditReportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ตรวจ binding ของ /change-requests/audit/export/** (จำลองพารามิเตอร์จริงจากหน้าจอ)
 */
class AuditExportControllerBindingTest {

    private AuditReportService service;
    private UserRepository userRepository;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(AuditReportService.class);
        userRepository = mock(UserRepository.class);
        User u = new User();
        u.setUsername("admin");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(u));
        when(service.buildPdf(any(), any(), any())).thenReturn(new AuditReportService.ExportFile(new byte[]{1, 2, 3}, "x.pdf"));
        when(service.buildExcel(any(), any(), any())).thenReturn(new AuditReportService.ExportFile(new byte[]{1, 2, 3}, "x.xlsx"));

        AuditExportController controller = new AuditExportController(service, userRepository,
                mock(com.wongsakronDBD.ChangeRequest.services.MonthlySummaryService.class),
                mock(com.wongsakronDBD.ChangeRequest.services.Impl.export.MonthlySummaryDocxRenderer.class),
                mock(com.wongsakronDBD.ChangeRequest.services.Impl.export.DocxToPdfConverter.class));
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        UserDetails principal = org.springframework.security.core.userdetails.User
                .withUsername("admin").password("x").authorities("ROLE_ADMIN").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void pdf_withFullFilters_ok() throws Exception {
        mvc.perform(get("/change-requests/audit/export/pdf")
                        .param("statuses", "CLOSED_SUCCESS")
                        .param("urgencies", "URGENT")
                        .param("impactLevels", "HIGH")
                        .param("systemIds", "11111111-1111-1111-1111-111111111111")
                        .param("from", "2026-01-01")
                        .param("to", "2026-12-31")
                        .param("q", "ทดสอบ")
                        .param("includeToc", "true")
                        .param("includeWatermark", "false")
                        .param("includeRequesters", "true")
                        .param("includeAssignees", "false")
                        .param("includeHeatmap", "true")
                        .param("includePrevCompare", "true")
                        .param("includeLogo", "false")
                        .param("includeQr", "false"))
                .andExpect(status().isOk());
    }

    @Test
    void excel_optionsOnly_ok() throws Exception {
        mvc.perform(get("/change-requests/audit/export/excel")
                        .param("includeToc", "true")
                        .param("includeWatermark", "true"))
                .andExpect(status().isOk());
    }

    @Test
    void pdf_noParams_ok() throws Exception {
        mvc.perform(get("/change-requests/audit/export/pdf"))
                .andExpect(status().isOk());
    }

    @Test
    void pdf_leadingAmpersand_ok() throws Exception {
        // จำลอง URL ที่มี "&" นำหน้า (กรณีไม่มีตัวกรอง) — ?&includeToc=true
        mvc.perform(get("/change-requests/audit/export/pdf?&&includeToc=true&includeWatermark=true"))
                .andExpect(status().isOk());
    }
}
