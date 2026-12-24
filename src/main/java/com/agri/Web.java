package com.agri;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class Web {
    private final JdbcTemplate db;
    private final PasswordEncoder enc;
    Web(JdbcTemplate db, PasswordEncoder enc) { this.db = db; this.enc = enc; }

    private List<Map<String, Object>> fertilizers() { return db.queryForList("SELECT * FROM fertilizers WHERE active ORDER BY name"); }

    @GetMapping("/login") String login() { return "login"; }
    @GetMapping("/register") String register() { return "register"; }

    @PostMapping("/register") String create(@RequestParam String username, @RequestParam String password, Model m) {
        if (!username.matches("[A-Za-z0-9_]{3,30}") || username.equalsIgnoreCase("admin") || !password.matches(Account.STRONG)) {
            m.addAttribute("error", "Use 3 to 30 letters or numbers for the name and 8 to 64 characters with a capital, small letter, number and symbol for the password.");
            return "register";
        }
        try { db.update("INSERT INTO users VALUES(?,?,'USER')", username, enc.encode(password)); }
        catch (DuplicateKeyException e) { m.addAttribute("error", "That username is taken."); return "register"; }
        return "redirect:/login?registered";
    }

    @GetMapping("/") String dashboard(@RequestParam(required = false) String district, Principal who, Model m) {
        m.addAttribute("crops", db.queryForObject("SELECT COUNT(*) FROM crops", Long.class));
        m.addAttribute("products", fertilizers().size());
        m.addAttribute("orders", db.queryForObject("SELECT COUNT(*) FROM orders WHERE username=?", Long.class, who.getName()));
        m.addAttribute("spent", db.queryForObject("SELECT COALESCE(SUM(total),0) FROM orders WHERE username=?", BigDecimal.class, who.getName()));
        m.addAttribute("districts", db.queryForList("SELECT DISTINCT district FROM crops ORDER BY district", String.class));
        m.addAttribute("district", district);
        m.addAttribute("results", db.queryForList("SELECT * FROM crops WHERE district=? ORDER BY name", district));
        return "dashboard";
    }

    @GetMapping("/shop") String shop(Model m) { m.addAttribute("items", fertilizers()); return "shop"; }

    @PostMapping("/cart/add") String add(@RequestParam int id, @RequestParam int qty, Principal who) {
        if (qty > 0 && qty <= 100)
            db.update("INSERT INTO cart SELECT ?, id, ? FROM fertilizers WHERE id=? AND active ON DUPLICATE KEY UPDATE qty=?", who.getName(), qty, id, qty);
        return "redirect:/cart";
    }

    @PostMapping("/cart/remove") String remove(@RequestParam int id, Principal who) {
        db.update("DELETE FROM cart WHERE username=? AND fertilizer_id=?", who.getName(), id);
        return "redirect:/cart";
    }

    private List<Map<String, Object>> cartOf(String user) {
        return db.queryForList("SELECT f.id, f.name, f.price, c.qty, f.price*c.qty AS amount FROM cart c JOIN fertilizers f ON f.id=c.fertilizer_id WHERE c.username=? AND f.active", user);
    }

    private BigDecimal total(List<Map<String, Object>> items) {
        return items.stream().map(i -> (BigDecimal) i.get("amount")).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @GetMapping("/cart") String cart(Principal who, Model m) {
        var items = cartOf(who.getName());
        m.addAttribute("items", items);
        m.addAttribute("total", total(items));
        m.addAttribute("history", db.queryForList("SELECT * FROM orders WHERE username=? ORDER BY id DESC", who.getName()));
        return "cart";
    }

    @Transactional
    @PostMapping("/checkout") public String checkout(@RequestParam String address, Principal who) {
        var items = cartOf(who.getName());
        if (items.isEmpty() || address.isBlank() || address.length() > 250) return "redirect:/cart?invalid";
        for (var i : items)
            if (db.update("UPDATE fertilizers SET stock=stock-? WHERE id=? AND stock>=?", i.get("qty"), i.get("id"), i.get("qty")) == 0)
                throw new IllegalStateException("Not enough stock for " + i.get("name"));
        // deleting first stops a double click from placing two orders
        if (db.update("DELETE FROM cart WHERE username=?", who.getName()) == 0) throw new IllegalStateException("Cart already checked out");
        String summary = String.join(", ", items.stream().map(i -> i.get("name") + " x " + i.get("qty")).toList());
        db.update("INSERT INTO orders(username,address,items,total) VALUES(?,?,?,?)",
                who.getName(), address, summary.substring(0, Math.min(summary.length(), 2000)), total(items));
        return "redirect:/cart?placed";
    }

    @ExceptionHandler(IllegalStateException.class) String failed() { return "redirect:/cart?stock"; }

    @GetMapping("/admin") String admin(Model m) {
        m.addAttribute("cropList", db.queryForList("SELECT * FROM crops ORDER BY district, name"));
        m.addAttribute("fertList", fertilizers());
        return "admin";
    }

    @PostMapping("/admin/crop") String saveCrop(@RequestParam(required = false) Integer id, @RequestParam String name,
            @RequestParam String district, @RequestParam String season, @RequestParam String fertilizer) {
        if (id == null) db.update("INSERT INTO crops(name,district,season,fertilizer) VALUES(?,?,?,?)", name, district, season, fertilizer);
        else db.update("UPDATE crops SET name=?,district=?,season=?,fertilizer=? WHERE id=?", name, district, season, fertilizer, id);
        return "redirect:/admin";
    }

    @PostMapping("/admin/fertilizer") String saveFert(@RequestParam(required = false) Integer id, @RequestParam String name,
            @RequestParam String description, @RequestParam BigDecimal price, @RequestParam int stock) {
        if (price.signum() <= 0 || stock < 0) return "redirect:/admin";
        if (id == null) db.update("INSERT INTO fertilizers(name,description,price,stock) VALUES(?,?,?,?)", name, description, price, stock);
        else db.update("UPDATE fertilizers SET name=?,description=?,price=?,stock=? WHERE id=?", name, description, price, stock, id);
        return "redirect:/admin";
    }

    @PostMapping("/admin/crop/delete") String delCrop(@RequestParam int id) { db.update("DELETE FROM crops WHERE id=?", id); return "redirect:/admin"; }
    @PostMapping("/admin/fertilizer/delete") String delFert(@RequestParam int id) { db.update("UPDATE fertilizers SET active=FALSE WHERE id=?", id); return "redirect:/admin"; }
}
