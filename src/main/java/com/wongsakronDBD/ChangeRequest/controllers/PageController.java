package com.wongsakronDBD.ChangeRequest.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Serves the Thymeleaf page shells. Data is loaded client-side from the secured REST APIs
 * using the JWT stored in the browser, so these views only render structure + navigation.
 */
@Controller
public class PageController {

    @GetMapping("/")
    public String root() {
        return "redirect:/dashboard";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/dashboard")
    public String dashboard() {
        return "dashboard";
    }

    @GetMapping("/requests/new")
    public String createRequest() {
        return "create";
    }

    @GetMapping("/requests")
    public String myRequests() {
        return "my-requests";
    }

    @GetMapping("/tasks")
    public String myTasks() {
        return "my-tasks";
    }

    // หน้า "ติดตามการดำเนินงาน" (read-only monitoring view)
    @GetMapping("/tracking")
    public String tracking() {
        return "tracking";
    }

    // หน้า "รายงานย้อนหลัง / ออดิท" (read-only) — สำหรับ 5 บทบาท (ไม่รวม Requester)
    @GetMapping("/audit")
    public String audit() {
        return "audit";
    }

    @GetMapping("/admin")
    public String adminConsole() {
        return "admin";
    }

    @GetMapping("/profile")
    public String profile() {
        return "profile";
    }

    // คู่มือการใช้งาน (ผู้ใช้ทั่วไป) + คู่มือผู้ดูแลระบบ (ADMIN — ตรวจบทบาทฝั่ง client)
    @GetMapping("/help")
    public String help() {
        return "help";
    }

    @GetMapping("/help/admin")
    public String helpAdmin() {
        return "help-admin";
    }

    @GetMapping("/requests/{id}")
    public String requestDetail(@PathVariable String id, Model model) {
        model.addAttribute("changeId", id);
        return "detail";
    }

    @GetMapping("/requests/{id}/print")
    public String requestPrint(@PathVariable String id, Model model) {
        model.addAttribute("changeId", id);
        return "print";
    }
}
