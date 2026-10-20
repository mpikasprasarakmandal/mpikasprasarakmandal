
package org.mpikas.donation;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailSendException;
import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.Properties;

import jakarta.activation.DataHandler;

@Service
public class GmailApiEmailService {

    private static final String TOKEN_URL =
            "https://oauth2.googleapis.com/token";

    private static final String SEND_URL =
            "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Value("${gmail.oauth.client-id:}")
    private String clientId;

    @Value("${gmail.oauth.client-secret:}")
    private String clientSecret;

    @Value("${gmail.oauth.refresh-token:}")
    private String refreshToken;

    @Value("${gmail.oauth.sender-email:}")
    private String senderEmail;

    public GmailApiEmailService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    /**
     * Sends a PDF receipt using the Gmail API.
     * Call this method only after the donation has been verified.
     */
    public void sendPdfReceipt(
            String recipient,
            String donorName,
            String subject,
            String body,
            String attachmentName,
            byte[] pdfBytes)
            throws IOException, MessagingException {

        validateConfiguration();

        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException(
                    "Recipient email is required.");
        }

        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException(
                    "PDF attachment is empty.");
        }

        String accessToken = getAccessToken();
        byte[] mimeBytes = createMimeMessage(
                recipient,
                donorName,
                subject,
                body,
                attachmentName,
                pdfBytes);

        String rawMessage = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(mimeBytes);

        String requestBody = objectMapper.writeValueAsString(
                java.util.Map.of("raw", rawMessage));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(SEND_URL))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        requestBody, StandardCharsets.UTF_8))
                .build();

        final HttpResponse<String> response;

        try {
            response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MailSendException(
                    "Gmail email request was interrupted.", e);
        }

        if (response.statusCode() < 200
                || response.statusCode() >= 300) {
            // Do not include the response body, access token,
            // refresh token, or message content in the exception.
            throw new MailSendException(
                    "Gmail API rejected the email. HTTP status: "
                            + response.statusCode());
        }
    }

    private String getAccessToken() throws IOException {
        String form =
                "client_id=" + encode(clientId)
                        + "&client_secret=" + encode(clientSecret)
                        + "&refresh_token=" + encode(refreshToken)
                        + "&grant_type=refresh_token";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(TOKEN_URL))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type",
                        "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        form, StandardCharsets.UTF_8))
                .build();

        final HttpResponse<String> response;

        try {
            response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(
                    "Gmail access-token request was interrupted.", e);
        }

        if (response.statusCode() != 200) {
            throw new MailSendException(
                    "Could not obtain a Gmail access token. HTTP status: "
                            + response.statusCode()
                            + ". Check OAuth configuration and refresh-token validity.");
        }

        JsonNode json = objectMapper.readTree(response.body());
        String accessToken = json.path("access_token").asText("");

        if (accessToken.isBlank()) {
            throw new MailSendException(
                    "Google did not return an access token.");
        }

        return accessToken;
    }

    private byte[] createMimeMessage(
            String recipient,
            String donorName,
            String subject,
            String body,
            String attachmentName,
            byte[] pdfBytes)
            throws MessagingException, IOException {

        Session session = Session.getInstance(new Properties());
        MimeMessage message = new MimeMessage(session);

        message.setFrom(new InternetAddress(senderEmail));
        message.setRecipient(
                Message.RecipientType.TO,
                new InternetAddress(recipient, true));

        message.setSubject(subject, StandardCharsets.UTF_8.name());
        message.setSentDate(new Date());

        MimeBodyPart textPart = new MimeBodyPart();
        textPart.setText(body, StandardCharsets.UTF_8.name());

        MimeBodyPart pdfPart = new MimeBodyPart();
        pdfPart.setDataHandler(new DataHandler(
                new ByteArrayDataSource(pdfBytes, "application/pdf")));
        pdfPart.setFileName(safeFilename(attachmentName));

        MimeMultipart multipart = new MimeMultipart();
        multipart.addBodyPart(textPart);
        multipart.addBodyPart(pdfPart);

        message.setContent(multipart);
        message.saveChanges();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        message.writeTo(output);

        return output.toByteArray();
    }

    private void validateConfiguration() {
        if (isBlank(clientId)
                || isBlank(clientSecret)
                || isBlank(refreshToken)
                || isBlank(senderEmail)) {
            throw new MailSendException(
                    "Gmail OAuth configuration is incomplete. "
                            + "Configure GMAIL_OAUTH_CLIENT_ID, "
                            + "GMAIL_OAUTH_CLIENT_SECRET, "
                            + "GMAIL_OAUTH_REFRESH_TOKEN and "
                            + "GMAIL_OAUTH_SENDER_EMAIL.");
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String safeFilename(String value) {
        if (isBlank(value)) {
            return "Donation-Receipt.pdf";
        }

        return value.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
