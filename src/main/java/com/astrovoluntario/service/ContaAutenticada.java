package com.astrovoluntario.service;

import lombok.Getter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.List;

/** Conta carregada do banco, com a versão que os tokens dela precisam ter. */
@Getter
public class ContaAutenticada extends User {

    private final int versaoToken;

    ContaAutenticada(com.astrovoluntario.entity.User conta) {
        super(conta.getEmail(), conta.getSenha(),
                List.of(new SimpleGrantedAuthority("ROLE_" + conta.getRole().name())));
        this.versaoToken = conta.getVersaoToken();
    }
}
