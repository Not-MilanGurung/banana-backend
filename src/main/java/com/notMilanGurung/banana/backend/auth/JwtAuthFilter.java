package com.notMilanGurung.banana.backend.auth;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.notMilanGurung.banana.backend.user.User;
import com.notMilanGurung.banana.backend.user.UserRepository;
import com.notMilanGurung.banana.backend.user.UserRole;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

  private final JwtService jwtService;
  private final CookieService cookieService;
  private final UserRepository userRepository;

  public JwtAuthFilter(JwtService jwtService, CookieService cookieService, UserRepository userRepository) {
    this.jwtService = jwtService;
    this.cookieService = cookieService;
    this.userRepository = userRepository;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest req) {
    return req.getServletPath().startsWith("/auth/");
  }

  @Override
  protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res,
                                  FilterChain chain) throws ServletException, IOException {
    String token = cookieService.read(req, CookieService.ACCESS);

    if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
      try {
        Claims claims = jwtService.parse(token);
        if ("access".equals(claims.get("type", String.class))) {
          UUID id = UUID.fromString(claims.getSubject());
          User user = userRepository.findById(id).orElse(null);
          if (user == null) {
            chain.doFilter(req, res);
            return;
          }
          if (user.isBanned()) {
            writeForbidden(res, "Account Banned", AuthService.formatBanMessage(user));
            return;
          }
          if (user.isPendingDeletion()) {
            writeForbidden(res, "Account Pending Deletion", AuthService.formatDeletionMessage(user));
            return;
          }

          UserRole role = user.getRole();
          AuthPrincipal principal = new AuthPrincipal(user.getId(), user.getUsername(), role);

          var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role.toString()));
          var auth = new UsernamePasswordAuthenticationToken(principal, null, authorities);
          SecurityContextHolder.getContext().setAuthentication(auth);
        }
      } catch (JwtException | IllegalArgumentException ignored) {
        System.err.println(ignored);
        // invalid/expired: stay unauthenticated, entry point returns 401
      }
    }
    chain.doFilter(req, res);
  }

  private void writeForbidden(HttpServletResponse res, String error, String message) throws IOException {
    cookieService.clearAuthCookies(res);
    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
    res.setContentType("application/json");
    res.setCharacterEncoding("UTF-8");
    res.getWriter().write("{\"error\":" + toJsonString(error) + ",\"message\":" + toJsonString(message) + "}");
  }

  private static String toJsonString(String value) {
    if (value == null) return "null";
    StringBuilder sb = new StringBuilder(value.length() + 2);
    sb.append('"');
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      switch (c) {
        case '"' -> sb.append("\\\"");
        case '\\' -> sb.append("\\\\");
        case '\n' -> sb.append("\\n");
        case '\r' -> sb.append("\\r");
        case '\t' -> sb.append("\\t");
        default -> {
          if (c < 0x20) {
            sb.append(String.format("\\u%04x", (int) c));
          } else {
            sb.append(c);
          }
        }
      }
    }
    sb.append('"');
    return sb.toString();
  }
}