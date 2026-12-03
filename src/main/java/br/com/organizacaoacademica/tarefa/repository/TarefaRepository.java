package br.com.organizacaoacademica.tarefa.repository;

import br.com.organizacaoacademica.tarefa.OrdenacaoTarefa;
import br.com.organizacaoacademica.tarefa.dto.DisciplinaTarefaFiltroResponse;
import br.com.organizacaoacademica.tarefa.entity.EstadoTarefa;
import br.com.organizacaoacademica.tarefa.entity.PrioridadeTarefa;
import br.com.organizacaoacademica.tarefa.entity.ParticipanteTarefa;
import br.com.organizacaoacademica.tarefa.entity.Tarefa;
import br.com.organizacaoacademica.tarefa.entity.TipoTarefa;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Consultas de tarefas com opções de escopo pelo usuário criador. */
public interface TarefaRepository extends JpaRepository<Tarefa, Long>, JpaSpecificationExecutor<Tarefa> {

	@Override
	@EntityGraph(attributePaths = {"criador", "disciplina"})
	List<Tarefa> findAll(Specification<Tarefa> specification);

	@Query("""
			select distinct new br.com.organizacaoacademica.tarefa.dto.DisciplinaTarefaFiltroResponse(
				tarefa.disciplina.id, tarefa.disciplina.nome)
			from Tarefa tarefa
			where tarefa.disciplina is not null
			  and (tarefa.criador.id = :usuarioId or exists (
				  select participante.id from ParticipanteTarefa participante
				  where participante.tarefa = tarefa and participante.usuario.id = :usuarioId
			  ))
			order by tarefa.disciplina.nome
			""")
	List<DisciplinaTarefaFiltroResponse> buscarDisciplinasAcessiveis(@Param("usuarioId") Long usuarioId);

	@Query("""
			select count(tarefa) from Tarefa tarefa
			where tarefa.criador.id = :usuarioId or exists (
				select participante.id from ParticipanteTarefa participante
				where participante.tarefa = tarefa and participante.usuario.id = :usuarioId
			)
			""")
	long contarTarefasAcessiveis(@Param("usuarioId") Long usuarioId);

	@Query("""
			select count(tarefa) from Tarefa tarefa
			where tarefa.estado = :estado
			  and (tarefa.criador.id = :usuarioId or exists (
				  select participante.id from ParticipanteTarefa participante
				  where participante.tarefa = tarefa and participante.usuario.id = :usuarioId
			  ))
			""")
	long contarTarefasAcessiveisPorEstado(
			@Param("usuarioId") Long usuarioId,
			@Param("estado") EstadoTarefa estado
	);

	@Query("""
			select count(tarefa) from Tarefa tarefa
			where tarefa.estado = :estado and tarefa.prazo < :hoje
			  and (tarefa.criador.id = :usuarioId or exists (
				  select participante.id from ParticipanteTarefa participante
				  where participante.tarefa = tarefa and participante.usuario.id = :usuarioId
			  ))
			""")
	long contarTarefasAtrasadasAcessiveis(
			@Param("usuarioId") Long usuarioId,
			@Param("estado") EstadoTarefa estado,
			@Param("hoje") LocalDate hoje
	);

	@Query("""
			select tarefa from Tarefa tarefa
			where tarefa.estado = :estado and tarefa.prazo >= :hoje
			  and (tarefa.criador.id = :usuarioId or exists (
				  select participante.id from ParticipanteTarefa participante
				  where participante.tarefa = tarefa and participante.usuario.id = :usuarioId
			  ))
			order by tarefa.prazo asc, tarefa.id asc
			""")
	List<Tarefa> buscarProximosPrazosAcessiveis(
			@Param("usuarioId") Long usuarioId,
			@Param("estado") EstadoTarefa estado,
			@Param("hoje") LocalDate hoje,
			Pageable pageable
	);

