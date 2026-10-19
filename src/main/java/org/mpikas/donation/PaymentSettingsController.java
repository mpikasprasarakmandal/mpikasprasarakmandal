
package org.mpikas.donation;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/payment-settings")
public class PaymentSettingsController {

    private final PaymentSettingsService paymentSettingsService;

    public PaymentSettingsController(
            PaymentSettingsService paymentSettingsService) {
        this.paymentSettingsService = paymentSettingsService;
    }

    @GetMapping
    public String paymentSettings(Model model) {
        model.addAttribute(
                "settings",
                paymentSettingsService.getSettings()
        );

        return "payment-settings";
    }

    @PostMapping
    public String savePaymentSettings(
            PaymentSettings submittedSettings,
            RedirectAttributes redirectAttributes) {

        PaymentSettings currentSettings =
                paymentSettingsService.getSettings();

        currentSettings.setGatewayEnabled(
                submittedSettings.isGatewayEnabled());

        currentSettings.setWhatsappEnabled(
                submittedSettings.isWhatsappEnabled());

        currentSettings.setWhatsappNumber(
                submittedSettings.getWhatsappNumber());

        currentSettings.setUpiId(
                submittedSettings.getUpiId());

        currentSettings.setBankAccountName(
                submittedSettings.getBankAccountName());

        currentSettings.setBankName(
                submittedSettings.getBankName());

        currentSettings.setBankAccountNumber(
                submittedSettings.getBankAccountNumber());

        currentSettings.setBankIfsc(
                submittedSettings.getBankIfsc());

        // Do not let an ordinary form submission mark a gateway
        // as active. Activation requires verified setup.
        paymentSettingsService.saveSettings(currentSettings);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Payment settings saved successfully."
        );

        return "redirect:/admin/payment-settings";
    }
}
