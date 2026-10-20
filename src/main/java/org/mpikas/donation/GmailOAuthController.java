
package org.mpikas.donation;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;

@Controller
public class GmailOAuthController {

    private static final String SCOPE =
            "https://www.googleapis.com/auth/gmail.send";

    private static final String STATE_KEY = "gmail_oauth_state";

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final SecureRandom secureRandom = new SecureRandom();
    private final ObjectMapper objectMapper;

    @Value("${gmail.oauth.client-id:}")
    private String clientId;

    @Value("${gmail.oauth.client-secret:}")
    private String clientSecret;

    @Value("${gmail.oauth.redirect-uri:http://localhost:8080/oauth2/callback}")
    private String redirectUri;

    public GmailOAuthController(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @GetMapping("/admin/gmail/oauth/start")
    public String startAuthorization(
            HttpSession session,
            HttpServletRequest request) {

        requireLocalhost(request);

        if (clientId == null || clientId.isBlank()
                || clientSecret == null || clientSecret.isBlank()) {
            throw new IllegalStateException(
                    "Configure GMAIL_OAUTH_CLIENT_ID and "
                            + "GMAIL_OAUTH_CLIENT_SECRET in IntelliJ.");
        }

        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        String state = HexFormat.of().formatHex(randomBytes);
        session.setAttribute(STATE_KEY, state);

        String url = "https://accounts.google.com/o/oauth2/v2/auth"
                + "?client_id=" + encode(clientId)
                + "&redirect_uri=" + encode(redirectUri)
                + "&response_type=code"
                + "&scope=" + encode(SCOPE)
                + "&access_type=offline"
                + "&prompt=consent"
                + "&state=" + encode(state);

        return "redirect:" + url;
    }

    @GetMapping(
            value = "/oauth2/callback",
            produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> handleCallback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpSession session,
            HttpServletRequest request)
            throws IOException, InterruptedException {

        requireLocalhost(request);

        if (error != null) {
            return noStore("Google authorization was not completed: " + error);
        }

        Object expectedState = session.getAttribute(STATE_KEY);
        session.removeAttribute(STATE_KEY);

        if (expectedState == null || state == null
                || !expectedState.equals(state)) {
            return noStore(
                    "Authorization state validation failed. "
                            + "Start the authorization process again.");
        }

        if (code == null || code.isBlank()) {
            return noStore("Google did not return an authorization code.");
        }

        String form = "code=" + encode(code)
                + "&client_id=" + encode(clientId)
                + "&client_secret=" + encode(clientSecret)
                + "&redirect_uri=" + encode(redirectUri)
                + "&grant_type=authorization_code";

        HttpRequest tokenRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://oauth2.googleapis.com/token"))
                .header("Content-Type",
                        "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = httpClient.send(
                tokenRequest, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            // Do not return Google's response body: it may contain details
            // that should not be exposed to the browser.
            return noStore(
                    "Google token exchange failed (HTTP "
                            + response.statusCode()
                            + "). Check the OAuth client and redirect URI.");
        }

        JsonNode tokenJson = objectMapper.readTree(response.body());
        String refreshToken = tokenJson.path("refresh_token").asText("");

        if (refreshToken.isBlank()) {
            return noStore(
                    "Google authorization succeeded, but no refresh token "
                            + "was returned. Start authorization again and ensure "
                            + "offline access and consent are requested.");
        }

        // This endpoint is localhost-only. The token is shown once so the
        // developer can copy it into IntelliJ's local environment variables.
        // Never log this value or share a screenshot containing it.
        return noStore(
                "Authorization succeeded.\n\n"
                        + "Copy the refresh token below into IntelliJ as "
                        + "GMAIL_OAUTH_REFRESH_TOKEN.\n\n"
                        + refreshToken
                        + "\n\nTreat this token like a password. Do not share it, "
                        + "commit it to Git, or deploy it in source code.");
    }

    private static void requireLocalhost(HttpServletRequest request) {
        String host = request.getServerName();

        if (!"localhost".equalsIgnoreCase(host)
                && !"127.0.0.1".equals(host)) {
            throw new IllegalStateException(
                    "Gmail OAuth setup is allowed locally only.");
        }
    }

    private static ResponseEntity<String> noStore(String message) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .contentType(MediaType.TEXT_PLAIN)
                .body(message);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
