package com.agri;

import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@SpringBootApplication
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Bean PasswordEncoder encoder() { return new BCryptPasswordEncoder(); }

    @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a
                .requestMatchers("/login", "/register", "/style.css", "/error").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/", true).permitAll())
            .logout(l -> l.logoutSuccessUrl("/login"))
            .build();
    }

    @Bean UserDetailsService users(JdbcTemplate db, LoginGuard guard) {
        return name -> db.query("SELECT * FROM users WHERE username=?",
                (r, i) -> User.withUsername(r.getString("username")).password(r.getString("password")).roles(r.getString("role")).accountLocked(guard.locked(name)).build(), name)
            .stream().findFirst().orElseThrow(() -> new UsernameNotFoundException(name));
    }

    // creates the "admin" account from the ADMIN_PASSWORD environment variable
    @Bean CommandLineRunner admin(JdbcTemplate db, PasswordEncoder enc) {
        return args -> {
            String p = System.getenv("ADMIN_PASSWORD");
            if (p != null && !p.isBlank())
                db.update("REPLACE INTO users VALUES('admin',?,'ADMIN')", enc.encode(p));
        };
    }
}
