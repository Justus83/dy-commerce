package com.dycommerce.security;

import java.io.IOException;
import java.util.UUID;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

public class AccountStatusFilter extends OncePerRequestFilter {
    private final JdbcTemplate jdbc;
    public AccountStatusFilter(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException{
        Authentication auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth!=null&&auth.getPrincipal() instanceof Jwt jwt){String status=jdbc.query("SELECT account_status FROM app_users WHERE id=?",(rs,n)->rs.getString(1),jwt.getSubject()).stream().findFirst().orElse("SUSPENDED");if(!"ACTIVE".equals(status)){response.setStatus(403);response.setContentType("application/json");response.setCharacterEncoding("UTF-8");response.getWriter().write("{\"message\":\"This account is suspended. Contact platform support.\"}");return;}}
        java.util.regex.Matcher match=java.util.regex.Pattern.compile("^/api/(?:businesses|storefront)/([0-9a-fA-F-]{36})(?:/|$)").matcher(request.getRequestURI());
        if(match.find()){String status=jdbc.query("SELECT platform_status FROM businesses WHERE id=?",(rs,n)->rs.getString(1),match.group(1)).stream().findFirst().orElse("ARCHIVED");if(!"ACTIVE".equals(status)){response.setStatus(403);response.setContentType("application/json");response.setCharacterEncoding("UTF-8");response.getWriter().write("{\"message\":\"This business is suspended or archived.\"}");return;}}
        chain.doFilter(request,response);
    }
}
