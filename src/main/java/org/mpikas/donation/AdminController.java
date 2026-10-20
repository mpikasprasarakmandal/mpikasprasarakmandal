
package org.mpikas.donation;

import jakarta.mail.MessagingException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;

@Controller
public class AdminController {

    private static final Logger logger =
            LoggerFactory.getLogger(AdminController.class);

    private final DonationRepository donationRepository;
    private final DonationPdfService donationPdfService;
    private final DonationEmailService donationEmailService;
    private final AuthenticationManager authenticationManager;
    private final JdbcTemplate jdbcTemplate;

    public AdminController(
            DonationRepository donationRepository,
            DonationPdfService donationPdfService,
            DonationEmailService donationEmailService,
            AuthenticationManager authenticationManager,
            JdbcTemplate jdbcTemplate) {

        this.donationRepository = donationRepository;
        this.donationPdfService = donationPdfService;
        this.donationEmailService = donationEmailService;
        this.authenticationManager = authenticationManager;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/admin")
    public String adminHome() {
        return "redirect:/admin/dashboard";
    }

    @GetMapping("/admin/dashboard")
    public String dashboard(Model model) {

        List<Donation> donations = donationRepository.findAll(
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        LocalDateTime cutoffDate = LocalDateTime.now().minusDays(30);

        long totalDonations = donations.size();

        long pendingDonations = donations.stream()
                .filter(d -> "PENDING".equalsIgnoreCase(
                        d.getPaymentStatus()))
                .count();

        long successfulDonations = donations.stream()
                .filter(this::isPaymentVerified)
                .count();

        long totalAmountReceived = donations.stream()
                .filter(this::isPaymentVerified)
                .mapToLong(d -> d.getAmount() == null
                        ? 0L : d.getAmount())
                .sum();

        List<Donation> oldPendingDonations = donations.stream()
                .filter(d -> !d.isArchived())
                .filter(d -> "PENDING".equalsIgnoreCase(
                        d.getPaymentStatus()))
                .filter(d -> d.getCreatedAt() != null
                        && d.getCreatedAt().isBefore(cutoffDate))
                .toList();

        model.addAttribute("donations", donations);
        model.addAttribute("totalDonations", totalDonations);
        model.addAttribute("pendingDonations", pendingDonations);
        model.addAttribute("successfulDonations", successfulDonations);
        model.addAttribute("totalAmountReceived", totalAmountReceived);
        model.addAttribute("oldPendingDonations", oldPendingDonations);
        model.addAttribute(
                "oldPendingCount", (long) oldPendingDonations.size());

        return "admin";
    }

    @PostMapping("/admin/donations/{id}/verify")
    public String verifyDonation(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        Optional<Donation> optionalDonation =
                donationRepository.findById(id);

        if (optionalDonation.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Donation record not found.");
            return "redirect:/admin/dashboard";
        }

        Donation donation = optionalDonation.get();

        if (!"PENDING".equalsIgnoreCase(donation.getPaymentStatus())) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Only pending donations can be verified.");
            return "redirect:/admin/dashboard";
        }

        // Verify and persist first. Email failure must not undo verification.
        donation.setPaymentStatus("VERIFIED");
        donationRepository.save(donation);

        boolean emailSent = attemptReceiptEmail(donation);

        if (emailSent) {
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Donation " + donation.getReferenceId()
                            + " verified. Receipt emailed to "
                            + donation.getEmail() + ".");
        } else {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Donation " + donation.getReferenceId()
                            + " is verified, but its receipt email could not "
                            + "be confirmed as sent. Check the email status "
                            + "and retry if necessary.");
        }

