package com.bib.assignment3.config;

import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class LoginSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        String target = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .anyMatch("ROLE_ADMIN"::equals)
                ? "/admin"
                : authentication.getAuthorities().stream()
                        .map(authority -> authority.getAuthority())
                        .anyMatch("ROLE_MANAGER"::equals)
                        ? "/manager"
                        : authentication.getAuthorities().stream()
                                .map(authority -> authority.getAuthority())
                                .anyMatch("ROLE_USER"::equals)
                                ? "/tasks"
                                : "/member";
        response.sendRedirect(request.getContextPath() + target);
    }
}
