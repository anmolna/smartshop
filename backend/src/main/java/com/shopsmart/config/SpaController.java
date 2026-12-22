package com.shopsmart.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Lets React Router handle page refreshes when the built frontend is served by Spring Boot. */
@Controller
public class SpaController {
    @GetMapping({"/login", "/register", "/forgot-password", "/cart", "/orders", "/assistant", "/manage", "/users", "/customers", "/dashboard", "/audit"})
    String index() {
        return "forward:/index.html";
    }
}
