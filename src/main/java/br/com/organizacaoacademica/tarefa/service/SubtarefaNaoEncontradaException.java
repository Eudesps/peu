package br.com.organizacaoacademica.tarefa.service;

public class SubtarefaNaoEncontradaException extends RuntimeException {
	public SubtarefaNaoEncontradaException() {
		super("Subtarefa nao encontrada nesta tarefa.");
	}
}
