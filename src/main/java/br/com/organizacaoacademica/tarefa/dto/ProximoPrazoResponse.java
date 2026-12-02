package br.com.organizacaoacademica.tarefa.dto;

import java.time.LocalDate;

/** Informações necessárias para exibir um prazo no painel. */
public record ProximoPrazoResponse(Long tarefaId, String titulo, LocalDate prazo) {
}
