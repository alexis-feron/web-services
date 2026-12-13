package com.miamzy.security;

import com.miamzy.repository.PartnerAccessRepository;
import com.miamzy.service.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final PartnerAccessRepository partnerAccesses;

    public JwtAuthenticationFilter(JwtService jwtService, PartnerAccessRepository partnerAccesses) {
        this.jwtService = jwtService;
        this.partnerAccesses = partnerAccesses;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        String token = header.substring(7).trim();
        try {
            Claims claims = jwtService.parseAndValidate(token);
            String role = claims.get("role", String.class);

            if ("PARTNER".equals(role)) {
                UUID tokenId = UUID.fromString(claims.getId());
                if (!partnerAccesses.existsByIdAndRevokedFalse(tokenId)) {
                    SecurityContextHolder.clearContext();
                    chain.doFilter(request, response);
                    return;
                }
                String scope = claims.get("scope", String.class);
                List<SimpleGrantedAuthority> authorities = List.of(
                        new SimpleGrantedAuthority("ROLE_PARTNER"),
                        new SimpleGrantedAuthority("SCOPE_" + scope)
                );
                Map<String, String> details = new HashMap<>();
                if (claims.get("restaurantId") != null) {
                    details.put("restaurantId", claims.get("restaurantId", String.class));
                }
                if (claims.get("consumerId") != null) {
                    details.put("consumerId", claims.get("consumerId", String.class));
                }
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken("partner", null, authorities);
                auth.setDetails(details);
                SecurityContextHolder.getContext().setAuthentication(auth);
            } else {
                UUID userId = UUID.fromString(claims.getSubject());
                List<SimpleGrantedAuthority> authorities = new ArrayList<>();
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(userId, null, authorities);
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        } catch (JwtException | IllegalArgumentException e) {
            SecurityContextHolder.clearContext();
        }

        chain.doFilter(request, response);
    }
}