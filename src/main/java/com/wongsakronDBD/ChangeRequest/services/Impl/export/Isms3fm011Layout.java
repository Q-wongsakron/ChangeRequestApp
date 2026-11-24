package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import java.util.ArrayList;
import java.util.List;

/**
 * พิกัดของแบบฟอร์ม ISMS-3FM-011 [Change Request-ก] 2563-V1.0
 *
 * ค่าทุกตัวสกัดจาก "ไฟล์ PDF ต้นฉบับ" (A4 = 595.32 x 841.92 pt) โดยตรง:
 *  - y ของข้อความ = ระยะจากขอบบนถึง baseline ของบรรทัดฟอร์มนั้น (ตัวหนังสือที่เติมจะนั่งบนเส้นขีดพอดี)
 *  - x ของข้อความ = จุดเริ่มต้นของเส้นขีด (underscore) ของช่องนั้น
 *  - w = ความกว้างของเส้นขีด (ใช้ย่อฟอนต์/จัดกึ่งกลาง/ตัดข้อความไม่ให้ล้นช่อง)
 *  - Box = มุมล่างซ้ายของกล่องติ๊ก (พิกัดจากล่าง) + ขนาด 7.9 x 7.9
 *  - Slot = บรรทัดเขียนข้อความยาว (x เริ่ม, baseline, ขอบขวา) ตรงกับเส้นขีดแต่ละเส้นของฟอร์มจริง
 */
public final class Isms3fm011Layout {

    private Isms3fm011Layout() {
    }

    public static final float PAGE_WIDTH = 595.32f;
    public static final float PAGE_HEIGHT = 841.92f;
    public static final float LINE_HEIGHT = 15.83f;

    /** ตำแหน่งข้อความ: x = ซ้าย, y = ระยะจากขอบบนถึง baseline, w = ความกว้างช่อง (0 = ไม่จำกัด) */
    public record Text(float x, float y, float w) {
        public Text(float x, float y) {
            this(x, y, 0f);
        }
    }

    /** กล่องติ๊ก: มุมล่างซ้าย + ขนาด (พิกัดจากล่าง) */
    public record Box(float x, float y, float w, float h) {
    }

    /** หนึ่งบรรทัดสำหรับข้อความยาว */
    public record Slot(float x, float y, float right) {
        public float width() {
            return right - x;
        }
    }

    /** ชุดช่องของการทดสอบ 1 แถว (เจ้าของระบบ / ผู้ใช้ / Security) */
    public record TestRow(Box used, Box unused, Box pass, Box fail, Box none, Box cond,
                          Text tester, List<Slot> condLines,
                          Text dateD, Text dateM, Text dateY) {
    }

    private static Box box(float x, float y) {
        return new Box(x, y, 7.9f, 7.9f);
    }

    private static Text t(float x, float y, float w) {
        return new Text(x, y, w);
    }

    /** สร้างบรรทัดจากรายการ baseline */
    private static List<Slot> rows(float x, float right, float... baselines) {
        List<Slot> list = new ArrayList<>();
        for (float b : baselines) list.add(new Slot(x, b, right));
        return List.copyOf(list);
    }

    /* ============================ PAGE 1 (ส่วน ก.) ============================ */
    public static final class P1 {
        private P1() {}
        public static final Text CHANGE_ID      = t(95.4f, 171.4f, 170f);
        public static final Text INCIDENT_ID    = t(377.8f, 171.4f, 170f);
        public static final Text REQ_NAME       = t(87.9f, 227.8f, 150f);
        public static final Text REQ_POSITION   = t(81.1f, 261.0f, 155f);
        public static final Text SYSTEM_NAME    = t(302.1f, 261.0f, 234f);
        public static final Text REQ_PHONE      = t(68.8f, 291.5f, 165f);
        public static final Text REQ_DEPARTMENT = t(351.0f, 291.5f, 185f);
        public static final Text REQ_EMAIL      = t(75.3f, 320.2f, 160f);
        public static final Text EXPECT_DAY     = t(403.4f, 320.2f, 24.6f);
        public static final Text EXPECT_MONTH   = t(431.8f, 320.2f, 54.2f);
        public static final Text EXPECT_YEAR    = t(489.9f, 320.2f, 49.3f);

