package com.it3180hust.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.it3180hust.exception.UserException;
import com.it3180hust.model.User;
import com.it3180hust.repository.UserRepository;
import com.it3180hust.service.UserService;

@RestController 
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;
    private final UserRepository userRepository;

    public UserController(UserService userService, UserRepository userRepository){
        this.userService = userService;
        this.userRepository = userRepository;
    }

    @GetMapping("/profile")
    public ResponseEntity<User> getUserProfileHandler(
            @RequestHeader("Authorization") String jwt) throws UserException{
        User user = userService.findUserProfileByJwt(jwt);
        return new ResponseEntity<>(user, HttpStatus.OK);
    }

    @PutMapping("/profile")
    public ResponseEntity<User> updateUserProfileHandler(
            @RequestBody Map<String, String> body,
            @RequestHeader("Authorization") String jwt) throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        if (body != null) {
            if (body.containsKey("firstName") && body.get("firstName") != null) {
                user.setFirstName(body.get("firstName").trim());
            }
            if (body.containsKey("lastName") && body.get("lastName") != null) {
                user.setLastName(body.get("lastName").trim());
            }
            if (body.containsKey("mobile") && body.get("mobile") != null) {
                user.setMobile(body.get("mobile").trim());
            }
        }
        return ResponseEntity.ok(userRepository.save(user));
    }
}
