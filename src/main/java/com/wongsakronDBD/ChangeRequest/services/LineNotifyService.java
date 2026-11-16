package com.wongsakronDBD.ChangeRequest.services;

public interface LineNotifyService {

    boolean isEnabled();

    /**
     * ส่งข้อความแจ้งเตือนผ่าน LINE Messaging API (push)
     * @param to      LINE User ID / Group ID / Room ID (ถ้าว่างจะใช้ค่า default จาก config)
     * @param message ข้อความที่จะส่ง
     */
    void push(String to, String message);
}