        /**
         * "รายละเอียดที่ต้องการให้มีการเปลี่ยนแปลง (พร้อมด้วยเหตุผล) :"
         * บรรทัดแรกคือบรรทัดหัวข้อเอง (เริ่มต่อจากเครื่องหมาย ":" ที่ x≈277) แล้วตามด้วยเส้นขีดอีก 18 เส้น = 19 บรรทัด
         */
        public static final List<Slot> DETAILS;
        static {
            List<Slot> l = new ArrayList<>();
            l.add(new Slot(277.5f, 342.4f, 546f));
            l.addAll(rows(46f, 546f,
                    358.2f, 374.0f, 389.8f, 405.6f, 421.5f, 437.3f, 453.2f, 468.9f, 484.7f,
                    500.6f, 516.4f, 532.3f, 548.1f, 563.8f, 579.7f, 595.5f, 611.3f, 627.2f));
            DETAILS = List.copyOf(l);
        }

        public static final Text SIGN_REQ_NAME        = t(108.1f, 696.8f, 152.7f);
        public static final Text SIGN_REQ_NAME_PAREN  = t(113.4f, 712.7f, 142.9f);
        public static final Text SIGN_REQ_DATE_D      = t(86.7f, 744.3f, 24.6f);
        public static final Text SIGN_REQ_DATE_M      = t(115.1f, 744.3f, 24.6f);
        public static final Text SIGN_REQ_DATE_Y      = t(143.5f, 744.3f, 24.7f);
        public static final Text SIGN_REQ_TIME        = t(194.6f, 744.3f, 64f);

        // ช่องผู้อนุมัติคำร้อง (กรณีผู้ร้องเป็นบุคคลภายนอก)
        public static final Text SIGN_APPROVER_NAME       = t(369.9f, 696.8f, 152.6f);
        public static final Text SIGN_APPROVER_NAME_PAREN = t(369.9f, 712.7f, 152.8f);
        public static final Text SIGN_APPROVER_POSITION   = t(368.7f, 728.5f, 152.7f);
        public static final Text SIGN_APPROVER_DATE_D     = t(348.1f, 744.3f, 24.6f);
        public static final Text SIGN_APPROVER_DATE_M     = t(376.5f, 744.3f, 24.6f);
        public static final Text SIGN_APPROVER_DATE_Y     = t(404.9f, 744.3f, 24.7f);
        public static final Text SIGN_APPROVER_TIME       = t(456.0f, 744.3f, 64f);

        public static final Box URGENT     = box(339.7f, 613.1f);
        public static final Box NON_URGENT = box(422.7f, 613.1f);
    }

    /* ============================ PAGE 2 (ส่วน ข.) ============================ */
    public static final class P2 {
        private P2() {}
        // เส้นขีดจริงของฟอร์ม: 4 / 7 / 5 บรรทัด
        public static final List<Slot> AFFECTED   = rows(46f, 546f, 243.1f, 259.0f, 274.7f, 290.6f);
        public static final List<Slot> RISKS      = rows(46f, 546f, 322.2f, 338.1f, 353.9f, 369.6f, 385.5f, 401.3f, 417.2f);
        public static final List<Slot> MITIGATION = rows(46f, 546f, 448.8f, 464.6f, 480.4f, 496.3f, 512.1f);

        public static final Text OTHER_TEXT = t(74.8f, 598.4f, 278f);
        /** ฟอร์มมีแค่ "สูง/กลาง" — ถ้าเป็น "ต่ำ" เขียนต่อท้ายคำว่า "กลาง" */
        public static final Text IMPACT_LOW_TEXT = t(264.0f, 621.1f, 30f);

        public static final Text SIGN_SO_NAME       = t(137.5f, 688.4f, 143f);
        public static final Text SIGN_SO_NAME_PAREN = t(136.8f, 704.1f, 143f);
        public static final Text SIGN_SO_POSITION   = t(138.3f, 720.0f, 142.7f);
        public static final Text SIGN_SO_DATE_D     = t(179.2f, 759.6f, 24.6f);
        public static final Text SIGN_SO_DATE_M     = t(207.7f, 759.6f, 24.6f);
        public static final Text SIGN_SO_DATE_Y     = t(236.1f, 759.6f, 24.6f);

