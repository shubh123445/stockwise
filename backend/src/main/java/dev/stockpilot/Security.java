package dev.stockpilot;

import static org.springframework.security.config.Customizer.withDefaults;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

@Configuration
@SecurityScheme(
        name = "bearer",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT")
class Security {
    @Bean
    SecretKey signingKey() throws Exception {
        return KeyGenerator.getInstance("HmacSHA256").generateKey();
    }

    @Bean
    JwtEncoder encoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder decoder(SecretKey key) {
        return NimbusJwtDecoder.withSecretKey(key).build();
    }

    @Bean
    SecurityFilterChain filter(HttpSecurity http) throws Exception {
        // Only bearer tokens in the Authorization header, no automatic browser credentials.
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        a ->
                                a.requestMatchers(
                                                "/api/login",
                                                "/error",
                                                "/v3/api-docs/**",
                                                "/swagger-ui/**",
                                                "/swagger-ui.html")
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .oauth2ResourceServer(o -> o.jwt(withDefaults()))
                .build();
    }
}

@RestController
class LoginController {
    private final JwtEncoder encoder;
    private final String password;

    LoginController(JwtEncoder encoder, @Value("${app.password}") String password) {
        this.encoder = encoder;
        this.password = password;
    }

    record Login(@NotBlank String username, @NotBlank String password) {}

    @PostMapping("/api/login")
    Map<String, String> login(@Valid @RequestBody Login login) {
        if (!"admin".equals(login.username())
                || !MessageDigest.isEqual(
                        password.getBytes(UTF_8), login.password().getBytes(UTF_8))) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        Instant now = Instant.now();
        var claims =
                JwtClaimsSet.builder()
                        .subject("admin")
                        .issuedAt(now)
                        .expiresAt(now.plus(8, ChronoUnit.HOURS))
                        .build();
        var headers = JwsHeader.with(MacAlgorithm.HS256).build();
        return Map.of(
                "token",
                encoder.encode(JwtEncoderParameters.from(headers, claims)).getTokenValue());
    }
}
