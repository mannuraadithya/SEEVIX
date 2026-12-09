
package com.seevix.backend.config;

import com.seevix.backend.entity.User;
import com.seevix.backend.repository.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class SessionAuthenticationFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;

    public SessionAuthenticationFilter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        try {

            HttpSession session = request.getSession(false);

            if (session != null &&
                SecurityContextHolder.getContext().getAuthentication() == null) {

                Object userIdObject = session.getAttribute("userId");

                Long userId = convertUserId(userIdObject);

                if (userId != null) {

                    User user = userRepository.findById(userId).orElse(null);

                    if (user != null && user.getRole() != null) {

                        UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                user.getId(),
                                null,
                                List.of(
                                    new SimpleGrantedAuthority(
                                        "ROLE_" + user.getRole().name()
                                    )
                                )
                            );

                        SecurityContextHolder.getContext()
                            .setAuthentication(authentication);

                        System.out.println(
                            "SEEVIX AUTHENTICATED: " +
                            user.getEmail() +
                            " | ROLE: " +
                            user.getRole() +
                            " | REQUEST: " +
                            request.getMethod() +
                            " " +
                            request.getRequestURI()
                        );

                    } else {

                        System.out.println(
                            "SEEVIX AUTH WARNING: User not found for session ID: " +
                            userId
                        );
                    }
                }
            }

            filterChain.doFilter(request, response);

        } finally {

            // Prevent authentication from leaking between requests.
            SecurityContextHolder.clearContext();
        }
    }

    private Long convertUserId(Object userIdObject) {

        if (userIdObject == null) {
            return null;
        }

        if (userIdObject instanceof Long) {
            return (Long) userIdObject;
        }

        if (userIdObject instanceof Number) {
            return ((Number) userIdObject).longValue();
        }

        if (userIdObject instanceof String) {

            try {
                return Long.parseLong((String) userIdObject);
            } catch (NumberFormatException error) {
                return null;
            }
        }

        return null;
    }
}