        public static final Text SIGN_CM_NAME       = t(364.3f, 688.4f, 142.9f);
        public static final Text SIGN_CM_NAME_PAREN = t(363.8f, 704.1f, 142.9f);
        public static final Text SIGN_CM_POSITION   = t(363.8f, 720.0f, 142.8f);
        public static final Text SIGN_CM_DATE_D     = t(403.8f, 759.6f, 24.6f);
        public static final Text SIGN_CM_DATE_M     = t(432.2f, 759.6f, 24.6f);
        public static final Text SIGN_CM_DATE_Y     = t(460.7f, 759.6f, 24.6f);

        public static final Box HARDWARE      = box(111.1f, 651.7f);
        public static final Box APPLICATION   = box(176.3f, 651.7f);
        public static final Box PLAN_CHANGE   = box(42.7f, 290.0f);
        public static final Box PLAN_BACKUP   = box(42.7f, 274.1f);
        public static final Box PLAN_ROLLBACK = box(42.7f, 258.3f);
        public static final Box PLAN_OTHER    = box(42.7f, 242.4f);   // กล่อง "อื่นๆ" (ของเดิมไม่มี)
        public static final Box IMPACT_HIGH   = box(156.0f, 219.8f);
        public static final Box IMPACT_MEDIUM = box(221.1f, 219.8f);
        public static final Box URGENT        = box(156.0f, 204.1f);
        public static final Box NON_URGENT    = box(221.0f, 204.1f);
        public static final Box TYPE_EMERGENCY = box(156.0f, 188.2f);
        public static final Box TYPE_MAJOR     = box(221.3f, 188.2f);
        public static final Box TYPE_MINOR     = box(263.9f, 188.2f);
    }

    /* ============================ PAGE 3 (ส่วน ค.) ============================ */
    public static final class P3 {
        private P3() {}
        // การจัดประชุมสรุปผล
        public static final Text MEET_DATE_D   = t(359.5f, 165.0f, 24.6f);
        public static final Text MEET_DATE_M   = t(387.9f, 165.0f, 24.6f);
        public static final Text MEET_DATE_Y   = t(416.4f, 165.0f, 24.6f);
        public static final Text MEET_TIME     = t(467.4f, 165.0f, 49.2f);
        public static final Text MEET_LOCATION = t(71.7f, 180.9f, 212f);
        public static final Text MEET_OTHER    = t(335.5f, 180.9f, 192f);

        // อนุมัติโดย Service Owner (คอลัมน์ซ้าย กว้างถึง x≈272)
        public static final Text APPROVER_NAME       = t(100.8f, 240.9f, 143f);
        public static final Text APPROVER_NAME_PAREN = t(101.4f, 256.7f, 142.9f);
        public static final Text APPROVER_POSITION   = t(103.1f, 272.4f, 137.8f);
        public static final Text APPROVER_DATE_D     = t(139.6f, 288.3f, 24.6f);
        public static final Text APPROVER_DATE_M     = t(168.0f, 288.3f, 24.6f);
        public static final Text APPROVER_DATE_Y     = t(196.5f, 288.3f, 24.6f);
        /** กรณีไม่อนุมัติ (ฟอร์มไม่มีช่อง) — เขียนในพื้นที่ว่างใต้วันที่ ภายในกรอบคอลัมน์ซ้าย */
        public static final List<Slot> REJECT_NOTE = rows(44f, 267f, 304.5f, 320.0f);

        // Assignee (คอลัมน์ขวา) สูงสุด 3 คน
        public static final Text ASSIGNEE1_NAME = t(337.9f, 228.7f, 152f);
        public static final Text ASSIGNEE1_DUTY = t(322.0f, 247.0f, 167f);
        public static final Text ASSIGNEE2_NAME = t(337.9f, 265.1f, 152f);
        public static final Text ASSIGNEE2_DUTY = t(322.0f, 283.4f, 167f);
        public static final Text ASSIGNEE3_NAME = t(337.9f, 301.5f, 152f);
        public static final Text ASSIGNEE3_DUTY = t(322.0f, 319.7f, 167f);
        public static final Text ASSIGNEE_MORE  = t(322.0f, 329.5f, 232f);

