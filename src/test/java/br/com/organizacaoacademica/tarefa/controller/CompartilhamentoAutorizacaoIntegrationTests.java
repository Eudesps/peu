package br.com.organizacaoacademica.tarefa.controller;

import br.com.organizacaoacademica.tarefa.dto.ConviteTarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.EstadoSubtarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.RespostaConviteRequest;
import br.com.organizacaoacademica.tarefa.dto.SubtarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaAtualizarRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaCriarRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaEstadoRequest;
import br.com.organizacaoacademica.tarefa.entity.EstadoConvite;
import br.com.organizacaoacademica.tarefa.entity.EstadoSubtarefa;
import br.com.organizacaoacademica.tarefa.entity.EstadoTarefa;
import br.com.organizacaoacademica.tarefa.entity.PrioridadeTarefa;
import br.com.organizacaoacademica.tarefa.entity.TipoTarefa;
import br.com.organizacaoacademica.tarefa.repository.ParticipanteTarefaRepository;
import br.com.organizacaoacademica.usuario.dto.CadastroUsuarioRequest;
import br.com.organizacaoacademica.usuario.dto.LoginRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CompartilhamentoAutorizacaoIntegrationTests {

	private static final String SENHA = "senha-forte-para-autorizacao";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private ParticipanteTarefaRepository participanteRepository;

	@Test
	void criadorAdministraSubtarefasEAsAtribuiAParticipanteAtivo() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario participante = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Relatorio em grupo");
		convidarEAceitar(criador, participante, tarefaId);
		Csrf csrfCentral = obterCsrf(criador.sessao());
		mockMvc.perform(put("/api/v1/tarefas/{id}", tarefaId)
					.session(csrfCentral.sessao()).header(csrfCentral.header(), csrfCentral.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaAtualizarRequest(
							"Relatorio final", null, null, LocalDate.of(2026, 12, 10), PrioridadeTarefa.ALTA))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.titulo").value("Relatorio final"));

		long subtarefaId = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Pesquisar fontes", "Fontes academicas", participante.id()));
		Csrf csrf = obterCsrf(criador.sessao());
		mockMvc.perform(put("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}", tarefaId, subtarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new SubtarefaRequest(
							"Fontes revisadas", "Inclui artigos", participante.id()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.titulo").value("Fontes revisadas"));

		alterarProgresso(criador, tarefaId, subtarefaId, EstadoSubtarefa.CONCLUIDA)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("CONCLUIDA"));

		long paraExcluir = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Rascunho", null, null));
		Csrf csrfExclusao = obterCsrf(criador.sessao());
		mockMvc.perform(delete("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}", tarefaId, paraExcluir)
					.session(csrfExclusao.sessao()).header(csrfExclusao.header(), csrfExclusao.token()))
				.andExpect(status().isNoContent());
	}

	@Test
	void participanteLeTarefaMasSoAtualizaProgressoDaSubtarefaAtribuidaAele() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario participante = criarUsuarioAutenticado();
		SessaoUsuario outroParticipante = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Projeto de equipe");
		convidarEAceitar(criador, participante, tarefaId);
		convidarEAceitar(criador, outroParticipante, tarefaId);
		long minhaSubtarefa = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Minha parte", null, participante.id()));
		long tarefaDoOutro = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Parte de outra pessoa", null, outroParticipante.id()));
		long semResponsavel = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Ainda sem responsavel", null, null));

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(participante.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.criadorId").value(criador.id()))
				.andExpect(jsonPath("$.criadorNome").value("Estudante"));
		mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/subtarefas", tarefaId).session(participante.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(3)));
		Csrf csrf = obterCsrf(participante.sessao());
		mockMvc.perform(put("/api/v1/tarefas/{id}", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaAtualizarRequest(
							"Edicao proibida", null, null,
							LocalDate.of(2026, 12, 10), PrioridadeTarefa.ALTA))))
				.andExpect(status().isNotFound());
		alterarProgresso(participante, tarefaId, minhaSubtarefa, EstadoSubtarefa.EM_ANDAMENTO)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("EM_ANDAMENTO"));
		alterarProgresso(participante, tarefaId, tarefaDoOutro, EstadoSubtarefa.CONCLUIDA)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
		alterarProgresso(participante, tarefaId, semResponsavel, EstadoSubtarefa.CONCLUIDA)
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/v1/tarefas/{tarefaId}/subtarefas", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new SubtarefaRequest("Nao permitida", null, null))))
				.andExpect(status().isNotFound());
		mockMvc.perform(put("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}", tarefaId, minhaSubtarefa)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new SubtarefaRequest("Reatribuida", null, null))))
				.andExpect(status().isNotFound());
		mockMvc.perform(delete("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}", tarefaId, minhaSubtarefa)
					.session(csrf.sessao()).header(csrf.header(), csrf.token()))
				.andExpect(status().isNotFound());
		mockMvc.perform(post("/api/v1/tarefas/{id}/convites", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new ConviteTarefaRequest("novo@example.edu"))))
				.andExpect(status().isNotFound());
	}

	@Test
	void listagemDeParticipantesExigeAcessoEIncluiSomenteVinculosAtivos() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario participanteAtivo = criarUsuarioAutenticado();
		SessaoUsuario convitePendente = criarUsuarioAutenticado();
		SessaoUsuario pessoaSemAcesso = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Projeto da turma");
		convidarEAceitar(criador, participanteAtivo, tarefaId);
		convidar(criador, tarefaId, convitePendente.email());

		for (SessaoUsuario autorizado : new SessaoUsuario[]{criador, participanteAtivo}) {
			mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/participantes", tarefaId)
						.session(autorizado.sessao()))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$", hasSize(1)))
					.andExpect(jsonPath("$[0].usuarioId").value(participanteAtivo.id()))
					.andExpect(jsonPath("$[0].nome").value("Estudante"));
		}

		for (SessaoUsuario semAcesso : new SessaoUsuario[]{convitePendente, pessoaSemAcesso}) {
			mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/participantes", tarefaId)
						.session(semAcesso.sessao()))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("TAREFA_NOT_FOUND"));
		}
	}

	@Test
	void criadorAcompanhaTodasAsSubtarefasEEstadoGeralSoMudaComConclusaoExplicita() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario responsavelUm = criarUsuarioAutenticado();
		SessaoUsuario responsavelDois = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Apresentacao em grupo");
		convidarEAceitar(criador, responsavelUm, tarefaId);
		convidarEAceitar(criador, responsavelDois, tarefaId);
		long primeiraSubtarefa = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Pesquisa", null, responsavelUm.id()));
		long segundaSubtarefa = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Slides", null, responsavelDois.id()));

		alterarProgresso(responsavelUm, tarefaId, primeiraSubtarefa, EstadoSubtarefa.EM_ANDAMENTO)
				.andExpect(status().isOk());
		alterarEstado(responsavelUm, tarefaId, EstadoTarefa.CONCLUIDA)
				.andExpect(status().isNotFound());

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(criador.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("ABERTA"));
		mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/subtarefas", tarefaId).session(criador.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].estado").value("EM_ANDAMENTO"))
				.andExpect(jsonPath("$[1].estado").value("PENDENTE"));

		alterarEstado(criador, tarefaId, EstadoTarefa.CONCLUIDA)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("OPEN_SUBTASKS_REMAIN"));
		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(criador.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("ABERTA"));

		alterarProgresso(criador, tarefaId, segundaSubtarefa, EstadoSubtarefa.EM_ANDAMENTO)
				.andExpect(status().isOk());
		alterarProgresso(criador, tarefaId, primeiraSubtarefa, EstadoSubtarefa.CONCLUIDA)
				.andExpect(status().isOk());
		alterarProgresso(criador, tarefaId, segundaSubtarefa, EstadoSubtarefa.CONCLUIDA)
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(criador.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("ABERTA"));

		alterarEstado(criador, tarefaId, EstadoTarefa.CONCLUIDA)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("CONCLUIDA"));
	}

	@Test
	void convidadoPendenteEOtherUsuarioNaoConsultamTarefaNemSubtarefas() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario pendente = criarUsuarioAutenticado();
		SessaoUsuario terceiro = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Privada");
		convidar(criador, tarefaId, pendente.email());
		long subtarefaId = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Material", null, criador.id()));

		for (SessaoUsuario semAcesso : new SessaoUsuario[]{pendente, terceiro}) {
			mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(semAcesso.sessao()))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("TAREFA_NOT_FOUND"));
			mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/subtarefas", tarefaId).session(semAcesso.sessao()))
					.andExpect(status().isNotFound());
			mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/participantes", tarefaId).session(semAcesso.sessao()))
					.andExpect(status().isNotFound());
			alterarProgresso(semAcesso, tarefaId, subtarefaId, EstadoSubtarefa.CONCLUIDA)
					.andExpect(status().isNotFound());
		}
	}

	@Test
	void removerParticipanteRevogaAcessoEDesatribuiSubtarefasSemApagarProgresso() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario participante = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Tarefa com remocao");
		convidarEAceitar(criador, participante, tarefaId);
		long subtarefaId = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Preparar slides", null, participante.id()));
		alterarProgresso(participante, tarefaId, subtarefaId, EstadoSubtarefa.EM_ANDAMENTO)
				.andExpect(status().isOk());

		Csrf csrfParticipante = obterCsrf(participante.sessao());
		mockMvc.perform(delete("/api/v1/tarefas/{tarefaId}/participantes/{participanteId}",
					tarefaId, participante.id())
					.session(csrfParticipante.sessao()).header(csrfParticipante.header(), csrfParticipante.token()))
				.andExpect(status().isNotFound());

		removerParticipante(criador, tarefaId, criador.id())
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PARTICIPANT_NOT_FOUND"));
		removerParticipante(criador, tarefaId, participante.id()).andExpect(status().isNoContent());
		assertThat(participanteRepository.existsByTarefa_IdAndUsuario_Id(tarefaId, participante.id())).isFalse();

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(participante.sessao()))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/subtarefas", tarefaId).session(criador.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].responsavelId").isEmpty())
				.andExpect(jsonPath("$[0].estado").value("EM_ANDAMENTO"));
	}

	@Test
	void participanteNaoPodeRemoverOutroParticipante() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario participanteQueTentaRemover = criarUsuarioAutenticado();
		SessaoUsuario participanteAlvo = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Remocao restrita ao criador");
		convidarEAceitar(criador, participanteQueTentaRemover, tarefaId);
		convidarEAceitar(criador, participanteAlvo, tarefaId);

		Csrf csrf = obterCsrf(participanteQueTentaRemover.sessao());
		mockMvc.perform(delete("/api/v1/tarefas/{tarefaId}/participantes/{participanteId}",
					tarefaId, participanteAlvo.id())
					.session(csrf.sessao()).header(csrf.header(), csrf.token()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TAREFA_NOT_FOUND"));

		assertThat(participanteRepository.existsByTarefa_IdAndUsuario_Id(tarefaId, participanteAlvo.id()))
				.isTrue();
		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(participanteAlvo.sessao()))
				.andExpect(status().isOk());
	}

	@Test
	void responsavelPrecisaSerCriadorOuParticipanteEConclusaoExigeSubtarefasConcluidas() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario participante = criarUsuarioAutenticado();
		SessaoUsuario estranho = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Conclusao" );
		convidarEAceitar(criador, participante, tarefaId);

		criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Parte valida", null, participante.id()));
		criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Parte invalida", null, estranho.id()), 400, "INVALID_SUBTASK_DATA");
		alterarEstado(criador, tarefaId, EstadoTarefa.CONCLUIDA)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("OPEN_SUBTASKS_REMAIN"));

		long subtarefaId = idDaPrimeiraSubtarefa(criador, tarefaId);
		alterarProgresso(criador, tarefaId, subtarefaId, EstadoSubtarefa.CONCLUIDA)
				.andExpect(status().isOk());
		alterarEstado(criador, tarefaId, EstadoTarefa.CONCLUIDA).andExpect(status().isOk());
		alterarProgresso(participante, tarefaId, subtarefaId, EstadoSubtarefa.PENDENTE)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("TAREFA_CONCLUIDA"));
	}

	@Test
	void somenteCriadorAtribuiEResponsavelDeveSerParticipanteAtivoDaquelaTarefa() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario participanteOriginal = criarUsuarioAutenticado();
		SessaoUsuario novoParticipante = criarUsuarioAutenticado();
		SessaoUsuario convitePendente = criarUsuarioAutenticado();
		SessaoUsuario participanteDeOutraTarefa = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Grupo principal");
		long outraTarefaId = criarTarefa(criador, TipoTarefa.COMPARTILHADA, "Outro grupo");
		convidarEAceitar(criador, participanteOriginal, tarefaId);
		convidarEAceitar(criador, novoParticipante, tarefaId);
		convidar(criador, tarefaId, convitePendente.email());
		convidarEAceitar(criador, participanteDeOutraTarefa, outraTarefaId);

		long subtarefaId = criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Preparar bibliografia", null, participanteOriginal.id()));
		editarSubtarefa(criador, tarefaId, subtarefaId,
				new SubtarefaRequest("Revisar bibliografia", null, novoParticipante.id()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.responsavelId").value(novoParticipante.id()));

		criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Responsavel pendente", null, convitePendente.id()),
				400, "INVALID_SUBTASK_DATA");
		criarSubtarefa(criador, tarefaId,
				new SubtarefaRequest("Responsavel de outra tarefa", null, participanteDeOutraTarefa.id()),
				400, "INVALID_SUBTASK_DATA");
		editarSubtarefa(criador, tarefaId, subtarefaId,
				new SubtarefaRequest("Atribuicao invalida", null, convitePendente.id()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_SUBTASK_DATA"));

		mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/subtarefas", tarefaId).session(criador.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].responsavelId").value(novoParticipante.id()));
		editarSubtarefa(participanteOriginal, tarefaId, subtarefaId,
				new SubtarefaRequest("Participante nao pode reatribuir", null, participanteOriginal.id()))
				.andExpect(status().isNotFound());
	}

	private long idDaPrimeiraSubtarefa(SessaoUsuario usuario, long tarefaId) throws Exception {
		MvcResult result = mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/subtarefas", tarefaId)
					.session(usuario.sessao()))
				.andExpect(status().isOk())
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get(0).get("id").asLong();
	}

	private long criarSubtarefa(SessaoUsuario usuario, long tarefaId, SubtarefaRequest request) throws Exception {
		MvcResult result = criarSubtarefa(usuario, tarefaId, request, 201, null);
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private org.springframework.test.web.servlet.ResultActions editarSubtarefa(
			SessaoUsuario usuario,
			long tarefaId,
			long subtarefaId,
			SubtarefaRequest request
	) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		return mockMvc.perform(put("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}", tarefaId, subtarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(request)));
	}

	private MvcResult criarSubtarefa(
			SessaoUsuario usuario,
			long tarefaId,
			SubtarefaRequest request,
			int statusEsperado,
			String codigoEsperado
	) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		var resultado = mockMvc.perform(post("/api/v1/tarefas/{tarefaId}/subtarefas", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(request)))
				.andExpect(status().is(statusEsperado));
		if (codigoEsperado != null) {
			resultado.andExpect(jsonPath("$.code").value(codigoEsperado));
		}
		return resultado.andReturn();
	}

	private org.springframework.test.web.servlet.ResultActions alterarProgresso(
			SessaoUsuario usuario,
			long tarefaId,
			long subtarefaId,
			EstadoSubtarefa estado
	) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		return mockMvc.perform(patch("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}/progresso",
					tarefaId, subtarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new EstadoSubtarefaRequest(estado))));
	}

	private org.springframework.test.web.servlet.ResultActions removerParticipante(
			SessaoUsuario criador,
			long tarefaId,
			long participanteId
	) throws Exception {
		Csrf csrf = obterCsrf(criador.sessao());
		return mockMvc.perform(delete("/api/v1/tarefas/{tarefaId}/participantes/{participanteId}",
				tarefaId, participanteId)
				.session(csrf.sessao()).header(csrf.header(), csrf.token()));
	}

	private org.springframework.test.web.servlet.ResultActions alterarEstado(
			SessaoUsuario usuario,
			long tarefaId,
			EstadoTarefa estado
	) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		return mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaEstadoRequest(estado))));
	}

	private long criarTarefa(SessaoUsuario usuario, TipoTarefa tipo, String titulo) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/tarefas")
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaCriarRequest(
							tipo, titulo, null, null, LocalDate.of(2026, 12, 10), PrioridadeTarefa.MEDIA))))
				.andExpect(status().isCreated())
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private void convidarEAceitar(SessaoUsuario criador, SessaoUsuario participante, long tarefaId) throws Exception {
		long conviteId = convidar(criador, tarefaId, participante.email());
		Csrf csrf = obterCsrf(participante.sessao());
		mockMvc.perform(patch("/api/v1/convites/{id}/resposta", conviteId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new RespostaConviteRequest(EstadoConvite.ACEITO))))
				.andExpect(status().isOk());
	}

	private long convidar(SessaoUsuario criador, long tarefaId, String email) throws Exception {
		Csrf csrf = obterCsrf(criador.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/tarefas/{id}/convites", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new ConviteTarefaRequest(email))))
				.andExpect(status().isCreated())
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private SessaoUsuario criarUsuarioAutenticado() throws Exception {
		String email = "authz-" + UUID.randomUUID() + "@example.edu";
		Csrf csrfCadastro = obterCsrf(null);
		mockMvc.perform(post("/api/v1/auth/register")
					.session(csrfCadastro.sessao()).header(csrfCadastro.header(), csrfCadastro.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new CadastroUsuarioRequest("Estudante", email, SENHA))))
				.andExpect(status().isCreated());

		MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
					.session(csrfCadastro.sessao()).header(csrfCadastro.header(), csrfCadastro.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new LoginRequest(email, SENHA))))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession sessao = (MockHttpSession) login.getRequest().getSession(false);
		MvcResult perfil = mockMvc.perform(get("/api/v1/auth/me").session(sessao))
				.andExpect(status().isOk())
				.andReturn();
		long id = jsonMapper.readTree(perfil.getResponse().getContentAsString()).get("id").asLong();
		return new SessaoUsuario(email, sessao, id);
	}

	private Csrf obterCsrf(MockHttpSession sessao) throws Exception {
		var request = get("/api/v1/auth/csrf");
		if (sessao != null) {
			request.session(sessao);
		}
		MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
		JsonNode token = jsonMapper.readTree(result.getResponse().getContentAsString());
		return new Csrf(
				(MockHttpSession) result.getRequest().getSession(false),
				token.get("headerName").asText(),
				token.get("token").asText());
	}

	private record SessaoUsuario(String email, MockHttpSession sessao, long id) {
	}

	private record Csrf(MockHttpSession sessao, String header, String token) {
	}
}
