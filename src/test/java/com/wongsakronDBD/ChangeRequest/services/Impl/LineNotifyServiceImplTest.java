package com.wongsakronDBD.ChangeRequest.services.Impl;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class LineNotifyServiceImplTest {

    /** subclass จับค่าที่จะ "ส่งจริง" โดยไม่ยิง HTTP */
    private static class CapturingLine extends LineNotifyServiceImpl {
        String sentTo;
        String sentMessage;
        CapturingLine(boolean enabled, String token, String defaultTo) {
            super(enabled, token, defaultTo);
        }
        @Override
        protected void send(String target, String message) {
            this.sentTo = target;
            this.sentMessage = message;
        }
    }

    @Test
    void disabled_doesNotSend() {
        CapturingLine svc = new CapturingLine(false, "token", "defaultTarget");

        assertThatCode(() -> svc.push("U1", "msg")).doesNotThrowAnyException();

        assertThat(svc.sentTo).isNull();
        assertThat(svc.isEnabled()).isFalse();
    }

    @Test
    void enabledWithoutToken_doesNotSend() {
        CapturingLine svc = new CapturingLine(true, "  ", "defaultTarget");

        svc.push("U1", "msg");

        assertThat(svc.sentTo).isNull();
        assertThat(svc.isEnabled()).isFalse();
    }

    @Test
    void enabledWithToken_sendsToRecipientLineUserId() {
        CapturingLine svc = new CapturingLine(true, "tok", "defaultTarget");

        svc.push("U123", "hello");

        assertThat(svc.sentTo).isEqualTo("U123");
        assertThat(svc.sentMessage).isEqualTo("hello");
        assertThat(svc.isEnabled()).isTrue();
    }

    @Test
    void enabledWithToken_fallsBackToDefaultTargetWhenRecipientHasNoLineId() {
        CapturingLine svc = new CapturingLine(true, "tok", "groupTarget");

        svc.push(null, "hello");

        assertThat(svc.sentTo).isEqualTo("groupTarget");
    }

    @Test
    void enabledWithTokenAndNoTargetAnywhere_doesNotSend() {
        CapturingLine svc = new CapturingLine(true, "tok", "");

        svc.push("   ", "hello");

        assertThat(svc.sentTo).isNull();
    }
}
