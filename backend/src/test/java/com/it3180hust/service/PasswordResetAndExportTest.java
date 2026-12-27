package com.it3180hust.service;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PasswordResetAndExportTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private String loginAs(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("jwt").asText();
    }

    @Test
    void forgotAndResetPasswordFlowWorksAndRejectsReusedCode() throws Exception {
        String email = "reset.tester@giftcard.com";
        mockMvc.perform(post("/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Reset",
                                "lastName", "Tester",
                                "email", email,
                                "password", "oldpass123"))))
                .andExpect(status().isCreated());

        MvcResult forgotRes = mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resetCode").isString())
                .andReturn();

        JsonNode forgotJson = objectMapper.readTree(forgotRes.getResponse().getContentAsString());
        String code = forgotJson.get("resetCode").asText();

        mockMvc.perform(post("/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "code", code,
                                "newPassword", "newpass456"))))
                .andExpect(status().isOk());

        // Login works with new password
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "newpass456"))))
                .andExpect(status().isCreated());

        // Reusing the same OTP must fail
        mockMvc.perform(post("/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "code", code,
                                "newPassword", "another789"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordReturns404ForUnknownEmail() throws Exception {
        mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "nobody.here@giftcard.com"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminExportEndpointsReturnCsvAndBlockCustomers() throws Exception {
        String adminJwt = loginAs("admin@giftcard.com", "admin123");
        String userJwt = loginAs("user@giftcard.com", "user123");

        mockMvc.perform(get("/api/admin/export/orders")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("giftcard-orders.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("Order ID,Order Date,Customer")));

        mockMvc.perform(get("/api/admin/export/users")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("giftcard-users.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("User ID,Full Name,Email")))
                .andExpect(content().string(containsString("admin@giftcard.com")))
                .andExpect(content().string(not(containsString("$2a$"))))
                .andExpect(content().string(not(containsString("$2b$"))));

        mockMvc.perform(get("/api/admin/export/orders")
                        .header("Authorization", "Bearer " + userJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/export/users")
                        .header("Authorization", "Bearer " + userJwt))
                .andExpect(status().isForbidden());
    }
}
