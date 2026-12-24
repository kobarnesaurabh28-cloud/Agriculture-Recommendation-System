package com.agri;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class Advice {
    @ModelAttribute("isAdmin")
    public boolean isAdmin(HttpServletRequest request) { return request.isUserInRole("ADMIN"); }
}