        // ผลการดำเนินงาน
        public static final Box SUCCESS = box(304.1f, 470.7f);
        public static final Box FAILED  = box(360.8f, 470.7f);
        /** "สาเหตุ: ____" แล้วต่อด้วยเส้นขีดยาวบรรทัดถัดไป (ในฟอร์ม 2 เส้นนี้คือสาเหตุต่อเนื่องกัน) */
        public static final List<Slot> FAIL_REASON = List.of(
                new Slot(442.6f, 370.1f, 534f),
                new Slot(303.1f, 386.0f, 546f));
        public static final Text RESULT_BY_NAME = t(102.9f, 386.4f, 93.6f);
        public static final Text RESULT_DATE_D  = t(213.2f, 386.4f, 19.7f);
        public static final Text RESULT_DATE_M  = t(236.7f, 386.4f, 19.7f);
        public static final Text RESULT_DATE_Y  = t(260.1f, 386.4f, 19.7f);

        // ทดสอบ 3 ชุด (เจ้าของระบบ / ผู้ใช้ / Security)
        public static final TestRow TEST_OWNER = new TestRow(
                box(207.1f, 438.1f), box(241.1f, 438.1f), box(304.1f, 438.1f),
                box(360.2f, 438.1f), box(419.2f, 438.1f), box(304.1f, 422.2f),
                t(129.9f, 419.1f, 137.7f),
                List.of(new Slot(387.8f, 418.6f, 538f), new Slot(303.1f, 434.4f, 542f)),
                t(171.6f, 435.4f, 24.6f), t(200.1f, 435.4f, 39.4f), t(243.3f, 435.4f, 24.6f));

        public static final TestRow TEST_USER = new TestRow(
                box(208.0f, 389.1f), box(242.1f, 389.1f), box(304.1f, 389.1f),
                box(360.2f, 389.1f), box(419.2f, 389.1f), box(304.1f, 373.3f),
                t(129.9f, 468.0f, 137.7f),
                List.of(new Slot(387.8f, 467.6f, 538f), new Slot(303.1f, 483.4f, 542f)),
                t(171.6f, 484.4f, 24.6f), t(200.1f, 484.4f, 39.4f), t(243.3f, 484.4f, 24.6f));

        public static final TestRow TEST_SECURITY = new TestRow(
                box(209.2f, 340.1f), box(243.2f, 340.1f), box(304.1f, 340.1f),
                box(360.2f, 340.1f), box(419.2f, 340.1f), box(304.1f, 324.3f),
                t(129.9f, 517.0f, 137.7f),
                List.of(new Slot(387.8f, 516.5f, 538f), new Slot(303.1f, 532.4f, 542f)),
                t(171.6f, 533.3f, 24.6f), t(200.1f, 533.3f, 39.4f), t(243.3f, 533.3f, 24.6f));

        // บันทึกผล/ข้อเสนอแนะ (6 เส้น)
        public static final List<Slot> RECORD = rows(46f, 541f, 565.5f, 581.3f, 597.2f, 612.9f, 628.8f, 644.6f);

        // เอกสารแนบ
        public static final Box ATTACH_EXEC = box(42.7f, 161.4f);
        public static final Box ATTACH_TEST = box(138.0f, 161.4f);

        // ลงนามผู้รับทราบ
        public static final Text ACK_NAME       = t(252.7f, 713.4f, 142.8f);
        public static final Text ACK_NAME_PAREN = t(253.1f, 729.2f, 143f);
        public static final Text ACK_POSITION   = t(257.3f, 745.1f, 138f);
        public static final Text ACK_DATE_D     = t(288.4f, 760.9f, 24.6f);
        public static final Text ACK_DATE_M     = t(316.9f, 760.9f, 24.6f);
        public static final Text ACK_DATE_Y     = t(345.3f, 760.9f, 24.6f);
    }
}