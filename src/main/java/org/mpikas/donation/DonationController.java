
package org.mpikas.donation;

import jakarta.validation.Valid;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DonationController {

    private static final String DONATIONS_UNAVAILABLE_MESSAGE =
            "Donations are temporarily unavailable. Please contact the trust for more information.";

    private final DonationRepository donationRepository;
    private final PaymentSettingsService paymentSettingsService;

    public DonationController(
            DonationRepository donationRepository,
            PaymentSettingsService paymentSettingsService) {
        this.donationRepository = donationRepository;
        this.paymentSettingsService = paymentSettingsService;
    }

    @GetMapping("/donate")
    public String showDonationForm(Model model) {
        if (!model.containsAttribute("donation")) {
            model.addAttribute("donation", new DonationForm());
        }

        addPaymentSettings(model);
        return "donate";
    }

    @PostMapping("/donate")
    public String submitDonation(
            @Valid @ModelAttribute("donation") DonationForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        PaymentSettings settings = paymentSettingsService.getSettings();

        boolean whatsappAvailable = isWhatsappAvailable(settings);
        boolean gatewayAvailable = isGatewayAvailable(settings);

        // If both payment methods are unavailable, stop submission.
        if (!whatsappAvailable && !gatewayAvailable) {
            model.addAttribute(
                    "donationError",
                    DONATIONS_UNAVAILABLE_MESSAGE);
            addPaymentSettings(model);
            return "donate";
        }

        Long amount = form.getAmount();

        if (amount != null) {
            if (amount < 1_000 || amount > 9_000_000) {
                bindingResult.rejectValue(
                        "amount",
                        "amount.range",
                        "Enter an amount between ₹1,000 and ₹90,00,000.");
            }

            if (amount > 20_000
                    && (form.getPan() == null || form.getPan().isBlank())) {
                bindingResult.rejectValue(
                        "pan",
                        "pan.required",
                        "PAN is required for donations above ₹20,000.");
            }
        }

        if (bindingResult.hasErrors()) {
            addPaymentSettings(model);
            return "donate";
        }

        /*
         * This controller currently implements the WhatsApp donation flow.
         * Gateway checkout must be implemented separately before
         * gateway-only donations can be processed.
         */
        if (!whatsappAvailable) {
            model.addAttribute(
                    "donationError",
                    "WhatsApp support is currently unavailable. Please use the available payment option.");
            addPaymentSettings(model);
            return "donate";
        }

        Donation donation = new Donation();

        donation.setReferenceId(generateReferenceId());
        donation.setFullName(form.getFullName().trim());
        donation.setEmail(form.getEmail().trim());
        donation.setPhone(form.getPhone().trim());
        donation.setAddress(form.getAddress().trim());
        donation.setPincode(form.getPincode().trim());
        donation.setCity(form.getCity().trim());
        donation.setState(form.getState().trim());
        donation.setAmount(amount);

        String pan = form.getPan();
        donation.setPan(
                pan == null || pan.isBlank()
                        ? null
                        : pan.trim().toUpperCase());

        // Saving donor details does not mean payment has been received.
        donation.setPaymentStatus("PENDING");
        donationRepository.save(donation);

        String whatsappNumber =
                settings.getWhatsappNumber().replaceAll("[^0-9]", "");

        String message =
                "Hello, I would like to make a donation to "
                        + "Mohammad Paigambar Islamiya Krida Aarogya "
                        + "and Shikshan Prasarak Mandal.\n\n"
                        + "Donation Reference: " + donation.getReferenceId()
                        + "\nDonor Name: " + donation.getFullName()
                        + "\nAmount: INR " + donation.getAmount()
                        + "\nPhone: " + donation.getPhone()
                        + "\nEmail: " + donation.getEmail()
                        + "\nPayment Status: PENDING"
                        + "\n\nPlease guide me on how to complete "
                        + "the donation. I understand payment must be verified.";

        String encodedMessage =
                URLEncoder.encode(message, StandardCharsets.UTF_8);

        String whatsappLink =
                "https://wa.me/" + whatsappNumber + "?text=" + encodedMessage;

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Your donation details have been saved. Your reference is "
                        + donation.getReferenceId()
                        + ". Payment is still pending verification.");

        return "redirect:" + whatsappLink;
    }

    private String generateReferenceId() {
        String date = LocalDate.now().format(
                DateTimeFormatter.BASIC_ISO_DATE);

        String uniquePart = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 8)
                .toUpperCase();

        return "MPIKAS-" + date + "-" + uniquePart;
    }

    private boolean isWhatsappAvailable(PaymentSettings settings) {
        return settings.isWhatsappEnabled()
                && settings.getWhatsappNumber() != null
                && settings.getWhatsappNumber()
                .replaceAll("[^0-9]", "")
                .matches("[1-9][0-9]{7,14}");
    }

    private boolean isGatewayAvailable(PaymentSettings settings) {
        return settings.isGatewayEnabled()
                && "ACTIVE".equalsIgnoreCase(settings.getGatewayStatus());
    }

    private void addPaymentSettings(Model model) {
        PaymentSettings settings = paymentSettingsService.getSettings();

        model.addAttribute("paymentSettings", settings);

        boolean whatsappAvailable = isWhatsappAvailable(settings);
        model.addAttribute("whatsappAvailable", whatsappAvailable);

        if (whatsappAvailable) {
            String whatsappNumber =
                    settings.getWhatsappNumber().replaceAll("[^0-9]", "");

            model.addAttribute(
                    "whatsappLink",
                    "https://wa.me/" + whatsappNumber
                            + "?text=Hello%2C%20I%20would%20like%20"
                            + "information%20about%20donating%20to%20the%20trust.");
        }

        boolean gatewayAvailable = isGatewayAvailable(settings);
        model.addAttribute("gatewayAvailable", gatewayAvailable);

        boolean donationsUnavailable =
                !whatsappAvailable && !gatewayAvailable;

        model.addAttribute("donationsUnavailable", donationsUnavailable);

        // Diagnostic logging; does not change payment availability.
        System.out.println(
                "DONATE DEBUG: whatsappEnabled="
                        + settings.isWhatsappEnabled()
                        + ", whatsappNumberPresent="
                        + (settings.getWhatsappNumber() != null
                        && !settings.getWhatsappNumber().isBlank())
                        + ", whatsappAvailable=" + whatsappAvailable
                        + ", gatewayAvailable=" + gatewayAvailable
                        + ", donationsUnavailable=" + donationsUnavailable);

        if (donationsUnavailable) {
            model.addAttribute(
                    "donationError",
                    DONATIONS_UNAVAILABLE_MESSAGE);
        }
    }
}
