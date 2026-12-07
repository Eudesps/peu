package br.com.organizacaoacademica;

import br.com.organizacaoacademica.disciplina.dto.DisciplinaRequest;
import br.com.organizacaoacademica.tarefa.dto.ConviteTarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.EstadoSubtarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.RespostaConviteRequest;
import br.com.organizacaoacademica.tarefa.dto.SubtarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaCriarRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaEstadoRequest;
import br.com.organizacaoacademica.tarefa.entity.EstadoConvite;
import br.com.organizacaoacademica.tarefa.entity.EstadoSubtarefa;
import br.com.organizacaoacademica.tarefa.entity.EstadoTarefa;
import br.com.organizacaoacademica.tarefa.entity.PrioridadeTarefa;
import br.com.organizacaoacademica.tarefa.entity.TipoTarefa;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FluxoAcademicoIntegradoIntegrationTests {

	private static final String SENHA = "senha-forte-para-fluxo-integrado";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Test
	void percorreDoCadastroAoPainelComTarefaCompartilhada() throws Exception {
		UsuarioLogado criador = cadastrarEEntrar("Criador");
		UsuarioLogado participante = cadastrarEEntrar("Participante");

		long disciplinaId = criarDisciplina(criador, "Projeto acadêmico");
		LocalDate prazo = LocalDate.now().plusDays(7);
		long tarefaId = criarTarefa(criador, disciplinaId, prazo);
		long conviteId = convidar(criador, participante.email(), tarefaId);

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(participante.sessao()))
				.andExpect(status().isNotFound());
		aceitarConvite(participante, conviteId);
		mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/participantes", tarefaId).session(criador.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].usuarioId").value(participante.id()));

		long subtarefaId = criarSubtarefa(criador, tarefaId, participante.id());
		mockMvc.perform(get("/api/v1/tarefas/{tarefaId}/subtarefas", tarefaId).session(participante.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].responsavelId").value(participante.id()))
				.andExpect(jsonPath("$[0].estado").value("PENDENTE"));
		atualizarProgresso(participante, tarefaId, subtarefaId, EstadoSubtarefa.CONCLUIDA);

		mockMvc.perform(get("/api/v1/tarefas/{id}", tarefaId).session(criador.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("ABERTA"));
		Csrf csrfParticipante = csrf(participante.sessao());
		mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", tarefaId)
					.session(csrfParticipante.sessao())
					.header(csrfParticipante.header(), csrfParticipante.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaEstadoRequest(EstadoTarefa.CONCLUIDA))))
				.andExpect(status().isNotFound());

		mockMvc.perform(get("/api/v1/painel").session(participante.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalTarefas").value(1))
				.andExpect(jsonPath("$.pendentes").value(1))
				.andExpect(jsonPath("$.concluidas").value(0))
				.andExpect(jsonPath("$.proximosPrazos", hasSize(1)))
				.andExpect(jsonPath("$.proximosPrazos[0].titulo").value("Trabalho de campo"));

		concluirTarefa(criador, tarefaId);
		mockMvc.perform(get("/api/v1/painel").session(criador.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalTarefas").value(1))
				.andExpect(jsonPath("$.pendentes").value(0))
				.andExpect(jsonPath("$.concluidas").value(1))
				.andExpect(jsonPath("$.proximosPrazos", hasSize(0)));

		Csrf csrfLogout = csrf(participante.sessao());
		mockMvc.perform(post("/api/v1/auth/logout")
					.session(csrfLogout.sessao()).header(csrfLogout.header(), csrfLogout.token()))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/auth/me").session(participante.sessao()))
				.andExpect(status().isUnauthorized());
	}

	private UsuarioLogado cadastrarEEntrar(String nome) throws Exception {
		String email = nome.toLowerCase() + "-" + UUID.randomUUID() + "@example.edu";
		Csrf csrfCadastro = csrf(null);
		mockMvc.perform(post("/api/v1/auth/register")
					.session(csrfCadastro.sessao()).header(csrfCadastro.header(), csrfCadastro.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new CadastroUsuarioRequest(nome, email, SENHA))))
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
		return new UsuarioLogado(email, sessao, id);
	}

	private long criarDisciplina(UsuarioLogado usuario, String nome) throws Exception {
		Csrf csrf = csrf(usuario.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/disciplinas")
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new DisciplinaRequest(nome))))
				.andExpect(status().isCreated())
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private long criarTarefa(UsuarioLogado usuario, long disciplinaId, LocalDate prazo) throws Exception {
		Csrf csrf = csrf(usuario.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/tarefas")
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaCriarRequest(
							TipoTarefa.COMPARTILHADA, "Trabalho de campo", null, disciplinaId,
							prazo, PrioridadeTarefa.ALTA))))
				.andExpect(status().isCreated())
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private long convidar(UsuarioLogado criador, String email, long tarefaId) throws Exception {
		Csrf csrf = csrf(criador.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/tarefas/{id}/convites", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new ConviteTarefaRequest(email))))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.estado").value("PENDENTE"))
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private void aceitarConvite(UsuarioLogado participante, long conviteId) throws Exception {
		Csrf csrf = csrf(participante.sessao());
		mockMvc.perform(patch("/api/v1/convites/{id}/resposta", conviteId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new RespostaConviteRequest(EstadoConvite.ACEITO))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("ACEITO"));
	}

	private long criarSubtarefa(UsuarioLogado criador, long tarefaId, long responsavelId) throws Exception {
		Csrf csrf = csrf(criador.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/tarefas/{id}/subtarefas", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(
							new SubtarefaRequest("Pesquisar fontes", "Leituras da disciplina", responsavelId))))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.responsavelId").value(responsavelId))
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private void atualizarProgresso(
			UsuarioLogado participante,
			long tarefaId,
			long subtarefaId,
			EstadoSubtarefa estado
	) throws Exception {
		Csrf csrf = csrf(participante.sessao());
		mockMvc.perform(patch("/api/v1/tarefas/{tarefaId}/subtarefas/{subtarefaId}/progresso",
					tarefaId, subtarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new EstadoSubtarefaRequest(estado))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value(estado.name()));
	}

	private void concluirTarefa(UsuarioLogado criador, long tarefaId) throws Exception {
		Csrf csrf = csrf(criador.sessao());
		mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaEstadoRequest(EstadoTarefa.CONCLUIDA))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("CONCLUIDA"));
	}

	private Csrf csrf(MockHttpSession sessao) throws Exception {
		var request = get("/api/v1/auth/csrf");
		if (sessao != null) {
			request.session(sessao);
		}
		MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
		JsonNode json = jsonMapper.readTree(result.getResponse().getContentAsString());
		return new Csrf((MockHttpSession) result.getRequest().getSession(false),
				json.get("headerName").asText(), json.get("token").asText());
	}

	private record UsuarioLogado(String email, MockHttpSession sessao, long id) {
	}

	private record Csrf(MockHttpSession sessao, String header, String token) {
	}
}
