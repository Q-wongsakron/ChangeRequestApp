package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ReportSettingDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.AppSetting;
import com.wongsakronDBD.ChangeRequest.repositories.AppSettingRepository;
import com.wongsakronDBD.ChangeRequest.services.AppSettingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AppSettingServiceImpl implements AppSettingService {

    public static final String K_SIGNER1_NAME = "report.signer1.name";
    public static final String K_SIGNER1_POS = "report.signer1.position";
    public static final String K_SIGNER2_NAME = "report.signer2.name";
    public static final String K_SIGNER2_POS = "report.signer2.position";

    // ค่าเริ่มต้นตามเอกสารต้นฉบับ (แก้ได้ที่หน้าผู้ดูแลระบบ)
    public static final String DEF_SIGNER1_NAME = "นายพงศกร ริยะมงคล";
    public static final String DEF_SIGNER1_POS = "นักวิชาการคอมพิวเตอร์ชำนาญการ";
    public static final String DEF_SIGNER2_NAME = "นางศิริพร ชำนาญชาติ";
    public static final String DEF_SIGNER2_POS = "ผู้อำนวยการศูนย์เทคโนโลยีสารสนเทศและการสื่อสาร";

    private final AppSettingRepository repository;

    public AppSettingServiceImpl(AppSettingRepository repository) {
        this.repository = repository;
    }

    private String get(String key, String def) {
        return repository.findById(key)
                .map(AppSetting::getValue)
                .filter(v -> v != null && !v.isBlank())
                .orElse(def);
    }

    private void put(String key, String value) {
        AppSetting s = repository.findById(key).orElseGet(() -> {
            AppSetting n = new AppSetting();
            n.setKey(key);
            return n;
        });
        s.setValue(value == null ? "" : value.trim());
        repository.save(s);
    }

    @Override
    public ReportSettingDto getReportSetting() {
        ReportSettingDto dto = new ReportSettingDto();
        dto.setSigner1Name(get(K_SIGNER1_NAME, DEF_SIGNER1_NAME));
        dto.setSigner1Position(get(K_SIGNER1_POS, DEF_SIGNER1_POS));
        dto.setSigner2Name(get(K_SIGNER2_NAME, DEF_SIGNER2_NAME));
        dto.setSigner2Position(get(K_SIGNER2_POS, DEF_SIGNER2_POS));
        return dto;
    }

    @Override
    public Map<String, String> getReportSettingMap() {
        ReportSettingDto d = getReportSetting();
        Map<String, String> m = new LinkedHashMap<>();
        m.put("signer1Name", d.getSigner1Name());
        m.put("signer1Position", d.getSigner1Position());
        m.put("signer2Name", d.getSigner2Name());
        m.put("signer2Position", d.getSigner2Position());
        return m;
    }

    @Override
    @Transactional
    public void putReportSetting(ReportSettingDto dto) {
        put(K_SIGNER1_NAME, dto.getSigner1Name());
        put(K_SIGNER1_POS, dto.getSigner1Position());
        put(K_SIGNER2_NAME, dto.getSigner2Name());
        put(K_SIGNER2_POS, dto.getSigner2Position());
    }
}
