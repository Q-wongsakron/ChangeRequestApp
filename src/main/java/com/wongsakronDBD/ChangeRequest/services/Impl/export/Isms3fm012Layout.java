package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import java.util.List;

/**
 * พิกัดของแบบฟอร์ม ISMS-3FM-012 [Standard Change] 2568-V1.0 (A4 แนวนอน 841.92 x 595.32 pt)
 *
 * สกัดจากไฟล์ฟอร์มต้นฉบับโดยตรง:
 *  - Text y = ระยะจากขอบบนถึง baseline ของเส้นขีดช่องนั้น (ตัวหนังสือที่เติมจะนั่งบนเส้นพอดี)
 *  - Text x = จุดเริ่มเส้นขีด (underscore) , w = ความกว้างเส้นขีด
 *  - Box = มุมล่างซ้ายของกล่องติ๊ก (พิกัดจากล่าง) + ขนาด 7.9 x 7.9
 *  - Slot = หนึ่งเส้นขีดยาว (x เริ่ม, baseline, ขอบขวา)
 *  - ColLine = เส้นลงชื่อ (ซ้าย, baseline, ขวา) สำหรับวางรูปลายเซ็นกึ่งกลาง
 */
public final class Isms3fm012Layout {

    private Isms3fm012Layout() {
    }

    public static final float PAGE_WIDTH = 841.92f;
    public static final float PAGE_HEIGHT = 595.32f;
    public static final float LINE_HEIGHT = 15.9f;

    public record Text(float x, float y, float w) {
    }

    /** กล่องติ๊ก: มุมล่างซ้าย + ขนาด (พิกัดจากล่าง) */
    public record Box(float x, float y, float w, float h) {
    }

    /** บรรทัดยาว: x ซ้าย, baseline (จากบน), ขอบขวา */
    public record Slot(float x, float y, float right) {
    }

    private static Text t(float x, float y, float w) {
        return new Text(x, y, w);
    }

    private static Box box(float xTop, float yTop) {
        // รับพิกัดจากบน แล้วแปลงเป็นมุมล่างซ้าย (พิกัดจากล่าง) ขนาด 7.9
        float s = 7.9f;
        return new Box(xTop, PAGE_HEIGHT - yTop - s, s, s);
    }

    private static Slot slot(float x, float y, float right) {
        return new Slot(x, y, right);
    }

    /* ===================== คอลัมน์ซ้าย: แบบบันทึกการเปลี่ยนแปลง ===================== */
    public static final class Left {
        private Left() {}

        public static final Text CHANGE_ID = t(72.9f, 110f, 93f);
        public static final Text DATE      = t(190.0f, 110f, 73f);
        public static final Text INCIDENT  = t(346.8f, 110f, 64f);

        public static final Text NAME       = t(56.6f, 126f, 105f);
        public static final Text POSITION   = t(203.2f, 126f, 84f);
        public static final Text DEPARTMENT = t(327.9f, 126f, 79f);
        public static final Text TOPIC      = t(110.9f, 142f, 300f);

        // ขั้นตอนแนวทางการดำเนินการ (6 บรรทัด)
        public static final List<Slot> STEPS = List.of(
                slot(46.9f, 192f, 411.4f), slot(46.9f, 207.9f, 411.4f), slot(46.9f, 223.8f, 411.4f),
                slot(46.9f, 239.7f, 411.4f), slot(46.9f, 255.6f, 411.4f), slot(46.9f, 271f, 411.4f));

        // ผลการดำเนินงาน (7 บรรทัด)
        public static final List<Slot> RESULT = List.of(
                slot(46.9f, 304f, 411.4f), slot(46.9f, 320f, 411.4f), slot(46.9f, 336f, 411.4f),
                slot(46.9f, 352f, 411.4f), slot(46.9f, 367.7f, 411.4f), slot(46.9f, 383.6f, 411.4f),
                slot(46.9f, 399.5f, 411.4f));

