package br.com.organizacaoacademica.tarefa.service;

import br.com.organizacaoacademica.tarefa.dto.PainelResponse;
import br.com.organizacaoacademica.tarefa.dto.ProximoPrazoResponse;
import br.com.organizacaoacademica.tarefa.entity.EstadoTarefa;
import br.com.organizacaoacademica.tarefa.repository.TarefaRepository;
import br.com.organizacaoacademica.usuario.entity.Usuario;
import br.com.organizacaoacademica.usuario.repository.UsuarioRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
public class PainelService {

	private static final int LIMITE_PROXIMOS_PRAZOS = 5;

	private final TarefaRepository tarefaRepository;
	private final UsuarioRepository usuarioRepository;

	public PainelService(TarefaRepository tarefaRepository, UsuarioRepository usuarioRepository) {
		this.tarefaRepository = tarefaRepository;
		this.usuarioRepository = usuarioRepository;
	}

	@Transactional(readOnly = true)
	public PainelResponse buscar(String emailAutenticado) {
		String emailNormalizado = emailAutenticado.trim().toLowerCase(Locale.ROOT);
		Usuario usuario = usuarioRepository.findByEmailIgnoreCase(emailNormalizado)
				.orElseThrow(() -> new IllegalStateException("A conta autenticada não foi encontrada."));
		Long usuarioId = usuario.getId();
		LocalDate hoje = LocalDate.now();

		long total = tarefaRepository.contarTarefasAcessiveis(usuarioId);
		long pendentes = tarefaRepository.contarTarefasAcessiveisPorEstado(usuarioId, EstadoTarefa.ABERTA);
		long concluidas = tarefaRepository.contarTarefasAcessiveisPorEstado(usuarioId, EstadoTarefa.CONCLUIDA);
		long atrasadas = tarefaRepository.contarTarefasAtrasadasAcessiveis(
				usuarioId, EstadoTarefa.ABERTA, hoje);
		List<ProximoPrazoResponse> proximosPrazos = tarefaRepository.buscarProximosPrazosAcessiveis(
				usuarioId,
				EstadoTarefa.ABERTA,
				hoje,
				PageRequest.of(0, LIMITE_PROXIMOS_PRAZOS)
		).stream().map(tarefa -> new ProximoPrazoResponse(
				tarefa.getId(), tarefa.getTitulo(), tarefa.getPrazo())).toList();

		return new PainelResponse(total, pendentes, concluidas, atrasadas, proximosPrazos);
	}
}
