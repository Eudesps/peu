package br.com.organizacaoacademica.tarefa.dto;

import java.util.List;

/** Resumo das tarefas visíveis para a conta autenticada. */
public record PainelResponse(
		long totalTarefas,
		long pendentes,
		long concluidas,
		long atrasadas,
		List<ProximoPrazoResponse> proximosPrazos
) {
}
