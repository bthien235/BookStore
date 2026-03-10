package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.constants.Provider;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IUserRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IRoleRepository;

import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class UserService implements UserDetailsService {
    private static final Pattern SIMPLE_EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9]{10}$");

    @Autowired
    private IUserRepository userRepository;
    @Autowired
    private IRoleRepository roleRepository;

    @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = { Exception.class, Throwable.class })
    public void save(@NotNull User user) {
        if (user.getProvider() == null || user.getProvider().isBlank()) {
            user.setProvider(Provider.LOCAL.value);
        }
        user.setPassword(new BCryptPasswordEncoder()
                .encode(user.getPassword()));

        userRepository.save(user);
    }

    // Gán role mặc định USER cho user mới
    @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = { Exception.class, Throwable.class })
    public void setDefaultRole(String username) {
        userRepository.findByUsername(username).ifPresent(user -> {
            user.getRoles()
                    .add(roleRepository.findRoleById(fit.hutech.giuaky_buithanhthien_3028.constants.Role.USER.value));
            userRepository.save(user);
        });
    }

    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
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

        existing.setEmail(safeEmail);
        existing.setPhone(safePhone);
        userRepository.save(existing);
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    // Lưu user từ OAuth2 và gán role mặc định
    @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = { Exception.class, Throwable.class })
    public void saveOauthUser(String email, String name) {
        Optional<User> existingUser = userRepository.findByUsername(email);
        if (existingUser.isEmpty()) {
            User user = new User();
            user.setUsername(email);
            user.setEmail(email);
            user.setProvider(Provider.GOOGLE.value);
            user.setPassword(new BCryptPasswordEncoder().encode("oauth2user"));
            user.getRoles()
                    .add(roleRepository.findRoleById(fit.hutech.giuaky_buithanhthien_3028.constants.Role.USER.value));
            userRepository.save(user);
            log.info("Created new OAuth2 user: {}", email);
        }
    }
}
