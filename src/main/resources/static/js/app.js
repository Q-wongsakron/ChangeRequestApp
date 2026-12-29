/* =========================================================================
 * Digital Change Request — shared front-end helpers
 * Vanilla JS + JWT (stored in localStorage). Loaded on every page.
 * ========================================================================= */
(function () {
    "use strict";

    const TOKEN_KEY = "dcr_token";
    const API = "";
    const THEME_KEY = "dcr_theme";

    /* ---------------- Theme (light/dark) ---------------- */
    function applyTheme(theme) {
        document.documentElement.classList.toggle("dark", theme === "dark");
    }
    function initTheme() {
        const saved = localStorage.getItem(THEME_KEY);
        if (saved) { applyTheme(saved); }
        else if (window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches) { applyTheme("dark"); }
        document.querySelectorAll("[data-theme-toggle]").forEach(function (b) {
            b.addEventListener("click", function () {
                const dark = document.documentElement.classList.toggle("dark");
                localStorage.setItem(THEME_KEY, dark ? "dark" : "light");
            });
        });
    }

    /* ---------------- Auth / token ---------------- */
    function getToken() {
        return localStorage.getItem(TOKEN_KEY);
    }
    function setToken(token) {
        localStorage.setItem(TOKEN_KEY, token);
    }
    function clearToken() {
        localStorage.removeItem(TOKEN_KEY);
    }
    function logout() {
        clearToken();
        window.location.href = "/login";
    }

    /* ---------------- fetch wrapper ---------------- */
    async function api(path, options = {}) {
        const opts = { method: options.method || "GET", headers: {} };
        const token = getToken();
        if (token) opts.headers["Authorization"] = "Bearer " + token;

        if (options.body instanceof FormData) {
            opts.body = options.body;
        } else if (options.body !== undefined) {
            opts.headers["Content-Type"] = "application/json";
            opts.body = JSON.stringify(options.body);
        }

        const res = await fetch(API + path, opts);

        if (res.status === 401) {
            clearToken();
            window.location.href = "/login";
            throw new Error("เซสชันหมดอายุ กรุณาเข้าสู่ระบบใหม่");
        }

        let payload = null;
        const text = await res.text();
        if (text) {
            try { payload = JSON.parse(text); } catch (e) { payload = text; }
        }

        if (!res.ok) {
            throw new Error(extractError(payload, res.status));
        }
        return payload;
    }

    function extractError(payload, status) {
        if (payload && typeof payload === "object") {
            if (payload.message) return payload.message;
            const values = Object.values(payload);
            if (values.length) return values.join("\n");
        }
        if (typeof payload === "string" && payload.trim()) return payload;
        if (status === 403) return "คุณไม่มีสิทธิ์ดำเนินการนี้";
        return "เกิดข้อผิดพลาดในการเชื่อมต่อ (" + status + ")";
    }

    /* ---------------- file access (แนบ JWT ไปด้วย เพราะลิงก์ตรงส่ง header ไม่ได้) ---------------- */
    async function fetchBlobUrl(path) {
        const token = getToken();
        const res = await fetch(API + path, { headers: token ? { Authorization: "Bearer " + token } : {} });
        if (res.status === 401) { throw new Error("เซสชันหมดอายุ กรุณาเข้าสู่ระบบใหม่"); }
        if (res.status === 403) { throw new Error("คุณไม่มีสิทธิ์เข้าถึงไฟล์นี้"); }
        if (!res.ok) {
            let msg = "ไม่สามารถเปิดไฟล์ได้ (" + res.status + ")";
            try {
                const ct = res.headers.get("content-type") || "";
                if (ct.indexOf("json") !== -1) {
                    const body = await res.json();
                    if (body && body.message) { msg = body.message; }
                }
            } catch (e) { /* ignore */ }
            throw new Error(msg);
        }
        return URL.createObjectURL(await res.blob());
    }

    async function openFile(path) {
        // เปิดหน้าต่างทันทีเพื่อรักษา user gesture (กัน popup blocker) แล้วค่อยใส่ URL ทีหลัง
        const win = window.open("", "_blank");
        try {
            const url = await fetchBlobUrl(path);
            if (win) { win.location.href = url; } else { window.location.href = url; }
            setTimeout(function () { URL.revokeObjectURL(url); }, 60000);
        } catch (err) {
            if (win) { win.close(); }
            toast(err.message, "error");
        }
    }

    async function downloadFile(path, name) {
        try {
            const url = await fetchBlobUrl(path);
            const a = document.createElement("a");
            a.href = url;
            a.download = name || "download";
            document.body.appendChild(a);
            a.click();
            a.remove();
            setTimeout(function () { URL.revokeObjectURL(url); }, 10000);
        } catch (err) { toast(err.message, "error"); }
    }

    function loadThumb(img, path) {
        fetchBlobUrl(path).then(function (url) { img.src = url; }).catch(function () { });
    }

    /* ---------------- current user ---------------- */    let mePromise = null;
    function getMe() {
        if (!mePromise) mePromise = api("/users/me");
        return mePromise;
    }
    function hasRole(me, role) {
        return !!me && Array.isArray(me.roles) && me.roles.indexOf(role) !== -1;
    }

    /* ---------------- role / status metadata ---------------- */
    const ROLE_LABELS = {
        REQUESTER: "Requester",
        SYSTEM_OWNER: "System Owner",
        CHANGE_MANAGER: "Change Manager",
        SERVICE_OWNER: "Service Owner",
        CAB: "CAB",
        ASSIGNEE: "Assignee",
        ADMIN: "Admin"
    };
    function roleLabel(role) {
        return ROLE_LABELS[role] || role;
    }

    const STATUS_META = {
        DRAFT:            { label: "ร่าง",                  badge: "bg-slate-100 text-slate-600 dark:bg-slate-700/60 dark:text-slate-200",   dot: "bg-slate-400" },
        SUBMITTED:        { label: "พิจารณารับคำร้อง",       badge: "bg-blue-50 text-blue-700 dark:bg-blue-900/40 dark:text-blue-200",      dot: "bg-blue-500" },
        SCREENING:        { label: "วิเคราะห์ผลกระทบ & จัดระดับ", badge: "bg-amber-50 text-amber-700 dark:bg-amber-900/40 dark:text-amber-200",    dot: "bg-amber-500" },
        PENDING_REVIEW:   { label: "รอทบทวนผลวิเคราะห์",     badge: "bg-orange-50 text-orange-700 dark:bg-orange-900/40 dark:text-orange-200",  dot: "bg-orange-500" },
        PENDING_APPROVAL: { label: "รอการอนุมัติ",            badge: "bg-brand-100 text-brand-700 dark:bg-brand-900/40 dark:text-brand-200",   dot: "bg-brand-600" },
        APPROVED:         { label: "อนุมัติแล้ว",            badge: "bg-emerald-50 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-200",dot: "bg-emerald-500" },
        IN_PROGRESS:      { label: "กำลังดำเนินการ",         badge: "bg-violet-100 text-violet-700 dark:bg-violet-900/40 dark:text-violet-200", dot: "bg-violet-500" },
        EXECUTION_FAILED: { label: "ดำเนินการไม่สำเร็จ",      badge: "bg-orange-50 text-orange-700 dark:bg-orange-900/40 dark:text-orange-200",  dot: "bg-orange-500" },
        MONITORING:       { label: "เฝ้าระวังผลกระทบ",         badge: "bg-cyan-50 text-cyan-700 dark:bg-cyan-900/40 dark:text-cyan-200",      dot: "bg-cyan-500" },
        CLOSED_SUCCESS:   { label: "ปิดคำขอสำเร็จ",          badge: "bg-emerald-100 text-emerald-800 dark:bg-emerald-900/50 dark:text-emerald-200",dot: "bg-emerald-600" },
        CLOSED_FAILED:    { label: "ยุติโดยไม่สำเร็จ",         badge: "bg-rose-100 text-rose-700 dark:bg-rose-900/40 dark:text-rose-200",     dot: "bg-rose-600" },
        ACKNOWLEDGED:     { label: "ลงนามรับทราบ",            badge: "bg-teal-50 text-teal-700 dark:bg-teal-900/40 dark:text-teal-200",       dot: "bg-teal-500" },
        REJECTED:         { label: "ไม่อนุมัติ",              badge: "bg-red-50 text-red-700 dark:bg-red-900/40 dark:text-red-200",        dot: "bg-red-500" },
        CANCELLED:        { label: "ยกเลิกแล้ว",             badge: "bg-slate-200 text-slate-600 dark:bg-slate-700 dark:text-slate-200",   dot: "bg-slate-500" },
        CAB_MEETING_SCHEDULED: { label: "กำหนดประชุม CAB", badge: "bg-indigo-50 text-indigo-700 dark:bg-indigo-900/40 dark:text-indigo-200", dot: "bg-indigo-500" },
        CAB_ANALYZING:    { label: "ประชุม CAB วิเคราะห์", badge: "bg-indigo-50 text-indigo-700 dark:bg-indigo-900/40 dark:text-indigo-200", dot: "bg-indigo-500" },
        PLAN_PREPARATION: { label: "จัดทำ/ปรับแผน", badge: "bg-orange-50 text-orange-700 dark:bg-orange-900/40 dark:text-orange-200", dot: "bg-orange-500" },
        CAB_REVIEW:       { label: "รอ CAB พิจารณาแผน", badge: "bg-brand-100 text-brand-700 dark:bg-brand-900/40 dark:text-brand-200", dot: "bg-brand-600" },
        IMPLEMENTING:     { label: "กำลังดำเนินการ (Major)", badge: "bg-violet-100 text-violet-700 dark:bg-violet-900/40 dark:text-violet-200", dot: "bg-violet-500" },
        ROLLED_BACK:      { label: "กู้คืนระบบแล้ว", badge: "bg-amber-50 text-amber-700 dark:bg-amber-900/40 dark:text-amber-200", dot: "bg-amber-500" },
        AWAITING_CAB_ACK: { label: "รอ CAB รับทราบผล", badge: "bg-teal-50 text-teal-700 dark:bg-teal-900/40 dark:text-teal-200", dot: "bg-teal-500" },
        EMERGENCY_ASSIGNED: { label: "กำหนดผู้รับผิดชอบ (Emergency)", badge: "bg-rose-50 text-rose-700 dark:bg-rose-900/40 dark:text-rose-200", dot: "bg-rose-500" },
        AWAITING_ACK:     { label: "รอลงนามรับทราบ", badge: "bg-teal-50 text-teal-700 dark:bg-teal-900/40 dark:text-teal-200", dot: "bg-teal-500" }
    };
    function statusMeta(status) {
        return STATUS_META[status] || { label: status || "—", badge: "bg-slate-100 text-slate-600 dark:bg-slate-700/60 dark:text-slate-200", dot: "bg-slate-400" };
    }
    function statusLabel(status) { return statusMeta(status).label; }

    const URGENCY_LABELS = { URGENT: "เร่งด่วน", NON_URGENT: "ไม่เร่งด่วน" };
    const CHANGE_TYPE_LABELS = { EMERGENCY: "Emergency", MAJOR: "Major", MINOR: "Minor", STANDARD: "Standard" };
    const IMPACT_LABELS = { HIGH: "สูง", MEDIUM: "ปานกลาง" };
    const TEST_RESULT_LABELS = { PASSED: "ผ่าน", FAILED: "ไม่ผ่าน", NOT_TESTED: "ไม่มีการทดสอบ", PASSED_WITH_CONDITIONS: "ผ่านแบบมีเงื่อนไข" };
    const DECISION_LABELS = { APPROVED: "อนุมัติ", REJECTED: "ไม่อนุมัติ" };

    const HAPPY_PATH = [
        { status: "DRAFT",            label: "ร่าง" },
        { status: "SUBMITTED",        label: "พิจารณารับคำร้อง" },
        { status: "SCREENING",        label: "วิเคราะห์ผลกระทบ & จัดระดับ" },
        { status: "PENDING_REVIEW",   label: "รอทบทวนผลวิเคราะห์" },
        { status: "PENDING_APPROVAL", label: "รอการอนุมัติ" },
        { status: "APPROVED",         label: "อนุมัติแล้ว" },
        { status: "MONITORING",       label: "เฝ้าระวังผลกระทบ" },
        { status: "CLOSED_SUCCESS",   label: "ปิดคำขอสำเร็จ" },
        { status: "ACKNOWLEDGED",     label: "ลงนามรับทราบ" }
    ];
    const BRANCH_STATUSES = ["REJECTED", "CANCELLED", "EXECUTION_FAILED", "IN_PROGRESS", "CLOSED_FAILED"];

    /* ---------------- formatting ---------------- */
    function escapeHtml(value) {
        if (value === null || value === undefined) return "";
        return String(value)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;").replace(/'/g, "&#39;");
    }
    function fmtDateTime(value) {
        if (!value) return "—";
        const d = new Date(value);
        if (isNaN(d)) return value;
        return d.toLocaleString("th-TH", { year: "numeric", month: "short", day: "numeric", hour: "2-digit", minute: "2-digit" });
    }
    function fmtDate(value) {
        if (!value) return "—";
        const d = new Date(value);
        if (isNaN(d)) return value;
        return d.toLocaleDateString("th-TH", { year: "numeric", month: "short", day: "numeric" });
    }

    /* ---------------- small HTML builders ---------------- */
    function statusPill(status) {
        const m = statusMeta(status);
        return '<span class="inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-semibold ' + m.badge + '">' +
            '<span class="h-1.5 w-1.5 rounded-full ' + m.dot + '"></span>' + escapeHtml(m.label) + '</span>';
    }
    function urgencyPill(urgency) {
        if (urgency === "URGENT") return '<span class="inline-flex rounded-full bg-rose-50 px-3 py-1 text-xs font-semibold text-rose-600 dark:bg-rose-900/40 dark:text-rose-200">เร่งด่วน</span>';
        if (urgency === "NON_URGENT") return '<span class="inline-flex rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-600 dark:bg-slate-800 dark:text-slate-300">ไม่เร่งด่วน</span>';
        return '<span class="inline-flex rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-500 dark:bg-slate-800 dark:text-slate-400">—</span>';
    }

    /* ---------------- shared builders (empty state / skeleton / chips) ---------------- */
    /** empty state ที่เป็นมิตร: ไอคอน + ข้อความ + คำใบ้ + ปุ่ม (ถ้ามี) */
    function emptyState(message, opts) {
        opts = opts || {};
        const icon = opts.icon || "📭";
        const hint = opts.hint ? '<p class="mt-1 text-xs text-slate-400">' + escapeHtml(opts.hint) + '</p>' : "";
        const action = (opts.actionLabel && opts.actionHref)
            ? '<a href="' + opts.actionHref + '" class="mt-4 inline-flex items-center gap-1.5 rounded-xl border border-brand-200 px-4 py-2 text-sm font-semibold text-brand-700 transition hover:bg-brand-50 dark:border-brand-800 dark:text-brand-300 dark:hover:bg-brand-900/30">' + escapeHtml(opts.actionLabel) + '</a>'
            : "";
        return '<div class="flex flex-col items-center justify-center rounded-2xl border border-dashed border-slate-200 px-6 py-12 text-center dark:border-slate-700">' +
            '<span class="dcr-empty-icon">' + icon + '</span>' +
            '<p class="mt-3 text-sm font-semibold text-slate-600 dark:text-slate-300">' + escapeHtml(message) + '</p>' +
            hint + action + '</div>';
    }

    /** แท่ง skeleton (shimmer) กำหนดขนาดผ่านคลาสได้ */
    function skeleton(cls) {
        return '<div class="skeleton ' + (cls || "h-16 w-full") + '"></div>';
    }

    /** skeleton การ์ดหลายใบ */
    function skeletonCards(n, cls) {
        let out = "";
        for (let i = 0; i < (n || 3); i++) out += '<div class="skeleton ' + (cls || "h-44 w-full") + '"></div>';
        return out;
    }

    /** chip กลางสำหรับจัดกลุ่ม tag/meta ให้อ่านง่าย */
    function metaChip(label, value) {
        return '<span class="inline-flex items-center gap-1 rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-600 dark:bg-slate-800 dark:text-slate-300">' +
            escapeHtml(label) + (value ? ': <span class="font-bold text-slate-700 dark:text-slate-100">' + escapeHtml(value) + '</span>' : "") + '</span>';
    }

    /** pill กลาง (พื้นอ่อน + ตัวอักษรเข้ม) สำหรับ tag ทั่วไป */
    function softPill(text, tone) {
        const tones = {
            brand: "bg-brand-50 text-brand-700 dark:bg-brand-900/30 dark:text-brand-200",
            amber: "bg-amber-50 text-amber-700 dark:bg-amber-900/30 dark:text-amber-200",
            rose: "bg-rose-50 text-rose-700 dark:bg-rose-900/30 dark:text-rose-200",
            emerald: "bg-emerald-50 text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-200",
            slate: "bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300"
        };
        return '<span class="inline-flex items-center rounded-full px-3 py-1 text-xs font-semibold ' + (tones[tone] || tones.slate) + '">' + escapeHtml(text) + '</span>';
    }

    /* ---------------- toast ---------------- */
    function toast(message, type = "info") {
        let host = document.getElementById("dcr-toast-host");
        if (!host) {
            host = document.createElement("div");
            host.id = "dcr-toast-host";
            host.className = "fixed bottom-5 right-5 z-[100] flex w-80 flex-col gap-2";
            document.body.appendChild(host);
        }
        const colors = {
            info: "border-brand-100 bg-white text-slate-700",
            success: "border-emerald-100 bg-white text-emerald-700",
            error: "border-rose-100 bg-white text-rose-700"
        };
        const icons = { info: "ℹ️", success: "✅", error: "⚠️" };
        const el = document.createElement("div");
        el.className = "flex items-start gap-2 rounded-2xl border px-4 py-3 text-sm font-medium shadow-card " + (colors[type] || colors.info);
        el.innerHTML = '<span>' + (icons[type] || "") + '</span><span class="flex-1 whitespace-pre-line">' + escapeHtml(message) + '</span>';
        host.appendChild(el);
        setTimeout(() => { el.style.transition = "opacity .3s"; el.style.opacity = "0"; setTimeout(() => el.remove(), 300); }, 4200);
    }

    /* ---------------- timeline (Step Wizard แบบที่ 2) ---------------- */
    function renderTimeline(container, status, history, opts) {
        if (!container) return;
        const reached = {};
        (history || []).forEach(h => {
            if (h && h.newStatus) reached[h.newStatus] = h.changedAt;
        });
        // ขั้น "ลงนามรับทราบ" เป็น pseudo-step (ไม่ได้เปลี่ยน ChangeStatus) — ใช้ acknowledgedAt จาก opts
        if (opts && opts.acknowledgedAt) {
            reached["ACKNOWLEDGED"] = opts.acknowledgedAt;
        }

        const idx = HAPPY_PATH.findIndex(s => s.status === status);
        const isBranch = BRANCH_STATUSES.indexOf(status) !== -1 || idx === -1;

        let html = '<div class="flex w-full min-w-[720px] items-start">';
        HAPPY_PATH.forEach((step, i) => {
            const isCurrent = !isBranch && i === idx;
            const isPassed = reached[step.status] !== undefined && !isCurrent;
            let circle, ring, label, when = reached[step.status];

            if (isCurrent) {
                circle = '<span class="flex h-10 w-10 items-center justify-center rounded-full bg-brand-gradient text-white animate-timeline-pulse">' +
                    '<svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="4"/></svg></span>';
                ring = "text-brand-700";
            } else if (isPassed) {
                circle = '<span class="flex h-10 w-10 items-center justify-center rounded-full bg-emerald-100 text-emerald-600">' +
                    '<svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6 9 17l-5-5"/></svg></span>';
                ring = "text-slate-600";
            } else {
                circle = '<span class="flex h-10 w-10 items-center justify-center rounded-full border-2 border-slate-200 bg-white text-slate-300">' +
                    '<span class="h-2 w-2 rounded-full bg-slate-200"></span></span>';
                ring = "text-slate-400";
            }

            label = '<p class="mt-2 max-w-[88px] text-center text-xs font-semibold ' + ring + '">' + escapeHtml(step.label) + '</p>';
            const whenHtml = (isPassed && when)
                ? '<p class="mt-0.5 text-center text-[10px] text-slate-400">' + escapeHtml(fmtDateTime(when)) + '</p>'
                : '<p class="mt-0.5 text-center text-[10px] text-transparent">-</p>';

            html += '<div class="flex flex-1 flex-col items-center px-1">' + circle + label + whenHtml + '</div>';

            if (i < HAPPY_PATH.length - 1) {
                const nextStatus = HAPPY_PATH[i + 1].status;
                const lineGreen = reached[nextStatus] !== undefined || isPassed;
                html += '<div class="mt-5 h-0.5 w-6 flex-none rounded-full ' + (lineGreen ? "bg-emerald-200" : "bg-slate-200") + '"></div>';
            }
        });
        html += '</div>';

        if (isBranch) {
            const m = statusMeta(status);
            html = '<div class="mb-4 inline-flex items-center gap-2 rounded-full px-3.5 py-1.5 text-sm font-semibold ' + m.badge + '">' +
                '<span class="h-2 w-2 rounded-full ' + m.dot + '"></span>สถานะปัจจุบัน: ' + escapeHtml(m.label) + '</div>' + html;
        }

        container.innerHTML = html;
    }

    /* ---------------- accordion ---------------- */
    function wireAccordion(root) {
        (root || document).querySelectorAll("[data-accordion]").forEach(card => {
            const header = card.querySelector("[data-accordion-header]");
            const bodyEl = card.querySelector("[data-accordion-body]");
            const chevron = card.querySelector("[data-accordion-chevron]");
            if (!header || !bodyEl) return;
            header.addEventListener("click", () => {
                const open = bodyEl.classList.toggle("hidden");
                if (chevron) chevron.style.transform = open ? "" : "rotate(180deg)";
            });
        });
    }

    /* ---------------- navigation ---------------- */
    function avatarInitials(name) {
        if (!name) return "?";
        const parts = name.trim().split(/\s+/);
        return (parts[0] ? parts[0][0] : "?").toUpperCase() + (parts[1] ? parts[1][0].toUpperCase() : "");
    }

    function initNav() {
        initTheme();
        if (!getToken()) { window.location.href = "/login"; return; }

        const btn = document.getElementById("nav-user-btn");
        const menu = document.getElementById("nav-user-menu");
        if (btn && menu) {
            btn.addEventListener("click", e => { e.stopPropagation(); closeNavMenus("nav-user-menu"); menu.classList.toggle("hidden"); });
            document.addEventListener("click", () => menu.classList.add("hidden"));
        }

        const mobileBtn = document.getElementById("nav-mobile-btn");
        const mobileMenu = document.getElementById("nav-mobile-menu");
        if (mobileBtn && mobileMenu) {
            mobileBtn.addEventListener("click", function (e) {
                e.stopPropagation();
                closeNavMenus("nav-mobile-menu");
                mobileMenu.classList.toggle("hidden");
            });
            document.addEventListener("click", function () { mobileMenu.classList.add("hidden"); });
        }
        wireDrawer();
        const out = document.getElementById("logout-btn");
        if (out) out.addEventListener("click", logout);

        initSheets();
        initNotifications();

        getMe().then(me => {
            const name = me.fullName || me.username || "ผู้ใช้งาน";
            const primaryRole = (me.roles && me.roles[0]) || "";
            setText("nav-user-name", name);
            setText("nav-user-role", roleLabel(primaryRole));
            setText("menu-user-name", name);
            setText("menu-user-email", me.email || me.username || "");
            setText("nav-user-avatar", avatarInitials(name));
            setText("nav-user-avatar-2", avatarInitials(name));

            const rolesHost = document.getElementById("menu-user-roles");
            if (rolesHost) {
                rolesHost.innerHTML = (me.roles || [])
                    .map(r => '<span class="rounded-full bg-brand-50 px-2.5 py-0.5 text-[11px] font-bold text-brand-700">' + escapeHtml(roleLabel(r)) + '</span>')
                    .join("");
            }

            const isAdmin = Array.isArray(me.roles) && me.roles.indexOf("ADMIN") !== -1;
            document.querySelectorAll("[data-admin-only]").forEach(function (el) {
                if (isAdmin) { el.classList.remove("hidden"); el.classList.add("flex"); }
                else { el.classList.add("hidden"); el.classList.remove("flex"); }
            });

            // แสดงเมื่อผู้ใช้มีบทบาทใดบทบาทหนึ่งใน data-role-any (คั่นด้วย comma)
            document.querySelectorAll("[data-role-any]").forEach(function (el) {
                const allowed = (el.getAttribute("data-role-any") || "").split(",").map(function (s) { return s.trim(); });
                const ok = Array.isArray(me.roles) && me.roles.some(function (r) { return allowed.indexOf(r) !== -1; });
                if (ok) { el.classList.remove("hidden"); el.classList.add("flex"); }
                else { el.classList.add("hidden"); el.classList.remove("flex"); }
            });

            // บังคับกรอกข้อมูลส่วนตัวเมื่อเข้าสู่ระบบครั้งแรก (โปรไฟล์ยังไม่ครบ: ตำแหน่ง/เบอร์/หน่วยงาน)
            const here = window.location.pathname;
            if (me.profileComplete === false && here !== "/profile" && here !== "/login") {
                window.location.href = "/profile?first=1";
                return;
            }

            document.dispatchEvent(new CustomEvent("dcr:me", { detail: me }));
        }).catch(() => { /* 401 handled by api() */ });
    }

    function setText(id, value) {
        const el = document.getElementById(id);
        if (el) el.textContent = value;
    }

    function closeNavMenus(except) {
        ["nav-user-menu", "nav-notif-menu", "nav-mobile-menu"].forEach(function (id) {
            if (id === except) return;
            const el = document.getElementById(id);
            if (el) el.classList.add("hidden");
        });
    }

    /* ---------------- hamburger drawer (จอเล็ก/แท็บเล็ต) ---------------- */
    function wireDrawer() {
        const hamburger = document.getElementById("nav-hamburger-btn");
        const drawer = document.getElementById("nav-drawer");
        if (!hamburger || !drawer) return;
        const backdrop = document.getElementById("nav-drawer-backdrop");
        let opened = false;

        function openDrawer() {
            opened = true;
            if (backdrop) backdrop.classList.remove("hidden");
            drawer.classList.remove("hidden");
            requestAnimationFrame(function () { drawer.classList.remove("-translate-x-full"); });
            hamburger.setAttribute("aria-expanded", "true");
        }
        function closeDrawer() {
            if (!opened) return;
            opened = false;
            drawer.classList.add("-translate-x-full");
            hamburger.setAttribute("aria-expanded", "false");
            setTimeout(function () {
                if (!opened) drawer.classList.add("hidden");
                if (backdrop) backdrop.classList.add("hidden");
            }, 200);
        }

        hamburger.addEventListener("click", function (e) { e.stopPropagation(); opened ? closeDrawer() : openDrawer(); });
        const closeBtn = document.getElementById("nav-drawer-close");
        if (closeBtn) closeBtn.addEventListener("click", closeDrawer);
        if (backdrop) backdrop.addEventListener("click", closeDrawer);
        document.addEventListener("keydown", function (e) { if (e.key === "Escape") closeDrawer(); });
        // ปิดอัตโนมัติเมื่อกดลิงก์ในเมนู
        drawer.querySelectorAll("a").forEach(function (a) { a.addEventListener("click", closeDrawer); });
    }

    /* ---------------- bottom sheets ---------------- */
    function initSheets() {
        const backdrop = document.getElementById("sheet-backdrop");
        function open(id) {
            const el = document.getElementById(id);
            if (!el) return;
            if (backdrop) backdrop.classList.remove("hidden");
            el.classList.remove("hidden");
            requestAnimationFrame(function () { el.classList.remove("translate-y-full"); });
            el.dataset.open = "1";
        }
        function closeAll() {
            document.querySelectorAll(".sheet").forEach(function (el) {
                if (el.dataset.open !== "1") return;
                el.classList.add("translate-y-full");
                setTimeout(function () { el.classList.add("hidden"); el.dataset.open = "0"; }, 220);
            });
            if (backdrop) backdrop.classList.add("hidden");
        }
        document.querySelectorAll("[data-sheet]").forEach(function (b) {
            b.addEventListener("click", function (e) { e.stopPropagation(); open(b.getAttribute("data-sheet")); });
        });
        document.querySelectorAll("[data-sheet-close]").forEach(function (b) { b.addEventListener("click", closeAll); });
        if (backdrop) backdrop.addEventListener("click", closeAll);
        document.addEventListener("keydown", function (e) { if (e.key === "Escape") closeAll(); });
    }

    /* ---------------- notifications ---------------- */
    function initNotifications() {
        const btn = document.getElementById("nav-notif-btn");
        const list = document.getElementById("nav-notif-list");
        const badge = document.getElementById("nav-notif-dot");
        if (!btn || !list) return;

        function refreshCount() {
            api("/notifications/unread-count").then(function (r) {
                const n = (r && r.count) || 0;
                if (badge) { badge.textContent = n; badge.classList.toggle("hidden", n === 0); }
            }).catch(function () { });
        }

        function renderList(items) {
            if (!items.length) { list.innerHTML = '<p class="px-4 py-8 text-center text-sm text-slate-400">ไม่มีการแจ้งเตือน</p>'; return; }
            list.innerHTML = items.map(function (nt) {
                return '<button data-notif="' + nt.notificationId + '" data-change="' + (nt.changeRequestId || "") + '" ' +
                    'class="flex w-full items-start gap-2 border-b border-slate-50 px-4 py-3 text-left transition hover:bg-slate-50 ' + (nt.isRead ? "" : "bg-brand-50/40") + '">' +
                    '<span class="mt-1.5 h-2 w-2 flex-none rounded-full ' + (nt.isRead ? "bg-slate-300" : "bg-brand-500") + '"></span>' +
                    '<span class="min-w-0 flex-1"><span class="block text-sm text-slate-700">' + escapeHtml(nt.message) + '</span>' +
                    '<span class="mt-0.5 block text-[11px] text-slate-400">' + (nt.changeCode ? escapeHtml(nt.changeCode) + " · " : "") + fmtDateTime(nt.createdAt) + '</span></span></button>';
            }).join("");
            list.querySelectorAll("[data-notif]").forEach(function (b) {
                b.addEventListener("click", function (e) {
                    e.stopPropagation();
                    const nid = b.getAttribute("data-notif");
                    const cid = b.getAttribute("data-change");
                    api("/notifications/" + nid + "/read", { method: "PUT" }).catch(function () { }).then(function () {
                        if (cid) window.location.href = "/requests/" + cid;
                        else refreshCount();
                    });
                });
            });
        }

        function loadList() {
            list.innerHTML = '<div class="h-16 animate-pulse bg-slate-50"></div>';
            api("/notifications?size=20").then(function (page) {
                renderList((page && page.content) ? page.content : (page || []));
            }).catch(function () { list.innerHTML = ""; });
        }

        // เปิด sheet แจ้งเตือน (ปุ่มมี data-sheet แล้ว) → โหลดรายการล่าสุด
        btn.addEventListener("click", function () { loadList(); });

        const readAll = document.getElementById("nav-notif-readall");
        if (readAll) readAll.addEventListener("click", function (e) {
            e.stopPropagation();
            api("/notifications/read-all", { method: "PUT" }).catch(function () { }).then(function () { refreshCount(); loadList(); });
        });

        refreshCount();
        loadList();
    }

    /* ---------------- expose ---------------- */
    /* ---------------- Date inputs: บังคับรูปแบบ วว/ดด/ปปปป ---------------- */
    // <input type="date"> แสดงตาม locale ของเบราว์เซอร์ (มักเป็น MM/DD/YYYY) — จึงสร้างช่องข้อความ วว/ดด/ปปปป แสดงแทน
    // โดยเก็บค่า ISO (YYYY-MM-DD) ไว้ใน input เดิม (name/id คงเดิม) เพื่อให้โค้ดอ่านค่าเดิมทำงานได้เหมือนเดิม
    function isoToDmy(iso) {
        const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(iso || ""));
        return m ? (m[3] + "/" + m[2] + "/" + m[1]) : "";
    }
    function dmyToIso(s) {
        const m = /^(\d{1,2})\/(\d{1,2})\/(\d{4})$/.exec(String(s || "").trim());
        if (!m) { return ""; }
        const d = ("0" + m[1]).slice(-2), mo = ("0" + m[2]).slice(-2);
        return m[3] + "-" + mo + "-" + d;
    }
    function maskDmy(v) {
        const d = String(v || "").replace(/\D/g, "").slice(0, 8);
        if (d.length > 4) { return d.slice(0, 2) + "/" + d.slice(2, 4) + "/" + d.slice(4); }
        if (d.length > 2) { return d.slice(0, 2) + "/" + d.slice(2); }
        return d;
    }
    function upgradeDateInputs(scope) {
        (scope || document).querySelectorAll('input[type="date"]').forEach(function (el) {
            if (el.getAttribute("data-dmy") === "1") { return; }
            el.setAttribute("data-dmy", "1");
            const txt = document.createElement("input");
            txt.type = "text"; txt.inputMode = "numeric"; txt.maxLength = 10;
            txt.placeholder = "วว/ดด/ปปปป";
            txt.className = el.className;
            txt.value = isoToDmy(el.value);
            el.style.display = "none";
            el.parentNode.insertBefore(txt, el);
            const sync = function () { el.value = dmyToIso(txt.value); };
            txt.addEventListener("input", function () { txt.value = maskDmy(txt.value); });
            txt.addEventListener("change", function () { sync(); txt.value = isoToDmy(el.value); });
            txt.addEventListener("blur", function () { sync(); txt.value = isoToDmy(el.value); });
            el.__dmyText = txt;
        });
    }
    function syncDateTexts(scope) {
        (scope || document).querySelectorAll('input[type="date"][data-dmy="1"]').forEach(function (el) {
            if (el.__dmyText) { el.__dmyText.value = isoToDmy(el.value); }
        });
    }

    window.DCR = {
        api, getToken, setToken, clearToken, logout,
        getMe, hasRole, initNav,
        roleLabel, statusMeta, statusLabel, statusPill, urgencyPill,
        renderTimeline, wireAccordion, toast,
        emptyState, skeleton, skeletonCards, metaChip, softPill,
        escapeHtml, fmtDate, fmtDateTime, avatarInitials,
        openFile, downloadFile, loadThumb, fetchBlobUrl,
        isoToDmy, dmyToIso, upgradeDateInputs, syncDateTexts,
        ROLE_LABELS, STATUS_META, URGENCY_LABELS, CHANGE_TYPE_LABELS, IMPACT_LABELS,
        TEST_RESULT_LABELS, DECISION_LABELS, HAPPY_PATH, BRANCH_STATUSES
    };

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", function () { upgradeDateInputs(document); });
    } else {
        upgradeDateInputs(document);
    }
})();
