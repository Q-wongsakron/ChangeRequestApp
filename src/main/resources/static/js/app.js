/* =========================================================================
 * Digital Change Request — shared front-end helpers
 * Vanilla JS + JWT (stored in localStorage). Loaded on every page.
 * ========================================================================= */
(function () {
    "use strict";

    const TOKEN_KEY = "dcr_token";
    const API = "";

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
        if (!res.ok) { throw new Error("ไม่สามารถเปิดไฟล์ได้ (" + res.status + ")"); }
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
        DRAFT:            { label: "ร่าง",                  badge: "bg-slate-100 text-slate-600",   dot: "bg-slate-400" },
        SUBMITTED:        { label: "ส่งคำขอแล้ว",           badge: "bg-blue-50 text-blue-700",      dot: "bg-blue-500" },
        SCREENING:        { label: "กำลังจัดประเภท",         badge: "bg-amber-50 text-amber-700",    dot: "bg-amber-500" },
        PENDING_APPROVAL: { label: "รอการอนุมัติ",            badge: "bg-brand-100 text-brand-700",   dot: "bg-brand-600" },
        APPROVED:         { label: "อนุมัติแล้ว",            badge: "bg-emerald-50 text-emerald-700",dot: "bg-emerald-500" },
        IN_PROGRESS:      { label: "กำลังดำเนินการ",         badge: "bg-violet-100 text-violet-700", dot: "bg-violet-500" },
        EXECUTION_FAILED: { label: "ดำเนินการไม่สำเร็จ",      badge: "bg-orange-50 text-orange-700",  dot: "bg-orange-500" },
        MONITORING:       { label: "เฝ้าระวังผลกระทบ",         badge: "bg-cyan-50 text-cyan-700",      dot: "bg-cyan-500" },
        CLOSED_SUCCESS:   { label: "ปิดคำขอสำเร็จ",          badge: "bg-emerald-100 text-emerald-800",dot: "bg-emerald-600" },
        CLOSED_FAILED:    { label: "ยุติโดยไม่สำเร็จ",         badge: "bg-rose-100 text-rose-700",     dot: "bg-rose-600" },
        REJECTED:         { label: "ไม่อนุมัติ",              badge: "bg-red-50 text-red-700",        dot: "bg-red-500" },
        CANCELLED:        { label: "ยกเลิกแล้ว",             badge: "bg-slate-200 text-slate-600",   dot: "bg-slate-500" }
    };
    function statusMeta(status) {
        return STATUS_META[status] || { label: status || "—", badge: "bg-slate-100 text-slate-600", dot: "bg-slate-400" };
    }
    function statusLabel(status) { return statusMeta(status).label; }

    const URGENCY_LABELS = { URGENT: "เร่งด่วน", NON_URGENT: "ไม่เร่งด่วน" };
    const CHANGE_TYPE_LABELS = { EMERGENCY: "ฉุกเฉิน", MAJOR: "ใหญ่", MINOR: "เล็กน้อย", STANDARD: "มาตรฐาน" };
    const IMPACT_LABELS = { HIGH: "สูง", MEDIUM: "ปานกลาง", LOW: "ต่ำ" };
    const TEST_RESULT_LABELS = { PASS: "ผ่าน", FAIL: "ไม่ผ่าน", NOT_TESTED: "ยังไม่ทดสอบ", CONDITIONAL_PASS: "ผ่านแบบมีเงื่อนไข" };
    const DECISION_LABELS = { APPROVED: "อนุมัติ", REJECTED: "ไม่อนุมัติ" };

    const HAPPY_PATH = [
        { status: "DRAFT",            label: "ร่าง" },
        { status: "SUBMITTED",        label: "ส่งคำขอแล้ว" },
        { status: "SCREENING",        label: "กำลังจัดประเภท" },
        { status: "PENDING_APPROVAL", label: "รอการอนุมัติ" },
        { status: "APPROVED",         label: "อนุมัติแล้ว" },
        { status: "MONITORING",       label: "เฝ้าระวังผลกระทบ" },
        { status: "CLOSED_SUCCESS",   label: "ปิดคำขอสำเร็จ" }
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
        if (urgency === "URGENT") return '<span class="inline-flex rounded-full bg-rose-50 px-3 py-1 text-xs font-semibold text-rose-600">เร่งด่วน</span>';
        if (urgency === "NON_URGENT") return '<span class="inline-flex rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-600">ไม่เร่งด่วน</span>';
        return '<span class="inline-flex rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-500">—</span>';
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
    function renderTimeline(container, status, history) {
        if (!container) return;
        const reached = {};
        (history || []).forEach(h => {
            if (h && h.newStatus) reached[h.newStatus] = h.changedAt;
        });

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
        const out = document.getElementById("logout-btn");
        if (out) out.addEventListener("click", logout);

        initNotifications();

        getMe().then(me => {
            const name = me.fullName || me.username || "ผู้ใช้งาน";
            const primaryRole = (me.roles && me.roles[0]) || "";
            setText("nav-user-name", name);
            setText("nav-user-role", roleLabel(primaryRole));
            setText("menu-user-name", name);
            setText("menu-user-email", me.email || me.username || "");
            setText("nav-user-avatar", avatarInitials(name));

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

    /* ---------------- notifications ---------------- */
    function initNotifications() {
        const btn = document.getElementById("nav-notif-btn");
        const menu = document.getElementById("nav-notif-menu");
        const list = document.getElementById("nav-notif-list");
        const badge = document.getElementById("nav-notif-dot");
        if (!btn || !menu || !list) return;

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

        btn.addEventListener("click", function (e) {
            e.stopPropagation();
            closeNavMenus("nav-notif-menu");
            const hidden = menu.classList.toggle("hidden");
            if (!hidden) loadList();
        });
        menu.addEventListener("click", function (e) { e.stopPropagation(); });
        document.addEventListener("click", function () { menu.classList.add("hidden"); });

        const readAll = document.getElementById("nav-notif-readall");
        if (readAll) readAll.addEventListener("click", function (e) {
            e.stopPropagation();
            api("/notifications/read-all", { method: "PUT" }).catch(function () { }).then(function () { refreshCount(); loadList(); });
        });

        refreshCount();
    }

    /* ---------------- expose ---------------- */
    window.DCR = {
        api, getToken, setToken, clearToken, logout,
        getMe, hasRole, initNav,
        roleLabel, statusMeta, statusLabel, statusPill, urgencyPill,
        renderTimeline, wireAccordion, toast,
        escapeHtml, fmtDate, fmtDateTime, avatarInitials,
        openFile, downloadFile, loadThumb,
        ROLE_LABELS, STATUS_META, URGENCY_LABELS, CHANGE_TYPE_LABELS, IMPACT_LABELS,
        TEST_RESULT_LABELS, DECISION_LABELS, HAPPY_PATH, BRANCH_STATUSES
    };
})();
