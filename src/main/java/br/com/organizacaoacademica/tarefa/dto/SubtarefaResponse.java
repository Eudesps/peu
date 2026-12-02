package br.com.organizacaoacademica.tarefa.dto;

import br.com.organizacaoacademica.tarefa.entity.EstadoSubtarefa;

import java.time.Instant;

public record SubtarefaResponse(
		Long id,
		Long tarefaId,
		Long responsavelId,
		String responsavelNome,
		String titulo,
		String descricao,
		EstadoSubtarefa estado,
		Instant criadaEm,
		Instant atualizadaEm
) {
}
