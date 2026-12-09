package com.smartattendance.filter;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@Slf4j
public class NetworkRestrictionFilter extends OncePerRequestFilter {

    @Value("${checkin.allowed-networks:}")
    private String allowedNetworksConfig;

    private List<IpAddressMatcher> allowedMatchers;

    @PostConstruct
    public void init() {
        if (allowedNetworksConfig == null || allowedNetworksConfig.isBlank()) {
            allowedMatchers = List.of(); // empty = restriction disabled
            log.info("NetworkRestrictionFilter: no networks configured - check-in is open to all IPs.");
            return;
        }

        allowedMatchers = java.util.Arrays.stream(allowedNetworksConfig.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(IpAddressMatcher::new)
                .toList();

        log.info("NetworkRestrictionFilter: check-in restricted to {} network(s): {}",
                allowedMatchers.size(), allowedNetworksConfig);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return allowedMatchers.isEmpty()
                || !request.getRequestURI().startsWith("/api/checkin");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String clientIp = resolveClientIp(request);
        boolean allowed = allowedMatchers.stream().anyMatch(m -> {
            try {
                return m.matches(clientIp);
            } catch (Exception e) {
                return false; // malformed IP - deny
            }
        });

        if (!allowed) {
            log.warn("NetworkRestrictionFilter: check-in blocked for IP {} - not in allowed networks.", clientIp);
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write("{\"valid\":false,\"reason\":\"NETWORK_RESTRICTED\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
