
package org.mpikas.donation;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentSettingsService {

    private final PaymentSettingsRepository repository;

    public PaymentSettingsService(PaymentSettingsRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public PaymentSettings getSettings() {
        return repository.findById(1L)
                .orElseGet(() -> {
                    PaymentSettings settings = new PaymentSettings();
                    settings.setId(1L);
                    settings.setGatewayEnabled(false);
                    settings.setWhatsappEnabled(true);
                    settings.setGatewayStatus("NOT_STARTED");

                    return repository.save(settings);
                });
    }

    @Transactional
    public PaymentSettings saveSettings(PaymentSettings settings) {
        settings.setId(1L);
        return repository.save(settings);
    }
}
