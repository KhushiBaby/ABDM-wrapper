/* (C) 2024 */
package in.nha.abdm.wrapper.v1.common.requests;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClientResponseException;

class SessionManagerRetryTest {

  private static WebClientResponseException status(int code) {
    return WebClientResponseException.create(
        code, "status " + code, HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8);
  }

  @Test
  void gatewayServerErrorIsRetried() {
    // The gateway answered the session call with 500 on 2026-12-14 and it was never retried.
    assertTrue(SessionManager.isRetryable(status(500)));
    assertTrue(SessionManager.isRetryable(status(503)));
  }

  @Test
  void clientErrorIsNotRetried() {
    assertFalse(SessionManager.isRetryable(status(401)));
    assertFalse(SessionManager.isRetryable(status(400)));
  }

  @Test
  void tokenIsStaleFromEighteenMinutes() {
    Instant fetched = Instant.parse("2026-12-14T11:11:12Z");
    assertFalse(SessionManager.isStale(fetched, fetched.plusSeconds(17 * 60)));
    assertTrue(SessionManager.isStale(fetched, fetched.plusSeconds(18 * 60)));
    assertTrue(SessionManager.isStale(null, fetched));
  }

  @Test
  void scheduledAndOnDemandRefreshShareOneLock() throws NoSuchMethodException {
    // The scheduler calls startSession() directly; requests go through fetchAccessToken().
    // Both must hold the same monitor so only one session request runs at a time.
    assertTrue(
        Modifier.isSynchronized(
            SessionManager.class.getDeclaredMethod("startSession").getModifiers()));
    assertTrue(
        Modifier.isSynchronized(
            SessionManager.class.getDeclaredMethod("fetchAccessToken").getModifiers()));
  }
}
