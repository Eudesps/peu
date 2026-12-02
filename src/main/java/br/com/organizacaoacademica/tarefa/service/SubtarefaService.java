package br.com.organizacaoacademica.tarefa.service;

import br.com.organizacaoacademica.tarefa.dto.EstadoSubtarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.SubtarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.SubtarefaResponse;
import br.com.organizacaoacademica.tarefa.entity.EstadoTarefa;
import br.com.organizacaoacademica.tarefa.entity.ParticipanteTarefa;
import br.com.organizacaoacademica.tarefa.entity.Subtarefa;
import br.com.organizacaoacademica.tarefa.entity.Tarefa;
import br.com.organizacaoacademica.tarefa.entity.TipoTarefa;
import br.com.organizacaoacademica.tarefa.repository.ParticipanteTarefaRepository;
import br.com.organizacaoacademica.tarefa.repository.SubtarefaRepository;
import br.com.organizacaoacademica.tarefa.repository.TarefaRepository;
import br.com.organizacaoacademica.usuario.entity.Usuario;
import br.com.organizacaoacademica.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class SubtarefaService {

	private final SubtarefaRepository subtarefaRepository;
	private final TarefaRepository tarefaRepository;
	private final ParticipanteTarefaRepository participanteRepository;
	private final UsuarioRepository usuarioRepository;

	public SubtarefaService(
			SubtarefaRepository subtarefaRepository,
			TarefaRepository tarefaRepository,
			ParticipanteTarefaRepository participanteRepository,
			UsuarioRepository usuarioRepository
	) {
		this.subtarefaRepository = subtarefaRepository;
		this.tarefaRepository = tarefaRepository;
		this.participanteRepository = participanteRepository;
		this.usuarioRepository = usuarioRepository;
	}

	@Transactional(readOnly = true)
	public List<SubtarefaResponse> listar(String emailAutenticado, Long tarefaId) {
		Long usuarioId = buscarUsuario(emailAutenticado).getId();
		buscarTarefaAcessivel(tarefaId, usuarioId);
		return subtarefaRepository.findAllByTarefa_IdOrderByIdAsc(tarefaId)
				.stream().map(SubtarefaService::paraResposta).toList();
	}

	@Transactional
	public SubtarefaResponse criar(String emailAutenticado, Long tarefaId, SubtarefaRequest request) {
		validarDados(request);
		Usuario criador = buscarUsuario(emailAutenticado);
		Tarefa tarefa = buscarTarefaDoCriador(tarefaId, criador.getId());
		validarTarefaAberta(tarefa);
		Usuario responsavel = buscarResponsavelValido(tarefa, criador, request.responsavelId());
		Subtarefa subtarefa = new Subtarefa(tarefa, request.titulo(), request.descricao(), responsavel);
		return paraResposta(subtarefaRepository.saveAndFlush(subtarefa));
	}

	@Transactional
	public SubtarefaResponse editar(
			String emailAutenticado,
			Long tarefaId,
			Long subtarefaId,
			SubtarefaRequest request
	) {
		validarDados(request);
		Usuario criador = buscarUsuario(emailAutenticado);
		Tarefa tarefa = buscarTarefaDoCriador(tarefaId, criador.getId());
		validarTarefaAberta(tarefa);
		Subtarefa subtarefa = buscarSubtarefa(tarefaId, subtarefaId);
		Usuario responsavel = buscarResponsavelValido(tarefa, criador, request.responsavelId());
		subtarefa.alterarDados(request.titulo(), request.descricao(), responsavel);
		return paraResposta(subtarefaRepository.saveAndFlush(subtarefa));
	}

	@Transactional
	public void excluir(String emailAutenticado, Long tarefaId, Long subtarefaId) {
		Long criadorId = buscarUsuario(emailAutenticado).getId();
		Tarefa tarefa = buscarTarefaDoCriador(tarefaId, criadorId);
		validarTarefaAberta(tarefa);
		subtarefaRepository.delete(buscarSubtarefa(tarefaId, subtarefaId));
		subtarefaRepository.flush();
	}

	@Transactional
	public SubtarefaResponse alterarProgresso(
			String emailAutenticado,
			Long tarefaId,
			Long subtarefaId,
			EstadoSubtarefaRequest request
	) {
		if (request == null || request.estado() == null) {
			throw new SubtarefaDadosInvalidosException();
		}
		Usuario usuario = buscarUsuario(emailAutenticado);
		Tarefa tarefa = buscarTarefaAcessivelParaAtualizacao(tarefaId, usuario.getId());
		validarTarefaAberta(tarefa);
		Subtarefa subtarefa = buscarSubtarefa(tarefaId, subtarefaId);

		boolean criador = tarefa.getCriador().getId().equals(usuario.getId());
		boolean responsavelParticipante = tarefa.getTipo() == TipoTarefa.COMPARTILHADA
				&& subtarefa.getResponsavel() != null
				&& subtarefa.getResponsavel().getId().equals(usuario.getId())
				&& participanteRepository.existsByTarefa_IdAndUsuario_Id(tarefaId, usuario.getId());
		if (!criador && !responsavelParticipante) {
			throw new SubtarefaAcessoNegadoException();
		}

		subtarefa.alterarEstado(request.estado());
		return paraResposta(subtarefaRepository.saveAndFlush(subtarefa));
	}

	private Usuario buscarResponsavelValido(Tarefa tarefa, Usuario criador, Long responsavelId) {
		if (responsavelId == null) {
			return null;
		}
		if (criador.getId().equals(responsavelId)) {
			return criador;
		}
		if (tarefa.getTipo() == TipoTarefa.COMPARTILHADA
				&& participanteRepository.existsByTarefa_IdAndUsuario_Id(tarefa.getId(), responsavelId)) {
			return usuarioRepository.findById(responsavelId)
					.orElseThrow(SubtarefaDadosInvalidosException::new);
		}
		throw new SubtarefaDadosInvalidosException();
	}

	private Usuario buscarUsuario(String emailAutenticado) {
		String emailNormalizado = emailAutenticado.trim().toLowerCase(Locale.ROOT);
		return usuarioRepository.findByEmailIgnoreCase(emailNormalizado)
				.orElseThrow(() -> new IllegalStateException("A conta autenticada nao foi encontrada."));
	}

	private Tarefa buscarTarefaDoCriador(Long tarefaId, Long criadorId) {
		return tarefaRepository.findByIdAndCriador_IdForUpdate(tarefaId, criadorId)
				.orElseThrow(TarefaNaoEncontradaException::new);
	}

	private Tarefa buscarTarefaAcessivel(Long tarefaId, Long usuarioId) {
		return tarefaRepository.findByIdAcessivelAoUsuario(tarefaId, usuarioId)
				.orElseThrow(TarefaNaoEncontradaException::new);
	}

	private Tarefa buscarTarefaAcessivelParaAtualizacao(Long tarefaId, Long usuarioId) {
		return tarefaRepository.findByIdAcessivelAoUsuarioForUpdate(tarefaId, usuarioId)
				.orElseThrow(TarefaNaoEncontradaException::new);
	}

	private Subtarefa buscarSubtarefa(Long tarefaId, Long subtarefaId) {
		return subtarefaRepository.findByIdAndTarefa_Id(subtarefaId, tarefaId)
				.orElseThrow(SubtarefaNaoEncontradaException::new);
	}

	private static void validarDados(SubtarefaRequest request) {
		if (request == null || request.titulo() == null || request.titulo().isBlank()
				|| request.titulo().length() > 160) {
			throw new SubtarefaDadosInvalidosException();
		}
	}

	private static void validarTarefaAberta(Tarefa tarefa) {
		if (tarefa.getEstado() == EstadoTarefa.CONCLUIDA) {
			throw new TarefaConcluidaException();
		}
	}

	private static SubtarefaResponse paraResposta(Subtarefa subtarefa) {
		Usuario responsavel = subtarefa.getResponsavel();
		return new SubtarefaResponse(
				subtarefa.getId(),
				subtarefa.getTarefa().getId(),
				responsavel == null ? null : responsavel.getId(),
				responsavel == null ? null : responsavel.getNome(),
				subtarefa.getTitulo(),
				subtarefa.getDescricao(),
				subtarefa.getEstado(),
				subtarefa.getCriadaEm(),
				subtarefa.getAtualizadaEm()
		);
	}
}
