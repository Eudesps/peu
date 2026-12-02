package br.com.organizacaoacademica.tarefa.service;

public class SubtarefaAcessoNegadoException extends RuntimeException {
	public SubtarefaAcessoNegadoException() {
		super("Somente o criador ou a pessoa responsavel pode atualizar o progresso.");
	}
}
