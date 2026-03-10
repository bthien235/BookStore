package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.constants.Provider;
import fit.hutech.giuaky_buithanhthien_3028.entities.PasswordResetToken;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IPasswordResetTokenRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IRoleRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IUserRepository;
import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@Slf4j
public class UserService implements UserDetailsService {
    private static final Pattern SIMPLE_EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9]{10}$");
    private static final int PASSWORD_MIN_LENGTH = 6;
    private static final int RESET_TOKEN_EXPIRE_MINUTES = 30;

    @Autowired
    private IUserRepository userRepository;
    @Autowired
    private IRoleRepository roleRepository;
    @Autowired
    private IPasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired
    private PasswordResetMailService passwordResetMailService;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = { Exception.class, Throwable.class })
    public void save(@NotNull User user) {
        if (user.getProvider() == null || user.getProvider().isBlank()) {
            user.setProvider(Provider.LOCAL.value);
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        userRepository.save(user);
    }

    @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = { Exception.class, Throwable.class })
    public void setDefaultRole(String username) {
        userRepository.findByUsername(username).ifPresent(user -> {
            user.getRoles().add(roleRepository.findRoleById(fit.hutech.giuaky_buithanhthien_3028.constants.Role.USER.value));
            userRepository.save(user);
        });
    }

    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    public Optional<User> resolveCurrentUser(Authentication authentication) {
        if (authentication == null) {
            return Optional.empty();
        }
        Object principal = authentication.getPrincipal();

        if (principal instanceof User user) {
            return Optional.of(user);
        }
        if (principal instanceof UserDetails userDetails) {
            return userRepository.findByUsername(userDetails.getUsername());
        }
        if (principal instanceof OAuth2User oAuth2User) {
            String email = oAuth2User.getAttribute("email");
            String username = (email != null && !email.isBlank()) ? email : oAuth2User.getName();
            return userRepository.findByUsername(username);
        }
        if (principal instanceof String username && !"anonymousUser".equalsIgnoreCase(username)) {
            return userRepository.findByUsername(username);
        }
        return Optional.empty();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = { Exception.class, Throwable.class })
    public void updateProfile(String username, String email, String phone) {
        if (email != null && !email.trim().isBlank()) {
            updateEmail(username, email);
        }
        updatePhone(username, phone);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = { Exception.class, Throwable.class })
    public void updatePhone(String username, String phone) {
        User existing = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String safePhone = phone == null ? "" : phone.trim();
        if (safePhone.isBlank()) {
            safePhone = null;
        } else if (!PHONE_PATTERN.matcher(safePhone).matches()) {
            throw new IllegalArgumentException("Số điện thoại phải gồm đúng 10 chữ số.");
        }

        if (safePhone != null) {
            String currentPhone = existing.getPhone();
            boolean changed = currentPhone == null || !safePhone.equals(currentPhone.trim());
            if (changed && userRepository.existsByPhone(safePhone)) {
                throw new IllegalArgumentException("Số điện thoại đã được sử dụng.");
            }
        }

        existing.setPhone(safePhone);
        userRepository.save(existing);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = { Exception.class, Throwable.class })
    public void updateEmail(String username, String email) {
        User existing = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String safeEmail = email == null ? "" : email.trim();
        if (safeEmail.isBlank() || !SIMPLE_EMAIL_PATTERN.matcher(safeEmail).matches()) {
            throw new IllegalArgumentException("Email không hợp lệ.");
        }

        String provider = existing.getProvider() == null ? "" : existing.getProvider().trim();
        boolean oauthAccount = Provider.GOOGLE.value.equalsIgnoreCase(provider);
        if (oauthAccount && !safeEmail.equalsIgnoreCase(existing.getEmail())) {
            throw new IllegalArgumentException("Tài khoản Google không thể đổi email.");
        }

        if (!safeEmail.equalsIgnoreCase(existing.getEmail()) && userRepository.existsByEmail(safeEmail)) {
            throw new IllegalArgumentException("Email đã được sử dụng.");
        }

        existing.setEmail(safeEmail);
        userRepository.save(existing);
    }

    public void sendEmailChangeOtp(String username, String otpCode) {
        User existing = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String provider = existing.getProvider() == null ? "" : existing.getProvider().trim();
        if (Provider.GOOGLE.value.equalsIgnoreCase(provider)) {
            throw new IllegalArgumentException("Tài khoản Google không hỗ trợ đổi email tại đây.");
        }
        if (existing.getEmail() == null || existing.getEmail().isBlank()) {
            throw new IllegalArgumentException("Tài khoản chưa có email cũ để xác thực OTP.");
        }

        try {
            passwordResetMailService.sendEmailChangeOtp(existing, otpCode);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Không gửi được OTP. Vui lòng kiểm tra cấu hình SMTP.", e);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = { Exception.class, Throwable.class })
    public void changePassword(String username, String currentPassword, String newPassword, String confirmPassword) {
        User existing = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String provider = existing.getProvider() == null ? "" : existing.getProvider().trim();
        if (Provider.GOOGLE.value.equalsIgnoreCase(provider)) {
            throw new IllegalArgumentException("Tài khoản Google không hỗ trợ đổi mật khẩu tại đây.");
        }

        if (currentPassword == null || currentPassword.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập mật khẩu hiện tại.");
        }
        if (!passwordEncoder.matches(currentPassword, existing.getPassword())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không đúng.");
        }

        validateNewPassword(newPassword, confirmPassword);

        if (passwordEncoder.matches(newPassword.trim(), existing.getPassword())) {
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        }

        existing.setPassword(passwordEncoder.encode(newPassword.trim()));
        userRepository.save(existing);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = { Exception.class, Throwable.class })
    public Optional<String> createPasswordResetToken(String identity) {
        String safeIdentity = identity == null ? "" : identity.trim();
        if (safeIdentity.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập email hoặc tên đăng nhập.");
        }

        Optional<User> userOpt = SIMPLE_EMAIL_PATTERN.matcher(safeIdentity).matches()
                ? userRepository.findByEmail(safeIdentity)
                : userRepository.findByUsername(safeIdentity);

        if (userOpt.isEmpty()) {
            return Optional.empty();
        }

        User user = userOpt.get();
        String provider = user.getProvider() == null ? "" : user.getProvider().trim();
        if (Provider.GOOGLE.value.equalsIgnoreCase(provider)) {
            throw new IllegalArgumentException("Tài khoản Google vui lòng đăng nhập bằng Google.");
        }

        passwordResetTokenRepository.deleteByExpiresAtBefore(LocalDateTime.now());

        PasswordResetToken token = new PasswordResetToken();
        token.setToken(UUID.randomUUID().toString().replace("-", ""));
        token.setUser(user);
        token.setExpiresAt(LocalDateTime.now().plusMinutes(RESET_TOKEN_EXPIRE_MINUTES));
        passwordResetTokenRepository.save(token);
        return Optional.of(token.getToken());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = { Exception.class, Throwable.class })
    public void requestPasswordReset(String identity, String appBaseUrl) {
        String safeIdentity = identity == null ? "" : identity.trim();
        if (safeIdentity.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập email hoặc tên đăng nhập.");
        }

        Optional<User> userOpt = SIMPLE_EMAIL_PATTERN.matcher(safeIdentity).matches()
                ? userRepository.findByEmail(safeIdentity)
                : userRepository.findByUsername(safeIdentity);

        if (userOpt.isEmpty()) {
            return;
        }

        User user = userOpt.get();
        String provider = user.getProvider() == null ? "" : user.getProvider().trim();
        if (Provider.GOOGLE.value.equalsIgnoreCase(provider)) {
            return;
        }

        String token = createPasswordResetToken(safeIdentity)
                .orElseThrow(() -> new IllegalArgumentException("Không thể tạo liên kết đặt lại mật khẩu."));

        try {
            passwordResetMailService.sendResetPasswordEmail(user, token, appBaseUrl);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Không gửi được email. Vui lòng kiểm tra cấu hình SMTP.", e);
        }
    }

    public boolean isResetTokenValid(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }

        Optional<PasswordResetToken> tokenOpt = passwordResetTokenRepository.findByToken(token.trim());
        if (tokenOpt.isEmpty()) {
            return false;
        }

        PasswordResetToken resetToken = tokenOpt.get();
        if (resetToken.getUsedAt() != null) {
            return false;
        }

        return resetToken.getExpiresAt().isAfter(LocalDateTime.now());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = { Exception.class, Throwable.class })
    public void resetPassword(String token, String newPassword, String confirmPassword) {
        String safeToken = token == null ? "" : token.trim();
        if (safeToken.isBlank()) {
            throw new IllegalArgumentException("Token đặt lại mật khẩu không hợp lệ.");
        }

        PasswordResetToken resetToken = passwordResetTokenRepository.findByToken(safeToken)
                .orElseThrow(() -> new IllegalArgumentException("Liên kết đặt lại mật khẩu không hợp lệ."));

        if (resetToken.getUsedAt() != null) {
            throw new IllegalArgumentException("Liên kết đặt lại mật khẩu đã được sử dụng.");
        }
        if (!resetToken.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Liên kết đặt lại mật khẩu đã hết hạn.");
        }

        validateNewPassword(newPassword, confirmPassword);

        User user = resetToken.getUser();
        user.setPassword(passwordEncoder.encode(newPassword.trim()));
        userRepository.save(user);

        resetToken.setUsedAt(LocalDateTime.now());
        passwordResetTokenRepository.save(resetToken);
    }

    private void validateNewPassword(String newPassword, String confirmPassword) {
        String safeNewPassword = newPassword == null ? "" : newPassword.trim();
        String safeConfirmPassword = confirmPassword == null ? "" : confirmPassword.trim();

        if (safeNewPassword.length() < PASSWORD_MIN_LENGTH) {
            throw new IllegalArgumentException("Mật khẩu mới phải có ít nhất 6 ký tự.");
        }
        if (!safeNewPassword.equals(safeConfirmPassword)) {
            throw new IllegalArgumentException("Xác nhận mật khẩu không khớp.");
        }
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = { Exception.class, Throwable.class })
    public void saveOauthUser(String email, String name) {
        Optional<User> existingUser = userRepository.findByUsername(email);
        if (existingUser.isEmpty()) {
            User user = new User();
            user.setUsername(email);
            user.setEmail(email);
            user.setProvider(Provider.GOOGLE.value);
            user.setPassword(passwordEncoder.encode("oauth2user"));
            user.getRoles().add(roleRepository.findRoleById(fit.hutech.giuaky_buithanhthien_3028.constants.Role.USER.value));
            userRepository.save(user);
            log.info("Created new OAuth2 user: {}", email);
        }
    }
}
