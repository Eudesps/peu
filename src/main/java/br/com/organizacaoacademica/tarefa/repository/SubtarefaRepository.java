package br.com.organizacaoacademica.tarefa.repository;

import br.com.organizacaoacademica.tarefa.entity.EstadoSubtarefa;
import br.com.organizacaoacademica.tarefa.entity.Subtarefa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubtarefaRepository extends JpaRepository<Subtarefa, Long> {

	List<Subtarefa> findAllByTarefa_IdOrderByIdAsc(Long tarefaId);

	List<Subtarefa> findAllByTarefa_IdAndResponsavel_Id(Long tarefaId, Long responsavelId);

	Optional<Subtarefa> findByIdAndTarefa_Id(Long id, Long tarefaId);

	boolean existsByTarefa_IdAndEstadoNot(Long tarefaId, EstadoSubtarefa estado);
}
