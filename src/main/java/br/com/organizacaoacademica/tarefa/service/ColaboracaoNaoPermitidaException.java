package br.com.organizacaoacademica.tarefa.service;

public class ColaboracaoNaoPermitidaException extends RuntimeException {
	public ColaboracaoNaoPermitidaException() {
		super("Esta operacao exige uma tarefa compartilhada.");
	}
}
