package org.mpikas.donation;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Service
public class DonationEmailService {

    private final JavaMailSender mailSender;
    private final DonationPdfService donationPdfService;

    public DonationEmailService(
            JavaMailSender mailSender,
            DonationPdfService donationPdfService) {
        this.mailSender = mailSender;
        this.donationPdfService = donationPdfService;
    }

    public void sendDonationReceipt(Donation donation)
            throws IOException, MessagingException, MailException {

        if (donation == null) {
            throw new IllegalArgumentException("Donation record was not found.");
        }

        String status = donation.getPaymentStatus();

        if (status == null ||
                !(status.equalsIgnoreCase("VERIFIED")
                        || status.equalsIgnoreCase("SUCCESS")
                        || status.equalsIgnoreCase("SUCCESSFUL"))) {
            throw new IllegalStateException(
                    "A receipt can only be emailed for a verified donation.");
        }

        String recipient = donation.getEmail();

        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException(
                    "This donor does not have an email address.");
        }

        // Generate the same PDF receipt used by the admin dashboard.
        byte[] pdfBytes =
                donationPdfService.generateDonationReceipt(donation);

        String referenceId = donation.getReferenceId() == null
                || donation.getReferenceId().isBlank()
                ? "DONATION-" + donation.getId()
                : donation.getReferenceId();

        MimeMessage message = mailSender.createMimeMessage();

        MimeMessageHelper helper = new MimeMessageHelper(
                message,
                true,
                StandardCharsets.UTF_8.name()
        );

        helper.setTo(recipient);
        helper.setSubject(
                "Your Donation Receipt - M.P.I.K.A. & S. Prasarak Mandal"
        );

        helper.setText(
                "Dear " + safeName(donation.getFullName()) + ",\n\n"
                        + "Thank you for supporting M.P.I.K.A. & S. Prasarak Mandal.\n\n"
                        + "Your donation has been verified by our trust. "
                        + "Please find your donation receipt attached as a PDF.\n\n"
                        + "Donation Reference: " + referenceId + "\n"
                        + "Donation Amount: Rs. " + donation.getAmount() + "\n\n"
                        + "Please keep this receipt for your records.\n\n"
                        + "With gratitude,\n"
                        + "M.P.I.K.A. & S. Prasarak Mandal\n"
                        + "mpikasprasarakmandal@gmail.com"
        );

        helper.addAttachment(
                "Donation-Receipt-" + safeFilename(referenceId) + ".pdf",
                new ByteArrayResource(pdfBytes),
                "application/pdf"
        );

        mailSender.send(message);
    }

    private String safeName(String name) {
        if (name == null || name.isBlank()) {
            return "Donor";
        }

        return name.replaceAll("[\\r\\n]", " ").trim();
    }

    private String safeFilename(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}