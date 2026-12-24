package com.it3180hust.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.it3180hust.exception.OrderException;
import com.it3180hust.exception.UserException;
import com.it3180hust.model.User;
import com.it3180hust.service.UserService;
import com.it3180hust.service.WalletService;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    private final WalletService walletService;
    private final UserService userService;

    public WalletController(WalletService walletService, UserService userService) {
        this.walletService = walletService;
        this.userService = userService;
    }

    @GetMapping("")
    public ResponseEntity<Map<String, Object>> getWallet(@RequestHeader("Authorization") String jwt)
            throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        return ResponseEntity.ok(walletService.getWalletSummary(user));
    }

    @PostMapping("/topup")
    public ResponseEntity<Map<String, Object>> topUpWallet(
            @RequestBody Map<String, Object> body,
            @RequestHeader("Authorization") String jwt) throws UserException, OrderException {
        User user = userService.findUserProfileByJwt(jwt);
        long amount = 0L;
        if (body != null && body.get("amount") instanceof Number num) {
            amount = num.longValue();
        }
        String channel = body != null && body.get("channel") != null ? String.valueOf(body.get("channel")) : "VIETQR";
        return ResponseEntity.ok(walletService.topUp(user, amount, channel));
    }
}
