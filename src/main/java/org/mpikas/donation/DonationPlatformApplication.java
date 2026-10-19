package org.mpikas.donation;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@EnableScheduling
@SpringBootApplication
public class DonationPlatformApplication {

	public static void main(String[] args) {
		SpringApplication.run(DonationPlatformApplication.class, args);
	}

}
