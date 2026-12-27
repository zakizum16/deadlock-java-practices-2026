package ru.etu.deadlock.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public record LoginRequest(@Email @NotBlank @Size(max = 254) String email,
                               @NotBlank @Size(max = 72) String password) {
    }

    public record Identity(String email, List<String> roles) {
        static Identity of(Authentication auth) {
            return new Identity(auth.getName(), auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority).sorted().toList());
        }
    }

    public record Token(String header, String token) {
    }

    private final AuthenticationManager manager;
    private final HttpSessionSecurityContextRepository contexts;
    private final HttpSessionCsrfTokenRepository tokens;

    public AuthController(AuthenticationManager manager, HttpSessionSecurityContextRepository contexts,
                          HttpSessionCsrfTokenRepository tokens) {
        this.manager = manager;
        this.contexts = contexts;
        this.tokens = tokens;
    }

    @GetMapping("/csrf")
    public Token csrf(CsrfToken token) { return new Token(token.getHeaderName(), token.getToken()); }

    @GetMapping("/me")
    public Identity current(Authentication auth) { return Identity.of(auth); }

    @PostMapping("/login")
    public Identity login(@Valid @RequestBody LoginRequest body, HttpServletRequest req, HttpServletResponse res) {
        if (body.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds byte limit");
        Authentication auth;
        try {
            auth = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(body.email(), body.password()));
        } catch (AuthenticationException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        new ChangeSessionIdAuthenticationStrategy().onAuthentication(auth, req, res);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, req, res);
        tokens.saveToken(null, req, res); // Rotate token at successful sign-in.
        return Identity.of(auth);
    }
}
