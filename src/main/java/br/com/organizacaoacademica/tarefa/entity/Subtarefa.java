package br.com.organizacaoacademica.tarefa.entity;

import br.com.organizacaoacademica.usuario.entity.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Objects;

/** Unidade de trabalho pertencente a uma tarefa e com responsável opcional. */
@Entity
@Table(
		name = "subtarefa",
		indexes = @Index(name = "idx_subtarefa_tarefa_id", columnList = "tarefa_id, id")
)
public class Subtarefa {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "tarefa_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_subtarefa_tarefa")
	)
	private Tarefa tarefa;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
			name = "responsavel_id",
		foreignKey = @ForeignKey(name = "fk_subtarefa_responsavel")
	)
	private Usuario responsavel;

	@NotBlank
	@Size(max = 160)
	@Column(name = "titulo", nullable = false, length = 160)
	private String titulo;

	@Column(name = "descricao", columnDefinition = "TEXT")
	private String descricao;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(name = "estado", nullable = false, length = 16)
	private EstadoSubtarefa estado;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private Instant criadaEm;

	@Column(name = "atualizada_em", nullable = false)
	private Instant atualizadaEm;

	protected Subtarefa() {
		// Required by JPA.
	}

	public Subtarefa(Tarefa tarefa, String titulo, String descricao, Usuario responsavel) {
		this.tarefa = Objects.requireNonNull(tarefa, "A tarefa e obrigatoria.");
		this.titulo = normalizar(titulo);
		this.descricao = normalizarDescricao(descricao);
		this.responsavel = responsavel;
		this.estado = EstadoSubtarefa.PENDENTE;
	}

	public Long getId() {
		return id;
	}

	public Tarefa getTarefa() {
		return tarefa;
	}

	public Usuario getResponsavel() {
		return responsavel;
	}

	public String getTitulo() {
		return titulo;
	}

	public String getDescricao() {
		return descricao;
	}

	public EstadoSubtarefa getEstado() {
		return estado;
	}

	public Instant getCriadaEm() {
		return criadaEm;
	}

	public Instant getAtualizadaEm() {
		return atualizadaEm;
	}

	public void alterarDados(String titulo, String descricao, Usuario responsavel) {
		this.titulo = normalizar(titulo);
		this.descricao = normalizarDescricao(descricao);
		this.responsavel = responsavel;
	}

	public void alterarEstado(EstadoSubtarefa estado) {
		this.estado = Objects.requireNonNull(estado, "O estado e obrigatorio.");
	}

	public void removerResponsavel() {
		this.responsavel = null;
	}

	@PrePersist
	void prepararParaPersistencia() {
		this.titulo = normalizar(this.titulo);
		this.descricao = normalizarDescricao(this.descricao);
		if (this.estado == null) {
			this.estado = EstadoSubtarefa.PENDENTE;
		}
		if (this.criadaEm == null) {
			this.criadaEm = Instant.now();
		}
		if (this.atualizadaEm == null) {
			this.atualizadaEm = this.criadaEm;
		}
	}

	@PreUpdate
	void atualizarDataDeModificacao() {
		this.titulo = normalizar(this.titulo);
		this.descricao = normalizarDescricao(this.descricao);
		this.atualizadaEm = Instant.now();
	}

	private static String normalizar(String valor) {
		return valor == null ? null : valor.trim();
	}

	private static String normalizarDescricao(String descricao) {
		String normalizada = normalizar(descricao);
		return normalizada == null || normalizada.isEmpty() ? null : normalizada;
	}
}