	default List<Tarefa> buscarComFiltrosAcessiveisAoUsuario(
			Long usuarioId,
			Long disciplinaId,
			LocalDate prazoInicio,
			LocalDate prazoFim,
			PrioridadeTarefa prioridade,
			EstadoTarefa estado,
			TipoTarefa tipo,
			OrdenacaoTarefa ordenarPor,
			Sort.Direction direcao
	) {
		Specification<Tarefa> filtros = (root, query, builder) -> {
			List<Predicate> condicoes = new ArrayList<>();
			Subquery<Long> participacoes = query.subquery(Long.class);
			var participante = participacoes.from(ParticipanteTarefa.class);
			participacoes.select(participante.get("tarefa").get("id"));
			participacoes.where(
					builder.equal(participante.get("usuario").get("id"), usuarioId),
					builder.equal(participante.get("tarefa").get("id"), root.get("id"))
			);
			condicoes.add(builder.or(
					builder.equal(root.get("criador").get("id"), usuarioId),
					builder.exists(participacoes)
			));
			if (disciplinaId != null) {
				condicoes.add(builder.equal(root.get("disciplinaId"), disciplinaId));
			}
			if (prazoInicio != null) {
				condicoes.add(builder.greaterThanOrEqualTo(root.<LocalDate>get("prazo"), prazoInicio));
			}
			if (prazoFim != null) {
				condicoes.add(builder.lessThanOrEqualTo(root.<LocalDate>get("prazo"), prazoFim));
			}
			if (prioridade != null) {
				condicoes.add(builder.equal(root.get("prioridade"), prioridade));
			}
			if (estado != null) {
				condicoes.add(builder.equal(root.get("estado"), estado));
			}
			if (tipo != null) {
				condicoes.add(builder.equal(root.get("tipo"), tipo));
			}
			var ordem = switch (ordenarPor) {
				case DISCIPLINA -> {
					var nomeDisciplina = root.join("disciplina", JoinType.LEFT).<String>get("nome");
					yield direcao.isAscending() ? builder.asc(nomeDisciplina) : builder.desc(nomeDisciplina);
				}
				case PRAZO -> direcao.isAscending()
						? builder.asc(root.<LocalDate>get("prazo"))
						: builder.desc(root.<LocalDate>get("prazo"));
				case PRIORIDADE -> {
					var prioridadeOrdenada = builder.selectCase(root.<PrioridadeTarefa>get("prioridade"))
						.when(PrioridadeTarefa.BAIXA, 1)
						.when(PrioridadeTarefa.MEDIA, 2)
						.when(PrioridadeTarefa.ALTA, 3);
					yield direcao.isAscending() ? builder.asc(prioridadeOrdenada) : builder.desc(prioridadeOrdenada);
				}
				case ESTADO -> {
					var estadoOrdenado = builder.selectCase(root.<EstadoTarefa>get("estado"))
						.when(EstadoTarefa.ABERTA, 1)
						.when(EstadoTarefa.CONCLUIDA, 2);
					yield direcao.isAscending() ? builder.asc(estadoOrdenado) : builder.desc(estadoOrdenado);
				}
			};
			query.orderBy(
					ordem,
					builder.asc(root.get("id"))
			);
			return builder.and(condicoes.toArray(Predicate[]::new));
		};
		return findAll(filtros);
	}

	Optional<Tarefa> findByIdAndCriador_Id(Long id, Long criadorId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select tarefa from Tarefa tarefa where tarefa.id = :tarefaId and tarefa.criador.id = :criadorId")
	Optional<Tarefa> findByIdAndCriador_IdForUpdate(
			@Param("tarefaId") Long tarefaId,
			@Param("criadorId") Long criadorId
	);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select tarefa from Tarefa tarefa where tarefa.id = :tarefaId")
	Optional<Tarefa> findByIdForUpdate(@Param("tarefaId") Long tarefaId);

	@Query("""
			select tarefa from Tarefa tarefa
			where tarefa.id = :tarefaId
			  and (tarefa.criador.id = :usuarioId or exists (
				  select participante.id from ParticipanteTarefa participante
				  where participante.tarefa = tarefa and participante.usuario.id = :usuarioId
			  ))
			""")
	Optional<Tarefa> findByIdAcessivelAoUsuario(
			@Param("tarefaId") Long tarefaId,
			@Param("usuarioId") Long usuarioId
	);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select tarefa from Tarefa tarefa
			where tarefa.id = :tarefaId
			  and (tarefa.criador.id = :usuarioId or exists (
				  select participante.id from ParticipanteTarefa participante
				  where participante.tarefa = tarefa and participante.usuario.id = :usuarioId
			  ))
			""")
	Optional<Tarefa> findByIdAcessivelAoUsuarioForUpdate(
			@Param("tarefaId") Long tarefaId,
			@Param("usuarioId") Long usuarioId
	);
}
