# บันทึกความคืบหน้าการพัฒนา (Development Changelog / Progress Log)

บันทึกขั้นตอนการพัฒนาของระบบ **DBD Change Request Management System** เรียงตามลำดับเวลา
รูปแบบอ้างอิง commit ใน git — ข้อมูลดึงจากประวัติ commit จริงของ repository

> อัปเดตล่าสุด: **22 ธ.ค. 2026** · สถานะ branch `main` = `a9fe3c6` (ตรงกับ `origin/main`)

---

## สถานะปัจจุบัน (สรุป)

| มิติ | สถานะ |
|---|---|
| โค้ด (local / GitHub `main`) | `a9fe3c6` — sync กับ `origin/main` แล้ว |
| Cloud Run (`change-request`) | image `:1.0` (rev `change-request-00020-h6z`) — **ล้าหลัง** ต้อง redeploy |
| VM (Ubuntu, เครือข่ายภายใน) | deploy ด้วย Docker Compose (ดู `deploy/`) |

---

## เฟสการพัฒนา (Development Phases)

### เฟส 0 — ตั้งต้นโปรเจกต์ (2026-10-27)
| Commit | รายละเอียด |
|---|---|
| `b27bacf` | Initial commit |
| `c8822e9` | `feat(auth): auth phase 1 complete` — เริ่มระบบยืนยันตัวตน |

### เฟส 1 — โมเดลข้อมูล & Repository (2026-10-28 → 10-29)
| Commit | รายละเอียด |
|---|---|
| `8a3dadf` | สร้าง enum entities |
| `faf54b9` | Change Request entities p1 |
| `77717e7` | สร้าง entities ครบ |
| `7051f31` | Repository ครบชุด |

### เฟส 2 — Core API (วงจรชีวิตคำร้อง) (2026-11-02 → 11-10)
| Commit | รายละเอียด |
|---|---|
| `0a736d3` | สร้าง Change Request (draft) |
| `bdf5a88` | classify (จัดประเภท) |
| `51ee55e` | Impact Analysis (วิเคราะห์ผลกระทบ) |
| `6534c3a` / `2121774` | Assign assignee (รองรับหลายผู้รับผิดชอบ) |
| `946ed14` | Approval (อนุมัติ) |
| `66bf8e3` | Execution result (ผลการดำเนินงาน/ทดสอบ) |
| `012c96f` | Close change request (ปิดคำร้อง) |
| `0e8fb28` | Acknowledge หลังปิด (ลงนามรับทราบ) |
| `25511f5` / `4ba6a5e` | แก้การตรวจสอบ role / owner / สิทธิ์การเข้าถึง |
| `7f6d454` | get my change requests |
| `b882b71` | Rollback endpoint |
| `fd04be0` | retry / close / attachment + ตั้งค่า CORS |

### เฟส 3 — Frontend (Thymeleaf) (2026-11-16)
| Commit | รายละเอียด |
|---|---|
| `b6a1dd6` | สร้าง frontend ด้วย Thymeleaf + debug backend |

### เฟส 4 — Audit / Export / Assignment / Monitoring / Seeders (2026-11-24)
| Commit | รายละเอียด |
|---|---|
| `5d20144` | export รายงาน audit, ผูก system-owner assignment, แก้ monitoring, seeders |

### เฟส 5 — เตรียม Deploy + Workflow/Notification (2026-12-03)
| Commit | รายละเอียด |
|---|---|
| `9cf1a71` / `97a203e` | Dockerfile + สคริปต์ deploy Google Cloud (Cloud Run + Cloud SQL) |
| `857483e` | CORS รองรับ origin ของ Cloud Run + honor `X-Forwarded-*` |
| `fd902db` | Seeder ชุดข้อมูล 24 เดือน (ครบ 4 flow, ค้าง 12 รายการ) |
| `2eee4c0` | เปลี่ยนหน้าแรกหลังล็อกอินตามบทบาท (admin / requester / others) |
| `81dd090` | แก้ seeder ให้ assignee ถูกผูกใน collection (notification ครบ) |
| `76e15c6` | พิมพ์ชื่อผู้ดำเนินการ/รับทราบในวงเล็บลายเซ็น ISMS-3FM-012 |
| `77e472d` | SUBMITTED แจ้งเฉพาะ System Owner; แจ้งเตือน ack/close ถูกขั้น; stepper ถึงขั้น ACK |

