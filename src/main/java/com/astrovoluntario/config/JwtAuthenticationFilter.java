package com.astrovoluntario.config;

import com.astrovoluntario.service.ContaAutenticada;
import com.astrovoluntario.service.CustomUserDetailsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.Optional;

/**
 * Autentica a requisição quando o token é válido. Com token inválido a requisição segue anônima:
 * rotas públicas funcionam e as protegidas recebem 401 do {@link RespostasDeSeguranca}.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIXO = "Bearer ";

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final HandlerExceptionResolver exceptionResolver;

    public JwtAuthenticationFilter(JwtService jwtService, CustomUserDetailsService userDetailsService,
                                   @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith(PREFIXO)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                jwtService.extrairDadosValidos(authHeader.substring(PREFIXO.length()))
                        .flatMap(this::buscarUsuario)
                        .ifPresent(usuario -> autenticar(usuario, request));
            } catch (RuntimeException e) {
                // Falha nossa (ex.: banco fora do ar), não do token: 500 no mesmo formato dos outros erros.
                exceptionResolver.resolveException(request, response, null, e);
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private Optional<ContaAutenticada> buscarUsuario(JwtService.Dados token) {
        try {
            // A busca aceita diferença de maiúsculas para o login; o token só vale para a conta exata que o recebeu.
            return Optional.of(userDetailsService.loadUserByUsername(token.email()))
                    .filter(conta -> conta.getUsername().equals(token.email()))
                    // Depois de um logout, a versão da conta é maior que a dos tokens antigos
                    .filter(conta -> conta.getVersaoToken() == token.versao());
        } catch (UsernameNotFoundException e) {
            return Optional.empty();
        }
    }

    private void autenticar(UserDetails usuario, HttpServletRequest request) {
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(usuario, null, usuario.getAuthorities());
        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authToken);
    }
}
