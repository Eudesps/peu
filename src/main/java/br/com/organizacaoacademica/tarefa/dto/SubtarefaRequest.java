package br.com.organizacaoacademica.tarefa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubtarefaRequest(
		@NotBlank @Size(max = 160) String titulo,
		String descricao,
		Long responsavelId
) {
	public SubtarefaRequest {
		titulo = titulo == null ? null : titulo.trim();
		descricao = descricao == null || descricao.trim().isEmpty() ? null : descricao.trim();
	}
}
