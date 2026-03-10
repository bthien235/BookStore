package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class PasswordResetMailService {
    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String fromAddress;
    @Value("${spring.mail.password:}")
    private String smtpPassword;

    public void sendResetPasswordEmail(User user, String token, String appBaseUrl) {
        if (fromAddress == null || fromAddress.isBlank() || smtpPassword == null || smtpPassword.isBlank()) {
            throw new IllegalStateException("SMTP username/password is empty. Please set MAIL_USERNAME and MAIL_PASSWORD.");
        }

        String baseUrl = (appBaseUrl == null || appBaseUrl.isBlank()) ? "http://localhost:8080" : appBaseUrl.trim();
        String resetLink = baseUrl + "/reset-password?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();
        if (fromAddress != null && !fromAddress.isBlank()) {
            message.setFrom(fromAddress);
        }
        message.setTo(user.getEmail());
        message.setSubject("Đặt lại mật khẩu - Tiệm Sách");
        message.setText(
                "Xin chào " + user.getUsername() + ",\n\n"
                        + "Bạn vừa yêu cầu đặt lại mật khẩu.\n"
                        + "Nhấn vào liên kết bên dưới để đặt lại mật khẩu (hiệu lực 30 phút):\n"
                        + resetLink + "\n\n"
                        + "Nếu bạn không yêu cầu, vui lòng bỏ qua email này."
        );

        try {
            mailSender.send(message);
        } catch (RuntimeException e) {
            log.error("Failed to send reset password email to {} via SMTP user {}. Cause: {}",
                    user.getEmail(), fromAddress, e.getMessage(), e);
            throw e;
        }
    }

    public void sendEmailChangeOtp(User user, String otpCode) {
        if (fromAddress == null || fromAddress.isBlank() || smtpPassword == null || smtpPassword.isBlank()) {
            throw new IllegalStateException("SMTP username/password is empty. Please set MAIL_USERNAME and MAIL_PASSWORD.");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(user.getEmail());
        message.setSubject("Mã OTP đổi email - Tiệm Sách");
        message.setText(
                "Xin chào " + user.getUsername() + ",\n\n"
                        + "Mã OTP để xác nhận đổi email của bạn là: " + otpCode + "\n"
                        + "Mã có hiệu lực trong 5 phút.\n\n"
                        + "Nếu bạn không yêu cầu, vui lòng bỏ qua email này."
        );

        try {
            mailSender.send(message);
        } catch (RuntimeException e) {
            log.error("Failed to send email-change OTP to {} via SMTP user {}. Cause: {}",
                    user.getEmail(), fromAddress, e.getMessage(), e);
            throw e;
        }
    }
}
