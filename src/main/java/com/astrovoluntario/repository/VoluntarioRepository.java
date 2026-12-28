package com.astrovoluntario.repository;

import com.astrovoluntario.entity.Voluntario;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VoluntarioRepository extends JpaRepository<Voluntario, Long>, JpaSpecificationExecutor<Voluntario> {

    Optional<Voluntario> findByUserId(Long userId);

    // Trava a linha: duas alterações simultâneas do mesmo perfil são aplicadas uma depois da outra
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Voluntario v WHERE v.user.id = :userId")
    Optional<Voluntario> findByUserIdParaAlterar(Long userId);

    // Traz a conta na mesma consulta; causas e habilidades vêm em lote (@BatchSize)
    @Override
    @EntityGraph(attributePaths = "user")
    Page<Voluntario> findAll(Pageable pageable);

    List<Voluntario> findByCidadeAndEstado(String cidade, String estado);

    List<Voluntario> findByCidadeIgnoreCase(String cidade);

    boolean existsByUserId(Long userId);
}