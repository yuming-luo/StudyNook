package api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CalendarOAuthReceiverTest {
    @Test
    void acceptsOnlyTheMatchingLoopbackCallback() {
        assertEquals("mock-code", CalendarOAuthReceiver.callbackCode("nonce", "GET", "/callback",
                "state=nonce&code=mock-code"));
        assertEquals("", CalendarOAuthReceiver.callbackCode("nonce", "GET", "/callback",
                "state=nonce&error=access_denied"));
        assertNull(CalendarOAuthReceiver.callbackCode("nonce", "GET", "/callback", "state=wrong&code=mock-code"));
        assertNull(CalendarOAuthReceiver.callbackCode("nonce", "GET", "/callback", "code=mock-code"));
        assertNull(CalendarOAuthReceiver.callbackCode("nonce", "GET", "/callback/other", "state=nonce&code=mock-code"));
        assertNull(CalendarOAuthReceiver.callbackCode("nonce", "GET", "/callback", "state=nonce&state=wrong&code=mock-code"));
    }
}