        public static final Box TEST_PASS = box(116.1f, 409.7f);
        public static final Box TEST_FAIL = box(114.8f, 425.6f);
        public static final Text TEST_FAIL_REASON = t(198.0f, 432f, 212f);
        public static final Text TESTER = t(147.1f, 448f, 265f);

        // ลงชื่อผู้ดำเนินการเปลี่ยนแปลง / ผู้ดูแลระบบ
        public static final Slot SIGN_OP  = slot(56.6f, 485f, 204.4f);
        public static final Slot SIGN_ACK = slot(251.7f, 485f, 404.4f);
        public static final Slot SIGN_OP_NAME  = slot(59.4f, 501f, 202.2f);
        public static final Slot SIGN_ACK_NAME = slot(251.7f, 501f, 404.4f);
        public static final Text SIGN_OP_DATE_D = t(68.6f, 533f, 24.6f);
        public static final Text SIGN_OP_DATE_M = t(97.1f, 533f, 54f);
        public static final Text SIGN_OP_DATE_Y = t(155.1f, 533f, 24.6f);
        public static final Text SIGN_ACK_DATE_D = t(269.3f, 533f, 24.6f);
        public static final Text SIGN_ACK_DATE_M = t(297.7f, 533f, 54f);
        public static final Text SIGN_ACK_DATE_Y = t(355.7f, 533f, 24.6f);
    }

    /* ===================== คอลัมน์ขวา: แบบบันทึกแผนกู้คืนระบบ ===================== */
    public static final class Right {
        private Right() {}

        public static final List<Slot> REASON = List.of(
                slot(457.1f, 127f, 821.7f), slot(457.1f, 143f, 821.7f), slot(457.1f, 159f, 821.7f),
                slot(457.1f, 175f, 821.7f), slot(457.1f, 191f, 821.7f));

        public static final List<Slot> STEPS = List.of(
                slot(457.1f, 224f, 821.7f), slot(457.1f, 240f, 821.7f), slot(457.1f, 256f, 821.7f),
                slot(457.1f, 272f, 821.7f), slot(457.1f, 288f, 821.7f));

        public static final List<Slot> RESULT = List.of(
                slot(457.1f, 321f, 821.7f), slot(457.1f, 337f, 821.7f), slot(457.1f, 353f, 821.7f),
                slot(457.1f, 369f, 821.7f), slot(457.1f, 385f, 821.7f), slot(457.1f, 401f, 821.7f));

        public static final Box TEST_PASS = box(526.4f, 410.5f);
        public static final Box TEST_FAIL = box(525.0f, 426.3f);
        public static final Text TEST_FAIL_REASON = t(608.3f, 433f, 212f);
        public static final Text TESTER = t(557.3f, 449f, 266f);

        public static final Slot SIGN_OP  = slot(469.2f, 486f, 617.1f);
        public static final Slot SIGN_ACK = slot(664.4f, 486f, 817.1f);
        public static final Slot SIGN_OP_NAME  = slot(472.1f, 502f, 614.9f);
        public static final Slot SIGN_ACK_NAME = slot(663.8f, 502f, 816.5f);
        public static final Text SIGN_OP_DATE_D = t(481.3f, 533f, 24.6f);
        public static final Text SIGN_OP_DATE_M = t(509.7f, 533f, 54f);
        public static final Text SIGN_OP_DATE_Y = t(567.7f, 533f, 24.6f);
        public static final Text SIGN_ACK_DATE_D = t(682.0f, 533f, 24.6f);
        public static final Text SIGN_ACK_DATE_M = t(710.4f, 533f, 54f);
        public static final Text SIGN_ACK_DATE_Y = t(768.4f, 533f, 24.6f);

        // ข้อความ "ไม่มีการกู้คืนระบบในรอบนี้" — วางบนบรรทัดสุดท้ายของ section
        // "ขั้นตอนแนวทางการดำเนินการกู้คืนระบบ" (y=288) เพื่อไม่ทับหัวข้อ "ผลการดำเนินงานกู้คืนระบบ" (y=305)
        public static final float NOTE_X = 439f;
        public static final float NOTE_RIGHT = 822f;
        public static final float NOTE_Y = 288f;
    }
}
