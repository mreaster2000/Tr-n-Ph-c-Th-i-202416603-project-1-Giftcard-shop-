package com.it3180hust.config;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import javax.crypto.SecretKey;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// đảm bảo bộ lọc thực hiện duy nhất một lần cho mỗi request gưi tới server
public class JwtValidator extends OncePerRequestFilter{

    private final SecretKey key;

    public JwtValidator(SecretKey key) {
        this.key = key;
    }

    // request: chứa dữ liệu gửi lên từ client
    // response: dữ liệu trả về client
    // filterChain: chuỗi các bộ lọc của Spring Security
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
    throws ServletException, IOException {
        // lấy giá trị chuỗi token từ Header của request --> là "Authorization"
        String jwt = request.getHeader(JwtConstant.JWT_HEADER);
        
        if (jwt != null && jwt.startsWith("Bearer ")){
            // cắt bỏ tiền tố "Bearer " để lấy chuỗi mã JWT thuần
            jwt = jwt.substring(7);  // 
            try{
                // khóa bí mật HMAC-SHA được truyền vào từ JwtProvider (app.jwt.secret)
                // dùng thư viện JJWT để xác minh SigningKey bằng "key"
                // kiểm tra tính toàn vẹn và hạn sử dụng của token
                // lấy đối tượng Claims (chứa thông tin/payload lưu trong token)
                Claims claims = Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(jwt).getBody();

                Object authoritiesClaim = claims.get("authorities");

                List<GrantedAuthority> auths = Collections.emptyList();

                if ((authoritiesClaim != null) && !String.valueOf(authoritiesClaim).equals("null")){
                    auths = AuthorityUtils.commaSeparatedStringToAuthorityList(String.valueOf(authoritiesClaim));
                }

                String email = String.valueOf(claims.get("email"));

                Authentication authentication = new UsernamePasswordAuthenticationToken(email, null, auths);

                // lưu đối tượng authentication vào SecurityContext
                SecurityContextHolder.getContext().setAuthentication(authentication);

            } catch (Exception e){
                // Token sai/hết hạn: trả 401 rõ ràng thay vì ném exception (trước đây gây lỗi 500).
                // Frontend (api.js) sẽ tự xóa token khi nhận 401.
                SecurityContextHolder.clearContext();
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"error\":\"Unauthorized\",\"message\":\"Invalid or expired token\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);

    }
}