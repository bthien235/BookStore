package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IUserRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IRoleRepository;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class UserService implements UserDetailsService {
    @Autowired
    private IUserRepository userRepository;
    @Autowired
    private IRoleRepository roleRepository;

    @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = { Exception.class, Throwable.class })
    public void save(@NotNull User user) {

        if (userRepository.existsByUsername(user.getUsername())) {
            throw new RuntimeException("Username đã tồn tại");
        }

        if (userRepository.existsByEmail(user.getEmail())) {
            throw new RuntimeException("Email đã tồn tại");
        }

        if (userRepository.existsByPhone(user.getPhone())) {
            throw new RuntimeException("Số điện thoại đã tồn tại");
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
            user.setPassword(new BCryptPasswordEncoder().encode("oauth2user"));
            user.getRoles()
                    .add(roleRepository.findRoleById(fit.hutech.giuaky_buithanhthien_3028.constants.Role.USER.value));
            userRepository.save(user);
            log.info("Created new OAuth2 user: {}", email);
        }
    }
}