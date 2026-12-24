package com.wongsakronDBD.ChangeRequest.services.Impl.notification;

import com.wongsakronDBD.ChangeRequest.domain.entities.NotificationSetting;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.NotificationChannel;
import com.wongsakronDBD.ChangeRequest.repositories.NotificationSettingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * กระจายการแจ้งเตือนออกช่องทางภายนอก (Email / LINE / Telegram / Discord)
 * อ่านการตั้งค่าจาก DB (ตาราง notification_settings) — เปิด/ปิดและตั้ง token ได้จากหน้าผู้ดูแลระบบ
 *
 * ทุกช่องทาง "ห้าม throw ออกไป" เพื่อไม่ให้กระทบ business flow หลัก (จะ log เตือนแทน)
 */
@Service
public class NotificationDispatchService {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatchService.class);
    private static final String LINE_PUSH_URI = "https://api.line.me/v2/bot/message/push";

    private final NotificationSettingRepository settingRepository;
    private RestClient http;

    public NotificationDispatchService(NotificationSettingRepository settingRepository) {
        this.settingRepository = settingRepository;
    }

    /** ส่งข้อความไปทุกช่องทางที่เปิดใช้งาน (ตามผู้รับ) */
    public void dispatch(User recipient, String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        for (NotificationSetting s : settingRepository.findAll()) {
            if (!s.isEnabled()) {
                continue;
            }
            Map<String, String> cfg = parse(s.getConfigJson());
            try {
                switch (s.getChannel()) {
                    case EMAIL -> {
                        String to = firstNonBlank(cfg.get("to"), recipient != null ? recipient.getEmail() : null);
                        if (notBlank(cfg.get("host")) && notBlank(to)) {
                            sendEmail(cfg, to, message);
                        }
                    }
                    case LINE -> {
                        String to = firstNonBlank(cfg.get("to"), recipient != null ? recipient.getLineUserId() : null);
                        if (notBlank(cfg.get("token")) && notBlank(to)) {
                            sendLine(cfg.get("token"), to, message);
                        }
                    }
                    case TELEGRAM -> {
                        if (notBlank(cfg.get("botToken")) && notBlank(cfg.get("chatId"))) {
                            sendTelegram(cfg.get("botToken"), cfg.get("chatId"), message);
                        }
                    }
                    case DISCORD -> {
                        String discordId = recipient != null ? recipient.getDiscordUserId() : null;
                        if (notBlank(cfg.get("botToken")) && notBlank(discordId)) {
                            sendDiscordDm(cfg.get("botToken"), discordId, message);
                        } else if (notBlank(cfg.get("webhookUrl"))) {
                            sendDiscord(cfg.get("webhookUrl"), message);
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("ส่งแจ้งเตือนช่องทาง {} ไม่สำเร็จ: {}", s.getChannel(), ex.getMessage());
            }
        }
    }

    /** ส่งข้อความทดสอบไปช่องทางเดียว — throw เมื่อตั้งค่าไม่ครบ เพื่อให้ผู้ดูแลเห็นข้อผิดพลาด */
    public void sendTest(NotificationChannel channel, Map<String, String> cfg, String to, String message) {
        cfg = cfg == null ? Map.of() : cfg;
        String msg = notBlank(message) ? message : "ทดสอบการแจ้งเตือนจากระบบ Change Request";
        switch (channel) {
            case EMAIL -> {
                String addr = firstNonBlank(to, cfg.get("to"));
                if (!notBlank(addr)) throw new IllegalArgumentException("ต้องระบุอีเมลปลายทางสำหรับทดสอบ");
                sendEmail(cfg, addr, msg);
            }
            case LINE -> {
                String target = firstNonBlank(to, cfg.get("to"));
                if (!notBlank(target)) throw new IllegalArgumentException("ต้องระบุ LINE userId/groupId ปลายทางสำหรับทดสอบ");
                sendLine(cfg.get("token"), target, msg);
            }
            case TELEGRAM -> {
                String chat = firstNonBlank(to, cfg.get("chatId"));
                if (!notBlank(chat)) throw new IllegalArgumentException("ต้องระบุ chatId ปลายทางสำหรับทดสอบ");
                sendTelegram(cfg.get("botToken"), chat, msg);
            }
            case DISCORD -> {
                String target = firstNonBlank(to, cfg.get("to"));
                if (notBlank(cfg.get("botToken")) && notBlank(target)) {
                    sendDiscordDm(cfg.get("botToken"), target, msg);
                } else {
                    sendDiscord(cfg.get("webhookUrl"), msg);
                }
            }
        }
    }

    /* ---------------- senders ---------------- */

    private void sendEmail(Map<String, String> cfg, String to, String message) {
        String host = cfg.get("host");
        if (!notBlank(host)) throw new IllegalArgumentException("ยังไม่ได้ตั้งค่า SMTP host");
        int port = parseInt(cfg.get("port"), 587);

        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        String username = trimToNull(cfg.get("username"));
        String password = trimToNull(cfg.get("password"));
        if (username != null) sender.setUsername(username);
        if (password != null) sender.setPassword(password);

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", username != null ? "true" : "false");
        props.put("mail.smtp.connectiontimeout", "5000");
        props.put("mail.smtp.timeout", "8000");
        props.put("mail.smtp.writetimeout", "8000");
        boolean ssl = port == 465;
        if (ssl) {
            props.put("mail.smtp.ssl.enable", "true");
        } else {
            boolean tls = !"false".equalsIgnoreCase(cfg.getOrDefault("tls", "true"));
            props.put("mail.smtp.starttls.enable", tls ? "true" : "false");
        }

        String from = firstNonBlank(cfg.get("from"), username);
        SimpleMailMessage mail = new SimpleMailMessage();
        if (from != null) mail.setFrom(from);
        mail.setTo(to);
        mail.setSubject("แจ้งเตือนจากระบบ Change Request");
        mail.setText(message);
        sender.send(mail);
    }

    private void sendLine(String token, String to, String message) {
        if (!notBlank(token)) throw new IllegalArgumentException("ยังไม่ได้ตั้งค่า LINE channel access token");
        http().post().uri(LINE_PUSH_URI)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("to", to, "messages", List.of(Map.of("type", "text", "text", message))))
                .retrieve()
                .toBodilessEntity();
    }

    private void sendTelegram(String botToken, String chatId, String message) {
        if (!notBlank(botToken)) throw new IllegalArgumentException("ยังไม่ได้ตั้งค่า Telegram bot token");
        String uri = "https://api.telegram.org/bot" + botToken.trim() + "/sendMessage";
        http().post().uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("chat_id", chatId, "text", message, "disable_web_page_preview", true))
                .retrieve()
                .toBodilessEntity();
    }

    private void sendDiscord(String webhookUrl, String message) {
        if (!notBlank(webhookUrl)) throw new IllegalArgumentException("ยังไม่ได้ตั้งค่า Discord webhook URL");
        http().post().uri(webhookUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("content", message))
                .retrieve()
                .toBodilessEntity();
    }

    /** ส่ง Discord DM รายคนผ่านบอท (Bot Token + Discord User ID ของผู้รับ) */
    private void sendDiscordDm(String botToken, String userId, String message) {
        if (!notBlank(botToken)) throw new IllegalArgumentException("ยังไม่ได้ตั้งค่า Discord bot token");
        if (!notBlank(userId)) throw new IllegalArgumentException("ผู้รับยังไม่มี Discord User ID");
        String auth = "Bot " + botToken.trim();
        @SuppressWarnings("unchecked")
        Map<String, Object> ch = http().post().uri("https://discord.com/api/v10/users/@me/channels")
                .header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("recipient_id", userId.trim()))
                .retrieve()
                .body(Map.class);
        Object channelId = ch == null ? null : ch.get("id");
        if (channelId == null) throw new IllegalStateException("สร้าง DM channel กับผู้รับไม่สำเร็จ");
        http().post().uri("https://discord.com/api/v10/channels/" + channelId + "/messages")
                .header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("content", message))
                .retrieve()
                .toBodilessEntity();
    }

    /* ---------------- helpers ---------------- */

    /** config เก็บเป็น query-string (key=value คั่นด้วย &, URL-encoded) — ไม่พึ่ง JSON library */
    public Map<String, String> parse(String encoded) {
        Map<String, String> m = new LinkedHashMap<>();
        if (encoded == null || encoded.isBlank()) {
            return m;
        }
        for (String pair : encoded.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int i = pair.indexOf('=');
            String k = i >= 0 ? pair.substring(0, i) : pair;
            String v = i >= 0 ? pair.substring(i + 1) : "";
            try {
                m.put(java.net.URLDecoder.decode(k, java.nio.charset.StandardCharsets.UTF_8),
                        java.net.URLDecoder.decode(v, java.nio.charset.StandardCharsets.UTF_8));
            } catch (Exception ex) {
                m.put(k, v);
            }
        }
        return m;
    }

    /** serialize config map เป็น query-string สำหรับเก็บลง DB */
    public static String serialize(Map<String, String> config) {
        if (config == null || config.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : config.entrySet()) {
            if (e.getKey() == null || e.getKey().isBlank()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(java.net.URLEncoder.encode(e.getKey(), java.nio.charset.StandardCharsets.UTF_8))
                    .append('=')
                    .append(java.net.URLEncoder.encode(e.getValue() == null ? "" : e.getValue(),
                            java.nio.charset.StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    private RestClient http() {
        if (http == null) {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofSeconds(4));
            factory.setReadTimeout(Duration.ofSeconds(8));
            http = RestClient.builder().requestFactory(factory).build();
        }
        return http;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static String trimToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private static String firstNonBlank(String a, String b) {
        return notBlank(a) ? a.trim() : (notBlank(b) ? b.trim() : null);
    }

    private static int parseInt(String s, int def) {
        try {
            return (s == null || s.isBlank()) ? def : Integer.parseInt(s.trim());
        } catch (Exception ex) {
            return def;
        }
    }
}
