package com.astrovoluntario.service;

import com.astrovoluntario.dto.VoluntarioRequestDTO;
import com.astrovoluntario.dto.VoluntarioResponseDTO;
import com.astrovoluntario.entity.Causa;
import com.astrovoluntario.entity.Habilidade;
import com.astrovoluntario.entity.User;
import com.astrovoluntario.entity.Voluntario;
import com.astrovoluntario.exception.ErroDeBanco;
import com.astrovoluntario.exception.PerfilJaExisteException;
import com.astrovoluntario.exception.PerfilNaoEncontradoException;
import com.astrovoluntario.exception.ReferenciaInexistenteException;
import com.astrovoluntario.mapper.VoluntarioMapper;
import com.astrovoluntario.repository.CausaRepository;
import com.astrovoluntario.repository.HabilidadeRepository;
import com.astrovoluntario.repository.UserRepository;
import com.astrovoluntario.repository.VoluntarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@Slf4j
public class VoluntarioService {

    private final VoluntarioRepository voluntarioRepository;
    private final UserRepository userRepository;
    private final HabilidadeRepository habilidadeRepository;
    private final CausaRepository causaRepository;
    private final VoluntarioMapper voluntarioMapper;

    @Transactional
    public VoluntarioResponseDTO criarPerfil(VoluntarioRequestDTO request) {
        User user = usuarioLogado();

        if (voluntarioRepository.existsByUserId(user.getId())) {
            throw new PerfilJaExisteException();
        }

        List<Habilidade> habilidades = buscar(habilidadeRepository, request.getHabilidades());
        List<Causa> causas = buscar(causaRepository, request.getCausas());
        validarIds(request, habilidades, causas);

        Voluntario voluntario = voluntarioMapper.toEntity(request);
        voluntario.setUser(user);
        voluntario.setHabilidades(habilidades);
        voluntario.setCausas(causas);

        try {
            voluntario = voluntarioRepository.saveAndFlush(voluntario);
        } catch (DataIntegrityViolationException e) {
            //Outra requisição criou o perfil depois da checagem acima
            throw ErroDeBanco.duplicidade(e) ? new PerfilJaExisteException() : e;
        }
        log.info("Perfil de voluntário criado para o usuário id={}", user.getId());

        return voluntarioMapper.toResponseDTO(voluntario);
    }

    @Transactional(readOnly = true)
    public VoluntarioResponseDTO meuPerfil() {
        return voluntarioRepository.findByUserId(usuarioLogado().getId())
                .map(voluntarioMapper::toResponseDTO)
                .orElseThrow(PerfilNaoEncontradoException::new);
    }

    @Transactional(readOnly = true)
    public List<VoluntarioResponseDTO> buscarTodos() {
        return voluntarioRepository.findAll().stream()
                .map(voluntarioMapper::toResponseDTO)
                .toList();
    }

    private User usuarioLogado() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
    }

    private static <T> List<T> buscar(JpaRepository<T, Long> repository, List<Long> ids) {
        return ids == null ? List.of() : repository.findAllById(ids);
    }

    private static void validarIds(VoluntarioRequestDTO request, List<Habilidade> habilidades, List<Causa> causas) {
        List<String> erros = new ArrayList<>();
        inexistentes(request.getHabilidades(), habilidades, Habilidade::getId)
                .ifPresent(ids -> erros.add("habilidades " + ids));
        inexistentes(request.getCausas(), causas, Causa::getId)
                .ifPresent(ids -> erros.add("causas " + ids));
        if (!erros.isEmpty()) {
            throw new ReferenciaInexistenteException(String.join("; ", erros));
        }
    }

    private static <T> Optional<Set<Long>> inexistentes(List<Long> pedidos, List<T> encontrados, Function<T, Long> id) {
        Set<Long> faltam = new TreeSet<>(pedidos == null ? List.of() : pedidos);
        encontrados.forEach(e -> faltam.remove(id.apply(e)));
        return faltam.isEmpty() ? Optional.empty() : Optional.of(faltam);
    }
}
