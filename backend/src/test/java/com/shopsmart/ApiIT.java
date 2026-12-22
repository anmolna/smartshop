package com.shopsmart;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Starts the whole application against PostgreSQL. Run with: mvn verify */
@SpringBootTest(properties = "app.import-catalog=false")
@AutoConfigureMockMvc
class ApiIT {
    @Autowired MockMvc mvc;

    private Cookie register() throws Exception {
        String body = """
                {"name":"Test","email":"%s@example.com","password":"password123"}
                """.formatted(UUID.randomUUID());
        return mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SS_TOKEN");
    }

    @Test
    void anonymousUsersAreRejected() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
    }

    @Test
    void customerCanBuyAProduct() throws Exception {
        Cookie user = register();
        mvc.perform(put("/api/cart/1").with(csrf()).cookie(user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/orders").with(csrf()).cookie(user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"address\":\"Bengaluru\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void customersCannotReadTheAuditLog() throws Exception {
        mvc.perform(get("/api/audit").cookie(register())).andExpect(status().isForbidden());
    }
}
