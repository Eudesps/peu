package br.com.organizacaoacademica.tarefa.service;

public class SubtarefaDadosInvalidosException extends RuntimeException {
	public SubtarefaDadosInvalidosException() {
		super("Informe titulo, estado e responsavel validos para a subtarefa.");
	}
}
