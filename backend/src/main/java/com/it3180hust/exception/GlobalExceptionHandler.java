package com.it3180hust.exception;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.bind.MethodArgumentNotValidException;

import com.it3180hust.response.AuthResponse;

@RestControllerAdvice 
public class GlobalExceptionHandler {
    // xử lí lỗi liên quan tới bán vượt
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<AuthResponse> handleOptimisticLockingFailure(OptimisticLockingFailureException ex, WebRequest req){
        AuthResponse response = new AuthResponse();
        response.setMessage("Sản phẩm vừa có người đặt trước hoặc đã thay đổi. Vui lòng tải lại trang và thử lại!");
        
        return new ResponseEntity<>(response, HttpStatus.CONFLICT);
    } 

    // xử lí lỗi liên quan tới UserException (ví dụ email đã tồn tại, dữ liệu không hợp lệ)
    @ExceptionHandler(UserException.class)
    public ResponseEntity<AuthResponse> userExceptionHandler(UserException e){
        AuthResponse response = new AuthResponse();
        response.setMessage(e.getMessage());
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(CartItemException.class)
    public ResponseEntity<AuthResponse> cartItemExceptionHandler(CartItemException e){
        AuthResponse response = new AuthResponse();
        response.setMessage(e.getMessage());
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(OrderException.class)
    public ResponseEntity<AuthResponse> orderExceptionHandler(OrderException e){
        AuthResponse response = new AuthResponse();
        response.setMessage(e.getMessage());
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ProductException.class)
    public ResponseEntity<AuthResponse> ProductExceptionHandler(ProductException e){
        AuthResponse response = new AuthResponse();
        response.setMessage(e.getMessage());
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<AuthResponse> ValidationExceptionHandler(MethodArgumentNotValidException e){
        AuthResponse response = new AuthResponse();
        // lấy message báo lỗi mà admin viết sẵn, tránh lấy error log của hệ thống
        String erorMsg = e.getBindingResult().getAllErrors().get(0).getDefaultMessage();
        response.setMessage(erorMsg);
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }
    
    @ExceptionHandler (AccessDeniedException.class)
    public ResponseEntity<AuthResponse> accessDeniedExceptionHandler(AccessDeniedException e){
        AuthResponse response = new AuthResponse();
        response.setMessage(e.getMessage());
        return new ResponseEntity<>(response, HttpStatus.FORBIDDEN);
    }
}
