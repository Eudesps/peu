package br.com.organizacaoacademica.tarefa.service;

import br.com.organizacaoacademica.tarefa.dto.ParticipanteTarefaResponse;
import br.com.organizacaoacademica.tarefa.entity.ConviteTarefa;
import br.com.organizacaoacademica.tarefa.entity.EstadoConvite;
import br.com.organizacaoacademica.tarefa.entity.EstadoTarefa;
import br.com.organizacaoacademica.tarefa.entity.ParticipanteTarefa;
import br.com.organizacaoacademica.tarefa.entity.Tarefa;
import br.com.organizacaoacademica.tarefa.entity.TipoTarefa;
import br.com.organizacaoacademica.tarefa.repository.ConviteTarefaRepository;
import br.com.organizacaoacademica.tarefa.repository.ParticipanteTarefaRepository;
import br.com.organizacaoacademica.tarefa.repository.SubtarefaRepository;
import br.com.organizacaoacademica.tarefa.repository.TarefaRepository;
import br.com.organizacaoacademica.usuario.entity.Usuario;
import br.com.organizacaoacademica.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class ParticipanteTarefaService {

	private final TarefaRepository tarefaRepository;
	private final ParticipanteTarefaRepository participanteRepository;
	private final ConviteTarefaRepository conviteRepository;
	private final SubtarefaRepository subtarefaRepository;
	private final UsuarioRepository usuarioRepository;

	public ParticipanteTarefaService(
			TarefaRepository tarefaRepository,
			ParticipanteTarefaRepository participanteRepository,
			ConviteTarefaRepository conviteRepository,
			SubtarefaRepository subtarefaRepository,
			UsuarioRepository usuarioRepository
	) {
		this.tarefaRepository = tarefaRepository;
		this.participanteRepository = participanteRepository;
		this.conviteRepository = conviteRepository;
		this.subtarefaRepository = subtarefaRepository;
		this.usuarioRepository = usuarioRepository;
	}

	@Transactional(readOnly = true)
	public List<ParticipanteTarefaResponse> listar(String emailAutenticado, Long tarefaId) {
		Long usuarioId = buscarUsuario(emailAutenticado).getId();
		Tarefa tarefa = tarefaRepository.findByIdAcessivelAoUsuario(tarefaId, usuarioId)
				.orElseThrow(TarefaNaoEncontradaException::new);
		if (tarefa.getTipo() != TipoTarefa.COMPARTILHADA) {
			throw new ColaboracaoNaoPermitidaException();
		}
		return participanteRepository.findAllByTarefa_IdOrderByAdicionadoEmAsc(tarefaId)
				.stream()
				.filter(participante -> !Objects.equals(participante.getUsuario().getId(), tarefa.getCriador().getId()))
				.map(participante -> new ParticipanteTarefaResponse(
						participante.getUsuario().getId(), participante.getUsuario().getNome()))
				.toList();
	}

	@Transactional
	public void remover(String emailAutenticado, Long tarefaId, Long participanteId) {
		Long criadorId = buscarUsuario(emailAutenticado).getId();
		Tarefa tarefa = tarefaRepository.findByIdAndCriador_IdForUpdate(tarefaId, criadorId)
				.orElseThrow(TarefaNaoEncontradaException::new);
		if (tarefa.getEstado() == EstadoTarefa.CONCLUIDA) {
			throw new TarefaConcluidaException();
		}
		if (tarefa.getTipo() != TipoTarefa.COMPARTILHADA) {
			throw new ColaboracaoNaoPermitidaException();
		}
		if (participanteId == null || participanteId.equals(criadorId)) {
			throw new ParticipanteNaoEncontradoException();
		}

		ParticipanteTarefa participante = participanteRepository
				.findByTarefa_IdAndUsuario_Id(tarefaId, participanteId).orElse(null);
		List<ConviteTarefa> convitesPendentes = conviteRepository.findAllByTarefa_IdAndUsuario_IdAndEstado(
				tarefaId, participanteId, EstadoConvite.PENDENTE);
		if (participante == null && convitesPendentes.isEmpty()) {
			throw new ParticipanteNaoEncontradoException();
		}

		if (participante != null) {
			subtarefaRepository.findAllByTarefa_IdAndResponsavel_Id(tarefaId, participanteId)
					.forEach(subtarefa -> subtarefa.removerResponsavel());
			participanteRepository.delete(participante);
		}
		convitesPendentes.forEach(ConviteTarefa::cancelar);
		subtarefaRepository.flush();
		participanteRepository.flush();
		conviteRepository.flush();
	}

	private Usuario buscarUsuario(String emailAutenticado) {
		String emailNormalizado = emailAutenticado.trim().toLowerCase(Locale.ROOT);
		return usuarioRepository.findByEmailIgnoreCase(emailNormalizado)
				.orElseThrow(() -> new IllegalStateException("A conta autenticada nao foi encontrada."));
	}
}
