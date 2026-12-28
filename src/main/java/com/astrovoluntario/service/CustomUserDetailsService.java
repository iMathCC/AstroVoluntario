package com.astrovoluntario.service;

import com.astrovoluntario.entity.User;
import com.astrovoluntario.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {

        //Busca o usuário no banco pelo email (a mensagem não inclui o email para ele não ir ao log)
        User user = userRepository.findByEmail(email)
                // Contas antigas podem ter email com maiúsculas
                .or(() -> userRepository.findByEmailIgnoreCase(email))
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));

        //Converte User para UserDetails
        List<SimpleGrantedAuthority> authorities = Collections.singletonList(
                new SimpleGrantedAuthority("ROLE_" + user.getRole().name())
        );

        return new org.springframework.security.core.userdetails.User(
                user.getEmail(),
                user.getSenha(),
                authorities
        );
    }
}
