package com.astrovoluntario.repository;

import com.astrovoluntario.entity.Voluntario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VoluntarioRepository extends JpaRepository<Voluntario, Long> {

    Optional<Voluntario> findByUserId(Long userId);

    // Traz a conta na mesma consulta; causas e habilidades vêm em lote (@BatchSize)
    @Override
    @EntityGraph(attributePaths = "user")
    Page<Voluntario> findAll(Pageable pageable);

    boolean existsByUserId(Long userId);
}