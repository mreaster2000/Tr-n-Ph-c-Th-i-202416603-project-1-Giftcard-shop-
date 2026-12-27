package com.it3180hust.controller;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.it3180hust.config.JwtProvider;
import com.it3180hust.exception.UserException;
import com.it3180hust.model.PasswordResetToken;
import com.it3180hust.model.User;
import com.it3180hust.repository.PasswordResetTokenRepository;
import com.it3180hust.repository.UserRepository;
import com.it3180hust.request.ForgotPasswordRequest;
import com.it3180hust.request.LoginRequest;
import com.it3180hust.request.ResetPasswordRequest;
import com.it3180hust.response.AuthResponse;
import com.it3180hust.service.CartService;
import com.it3180hust.service.CustomUserServiceImplementation;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final int RESET_EXPIRY_MINUTES = 15;
    private final SecureRandom secureRandom = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final JwtProvider jwtProvider;
    private final PasswordEncoder passwordEncoder;
    private final CustomUserServiceImplementation customUserService;
    private final CartService cartService;
    private final boolean exposeResetCode;

    public AuthController(UserRepository userRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            CustomUserServiceImplementation customUserService,
            PasswordEncoder passwordEncoder,
            JwtProvider jwtProvider,
            CartService cartService,
            @Value("${app.auth.expose-reset-code:false}") boolean exposeResetCode) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.customUserService = customUserService;
        this.passwordEncoder = passwordEncoder;
        this.jwtProvider = jwtProvider;
        this.cartService = cartService;
        this.exposeResetCode = exposeResetCode;
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> createUserHandler(@RequestBody User user) throws UserException {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()
                || user.getPassword() == null || user.getPassword().isBlank()) {
            throw new UserException("Email and password are required.");
        }
        String email = user.getEmail().trim().toLowerCase();
        String password = user.getPassword();
        String firstName = user.getFirstName() != null ? user.getFirstName().trim() : "";
        String lastName = user.getLastName() != null ? user.getLastName().trim() : "";
        String mobile = user.getMobile() != null ? user.getMobile().trim() : null;

        User isEmailExist = userRepository.findByEmail(email);
        if (isEmailExist != null) {
            throw new UserException("Email is already used with another account.");
        }

        User createdUser = new User();
        createdUser.setPassword(passwordEncoder.encode(password));
        createdUser.setEmail(email);
        createdUser.setFirstName(firstName);
        createdUser.setLastName(lastName);
        createdUser.setMobile(mobile);
        createdUser.setCreatedAt(LocalDateTime.now());

        // Always assign ROLE_USER on public signup so clients cannot self-promote
        createdUser.setRole("ROLE_USER");

        User savedUser = userRepository.save(createdUser);
        cartService.createCart(savedUser);

        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(savedUser.getRole()));

        Authentication authentication = new UsernamePasswordAuthenticationToken(
                savedUser.getEmail(), savedUser.getPassword(), authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        String token = jwtProvider.generateToken(authentication);
        AuthResponse authResponse = new AuthResponse(token, "Signed Up Successfully");
        return new ResponseEntity<>(authResponse, HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> loginUserHandler(@Valid @RequestBody LoginRequest loginRequest) {
        String username = loginRequest.getEmail();
        String password = loginRequest.getPassword();

        Authentication authentication = authenticate(username, password);
        String token = jwtProvider.generateToken(authentication);

        AuthResponse authResponse = new AuthResponse(token, "Logged in Successfully");
        return new ResponseEntity<>(authResponse, HttpStatus.CREATED);
    }

    // Generate a 15-minute single-use 6-digit OTP stored in password_reset_token
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, Object>> forgotPassword(@RequestBody ForgotPasswordRequest req) {
        if (req == null || req.getEmail() == null || req.getEmail().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email is required."));
        }
        String email = req.getEmail().trim().toLowerCase();
        User user = userRepository.findByEmail(email);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "No account found with that email."));
        }

        passwordResetTokenRepository.deleteByEmail(email);

        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        LocalDateTime now = LocalDateTime.now();
        PasswordResetToken token = new PasswordResetToken();
        token.setEmail(email);
        token.setOtpCode(code);
        token.setCreatedAt(now);
        token.setExpiresAt(now.plusMinutes(RESET_EXPIRY_MINUTES));
        token.setUsed(false);
        passwordResetTokenRepository.save(token);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "Password reset code generated. Valid for " + RESET_EXPIRY_MINUTES + " minutes.");
        body.put("expiresInMinutes", RESET_EXPIRY_MINUTES);
        if (exposeResetCode) {
            body.put("resetCode", code);
        }
        return ResponseEntity.ok(body);
    }

    // Verify OTP and update the user's BCrypt password hash
    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, Object>> resetPassword(@RequestBody ResetPasswordRequest req) {
        if (req == null || req.getEmail() == null || req.getEmail().isBlank()
                || req.getCode() == null || req.getCode().isBlank()
                || req.getNewPassword() == null || req.getNewPassword().length() < 6) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Email, 6-digit code, and a new password (min 6 characters) are required."));
        }
        String email = req.getEmail().trim().toLowerCase();
        User user = userRepository.findByEmail(email);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "No account found with that email."));
        }

        Optional<PasswordResetToken> latest = passwordResetTokenRepository
                .findTopByEmailAndUsedFalseOrderByCreatedAtDesc(email);
        if (latest.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid or expired reset code."));
        }

        PasswordResetToken token = latest.get();
        if (token.getExpiresAt().isBefore(LocalDateTime.now())
                || !token.getOtpCode().equals(req.getCode().trim())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid or expired reset code."));
        }

        token.setUsed(true);
        passwordResetTokenRepository.save(token);

        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(user);

        return ResponseEntity.ok(Map.of("message", "Password updated successfully. You can now log in."));
    }

    private Authentication authenticate(String username, String password) {
        UserDetails userDetails;
        try {
            userDetails = customUserService.loadUserByUsername(username);
        } catch (UsernameNotFoundException e) {
            throw new BadCredentialsException("Invalid Email or Password");
        }

        if (!passwordEncoder.matches(password, userDetails.getPassword())) {
            throw new BadCredentialsException("Invalid Email or Password.");
        }

        return new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<AuthResponse> handleBadCredentialsException(BadCredentialsException e) {
        AuthResponse response = new AuthResponse();
        response.setMessage(e.getMessage());
        return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
    }
}
