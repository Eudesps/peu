package br.com.organizacaoacademica.tarefa.repository;

import br.com.organizacaoacademica.tarefa.entity.ParticipanteTarefa;
import br.com.organizacaoacademica.tarefa.entity.ParticipanteTarefaId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ParticipanteTarefaRepository extends JpaRepository<ParticipanteTarefa, ParticipanteTarefaId> {

	boolean existsByTarefa_IdAndUsuario_Id(Long tarefaId, Long usuarioId);

	List<ParticipanteTarefa> findAllByTarefa_IdOrderByAdicionadoEmAsc(Long tarefaId);

	Optional<ParticipanteTarefa> findByTarefa_IdAndUsuario_Id(Long tarefaId, Long usuarioId);
}
