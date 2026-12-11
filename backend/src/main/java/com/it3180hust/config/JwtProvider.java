package com.it3180hust.config;

import java.util.Date;
import java.util.stream.Collectors;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Class này sinh và giải mã JWT (JSON Web Token)
 */
@Service 
public class JwtProvider{
    /** key lấy được bằng thuật toán HMAC-SHA đổi từ secret (app.jwt.secret) sang dạng Byte */
    private final SecretKey key;

    /** Thời gian sống của token (ms), cấu hình qua app.jwt.expiration-ms */
    private final long expirationMs;

    public JwtProvider(@Value("${app.jwt.secret}") String secret,
                       @Value("${app.jwt.expiration-ms:86400000}") long expirationMs) {
        if (secret == null || secret.getBytes().length < 32) {
            throw new IllegalStateException(
                "app.jwt.secret (env JWT_SECRET) must be at least 32 bytes long for HMAC-SHA256.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes());
        this.expirationMs = expirationMs;
    }

    /** Khóa ký dùng chung cho JwtValidator */
    public SecretKey getKey() {
        return key;
    }

    /** Tạo token khi người dùng đăng nhập thành công */
    public String generateToken(Authentication auth){
        @SuppressWarnings("null")
                            // lấy ra danh sách các quyền (ROLE_CUSTOMER, ROLE_ADMIN)
        String authorities = auth.getAuthorities().stream()
                            .map(GrantedAuthority::getAuthority)
                            // nối các quyền thành một chuỗi duy nhất ngăn cách bằng dấu phẩy
                            // VD: ROLE_CUSTOMER,ROLE_ADMIN
                            .collect(Collectors.joining(","));
        
                            
                    // sử dụng thư viện jjwt để tạo chuỗi token
        String jwt = Jwts.builder()
                    // lưu thời điểm tạo token (ngày giờ hiện tại)
                    .setIssuedAt(new Date())
                    // thời điểm hết hạn token = hiện tại + app.jwt.expiration-ms (mặc định 24h)
                    .setExpiration(new Date(new Date().getTime() + expirationMs))
                    // nhúng thông tin 'email' vào phần thân (payload) của token
                    .claim("email", auth.getName())
                    // nhúng chuỗi các quyền (roles) vào Payload
                    .claim("authorities", authorities)
                    // ký điện tử lên token bằng khóa 'key' đảm bảo cho dữ liệu không bị thay đổi giữa chừng
                    .signWith(key).
                    // đóng gói và trả về chuỗi JWT hoàn chỉnh dạng 3 phần nối nhau bằng dấu chấm:
                    // header.payload.signature
                    compact();

        return jwt;
    }

    /** Trích xuất Email từ Token */
    public String getEmailFromToken(String jwt){
        // loại bỏ chuỗi "Bearer " từ jwt lấy được
        jwt = jwt.substring(7);

        Claims claims = Jwts.parserBuilder()
                        // đối chiếu kiểm tra chữ ký xem token có bị chỉnh sửa hay không
                        // thư viện sẽ tự động ném ra ngoại lệ (ExpiredJwtException, SignatureException,...)
                        .setSigningKey(key)
                        .build()
                        .parseClaimsJws(jwt)
                        // trả về đối tượng claims
                        .getBody();

        String email = String.valueOf(claims.get("email"));

        return email;
    }
}
