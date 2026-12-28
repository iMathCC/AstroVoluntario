package com.astrovoluntario.service;

import com.astrovoluntario.entity.User;
import com.astrovoluntario.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public ContaAutenticada loadUserByUsername(String email) throws UsernameNotFoundException {

        //Busca o usuário no banco pelo email (a mensagem não inclui o email para ele não ir ao log)
        User user = userRepository.findByEmail(email)
                // Contas antigas podem ter email com maiúsculas
                .or(() -> userRepository.findByEmailIgnoreCase(email))
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));

        return new ContaAutenticada(user);
    }
}
