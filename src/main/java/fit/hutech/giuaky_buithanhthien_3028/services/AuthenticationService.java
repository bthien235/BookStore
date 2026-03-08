package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.dto.request.AuthenticationRequest;
import fit.hutech.giuaky_buithanhthien_3028.dto.response.AuthenticationResponse;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationService {
    AuthenticationManager authenticationManager;
    JwtService jwtService;

    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));

            UserDetails userDetails = jwtService.loadUser(request.getUsername());
            String token = jwtService.generateToken(userDetails);

            return AuthenticationResponse.builder()
                    .isAuthenticated(true)
                    .token(token)
                    .build();
        } catch (AuthenticationException ex) {
            return AuthenticationResponse.builder()
                    .isAuthenticated(false)
                    .token(null)
                    .build();
        }
    }
}
