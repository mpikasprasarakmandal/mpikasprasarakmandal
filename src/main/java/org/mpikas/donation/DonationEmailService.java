package org.mpikas.donation;

import org.springframework.mail.MailSendException;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class DonationEmailService {

    private final DonationPdfService donationPdfService;
    private final GmailApiEmailService gmailApiEmailService;

    public DonationEmailService(
            DonationPdfService donationPdfService,
            GmailApiEmailService gmailApiEmailService) {

        this.donationPdfService = donationPdfService;
        this.gmailApiEmailService = gmailApiEmailService;
    }

    public void sendDonationReceipt(Donation donation)
            throws IOException,
            jakarta.mail.MessagingException {

        if (donation == null) {
            throw new IllegalArgumentException(
                    "Donation record was not found.");
        }

        String status = donation.getPaymentStatus();

        if (status == null
                || !(status.equalsIgnoreCase("VERIFIED")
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

        String referenceId = donation.getReferenceId() == null
                || donation.getReferenceId().isBlank()
                ? "DONATION-" + donation.getId()
                : donation.getReferenceId();

        String donorName = safeName(donation.getFullName());

        String subject =
                "Your Donation Receipt - M.P.I.K.A. & S. Prasarak Mandal";

        String body =
                "Dear " + donorName + ",\n\n"
                        + "Thank you for supporting "
                        + "M.P.I.K.A. & S. Prasarak Mandal.\n\n"
                        + "Your donation has been verified by our trust. "
                        + "Please find your donation receipt attached as a PDF.\n\n"
                        + "Donation Reference: " + referenceId + "\n"
                        + "Donation Amount: Rs. " + donation.getAmount() + "\n\n"
                        + "Please keep this receipt for your records.\n\n"
                        + "With gratitude,\n"
                        + "M.P.I.K.A. & S. Prasarak Mandal\n"
                        + "mpikasprasarakmandal@gmail.com";

        byte[] pdfBytes =
                donationPdfService.generateDonationReceipt(donation);

        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new MailSendException(
                    "The donation receipt PDF could not be generated.");
        }

        String attachmentName =
                "Donation-Receipt-" + safeFilename(referenceId) + ".pdf";

        try {
            gmailApiEmailService.sendPdfReceipt(
                    recipient,
                    donorName,
                    subject,
                    body,
                    attachmentName,
                    pdfBytes
            );
        } catch (IOException | jakarta.mail.MessagingException e) {
            throw e;
        } catch (Exception e) {
            throw new MailSendException(
                    "Gmail API could not send the donation receipt.", e);
        }
    }

    private String safeName(String name) {
        if (name == null || name.isBlank()) {
            return "Donor";
        }

        return name.replaceAll("[\\r\\n]", " ").trim();
    }

    private String safeFilename(String value) {
        if (value == null || value.isBlank()) {
            return "donation";
        }

        return value.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
