package com.shopsmart;

import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Starts the whole application against PostgreSQL. Run with: mvn verify */
@SpringBootTest(properties = {"app.import-catalog=false", "spring.mail.username=shop@example.com"})
@AutoConfigureMockMvc
class ApiIT {
    @Autowired MockMvc mvc;
    @MockitoBean JavaMailSender mail;
    @Autowired JdbcClient db;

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
    void passwordResetOtpWorksOnceAndEndsOldSessions() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        Cookie oldSession = mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(email)))
                .andReturn().getResponse().getCookie("SS_TOKEN");

        mvc.perform(post("/api/auth/forgot-password").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"%s\"}".formatted(email)))
                .andExpect(status().isNoContent());
        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, timeout(5000)).send(sent.capture());
        String code = sent.getValue().getText().replaceAll("(?s).*password is (\\d{6}).*", "$1");
        org.junit.jupiter.api.Assertions.assertEquals(email, sent.getValue().getTo()[0]);
        String reset = "{\"email\":\"%s\",\"code\":\"%s\",\"password\":\"new-password-456\"}".formatted(email, code);

        mvc.perform(post("/api/auth/reset-password").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(reset))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/reset-password").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(reset))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/products").cookie(oldSession)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"new-password-456\"}".formatted(email)))
                .andExpect(status().isOk());
    }

    @Test
    void adminSeesCustomersButCannotBuy() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        Cookie admin = mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Boss\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(email)))
                .andReturn().getResponse().getCookie("SS_TOKEN");
        db.sql("UPDATE users SET role = 'ADMIN' WHERE email = ?").param(email).update();

        mvc.perform(put("/api/cart/1").with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/orders").with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"address\":\"Bengaluru\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/payments/demo").with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"address\":\"Bengaluru\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/products/2/stock").with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stock\":7}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/products/2/stock").with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stock\":-1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/products/2/stock").with(csrf()).cookie(register())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stock\":7}"))
                .andExpect(status().isForbidden());
        Cookie buyer = register();
        mvc.perform(put("/api/cart/3").with(csrf()).cookie(buyer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"));
        String id = mvc.perform(post("/api/orders").with(csrf()).cookie(buyer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"address\":\"Bengaluru\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString().replaceAll("\\D", "");
        String cancel = "{\"delivery\":\"CANCELLED\"}";
        mvc.perform(patch("/api/admin/orders/" + id).with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(cancel))
                .andExpect(status().isNoContent());
        mvc.perform(patch("/api/admin/orders/" + id).with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(cancel))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/admin/summary").cookie(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/orders").cookie(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/customers").cookie(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/customers").cookie(register())).andExpect(status().isForbidden());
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
