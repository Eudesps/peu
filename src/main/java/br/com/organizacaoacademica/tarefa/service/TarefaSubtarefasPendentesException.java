package br.com.organizacaoacademica.tarefa.service;

public class TarefaSubtarefasPendentesException extends RuntimeException {
	public TarefaSubtarefasPendentesException() {
		super("Conclua todas as subtarefas antes de concluir a tarefa.");
	}
}