### เฟส 6 — Admin / Notifications / Hardening + UI fixes (2026-12-04)
| Commit | รายละเอียด |
|---|---|
| `7bc1b1f` | Admin แก้ข้อมูลผู้ใช้ได้ทุกฟิลด์ + รีเซ็ตรหัสผ่าน |
| `89e1202` | Admin ลบผู้ใช้ (มี guard: ตัวเอง / admin คนสุดท้าย / ข้อมูลอ้างอิง) |
| `8c22ad5` | ช่องทางแจ้งเตือนภายนอก (Email/LINE/Telegram/Discord) — เปิด/ปิด + token/test ผ่านหน้าผู้ดูแล |
| `6f6bd0b` | ปุ่ม primary next-step เด่น + ปุ่มรอง/อันตรายกระชับ |
| `6bfdacf` | แก้บั๊กชุดใหญ่ (XSS, print ไฟล์แนบ, guard resubmit/submit, CORS, วันที่ ack ใน PDF, rollback seq, stream leak, seed guard) |
| `c837df2` / `3581210` / `c70cb82` | Audit report chart: เทียบปีต่อปี (paired bars) + ป้ายค่า + headroom + ตัด watermark |
| `104f4a7` | 400 ที่เป็นมิตรกับ input ผิดพลาด + ลด log stack-trace ของ business error |
| `0c466a8` | assignee แก้ผลดำเนินการได้ขณะยังไม่ปิดคำร้อง |
| `9d7ef30` / `102028c` | แก้ flow stepper (Major/Emergency) ไม่เด้งกลับขั้น 1 · DRAFT แสดงขั้น 1 ถูกต้อง |
| `2b701f2` | modal execution-result เติมค่าล่าสุดที่บันทึกไว้ (รวม 3 บล็อกทดสอบ) |
| `ab6e69e` | sync assignee ตอน update (ลบคนที่ถูกถอดออก) |
| `a998232` / `6043e3e` | ให้ System Owner ลงนามรับทราบผลการปิดได้ + แจ้งเตือน SO เมื่อรอ ack |

### เฟส 7 — เอกสารระบบ (2026-12-08)
| Commit | รายละเอียด |
|---|---|
| `f4d0081` | README ละเอียด (features, architecture, workflows, roles, deploy) + `.env.example` |
| `4f02272` | ขยายฟอนต์รายงาน audit PDF ให้ตรง spec (THSarabunNew) |

### เฟส 8 — เอกสาร + Manual ในแอป (2026-12-18 → 12-21)
| Commit | รายละเอียด |
|---|---|
| `70c179d` | เพิ่ม SPEC/API spec, คู่มือผู้ใช้/แอดมิน, คู่มือ deploy บน VM (Docker Compose) |
| `2452af1` | ลบขยะ macOS (`__MACOSX`) ใน fonts + ignore |
| `3a9aa1a` | หน้า manual ผู้ใช้/แอดมินในแอป + ดาวน์โหลด PDF |
| `a9fe3c6` | เปิดให้แอดมินดาวน์โหลด SPEC / API-SPEC จากหน้า manual (HEAD ปัจจุบัน) |

### เฟส 9 — เอกสารขั้นการพัฒนา (2026-12-22)
- เพิ่ม [`Development-Guide.md`](Development-Guide.md) — คู่มือนักพัฒนา (รวม **ขั้นตอน deploy ลง VM** ฉบับเต็ม + **แก้โค้ดแล้ว redeploy** § 8.3 ทั้ง VM และ Cloud)
- เพิ่ม [`Changelog.md`](Changelog.md) — ไฟล์นี้ (บันทึกความคืบหน้า)
- redeploy Cloud Run เป็น HEAD (rev `change-request-00021-j4t`)

---

## งานค้าง / ถัดไป (Backlog)

- [ ] **Redeploy Cloud Run** ให้เป็น HEAD (`a9fe3c6`) — ปัจจุบัน image `:1.0` วันที่ 8 ธ.ค.
- [ ] **Deploy บน VM** ให้ตรง HEAD (ต้องเปิดเครื่อง VM + สิทธิ์ SSH)
- [ ] ทบทวน `DB_DDL_AUTO`: หลังสคีมาครบ เปลี่ยนจาก `update` เป็น `validate` (ดู `deploy/README.md`)
- [ ] พิจารณาความปลอดภัย: หลีกเลี่ยง `CLOUD_RUN_ALLOW_UNAUTH=true` และ least-privilege ของ service account (ดู [`System-Specification.md`](System-Specification.md) หัวข้อ Roadmap)
