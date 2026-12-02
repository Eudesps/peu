package br.com.organizacaoacademica.tarefa.controller;

import br.com.organizacaoacademica.tarefa.dto.ConviteTarefaRequest;
import br.com.organizacaoacademica.tarefa.dto.RespostaConviteRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaCriarRequest;
import br.com.organizacaoacademica.tarefa.dto.TarefaEstadoRequest;
import br.com.organizacaoacademica.tarefa.entity.EstadoConvite;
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
class PainelFlowIntegrationTests {

	private static final String SENHA = "senha-forte-para-painel";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Test
	void resumeSomenteTarefasPropriasEComParticipacaoAceitaEOrdenaOsCincoProximosPrazos() throws Exception {
		LocalDate hoje = LocalDate.now();
		SessaoUsuario usuario = criarUsuarioAutenticado();
		SessaoUsuario criadorDaTarefaCompartilhada = criarUsuarioAutenticado();
		SessaoUsuario remetenteDeConvitePendente = criarUsuarioAutenticado();
		SessaoUsuario pessoaSemAcesso = criarUsuarioAutenticado();

		criarTarefa(usuario, TipoTarefa.INDIVIDUAL, "Atrasada", hoje.minusDays(1));
		criarTarefa(usuario, TipoTarefa.INDIVIDUAL, "Vence hoje", hoje);
		criarTarefa(usuario, TipoTarefa.INDIVIDUAL, "Prazo em dois dias", hoje.plusDays(2));
		criarTarefa(usuario, TipoTarefa.INDIVIDUAL, "Prazo em quatro dias", hoje.plusDays(4));
		criarTarefa(usuario, TipoTarefa.INDIVIDUAL, "Prazo em seis dias", hoje.plusDays(6));
		criarTarefa(usuario, TipoTarefa.INDIVIDUAL, "Prazo em sete dias", hoje.plusDays(7));
		long tarefaConcluida = criarTarefa(usuario, TipoTarefa.INDIVIDUAL, "Concluída", hoje.plusDays(3));
		concluirTarefa(usuario, tarefaConcluida);

		long tarefaCompartilhadaAceita = criarTarefa(
				criadorDaTarefaCompartilhada, TipoTarefa.COMPARTILHADA, "Compartilhada aceita", hoje.plusDays(1));
		convidarEResponder(criadorDaTarefaCompartilhada, usuario, tarefaCompartilhadaAceita, EstadoConvite.ACEITO);

		long tarefaComConvitePendente = criarTarefa(
				remetenteDeConvitePendente, TipoTarefa.COMPARTILHADA, "Convite pendente", hoje);
		convidarEResponder(remetenteDeConvitePendente, usuario, tarefaComConvitePendente, null);
		criarTarefa(pessoaSemAcesso, TipoTarefa.INDIVIDUAL, "Tarefa alheia", hoje);

		mockMvc.perform(get("/api/v1/painel").session(usuario.sessao()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalTarefas").value(8))
				.andExpect(jsonPath("$.pendentes").value(7))
				.andExpect(jsonPath("$.concluidas").value(1))
				.andExpect(jsonPath("$.atrasadas").value(1))
				.andExpect(jsonPath("$.proximosPrazos", hasSize(5)))
				.andExpect(jsonPath("$.proximosPrazos[0].titulo").value("Vence hoje"))
				.andExpect(jsonPath("$.proximosPrazos[1].titulo").value("Compartilhada aceita"))
				.andExpect(jsonPath("$.proximosPrazos[2].titulo").value("Prazo em dois dias"))
				.andExpect(jsonPath("$.proximosPrazos[3].titulo").value("Prazo em quatro dias"))
				.andExpect(jsonPath("$.proximosPrazos[4].titulo").value("Prazo em seis dias"))
				.andExpect(jsonPath("$.proximosPrazos[0].prazo").value(hoje.toString()))
				.andExpect(jsonPath("$.proximosPrazos[1].prazo").value(hoje.plusDays(1).toString()));
	}

	@Test
	void painelExigeAutenticacao() throws Exception {
		mockMvc.perform(get("/api/v1/painel"))
				.andExpect(status().isUnauthorized());
	}

	private void convidarEResponder(
			SessaoUsuario criador,
			SessaoUsuario convidado,
			long tarefaId,
			EstadoConvite resposta
	) throws Exception {
		Csrf csrfCriador = obterCsrf(criador.sessao());
		MvcResult convite = mockMvc.perform(post("/api/v1/tarefas/{id}/convites", tarefaId)
					.session(csrfCriador.sessao()).header(csrfCriador.header(), csrfCriador.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new ConviteTarefaRequest(convidado.email()))))
				.andExpect(status().isCreated())
				.andReturn();

		if (resposta == null) {
			return;
		}

		long conviteId = jsonMapper.readTree(convite.getResponse().getContentAsString()).get("id").asLong();
		Csrf csrfConvidado = obterCsrf(convidado.sessao());
		mockMvc.perform(patch("/api/v1/convites/{id}/resposta", conviteId)
					.session(csrfConvidado.sessao()).header(csrfConvidado.header(), csrfConvidado.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new RespostaConviteRequest(resposta))))
				.andExpect(status().isOk());
	}

	private long criarTarefa(SessaoUsuario usuario, TipoTarefa tipo, String titulo, LocalDate prazo) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		MvcResult result = mockMvc.perform(post("/api/v1/tarefas")
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaCriarRequest(
							tipo, titulo, null, null, prazo, PrioridadeTarefa.MEDIA))))
				.andExpect(status().isCreated())
				.andReturn();
		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private void concluirTarefa(SessaoUsuario usuario, long tarefaId) throws Exception {
		Csrf csrf = obterCsrf(usuario.sessao());
		mockMvc.perform(patch("/api/v1/tarefas/{id}/estado", tarefaId)
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new TarefaEstadoRequest(EstadoTarefa.CONCLUIDA))))
				.andExpect(status().isOk());
	}

	private SessaoUsuario criarUsuarioAutenticado() throws Exception {
		String email = "painel-" + UUID.randomUUID() + "@example.edu";
		Csrf csrf = obterCsrf(null);
		mockMvc.perform(post("/api/v1/auth/register")
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content(jsonMapper.writeValueAsString(new CadastroUsuarioRequest("Estudante", email, SENHA))))
				.andExpect(status().isCreated());

		MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
					.session(csrf.sessao()).header(csrf.header(), csrf.token())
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
