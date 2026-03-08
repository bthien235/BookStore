package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.dto.request.AuthenticationRequest;
import fit.hutech.giuaky_buithanhthien_3028.dto.response.AuthenticationResponse;
import fit.hutech.giuaky_buithanhthien_3028.services.AuthenticationService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationController {
    AuthenticationService authenticationService;

    @PostMapping("/token")
    public ResponseEntity<AuthenticationResponse> authenticate(
            @RequestBody AuthenticationRequest request,
            HttpServletResponse servletResponse) {
        AuthenticationResponse authResponse = authenticationService.authenticate(request);
        if (Boolean.TRUE.equals(authResponse.getIsAuthenticated()) && authResponse.getToken() != null) {
            Cookie cookie = new Cookie("access_token", authResponse.getToken());
            cookie.setHttpOnly(true);
            cookie.setPath("/");
            servletResponse.addCookie(cookie);
            return ResponseEntity.ok(authResponse);
        }
        return ResponseEntity.status(401).body(authResponse);
    }
}
