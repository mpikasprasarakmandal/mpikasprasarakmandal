
package org.mpikas.donation;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendPasswordResetEmail(
            String recipientEmail,
            String resetUrl) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo(recipientEmail);
        message.setSubject(
                "Admin Password Reset - M.P.I.K.A. & S. Prasarak Mandal");

        message.setText(
                "Hello,\n\n"
                        + "A request was made to reset the administrator password "
                        + "for your trust website.\n\n"
                        + "Use the link below to reset your password. "
                        + "This link expires in 15 minutes and can be used only once:\n\n"
                        + resetUrl
                        + "\n\nIf you did not request this, you can ignore this email.\n\n"
                        + "Regards,\n"
                        + "M.P.I.K.A. & S. Prasarak Mandal");

        mailSender.send(message);
    }

    public void sendUsernameRecoveryEmail(
            String recipientEmail,
            String username) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo(recipientEmail);
        message.setSubject(
                "Admin Username Recovery - M.P.I.K.A. & S. Prasarak Mandal");

        message.setText(
                "Hello,\n\n"
                        + "Your administrator username is:\n\n"
                        + username
                        + "\n\nIf you did not request this email, "
                        + "please contact the trust administrator.\n\n"
                        + "Regards,\n"
                        + "M.P.I.K.A. & S. Prasarak Mandal");

        mailSender.send(message);
    }
}
