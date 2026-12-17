package org.hit.renalinsight.security.jwt;
import org.hit.renalinsight.repository.UserRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.ArrayList;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwt;private final UserRepository users;private final String adminEmail;
    public JwtAuthenticationFilter(JwtService jwt,UserRepository users,
        @org.springframework.beans.factory.annotation.Value("${application.admin.email:admin@renal.local}") String adminEmail) {this.jwt=jwt;this.users=users;this.adminEmail=adminEmail.strip();}
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
        String value=request.getHeader(HttpHeaders.AUTHORIZATION);
        if(value!=null && value.startsWith("Bearer ")) {
            try {
                var claims=jwt.verify(value.substring(7));
                // The sole configured admin cannot be disabled via the application. Allow its
                // signed, unexpired token to inspect database outages without a DB lookup.
                if("GET".equals(request.getMethod()) && (request.getContextPath()+"/api/admin/health").equals(request.getRequestURI())
                    && "ADMIN".equals(claims.role()) && adminEmail.equalsIgnoreCase(claims.email())) {
                    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                        claims.userId(),null,java.util.List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
                } else {
                var user=users.findById(claims.userId()).orElse(null);
                if(user!=null && user.isEnabled() && user.getRequestedUserType()==null) {
                    var authorities=new ArrayList<SimpleGrantedAuthority>();
                    authorities.add(new SimpleGrantedAuthority("ROLE_"+user.getRole().name()));
                    if(user.getUserType()!=null) authorities.add(new SimpleGrantedAuthority("TYPE_"+user.getUserType().name()));
                    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user.getId(),null,authorities));
                }
                }
            } catch(RuntimeException ignored) {SecurityContextHolder.clearContext();}
        }
        chain.doFilter(request,response);
    }
}