        return "redirect:/admin/dashboard";
    }

    @PostMapping("/admin/donations/{id}/reject")
    public String rejectDonation(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        Optional<Donation> optionalDonation =
                donationRepository.findById(id);

        if (optionalDonation.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Donation record not found.");
            return "redirect:/admin/dashboard";
        }

        Donation donation = optionalDonation.get();

        if (!"PENDING".equalsIgnoreCase(donation.getPaymentStatus())) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Only pending donations can be rejected.");
            return "redirect:/admin/dashboard";
        }

        donation.setPaymentStatus("REJECTED");
        donationRepository.save(donation);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Donation " + donation.getReferenceId()
                        + " marked as rejected.");

        return "redirect:/admin/dashboard";
    }

    /**
     * Sends the PDF receipt to a verified donor.
     * Already-sent receipts are not automatically sent again.
     */
    @PostMapping("/admin/donations/{id}/send-receipt")
    public String sendReceiptEmail(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        Optional<Donation> optionalDonation =
                donationRepository.findById(id);

        if (optionalDonation.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Donation record not found.");
            return "redirect:/admin/dashboard";
        }

        Donation donation = optionalDonation.get();

        if (!isPaymentVerified(donation)) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "A receipt can only be emailed after payment verification.");
            return "redirect:/admin/dashboard";
        }

        if ("SENT".equalsIgnoreCase(donation.getReceiptEmailStatus())) {
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "A receipt has already been recorded as sent for donation "
                            + donation.getReferenceId() + ".");
            return "redirect:/admin/dashboard";
        }

        if (donation.getEmail() == null
                || donation.getEmail().isBlank()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "This donor does not have an email address.");
            return "redirect:/admin/dashboard";
        }

        boolean emailSent = attemptReceiptEmail(donation);

        if (emailSent) {
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Donation receipt sent to " + donation.getEmail() + ".");
        } else {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "The receipt email failed or its delivery is uncertain. "
                            + "Check the application logs before retrying.");
        }

        return "redirect:/admin/dashboard";
    }

    /**
     * Attempts to email the receipt and persists the result.
     *
     * SENT means the email service returned successfully. It does not
     * guarantee that the message reached the recipient's inbox.
     */
    private boolean attemptReceiptEmail(Donation donation) {

        if (!isPaymentVerified(donation)) {
            logger.warn(
                    "Receipt email refused for unverified donation ID {}",
                    donation.getId());
            return false;
        }

        if (donation.getEmail() == null
                || donation.getEmail().isBlank()) {

            donation.setReceiptEmailStatus("FAILED");
            donationRepository.save(donation);

            logger.warn(
                    "Receipt email refused: missing email for donation ID {}",
                    donation.getId());
            return false;
        }

        if ("SENT".equalsIgnoreCase(donation.getReceiptEmailStatus())) {
            return true;
        }

        // Persist an explicit in-progress state before contacting Gmail.
        donation.setReceiptEmailStatus("SENDING");
        donationRepository.save(donation);

        try {
            donationEmailService.sendDonationReceipt(donation);

            donation.setReceiptEmailStatus("SENT");
            donation.setReceiptEmailSentAt(LocalDateTime.now());
            donationRepository.save(donation);

            logger.info(
                    "Receipt email accepted by email service for donation ID {}",
                    donation.getId());

            return true;

        } catch (IOException | MessagingException | MailException e) {

            donation.setReceiptEmailStatus("FAILED");
            donationRepository.save(donation);

            logger.error(
                    "Receipt email failed or delivery is uncertain for donation ID {}",
                    donation.getId(), e);

            return false;
        } catch (RuntimeException e) {

            donation.setReceiptEmailStatus("FAILED");
            donationRepository.save(donation);

            logger.error(
                    "Unexpected receipt email error for donation ID {}",
                    donation.getId(), e);

            return false;
        }
    }

    private boolean isPaymentVerified(Donation donation) {
        String status = donation.getPaymentStatus();

        return "VERIFIED".equalsIgnoreCase(status)
                || "SUCCESS".equalsIgnoreCase(status)
                || "SUCCESSFUL".equalsIgnoreCase(status);
    }

    @GetMapping("/admin/donations/{id}/receipt.pdf")
    public ResponseEntity<?> downloadDonationReceipt(
            @PathVariable Long id) throws IOException {

        Optional<Donation> optionalDonation =
                donationRepository.findById(id);

        if (optionalDonation.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Donation donation = optionalDonation.get();

        if (!isPaymentVerified(donation)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(
                            "A receipt is available only after payment verification.");
        }

        byte[] pdf =
                donationPdfService.generateDonationReceipt(donation);

        String reference = donation.getReferenceId() == null
                ? String.valueOf(donation.getId())
                : donation.getReferenceId()
                .replaceAll("[^A-Za-z0-9_-]", "_");

        String filename = "donation-receipt-" + reference + ".pdf";

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/admin/dashboard/donations.pdf")
    public ResponseEntity<byte[]> downloadDonationStatement()
            throws IOException {

        List<Donation> donations = donationRepository.findAll(
                Sort.by(Sort.Direction.DESC, "createdAt")
        ).stream().filter(this::isPaymentVerified).toList();

        byte[] pdf = donationPdfService.generateStatement(donations);

        String filename = "donation-statement-"
                + LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                + ".pdf";

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/admin/dashboard/donations/selected.pdf")
    public ResponseEntity<?> downloadSelectedVerifiedStatement(
            @RequestParam(name = "ids", required = false) List<Long> ids)
            throws IOException {

        if (ids == null || ids.isEmpty()) {
            return ResponseEntity.badRequest()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body("Select at least one donation.");
        }

        Set<Long> selectedIds = new HashSet<>(ids);

        List<Donation> verified = donationRepository.findAllById(selectedIds)
                .stream()
                .filter(this::isPaymentVerified)
                .sorted((a, b) -> {
                    if (a.getCreatedAt() == null) return 1;
                    if (b.getCreatedAt() == null) return -1;
                    return b.getCreatedAt().compareTo(a.getCreatedAt());
                })
                .toList();

        if (verified.isEmpty()) {
            return ResponseEntity.badRequest()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body("No verified donations were selected.");
        }

        byte[] pdf = donationPdfService.generateStatement(verified);

        String filename = "verified-donations-selected-"
                + LocalDate.now().format(DateTimeFormatter.ISO_DATE) + ".pdf";

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    /**
     * Permanently removes every donation and restarts the PostgreSQL
     * identity sequence. Protected by the existing /admin/** security rule
     * and CSRF.
     */
    @PostMapping("/admin/donations/reset-all-and-restart-ids")
    @Transactional
    public String resetAllDonations(
            @RequestParam(name = "adminPassword", required = false)
            String adminPassword,
            @RequestParam(name = "confirmationPhrase", required = false)
            String confirmationPhrase,
            RedirectAttributes redirectAttributes) {

        if (adminPassword == null || adminPassword.isBlank()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Enter your current admin password.");
            return "redirect:/admin/dashboard";
        }

        if (!"DELETE ALL DONATIONS".equals(confirmationPhrase)) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "The confirmation phrase does not match.");
            return "redirect:/admin/dashboard";
        }

        Authentication currentAuth =
                SecurityContextHolder.getContext().getAuthentication();

        if (currentAuth == null
                || !currentAuth.isAuthenticated()
                || currentAuth.getName() == null
                || "anonymousUser".equals(currentAuth.getName())) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Please log in as an administrator again.");
            return "redirect:/admin/dashboard";
        }

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            currentAuth.getName(), adminPassword));
        } catch (AuthenticationException ex) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Incorrect admin password. Nothing was deleted.");
            return "redirect:/admin/dashboard";
        }

        jdbcTemplate.execute(
                "TRUNCATE TABLE donations RESTART IDENTITY");

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "All donation records were deleted and the numeric ID sequence was reset.");

        return "redirect:/admin/dashboard";
    }

    @PostMapping("/admin/donations/bulk-delete")
    public String deleteSelectedDonations(
            @RequestParam(name = "ids", required = false) List<Long> ids,
            RedirectAttributes redirectAttributes) {

        if (ids == null || ids.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Select at least one donation.");
            return "redirect:/admin/dashboard";
        }

        List<Donation> selected =
                donationRepository.findAllById(new HashSet<>(ids));

        if (selected.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "No matching donation records were found.");
            return "redirect:/admin/dashboard";
        }

        donationRepository.deleteAll(selected);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Deleted " + selected.size()
                        + " selected donation record(s).");

        return "redirect:/admin/dashboard";
    }
}
