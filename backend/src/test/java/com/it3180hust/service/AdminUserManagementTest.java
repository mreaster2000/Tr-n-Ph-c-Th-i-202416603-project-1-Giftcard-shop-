package com.it3180hust.service;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.it3180hust.config.JwtProvider;
import com.it3180hust.model.User;
import com.it3180hust.repository.UserRepository;
import com.it3180hust.repository.WalletTransactionRepository;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminUserManagementTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private WalletTransactionRepository walletTransactionRepository;
    @Autowired
    private JwtProvider jwtProvider;

    private MockMvc mockMvc;
    private User admin;
    private User customer;
    private String adminBearer;
    private String userBearer;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        admin = userRepository.findByEmail("admin@giftcard.com");
        customer = userRepository.findByEmail("user@giftcard.com");

        adminBearer = "Bearer " + jwtProvider.generateToken(new UsernamePasswordAuthenticationToken(
                admin.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        userBearer = "Bearer " + jwtProvider.generateToken(new UsernamePasswordAuthenticationToken(
                customer.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }

    @Test
    void adminCanListUsersWithoutExposingPasswords() throws Exception {
        mockMvc.perform(get("/api/admin/users").header("Authorization", adminBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$[0].email").isNotEmpty())
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    void regularUserGets403OnAdminUsersEndpoint() throws Exception {
        mockMvc.perform(get("/api/admin/users").header("Authorization", userBearer))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanChangeAnotherUsersRoleButCannotDemoteSelf() throws Exception {
        mockMvc.perform(put("/api/admin/users/" + customer.getId() + "/role")
                        .header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ROLE_ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ROLE_ADMIN"));

        mockMvc.perform(put("/api/admin/users/" + admin.getId() + "/role")
                        .header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ROLE_USER\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminBalanceAdjustmentUpdatesBalanceAndWritesLedgerTx() throws Exception {
        long before = customer.getBalance();
        long beforeTxCount = walletTransactionRepository.findByUserIdOrderByCreatedAtDesc(customer.getId()).size();

        mockMvc.perform(put("/api/admin/users/" + customer.getId() + "/balance")
                        .header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":250000,\"note\":\"Promo compensation\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(before + 250000L));

        assertEquals(before + 250000L, userRepository.findById(customer.getId()).orElseThrow().getBalance());
        assertEquals(beforeTxCount + 1, walletTransactionRepository.findByUserIdOrderByCreatedAtDesc(customer.getId()).size());
    }
}
