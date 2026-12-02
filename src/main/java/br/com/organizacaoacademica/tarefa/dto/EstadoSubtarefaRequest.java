package br.com.organizacaoacademica.tarefa.dto;

import br.com.organizacaoacademica.tarefa.entity.EstadoSubtarefa;
import jakarta.validation.constraints.NotNull;

public record EstadoSubtarefaRequest(@NotNull EstadoSubtarefa estado) {
}
