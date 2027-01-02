package example;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.transaction.annotation.Transactional;

// Analysis fixture only: never start an application from this deliberately risky configuration.
class SuspiciousConfig {
    SecurityFilterChain chain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.disable());
        NoOpPasswordEncoder.getInstance();
        return http.build();
    }

    void call() {
        this.write();
    }

    @Transactional
    private void write() {
        // No actual resource access in this fixture.
    }
}
