
package org.mpikas.donation;

import com.cloudinary.Cloudinary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class CloudinaryConfig {

    @Value("${CLOUDINARY_CLOUD_NAME:}")
    private String cloudName;

    @Value("${CLOUDINARY_API_KEY:}")
    private String apiKey;

    @Value("${CLOUDINARY_API_SECRET:}")
    private String apiSecret;

    @Bean
    public Cloudinary cloudinary() {
        if (cloudName.isBlank()
                || apiKey.isBlank()
                || apiSecret.isBlank()) {
            throw new IllegalStateException(
                    "Cloudinary credentials are missing. "
                            + "Configure CLOUDINARY_CLOUD_NAME, "
                            + "CLOUDINARY_API_KEY, and "
                            + "CLOUDINARY_API_SECRET in your environment."
            );
        }

        Map<String, Object> configuration = new HashMap<>();
        configuration.put("cloud_name", cloudName);
        configuration.put("api_key", apiKey);
        configuration.put("api_secret", apiSecret);
        configuration.put("secure", true);

        return new Cloudinary(configuration);
    }
}
