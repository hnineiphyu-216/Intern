package com.bib.assignment3.config;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class LoginSuccessHandlerTest {

    @Test
    void redirectsMemberToMemberDashboard() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(request.getContextPath()).thenReturn("");

        UsernamePasswordAuthenticationToken authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        "member@example.test", null, List.of(new SimpleGrantedAuthority("ROLE_MEMBER")));

        new LoginSuccessHandler().onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/member");
    }

    @Test
    void redirectsUserToTaskList() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(request.getContextPath()).thenReturn("");

        UsernamePasswordAuthenticationToken authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        "user@example.test", null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        new LoginSuccessHandler().onAuthenticationSuccess(request, response, authentication);

        verify(response).sendRedirect("/tasks");
    }
}
