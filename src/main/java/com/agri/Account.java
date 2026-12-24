package com.agri;

import java.security.Principal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class Account {
    static final String STRONG = "(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,64}";
    private final JdbcTemplate db;
    private final PasswordEncoder enc;
    public Account(JdbcTemplate db, PasswordEncoder enc) { this.db = db; this.enc = enc; }

    @GetMapping("/account") public String account() { return "account"; }

    @PostMapping("/account") public String change(@RequestParam String current, @RequestParam String next, Principal who, Model m) {
        String hash = db.queryForObject("SELECT password FROM users WHERE username=?", String.class, who.getName());
        if (who.getName().equalsIgnoreCase("admin")) m.addAttribute("message", "Change the admin password when starting the app.");
        else if (!enc.matches(current, hash)) m.addAttribute("message", "Current password is wrong.");
        else if (!next.matches(STRONG)) m.addAttribute("message", "New password is too weak.");
        else {
            db.update("UPDATE users SET password=? WHERE username=?", enc.encode(next), who.getName());
            m.addAttribute("message", "Password changed.");
        }
        return "account";
    }

    @GetMapping("/admin/orders") public String orders(Model m) {
        m.addAttribute("orderList", db.queryForList("SELECT * FROM orders ORDER BY id DESC"));
        return "orders";
    }
}
