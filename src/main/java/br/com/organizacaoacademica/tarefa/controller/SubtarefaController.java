package br.com.organizacaoacademica.tarefa.controller;

import br.com.organizacaoacademica.tarefa.dto.EstadoSubtarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.SubtarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.SubtarefaResponse;
import br.com.organizacaoacademica.tarefa.service.SubtarefaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
public class SubtarefaController {

	private final SubtarefaService subtarefaService;

	public SubtarefaController(SubtarefaService subtarefaService) {
		this.subtarefaService = subtarefaService;
	}

	@GetMapping("/api/v1/tarefas/{tarefaId}/subtarefas")
	public List<SubtarefaResponse> listar(
			@PathVariable Long tarefaId,
			Authentication authentication
	) {
		return subtarefaService.listar(authentication.getName(), tarefaId);
	}

	@PostMapping("/api/v1/tarefas/{tarefaId}/subtarefas")
	public ResponseEntity<SubtarefaResponse> criar(
			@PathVariable Long tarefaId,
			@Valid @RequestBody SubtarefaRequest request,
			Authentication authentication
	) {
		SubtarefaResponse subtarefa = subtarefaService.criar(authentication.getName(), tarefaId, request);
		return ResponseEntity.created(URI.create(
				"/api/v1/tarefas/" + tarefaId + "/subtarefas/" + subtarefa.id())).body(subtarefa);
	}

	@PutMapping("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}")
	public SubtarefaResponse editar(
			@PathVariable Long tarefaId,
			@PathVariable Long subtarefaId,
			@Valid @RequestBody SubtarefaRequest request,
			Authentication authentication
	) {
		return subtarefaService.editar(authentication.getName(), tarefaId, subtarefaId, request);
	}

	@DeleteMapping("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}")
	public ResponseEntity<Void> excluir(
			@PathVariable Long tarefaId,
			@PathVariable Long subtarefaId,
			Authentication authentication
	) {
		subtarefaService.excluir(authentication.getName(), tarefaId, subtarefaId);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
	}

	@PatchMapping("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}/progresso")
	public SubtarefaResponse alterarProgresso(
			@PathVariable Long tarefaId,
			@PathVariable Long subtarefaId,
			@Valid @RequestBody EstadoSubtarefaRequest request,
			Authentication authentication
	) {
		return subtarefaService.alterarProgresso(authentication.getName(), tarefaId, subtarefaId, request);
	}
}
