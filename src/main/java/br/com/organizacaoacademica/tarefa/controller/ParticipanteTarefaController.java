package br.com.organizacaoacademica.tarefa.controller;

import br.com.organizacaoacademica.tarefa.dto.ParticipanteTarefaResponse;
import br.com.organizacaoacademica.tarefa.service.ParticipanteTarefaService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ParticipanteTarefaController {

	private final ParticipanteTarefaService participanteService;

	public ParticipanteTarefaController(ParticipanteTarefaService participanteService) {
		this.participanteService = participanteService;
	}

	@GetMapping("/api/v1/tarefas/{tarefaId}/participantes")
	public List<ParticipanteTarefaResponse> listar(
			@PathVariable Long tarefaId,
			Authentication authentication
	) {
		return participanteService.listar(authentication.getName(), tarefaId);
	}

	@DeleteMapping("/api/v1/tarefas/{tarefaId}/participantes/{participanteId}")
	public ResponseEntity<Void> remover(
			@PathVariable Long tarefaId,
			@PathVariable Long participanteId,
			Authentication authentication
	) {
		participanteService.remover(authentication.getName(), tarefaId, participanteId);
		return ResponseEntity.noContent().build();
	}
}
