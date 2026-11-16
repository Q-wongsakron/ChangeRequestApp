package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.services.LineNotifyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * ส่งการแจ้งเตือนผ่าน LINE Messaging API (push message)
 * ตั้งค่าผ่าน application.properties / .env:
 *   line.enabled=true
 *   line.channel-access-token=<Channel access token (long-lived)>
 *   line.default-to=<groupId/userId ปลายทางสำรอง ถ้าผู้ใช้ไม่ระบุ LINE User ID>
 *
 * ถ้า disabled / ไม่มี token / ไม่มี target จะ "ข้าม" อย่างเงียบๆ เพื่อไม่กระทบ flow หลัก
 */
@Service
public class LineNotifyServiceImpl implements LineNotifyService {

    private static final Logger log = LoggerFactory.getLogger(LineNotifyServiceImpl.class);
    private static final String PUSH_URI = "https://api.line.me/v2/bot/message/push";

    private final boolean enabled;
    private final String channelAccessToken;
    private final String defaultTo;

    private RestClient restClient;

    public LineNotifyServiceImpl(
            @Value("${line.enabled:false}") boolean enabled,
            @Value("${line.channel-access-token:}") String channelAccessToken,
            @Value("${line.default-to:}") String defaultTo) {
        this.enabled = enabled;
        this.channelAccessToken = channelAccessToken == null ? "" : channelAccessToken.trim();
        this.defaultTo = defaultTo == null ? "" : defaultTo.trim();
    }

    @Override
    public boolean isEnabled() {
        return enabled && !channelAccessToken.isBlank();
    }

    @Override
    public void push(String to, String message) {
        if (!enabled) {
            log.debug("LINE ปิดใช้งาน — ข้ามการแจ้งเตือน");
            return;
        }
        if (channelAccessToken.isBlank()) {
            log.warn("LINE เปิดใช้งานแต่ไม่มี channel-access-token — ข้ามการแจ้งเตือน");
            return;
        }
        if (message == null || message.isBlank()) {
            return;
        }
        String target = (to != null && !to.isBlank()) ? to.trim() : defaultTo;
        if (target.isBlank()) {
            log.debug("ไม่มี LINE target (ผู้ใช้ไม่มี lineUserId และไม่มี default-to) — ข้าม");
            return;
        }

        try {
            send(target, message);
            log.info("ส่งการแจ้งเตือน LINE สำเร็จ -> {}", target);
        } catch (Exception ex) {
            // ห้าม throw ออกไป เพราะจะทำให้ business flow ล้มเหลวจากการแจ้งเตือนล้ม
            log.warn("ส่งการแจ้งเตือน LINE ไม่สำเร็จ: {}", ex.getMessage());
        }
    }

    /** แยกเมธอดไว้เพื่อให้ทดสอบได้โดยไม่ต้องยิง HTTP จริง */
    protected void send(String target, String message) {
        client().post()
                .uri(PUSH_URI)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + channelAccessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("to", target, "messages", List.of(Map.of("type", "text", "text", message))))
                .retrieve()
                .toBodilessEntity();
    }

    private RestClient client() {
        if (restClient == null) {
            // กำหนด timeout เพื่อไม่ให้การเรียก LINE ไปค้าง workflow หลักเวลาปลายทางล่ม/ตอบช้า
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofSeconds(3));
            factory.setReadTimeout(Duration.ofSeconds(5));
            restClient = RestClient.builder().requestFactory(factory).build();
        }
        return restClient;
    }
}
