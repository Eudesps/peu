package br.com.organizacaoacademica.tarefa.service;

public class ParticipanteNaoEncontradoException extends RuntimeException {
	public ParticipanteNaoEncontradoException() {
		super("Participante nao encontrado nesta tarefa.");
	}
}
