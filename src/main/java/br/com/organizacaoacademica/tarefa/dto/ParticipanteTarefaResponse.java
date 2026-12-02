package br.com.organizacaoacademica.tarefa.dto;

/** Identificação pública de uma pessoa com participação ativa na tarefa. */
public record ParticipanteTarefaResponse(Long usuarioId, String nome) {
}
