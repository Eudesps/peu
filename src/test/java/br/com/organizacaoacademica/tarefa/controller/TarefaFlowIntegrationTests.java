package br.com.organizacaoacademica.tarefa.controller;

import br.com.organizacaoacademica.disciplina.dto.DisciplinaRequest;
import br.com.organizacaoacademica.tarefa.dto.ConviteTarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.RespostaConviteRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaAtualizarRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaCriarRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaEstadoRequest;
import br.com.organizacaoacademica.tarefa.entity.EstadoTarefa;
import br.com.organizacaoacademica.tarefa.entity.EstadoConvite;
import br.com.organizacaoacademica.tarefa.entity.PrioridadeTarefa;
import br.com.organizacaoacademica.tarefa.entity.TipoTarefa;
import br.com.organizacaoacademica.tarefa.repository.TarefaRepository;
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

import static org.hamcrest.Matchers.hasSize;
import static org.assertj.core.api.Assertions.assertThat;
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
class TarefaFlowIntegrationTests {

	private static final String SENHA = "senha-forte-para-tarefa";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private TarefaRepository tarefaRepository;

	@Test
	void usuarioCriaTarefaComDisciplinaEValoresPadrao() throws Exception {
		SessaoUsuario usuario = criarUsuarioAutenticado();
		long disciplinaId = criarDisciplina(usuario, "Cálculo");
		TarefaCriarRequest request = new TarefaCriarRequest(
				TipoTarefa.INDIVIDUAL,
				"  Prova de integrais  ",
				"  Rever os exercícios  ",
				disciplinaId,
				LocalDate.of(2026, 12, 10),
				null
		);
		Csrf csrf = obterCsrf(usuario.sessao());

		MvcResult result = mockMvc.perform(post("/api/v1/tarefas")
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(request)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.tipo").value("INDIVIDUAL"))
				.andExpect(jsonPath("$.titulo").value("Prova de integrais"))
				.andExpect(jsonPath("$.descricao").value("Rever os exercícios"))
				.andExpect(jsonPath("$.disciplinaId").value(disciplinaId))
				.andExpect(jsonPath("$.disciplinaNome").value("Cálculo"))
				.andExpect(jsonPath("$.prazo").value("2026-12-10"))
				.andExpect(jsonPath("$.prioridade").value("MEDIA"))
				.andExpect(jsonPath("$.estado").value("ABERTA"))
				.andExpect(jsonPath("$.criadaEm").exists())
				.andExpect(jsonPath("$.atualizadaEm").exists())
				.andReturn();

		JsonNode body = jsonMapper.readTree(result.getResponse().getContentAsString());
		assertThat(result.getResponse().getHeader("Location"))
				.isEqualTo("/api/v1/tarefas/" + body.get("id").asLong());
	}

	@Test
	void listaFiltraPorDisciplinaPrazoPrioridadeEstadoEIsolaCadaUsuario() throws Exception {
		SessaoUsuario proprietario = criarUsuarioAutenticado();
		SessaoUsuario outraPessoa = criarUsuarioAutenticado();
		long disciplinaFiltrada = criarDisciplina(proprietario, "Zoologia");
		long outraDisciplina = criarDisciplina(proprietario, "Álgebra");
		long disciplinaAlheia = criarDisciplina(outraPessoa, "Disciplina privada");

		long tarefaEsperada = criarTarefa(proprietario, new TarefaCriarRequest(
				TipoTarefa.INDIVIDUAL, "Prova", null, disciplinaFiltrada,
				LocalDate.of(2026, 12, 10), PrioridadeTarefa.ALTA));
		long tarefaAnterior = criarTarefa(proprietario, new TarefaCriarRequest(
				TipoTarefa.INDIVIDUAL, "Leitura", null, outraDisciplina,
				LocalDate.of(2026, 12, 20), PrioridadeTarefa.BAIXA));
		alterarEstado(proprietario, tarefaAnterior, EstadoTarefa.CONCLUIDA);
		criarTarefa(outraPessoa, new TarefaCriarRequest(
				TipoTarefa.COMPARTILHADA, "Tarefa de outra pessoa", null, null,
				LocalDate.of(2026, 12, 5), PrioridadeTarefa.ALTA));

		mockMvc.perform(get("/api/v1/tarefas")
					.session(proprietario.sessao())
					.param("disciplinaId", String.valueOf(disciplinaFiltrada))
					.param("prazoInicio", "2026-12-01")
					.param("prazoFim", "2026-12-31")
					.param("prioridade", "ALTA")
					.param("estado", "ABERTA"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].id").value(tarefaEsperada));

		mockMvc.perform(get("/api/v1/tarefas").session(proprietario.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].id").value(tarefaEsperada))
				.andExpect(jsonPath("$[1].id").value(tarefaAnterior));

		mockMvc.perform(get("/api/v1/tarefas")
					.session(proprietario.sessao())
					.param("ordenarPor", "PRIORIDADE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(tarefaAnterior))
				.andExpect(jsonPath("$[1].id").value(tarefaEsperada));

		mockMvc.perform(get("/api/v1/tarefas")
					.session(proprietario.sessao())
					.param("ordenarPor", "DISCIPLINA"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(tarefaAnterior))
				.andExpect(jsonPath("$[1].id").value(tarefaEsperada));

		mockMvc.perform(get("/api/v1/tarefas")
					.session(proprietario.sessao())
					.param("ordenarPor", "ESTADO")
					.param("direcao", "DESC"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(tarefaAnterior))
				.andExpect(jsonPath("$[1].id").value(tarefaEsperada));

		mockMvc.perform(get("/api/v1/tarefas")
					.session(proprietario.sessao())
					.param("ordenarPor", "PRAZO")
					.param("direcao", "DESC"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(tarefaAnterior))
				.andExpect(jsonPath("$[1].id").value(tarefaEsperada));

		mockMvc.perform(get("/api/v1/tarefas").session(outraPessoa.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].titulo").value("Tarefa de outra pessoa"));

		mockMvc.perform(get("/api/v1/tarefas")
					.session(proprietario.sessao())
					.param("disciplinaId", String.valueOf(disciplinaAlheia)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void listaCombinaTipoComDisciplinaStatusPrioridadeEPrazo() throws Exception {
		SessaoUsuario usuario = criarUsuarioAutenticado();
		long disciplinaId = criarDisciplina(usuario, "Biologia");
		long tarefaIndividual = criarTarefa(usuario, new TarefaCriarRequest(
				TipoTarefa.INDIVIDUAL, "Revisar anotações", null, disciplinaId,
				LocalDate.of(2026, 12, 10), PrioridadeTarefa.ALTA));
		long tarefaCompartilhada = criarTarefa(usuario, new TarefaCriarRequest(
				TipoTarefa.COMPARTILHADA, "Preparar seminário", null, disciplinaId,
				LocalDate.of(2026, 12, 11), PrioridadeTarefa.ALTA));
		criarTarefa(usuario, new TarefaCriarRequest(
				TipoTarefa.INDIVIDUAL, "Prazo fora do intervalo", null, disciplinaId,
				LocalDate.of(2027, 1, 5), PrioridadeTarefa.ALTA));

		for (String tipo : new String[]{"INDIVIDUAL", "COMPARTILHADA"}) {
			long tarefaEsperada = tipo.equals("INDIVIDUAL") ? tarefaIndividual : tarefaCompartilhada;
			mockMvc.perform(get("/api/v1/tarefas")
						.session(usuario.sessao())
						.param("disciplinaId", String.valueOf(disciplinaId))
						.param("prazoInicio", "2026-12-01")
						.param("prazoFim", "2026-12-31")
						.param("prioridade", "ALTA")
						.param("estado", "ABERTA")
						.param("tipo", tipo))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$", hasSize(1)))
					.andExpect(jsonPath("$[0].id").value(tarefaEsperada))
					.andExpect(jsonPath("$[0].tipo").value(tipo));
		}
	}

	@Test
	void opcoesDeDisciplinaIncluemTarefasCompartilhadasAcessiveisSemExporOutras() throws Exception {
		SessaoUsuario criador = criarUsuarioAutenticado();
		SessaoUsuario participante = criarUsuarioAutenticado();
		SessaoUsuario convitePendente = criarUsuarioAutenticado();
		SessaoUsuario outraPessoa = criarUsuarioAutenticado();
		long disciplinaDoGrupo = criarDisciplina(criador, "Projeto de ecologia");
		long tarefaCompartilhada = criarTarefa(criador, new TarefaCriarRequest(
				TipoTarefa.COMPARTILHADA, "Pesquisa de campo", null, disciplinaDoGrupo,
				LocalDate.of(2026, 12, 20), PrioridadeTarefa.MEDIA));
		convidarEAceitar(criador, participante, tarefaCompartilhada);
		convidar(criador, convitePendente, tarefaCompartilhada);
		long disciplinaPrivada = criarDisciplina(outraPessoa, "Disciplina privada");
		criarTarefa(outraPessoa, new TarefaCriarRequest(
				TipoTarefa.INDIVIDUAL, "Atividade particular", null, disciplinaPrivada,
				LocalDate.of(2026, 12, 20), PrioridadeTarefa.MEDIA));

		for (SessaoUsuario usuarioComAcesso : new SessaoUsuario[]{criador, participante}) {
			mockMvc.perform(get("/api/v1/tarefas/filtros/disciplinas").session(usuarioComAcesso.sessao()))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$", hasSize(1)))
					.andExpect(jsonPath("$[0].id").value(disciplinaDoGrupo))
					.andExpect(jsonPath("$[0].nome").value("Projeto de ecologia"));
		}
		mockMvc.perform(get("/api/v1/tarefas/filtros/disciplinas").session(convitePendente.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
		mockMvc.perform(get("/api/v1/tarefas/filtros/disciplinas").session(outraPessoa.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].id").value(disciplinaPrivada))
				.andExpect(jsonPath("$[0].nome").value("Disciplina privada"));
	}

	@Test
	void usuarioVisualizaSuaTarefaMasRecebe404ParaIdDeOutraPessoa() throws Exception {
		SessaoUsuario proprietario = criarUsuarioAutenticado();
		SessaoUsuario outraPessoa = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(proprietario, tarefaBasica("Minha tarefa"));

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(proprietario.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.titulo").value("Minha tarefa"));

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(outraPessoa.sessao()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TAREFA_NOT_FOUND"));
	}

	@Test
	void usuarioEditaDadosCentraisSemAlterarTipoOuCriador() throws Exception {
		SessaoUsuario usuario = criarUsuarioAutenticado();
		long disciplinaId = criarDisciplina(usuario, "Pesquisa");
		long tarefaId = criarTarefa(usuario, new TarefaCriarRequest(
				TipoTarefa.COMPARTILHADA, "Trabalho", null, null,
				LocalDate.of(2026, 12, 10), PrioridadeTarefa.BAIXA));
		TarefaAtualizarRequest request = new TarefaAtualizarRequest(
				"Trabalho final",
				"Dividir a pesquisa",
				disciplinaId,
				LocalDate.of(2026, 12, 20),
				PrioridadeTarefa.ALTA
		);
		Csrf csrf = obterCsrf(usuario.sessao());

		mockMvc.perform(put("/api/v1/tarefas/{id}", tarefaId)
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(request)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tipo").value("COMPARTILHADA"))
				.andExpect(jsonPath("$.titulo").value("Trabalho final"))
				.andExpect(jsonPath("$.descricao").value("Dividir a pesquisa"))
				.andExpect(jsonPath("$.disciplinaId").value(disciplinaId))
				.andExpect(jsonPath("$.disciplinaNome").value("Pesquisa"))
				.andExpect(jsonPath("$.prazo").value("2026-12-20"))
				.andExpect(jsonPath("$.prioridade").value("ALTA"));
	}

	@Test
	void somenteCriadorPodeEditarOuAlterarEstadoEConclusaoBloqueiaEdicao() throws Exception {
		SessaoUsuario proprietario = criarUsuarioAutenticado();
		SessaoUsuario outraPessoa = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(proprietario, tarefaBasica("Tarefa protegida"));
		TarefaAtualizarRequest alteracao = new TarefaAtualizarRequest(
				"Tentativa indevida", null, null,
				LocalDate.of(2026, 12, 12), PrioridadeTarefa.ALTA);
		Csrf csrfOutraPessoa = obterCsrf(outraPessoa.sessao());

		mockMvc.perform(put("/api/v1/tarefas/{id}", tarefaId)
					.session(csrfOutraPessoa.sessao())
					.header(csrfOutraPessoa.header(), csrfOutraPessoa.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(alteracao)))
				.andExpect(status().isNotFound());

		mockMvc.perform(delete("/api/v1/tarefas/{id}", tarefaId)
					.session(csrfOutraPessoa.sessao())
					.header(csrfOutraPessoa.header(), csrfOutraPessoa.token()))
				.andExpect(status().isNotFound());
		mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", tarefaId)
					.session(csrfOutraPessoa.sessao())
					.header(csrfOutraPessoa.header(), csrfOutraPessoa.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaEstadoRequest(EstadoTarefa.CONCLUIDA))))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(proprietario.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.titulo").value("Tarefa protegida"))
				.andExpect(jsonPath("$.estado").value("ABERTA"));

		alterarEstado(proprietario, tarefaId, EstadoTarefa.CONCLUIDA);
		Csrf csrfProprietario = obterCsrf(proprietario.sessao());
		mockMvc.perform(put("/api/v1/tarefas/{id}", tarefaId)
					.session(csrfProprietario.sessao())
					.header(csrfProprietario.header(), csrfProprietario.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(alteracao)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("TAREFA_CONCLUIDA"));

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(proprietario.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.titulo").value("Tarefa protegida"))
				.andExpect(jsonPath("$.estado").value("CONCLUIDA"));
	}

	@Test
	void criadorPodeReabrirTarefaEExcluirSuaTarefa() throws Exception {
		SessaoUsuario usuario = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(usuario, tarefaBasica("Excluir depois"));
		alterarEstado(usuario, tarefaId, EstadoTarefa.ABERTA);
		alterarEstado(usuario, tarefaId, EstadoTarefa.CONCLUIDA);
		alterarEstado(usuario, tarefaId, EstadoTarefa.ABERTA);
		alterarEstado(usuario, tarefaId, EstadoTarefa.CONCLUIDA);

		Csrf csrf = obterCsrf(usuario.sessao());
		mockMvc.perform(delete("/api/v1/tarefas/{id}", tarefaId)
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(usuario.sessao()))
				.andExpect(status().isNotFound());
	}

	@Test
	void rejeitaDadosInvalidosDisciplinasAlheiasEFiltrosIncoerentes() throws Exception {
		SessaoUsuario proprietario = criarUsuarioAutenticado();
		SessaoUsuario outraPessoa = criarUsuarioAutenticado();
		long disciplinaAlheia = criarDisciplina(proprietario, "Disciplina privada");
		long tarefaDaOutraPessoa = criarTarefa(outraPessoa, tarefaBasica("Sem disciplina"));
		long tarefaPropria = criarTarefa(proprietario, tarefaBasica("Validar atualização"));
		Csrf csrf = obterCsrf(outraPessoa.sessao());

		mockMvc.perform(post("/api/v1/tarefas")
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaCriarRequest(
							TipoTarefa.INDIVIDUAL, "Inválida", null, disciplinaAlheia,
							LocalDate.of(2026, 12, 10), PrioridadeTarefa.MEDIA))))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("DISCIPLINA_NOT_FOUND"));

		Csrf csrfEdicao = obterCsrf(outraPessoa.sessao());
		mockMvc.perform(put("/api/v1/tarefas/{id}", tarefaDaOutraPessoa)
					.session(csrfEdicao.sessao())
					.header(csrfEdicao.header(), csrfEdicao.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaAtualizarRequest(
							"Sem disciplina", null, disciplinaAlheia,
							LocalDate.of(2026, 12, 10), PrioridadeTarefa.MEDIA))))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("DISCIPLINA_NOT_FOUND"));

		Csrf csrfProprietario = obterCsrf(proprietario.sessao());
		mockMvc.perform(post("/api/v1/tarefas")
					.session(csrfProprietario.sessao())
					.header(csrfProprietario.header(), csrfProprietario.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaCriarRequest(
							TipoTarefa.INDIVIDUAL, "   ", null, null,
							LocalDate.of(2026, 12, 10), PrioridadeTarefa.MEDIA))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		Csrf csrfCamposObrigatorios = obterCsrf(proprietario.sessao());
		mockMvc.perform(post("/api/v1/tarefas")
					.session(csrfCamposObrigatorios.sessao())
					.header(csrfCamposObrigatorios.header(), csrfCamposObrigatorios.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"tipo\":\"INDIVIDUAL\",\"titulo\":\"Sem prazo\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		Csrf csrfTipoObrigatorio = obterCsrf(proprietario.sessao());
		mockMvc.perform(post("/api/v1/tarefas")
					.session(csrfTipoObrigatorio.sessao())
					.header(csrfTipoObrigatorio.header(), csrfTipoObrigatorio.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"titulo\":\"Sem tipo\",\"prazo\":\"2026-12-10\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		Csrf csrfPrioridadeInvalida = obterCsrf(proprietario.sessao());
		mockMvc.perform(post("/api/v1/tarefas")
					.session(csrfPrioridadeInvalida.sessao())
					.header(csrfPrioridadeInvalida.header(), csrfPrioridadeInvalida.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"tipo\":\"INDIVIDUAL\",\"titulo\":\"Prioridade inválida\","
							+ "\"prazo\":\"2026-12-10\",\"prioridade\":\"URGENTE\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

		Csrf csrfDataInvalida = obterCsrf(proprietario.sessao());
		mockMvc.perform(post("/api/v1/tarefas")
					.session(csrfDataInvalida.sessao())
					.header(csrfDataInvalida.header(), csrfDataInvalida.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"tipo\":\"INDIVIDUAL\",\"titulo\":\"Data inválida\","
							+ "\"prazo\":\"2026-02-30\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

		Csrf csrfPrioridadeEdicao = obterCsrf(proprietario.sessao());
		mockMvc.perform(put("/api/v1/tarefas/{id}", tarefaPropria)
					.session(csrfPrioridadeEdicao.sessao())
					.header(csrfPrioridadeEdicao.header(), csrfPrioridadeEdicao.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaAtualizarRequest(
							"Sem prioridade", null, null, LocalDate.of(2026, 12, 10), null))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		Csrf csrfEstadoObrigatorio = obterCsrf(proprietario.sessao());
		mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", tarefaPropria)
					.session(csrfEstadoObrigatorio.sessao())
					.header(csrfEstadoObrigatorio.header(), csrfEstadoObrigatorio.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"estado\":null}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		criarTarefa(proprietario, new TarefaCriarRequest(
				TipoTarefa.INDIVIDUAL, "Atividade atrasada", null, null,
				LocalDate.of(2020, 1, 1), PrioridadeTarefa.BAIXA));

		mockMvc.perform(get("/api/v1/tarefas")
					.session(proprietario.sessao())
					.param("prazoInicio", "2026-12-20")
					.param("prazoFim", "2026-12-01"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_TASK_FILTER"));

		mockMvc.perform(get("/api/v1/tarefas")
					.session(proprietario.sessao())
					.param("prioridade", "URGENTE"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
	}

	@Test
	void endpointsDeTarefasExigemAutenticacao() throws Exception {
		Csrf csrf = obterCsrf(null);
		mockMvc.perform(get("/api/v1/tarefas").session(csrf.sessao()))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		mockMvc.perform(get("/api/v1/tarefas/filtros/disciplinas").session(csrf.sessao()))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/tarefas/{id}", 1L).session(csrf.sessao()))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/tarefas")
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(tarefaBasica("Sem sessão"))))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(put("/api/v1/tarefas/{id}", 1L)
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaAtualizarRequest(
							"Sem sessão", null, null, LocalDate.of(2026, 12, 10), PrioridadeTarefa.MEDIA))))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", 1L)
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaEstadoRequest(EstadoTarefa.CONCLUIDA))))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(delete("/api/v1/tarefas/{id}", 1L)
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token()))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void exigeCsrfEmTodasAsMutacoesDeTarefa() throws Exception {
		SessaoUsuario usuario = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(usuario, tarefaBasica("Protegida contra CSRF"));

		mockMvc.perform(post("/api/v1/tarefas")
					.session(usuario.sessao())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(tarefaBasica("Sem token"))))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
		mockMvc.perform(put("/api/v1/tarefas/{id}", tarefaId)
					.session(usuario.sessao())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaAtualizarRequest(
							"Sem token", null, null, LocalDate.of(2026, 12, 11), PrioridadeTarefa.ALTA))))
				.andExpect(status().isForbidden());
		mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", tarefaId)
					.session(usuario.sessao())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaEstadoRequest(EstadoTarefa.CONCLUIDA))))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/v1/tarefas/{id}", tarefaId)
					.session(usuario.sessao()))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(usuario.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.titulo").value("Protegida contra CSRF"))
				.andExpect(jsonPath("$.estado").value("ABERTA"));
	}

	@Test
	void identificadorDeCriadorEnviadoNoJsonNaoTransferePropriedade() throws Exception {
		SessaoUsuario proprietarioDaSessao = criarUsuarioAutenticado();
		SessaoUsuario pessoaForjada = criarUsuarioAutenticado();
		MvcResult perfilForjado = mockMvc.perform(get("/api/v1/auth/me").session(pessoaForjada.sessao()))
				.andExpect(status().isOk())
				.andReturn();
		long idPessoaForjada = jsonMapper.readTree(perfilForjado.getResponse().getContentAsString())
				.get("id").asLong();
		String body = "{\"tipo\":\"INDIVIDUAL\",\"titulo\":\"Proprietário da sessão\","
				+ "\"prazo\":\"2026-12-10\",\"criadorId\":" + idPessoaForjada + "}";
		Csrf csrf = obterCsrf(proprietarioDaSessao.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/tarefas")
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(body))
				.andExpect(status().isCreated())
				.andReturn();
		long tarefaId = jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
		long idProprietario = jsonMapper.readTree(mockMvc.perform(
					get("/api/v1/auth/me").session(proprietarioDaSessao.sessao()))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();

		assertThat(tarefaRepository.findById(tarefaId).orElseThrow().getCriador().getId())
				.isEqualTo(idProprietario)
				.isNotEqualTo(idPessoaForjada);
		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(pessoaForjada.sessao()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TAREFA_NOT_FOUND"));
	}

	@Test
	void idsInexistentesRecebemMesmo404EmLeituraEdicaoEstadoEExclusao() throws Exception {
		SessaoUsuario usuario = criarUsuarioAutenticado();
		long idInexistente = Long.MAX_VALUE;
		Csrf csrf = obterCsrf(usuario.sessao());

		mockMvc.perform(get("/api/v1/tarefas/{id}", idInexistente).session(usuario.sessao()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TAREFA_NOT_FOUND"));
		mockMvc.perform(put("/api/v1/tarefas/{id}", idInexistente)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaAtualizarRequest(
							"Tarefa", null, null, LocalDate.of(2026, 12, 10), PrioridadeTarefa.MEDIA))))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TAREFA_NOT_FOUND"));
		mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", idInexistente)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaEstadoRequest(EstadoTarefa.CONCLUIDA))))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TAREFA_NOT_FOUND"));
		mockMvc.perform(delete("/api/v1/tarefas/{id}", idInexistente)
					.session(csrf.sessao()).header(csrf.header(), csrf.token()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TAREFA_NOT_FOUND"));
	}

	@Test
	void rejeitaOrdenacaoEParametrosDeDataInvalidos() throws Exception {
		SessaoUsuario usuario = criarUsuarioAutenticado();

		mockMvc.perform(get("/api/v1/tarefas").session(usuario.sessao()).param("ordenarPor", "DESCONHECIDO"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
		mockMvc.perform(get("/api/v1/tarefas").session(usuario.sessao()).param("direcao", "LATERAL"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
		mockMvc.perform(get("/api/v1/tarefas").session(usuario.sessao()).param("prazoInicio", "ontem"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
		mockMvc.perform(get("/api/v1/tarefas").session(usuario.sessao()).param("disciplinaId", "abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
	}

	@Test
	void rejeitaTituloAcimaDoLimiteNaCriacaoEEdicaoSemAlterarRegistro() throws Exception {
		SessaoUsuario usuario = criarUsuarioAutenticado();
		long tarefaId = criarTarefa(usuario, tarefaBasica("Título original"));
		Csrf csrf = obterCsrf(usuario.sessao());
		String tituloLongo = "T".repeat(161);

		mockMvc.perform(post("/api/v1/tarefas")
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaCriarRequest(
							TipoTarefa.INDIVIDUAL, tituloLongo, null, null,
							LocalDate.of(2026, 12, 10), PrioridadeTarefa.MEDIA))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		mockMvc.perform(put("/api/v1/tarefas/{id}", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaAtualizarRequest(
							tituloLongo, null, null, LocalDate.of(2026, 12, 10), PrioridadeTarefa.MEDIA))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(usuario.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.titulo").value("Título original"));
	}

	private long criarDisciplina(SessaoUsuario usuario, String nome) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/disciplinas")
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new DisciplinaRequest(nome))))
				.andExpect(status().isCreated())
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private long criarTarefa(SessaoUsuario usuario, TarefaCriarRequest request) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/tarefas")
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(request)))
				.andExpect(status().isCreated())
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private void alterarEstado(SessaoUsuario usuario, long tarefaId, EstadoTarefa estado) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", tarefaId)
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaEstadoRequest(estado))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value(estado.name()));
	}

	private void convidarEAceitar(SessaoUsuario criador, SessaoUsuario participante, long tarefaId) throws Exception {
		long conviteId = convidar(criador, participante, tarefaId);
		Csrf csrf = obterCsrf(participante.sessao());
		mockMvc.perform(patch("/api/v1/convites/{id}/resposta", conviteId)
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new RespostaConviteRequest(EstadoConvite.ACEITO))))
				.andExpect(status().isOk());
	}

	private long convidar(SessaoUsuario criador, SessaoUsuario convidado, long tarefaId) throws Exception {
		Csrf csrf = obterCsrf(criador.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/tarefas/{id}/convites", tarefaId)
					.session(csrf.sessao())
					.header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new ConviteTarefaRequest(convidado.email()))))
				.andExpect(status().isCreated())
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private TarefaCriarRequest tarefaBasica(String titulo) {
		return new TarefaCriarRequest(
				TipoTarefa.INDIVIDUAL, titulo, null, null,
				LocalDate.of(2026, 12, 10), PrioridadeTarefa.MEDIA);
	}

	private SessaoUsuario criarUsuarioAutenticado() throws Exception {
		String email = "tarefa-" + UUID.randomUUID() + "@example.edu";
		Csrf csrfCadastro = obterCsrf(null);
		mockMvc.perform(post("/api/v1/auth/register")
					.session(csrfCadastro.sessao())
					.header(csrfCadastro.header(), csrfCadastro.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(
							new CadastroUsuarioRequest("Estudante", email, SENHA))))
				.andExpect(status().isCreated());

		MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
					.session(csrfCadastro.sessao())
					.header(csrfCadastro.header(), csrfCadastro.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new LoginRequest(email, SENHA))))
				.andExpect(status().isOk())
				.andReturn();
		return new SessaoUsuario(email, (MockHttpSession) login.getRequest().getSession(false));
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

	private record SessaoUsuario(String email, MockHttpSession sessao) {
	}

	private record Csrf(MockHttpSession sessao, String header, String token) {
	}
}
