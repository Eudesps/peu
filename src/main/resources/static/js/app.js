(() => {
	const pages = [...document.querySelectorAll("[data-page]")];
	const pageLinks = [...document.querySelectorAll("[data-page-link]")];
	const currentPageLabel = document.querySelector("#current-page-label");
	const mainContent = document.querySelector("#main-content");
	const sidebar = document.querySelector("#sidebar");
	const menuToggle = document.querySelector("#menu-toggle");
	const sidebarBackdrop = document.querySelector("#sidebar-backdrop");
	const accountName = document.querySelector("#account-name");
	const dashboardMetrics = document.querySelector("#dashboard-metrics");
	const dashboardMessage = document.querySelector("#dashboard-message");
	const upcomingMessage = document.querySelector("#upcoming-message");
	const upcomingDeadlines = document.querySelector("#upcoming-deadlines");
	const taskListView = document.querySelector("#task-list-view");
	const taskList = document.querySelector("#task-list");
	const taskListMessage = document.querySelector("#task-list-message");
	const taskFilters = document.querySelector("#task-filters");
	const taskFilterMessage = document.querySelector("#task-filter-message");
	const taskFormView = document.querySelector("#task-form-view");
	const taskForm = document.querySelector("#task-form");
	const taskFormMessage = document.querySelector("#task-form-message");
	const taskDetailView = document.querySelector("#task-detail-view");
	const taskDetailCard = document.querySelector("#task-detail-card");
	const taskDetailMessage = document.querySelector("#task-detail-message");
	const sharedListView = document.querySelector("#shared-list-view");
	const sharedTaskList = document.querySelector("#shared-task-list");
	const sharedListMessage = document.querySelector("#shared-list-message");
	const sharedDetailView = document.querySelector("#shared-detail-view");
	const sharedDetailContent = document.querySelector("#shared-detail-content");
	const sharedDetailMessage = document.querySelector("#shared-detail-message");
	const sharedSubtaskForm = document.querySelector("#shared-subtask-form");
	const sharedSubtaskFormMessage = document.querySelector("#shared-subtask-form-message");
	let ultimaPaginaAtiva = null;
	let tarefaAtiva = null;
	let contaAtual = null;
	let tarefaCompartilhadaAtiva = null;
	let participantesCompartilhada = [];
	let subtarefasCompartilhada = [];
	let subtarefaEmEdicaoId = null;
	let disciplinasFiltroCarregadas = false;

	function pageIdFromHash() {
		const requestedPage = window.location.hash.slice(1);
		return pages.some((page) => page.dataset.page === requestedPage) ? requestedPage : "inicio";
	}

	function closeMenu({ returnFocus = false } = {}) {
		sidebar.classList.remove("is-open");
		menuToggle.setAttribute("aria-expanded", "false");
		menuToggle.setAttribute("aria-label", "Abrir menu");
		sidebarBackdrop.hidden = true;
		if (returnFocus) {
			menuToggle.focus();
		}
	}

	function showPage({ focusHeading = false } = {}) {
		const activePageId = pageIdFromHash();
		const mudouPagina = ultimaPaginaAtiva !== activePageId;
		const activePage = pages.find((page) => page.dataset.page === activePageId);
		const heading = activePage.querySelector("h1");

		pages.forEach((page) => {
			page.hidden = page !== activePage;
		});

		pageLinks.forEach((link) => {
			if (link.dataset.pageLink === activePageId) {
				link.setAttribute("aria-current", "page");
			} else {
				link.removeAttribute("aria-current");
			}
		});

		currentPageLabel.textContent = heading.textContent;
		document.title = `${heading.textContent} | Organiza`;
		closeMenu();

		if (focusHeading) {
			heading.focus({ preventScroll: true });
		}

		if (mudouPagina && activePageId === "tarefas") {
			void mostrarListaTarefas();
		}
		if (mudouPagina && activePageId === "compartilhadas") {
			void mostrarListaCompartilhadas();
		}
		ultimaPaginaAtiva = activePageId;
	}

	async function carregarContaAtual() {
		try {
			const response = await fetch("/api/v1/auth/me", {
				credentials: "same-origin",
				cache: "no-store",
				headers: { Accept: "application/json" },
			});

			if (response.status === 401) {
				accountName.textContent = "Sessão não iniciada";
				return;
			}

			if (!response.ok) {
				accountName.textContent = "API indisponível";
				return;
			}

			const account = await response.json();
			contaAtual = account;
			accountName.textContent = account.nome || "Conta conectada";
			if (pageIdFromHash() === "compartilhadas") {
				void mostrarListaCompartilhadas();
			}
		} catch {
			accountName.textContent = "API indisponível";
		}
	}

	function formatarPrazo(dataIso) {
		const [ano, mes, dia] = dataIso.split("-").map(Number);
		const data = new Date(ano, mes - 1, dia);
		return new Intl.DateTimeFormat("pt-BR", {
			day: "numeric",
			month: "long",
			year: "numeric",
		}).format(data);
	}

	function exibirFalhaDoPainel(mensagem) {
		dashboardMessage.textContent = mensagem;
		upcomingMessage.textContent = mensagem;
		dashboardMetrics.setAttribute("aria-busy", "false");
		upcomingDeadlines.hidden = true;
		upcomingDeadlines.replaceChildren();
	}

	async function carregarPainel() {
		try {
			const response = await fetch("/api/v1/painel", {
				credentials: "same-origin",
				cache: "no-store",
				headers: { Accept: "application/json" },
			});

			if (response.status === 401) {
				exibirFalhaDoPainel("Entre na sua conta para ver suas tarefas e prazos.");
				return;
			}

			if (!response.ok) {
				exibirFalhaDoPainel("Não foi possível carregar o painel agora.");
				return;
			}

			const painel = await response.json();
			document.querySelector("#metric-total").textContent = String(painel.totalTarefas);
			document.querySelector("#metric-pending").textContent = String(painel.pendentes);
			document.querySelector("#metric-completed").textContent = String(painel.concluidas);
			document.querySelector("#metric-overdue").textContent = String(painel.atrasadas);
			dashboardMetrics.setAttribute("aria-busy", "false");
			dashboardMessage.textContent = painel.totalTarefas === 0
					? "Nenhuma tarefa encontrada para sua conta."
					: "Resumo carregado com as tarefas da sua conta.";

			upcomingDeadlines.replaceChildren();
			if (painel.proximosPrazos.length === 0) {
				upcomingMessage.textContent = "Não há tarefas abertas com prazo para hoje ou depois.";
				upcomingDeadlines.hidden = true;
				return;
			}

			painel.proximosPrazos.forEach((tarefa) => {
				const item = document.createElement("li");
				item.className = "deadline-item";

				const titulo = document.createElement("span");
				titulo.className = "deadline-title";
				titulo.textContent = tarefa.titulo;

				const prazo = document.createElement("time");
				prazo.className = "deadline-date";
				prazo.dateTime = tarefa.prazo;
				prazo.textContent = formatarPrazo(tarefa.prazo);

				item.append(titulo, prazo);
				upcomingDeadlines.append(item);
			});
			upcomingMessage.textContent = "Até cinco tarefas abertas com os prazos mais próximos.";
			upcomingDeadlines.hidden = false;
		} catch {
			exibirFalhaDoPainel("Não foi possível conectar à API para carregar o painel.");
		}
	}

	function mensagemDeErroApi(status, code, mensagem) {
		if (status === 401) {
			return "Sua sessão não está iniciada ou expirou. Entre novamente para continuar.";
		}
		if (status === 403) {
			return "A API recusou esta operação. Atualize a página e confirme sua permissão.";
		}
		if (code === "TAREFA_NOT_FOUND") {
			return "Tarefa não encontrada ou sem permissão para realizar esta alteração.";
		}
		if (code === "TAREFA_CONCLUIDA") {
			return "Esta tarefa está concluída e precisa ser reaberta antes da edição.";
		}
		if (code === "DISCIPLINA_NOT_FOUND") {
			return "A disciplina selecionada não existe ou não pertence à sua conta.";
		}
		if (code === "INVALID_TASK_DATA" || code === "VALIDATION_ERROR" || code === "MALFORMED_REQUEST") {
			return "Confira os campos obrigatórios e os valores informados.";
		}
		return mensagem || "Não foi possível concluir a operação. Tente novamente.";
	}

	async function requisitarApi(caminho, opcoes = {}) {
		const headers = new Headers(opcoes.headers || {});
		headers.set("Accept", "application/json");
		if (opcoes.body) {
			headers.set("Content-Type", "application/json");
		}

		const response = await fetch(caminho, {
			...opcoes,
			credentials: "same-origin",
			cache: "no-store",
			headers,
		});
		const body = await response.json().catch(() => null);

		if (!response.ok) {
			const error = new Error(mensagemDeErroApi(response.status, body?.code, body?.message));
			error.status = response.status;
			error.code = body?.code;
			throw error;
		}
		return body;
	}

	function rotuloTipo(tipo) {
		return tipo === "COMPARTILHADA" ? "Compartilhada" : "Individual";
	}

	function classeTipo(tipo) {
		return tipo === "COMPARTILHADA" ? "task-type-shared" : "task-type-individual";
	}

	function rotuloPrioridade(prioridade) {
		return ({ BAIXA: "Baixa", MEDIA: "Média", ALTA: "Alta" })[prioridade] || "Não definida";
	}

	function rotuloEstado(estado) {
		return estado === "CONCLUIDA" ? "Concluída" : "Aberta";
	}

	function classeEstado(estado) {
		return estado === "CONCLUIDA" ? "task-status-completed" : "task-status-open";
	}

	function formatarDataLocal(dataIso) {
		const [ano, mes, dia] = dataIso.split("-").map(Number);
		return new Intl.DateTimeFormat("pt-BR", {
			day: "numeric",
			month: "long",
			year: "numeric",
		}).format(new Date(ano, mes - 1, dia));
	}

	function definirFeedback(elemento, mensagem, tipo = "info") {
		elemento.textContent = mensagem;
		elemento.className = `task-feedback task-feedback-${tipo}`;
	}

	function criarBadge(texto, classe) {
		const badge = document.createElement("span");
		badge.className = classe;
		badge.textContent = texto;
		return badge;
	}

	function criarMetadado(rotulo, valor) {
		const item = document.createElement("div");
		item.className = "task-meta-item";
		const label = document.createElement("span");
		label.className = "task-meta-label";
		label.textContent = rotulo;
		const conteudo = document.createElement("span");
		conteudo.className = "task-meta-value";
		conteudo.textContent = valor;
		item.append(label, conteudo);
		return item;
	}

	function criarCartaoTarefa(tarefa) {
		const card = document.createElement("article");
		card.className = "task-card";

		const top = document.createElement("div");
		top.className = "task-card-top";
		top.append(
			criarBadge(rotuloTipo(tarefa.tipo), `task-type-badge ${classeTipo(tarefa.tipo)}`),
			criarBadge(rotuloEstado(tarefa.estado), `task-status-badge ${classeEstado(tarefa.estado)}`)
		);

		const title = document.createElement("h2");
		title.className = "task-card-title";
		title.textContent = tarefa.titulo;

		const description = document.createElement("p");
		description.className = "task-card-description";
		description.textContent = tarefa.descricao || "Sem descrição.";

		const metadata = document.createElement("div");
		metadata.className = "task-card-metadata";
		metadata.append(
			criarMetadado("Disciplina", tarefa.disciplinaNome || "Sem disciplina"),
			criarMetadado("Prazo", formatarDataLocal(tarefa.prazo)),
			criarMetadado("Prioridade", rotuloPrioridade(tarefa.prioridade))
		);

		const actions = document.createElement("div");
		actions.className = "task-card-actions";
		const detailButton = document.createElement("button");
		detailButton.type = "button";
		detailButton.className = "button-secondary";
		detailButton.dataset.taskAction = "view";
		detailButton.dataset.taskId = tarefa.id;
		detailButton.textContent = "Ver detalhes";
		const editButton = document.createElement("button");
		editButton.type = "button";
		editButton.className = "button-text";
		editButton.dataset.taskAction = "edit";
		editButton.dataset.taskId = tarefa.id;
		editButton.textContent = "Editar";
		actions.append(detailButton, editButton);

		card.append(top, title, description, metadata, actions);
		return card;
	}

	async function carregarTarefas() {
		await carregarDisciplinasFiltro();
		definirFeedback(taskListMessage, "Carregando tarefas…");
		taskList.setAttribute("aria-busy", "true");
		taskList.replaceChildren();
		try {
			const prazoInicio = document.querySelector("#filter-due-start").value;
			const prazoFim = document.querySelector("#filter-due-end").value;
			if (prazoInicio && prazoFim && prazoInicio > prazoFim) {
				throw new Error("A data inicial do prazo deve ser anterior ou igual à data final.");
			}
			const parametros = new URLSearchParams();
			for (const [chave, valor] of new FormData(taskFilters)) {
				if (String(valor).trim() !== "") {
					parametros.set(chave, String(valor));
				}
			}
			const query = parametros.toString();
			const caminho = query ? `/api/v1/tarefas?${query}` : "/api/v1/tarefas";
			const tarefas = await requisitarApi(caminho);
			if (!Array.isArray(tarefas)) {
				throw new Error("A API retornou uma lista de tarefas inválida.");
			}
			tarefas.forEach((tarefa) => taskList.append(criarCartaoTarefa(tarefa)));
			definirFeedback(taskListMessage, tarefas.length === 0
					? "Nenhuma tarefa corresponde aos filtros selecionados."
					: `${tarefas.length} ${tarefas.length === 1 ? "tarefa encontrada" : "tarefas encontradas"} com os filtros atuais.`);
		} catch (error) {
			definirFeedback(taskListMessage, error.message, "error");
		} finally {
			taskList.setAttribute("aria-busy", "false");
		}
	}

	async function carregarDisciplinasFiltro() {
		if (disciplinasFiltroCarregadas) {
			return;
		}
		try {
			const disciplinas = await requisitarApi("/api/v1/tarefas/filtros/disciplinas");
			if (!Array.isArray(disciplinas)) {
				throw new Error("A API retornou uma lista de disciplinas inválida.");
			}
			const select = document.querySelector("#filter-discipline");
			disciplinas.forEach((disciplina) => {
				const option = document.createElement("option");
				option.value = String(disciplina.id);
				option.textContent = disciplina.nome;
				select.append(option);
			});
			disciplinasFiltroCarregadas = true;
			taskFilterMessage.textContent = "";
		} catch (error) {
			taskFilterMessage.textContent = `Não foi possível carregar disciplinas: ${error.message}`;
		}
	}

	taskFilters.addEventListener("submit", (event) => {
		event.preventDefault();
		void carregarTarefas();
	});
	document.querySelector("#clear-task-filters").addEventListener("click", () => {
		taskFilters.reset();
		taskFilterMessage.textContent = "";
		void carregarTarefas();
	});

	async function mostrarListaTarefas() {
		taskListView.hidden = false;
		taskFormView.hidden = true;
		taskDetailView.hidden = true;
		tarefaAtiva = null;
		await carregarTarefas();
		document.querySelector("#heading-tarefas").focus({ preventScroll: true });
	}

	async function buscarDisciplinas() {
		return requisitarApi("/api/v1/disciplinas");
	}

	function preencherDisciplinas(disciplinas, tarefa = null) {
		const select = document.querySelector("#task-discipline");
		select.replaceChildren();
		const semDisciplina = document.createElement("option");
		semDisciplina.value = "";
		semDisciplina.textContent = "Sem disciplina";
		select.append(semDisciplina);

		const idsDisponiveis = new Set(disciplinas.map((disciplina) => String(disciplina.id)));
		if (tarefa?.disciplinaId && !idsDisponiveis.has(String(tarefa.disciplinaId))) {
			const disciplinaAtual = document.createElement("option");
			disciplinaAtual.value = String(tarefa.disciplinaId);
			disciplinaAtual.textContent = tarefa.disciplinaNome || "Disciplina desta tarefa";
			disciplinaAtual.disabled = true;
			select.append(disciplinaAtual);
		}

		disciplinas.forEach((disciplina) => {
			const option = document.createElement("option");
			option.value = String(disciplina.id);
			option.textContent = disciplina.nome;
			select.append(option);
		});
		select.value = tarefa?.disciplinaId == null ? "" : String(tarefa.disciplinaId);
	}

	async function abrirFormulario(tarefa = null) {
		tarefaAtiva = tarefa;
		taskListView.hidden = true;
		taskDetailView.hidden = true;
		taskFormView.hidden = false;
		taskForm.reset();
		definirFeedback(taskFormMessage, "");
		document.querySelector("#discipline-load-message").textContent = "Carregando disciplinas…";
		document.querySelector("#task-form-title").textContent = tarefa ? "Editar tarefa" : "Nova tarefa";
		document.querySelector("#task-type-field").hidden = Boolean(tarefa);
		const tipoImutavel = document.querySelector("#task-type-locked");
		tipoImutavel.hidden = !tarefa;
		if (tarefa) {
			tipoImutavel.textContent = `Tipo: ${rotuloTipo(tarefa.tipo)}. O tipo não pode ser alterado após a criação.`;
			const avisoEdicao = tarefa.tipo === "COMPARTILHADA"
					? "Somente o criador pode alterar os dados centrais de uma tarefa compartilhada. A API verifica essa permissão ao salvar."
					: "O status da tarefa é exibido nos detalhes e não pode ser alterado neste formulário.";
			document.querySelector("#task-edit-notice").textContent = tarefa.estado === "CONCLUIDA"
					? `${avisoEdicao} Uma tarefa concluída precisa ser reaberta antes de editar os dados.`
					: avisoEdicao;
			document.querySelector("#task-edit-notice").hidden = false;
			document.querySelector("#task-title").value = tarefa.titulo || "";
			document.querySelector("#task-description").value = tarefa.descricao || "";
			document.querySelector("#task-due-date").value = tarefa.prazo || "";
			document.querySelector("#task-priority").value = tarefa.prioridade || "MEDIA";
		} else {
			document.querySelector("#task-edit-notice").hidden = true;
			document.querySelector("#task-type").value = "INDIVIDUAL";
			document.querySelector("#task-priority").value = "MEDIA";
		}

		try {
			const disciplinas = await buscarDisciplinas();
			preencherDisciplinas(disciplinas, tarefa);
			document.querySelector("#discipline-load-message").textContent = disciplinas.length === 0
					? "Você ainda não tem disciplinas cadastradas; este campo é opcional."
					: "";
		} catch (error) {
			preencherDisciplinas([], tarefa);
			document.querySelector("#discipline-load-message").textContent = error.message;
		}
		document.querySelector("#task-title").focus();
	}

	function mostrarDetalhes(tarefa, mensagem = "") {
		tarefaAtiva = tarefa;
		taskListView.hidden = true;
		taskFormView.hidden = true;
		taskDetailView.hidden = false;
		taskDetailCard.hidden = false;
		definirFeedback(taskDetailMessage, mensagem, mensagem ? "success" : "info");
		document.querySelector("#task-detail-title").textContent = "Detalhes da tarefa";
		document.querySelector("#detail-task-title").textContent = tarefa.titulo;
		document.querySelector("#detail-type").textContent = rotuloTipo(tarefa.tipo);
		document.querySelector("#detail-type").className = `task-type-badge ${classeTipo(tarefa.tipo)}`;
		document.querySelector("#detail-status").textContent = rotuloEstado(tarefa.estado);
		document.querySelector("#detail-status").className = `task-status-badge ${classeEstado(tarefa.estado)}`;
		document.querySelector("#detail-description").textContent = tarefa.descricao || "Sem descrição informada.";
		document.querySelector("#detail-discipline").textContent = tarefa.disciplinaNome || "Sem disciplina";
		document.querySelector("#detail-due-date").textContent = formatarDataLocal(tarefa.prazo);
		document.querySelector("#detail-priority").textContent = rotuloPrioridade(tarefa.prioridade);
		document.querySelector("#detail-status-text").textContent = rotuloEstado(tarefa.estado);
		document.querySelector("#detail-task-title").focus({ preventScroll: true });
	}

	async function abrirDetalhes(tarefaId) {
		taskListView.hidden = true;
		taskFormView.hidden = true;
		taskDetailView.hidden = false;
		taskDetailCard.hidden = true;
		definirFeedback(taskDetailMessage, "Carregando detalhes…");
		document.querySelector("#task-detail-title").focus({ preventScroll: true });
		try {
			const tarefa = await requisitarApi(`/api/v1/tarefas/${tarefaId}`);
			mostrarDetalhes(tarefa);
		} catch (error) {
			definirFeedback(taskDetailMessage, error.message, "error");
			document.querySelector("#task-detail-title").focus({ preventScroll: true });
		}
	}

	async function obterCsrf() {
		return requisitarApi("/api/v1/auth/csrf");
	}

	async function salvarTarefa(event) {
		event.preventDefault();
		if (!taskForm.reportValidity()) {
			return;
		}

		const editando = tarefaAtiva !== null;
		const botaoSalvar = document.querySelector("#save-task-button");
		botaoSalvar.disabled = true;
		botaoSalvar.textContent = "Salvando…";
		definirFeedback(taskFormMessage, "Enviando seus dados…");
		const disciplinaSelecionada = document.querySelector("#task-discipline").value;
		const payload = {
			titulo: document.querySelector("#task-title").value,
			descricao: document.querySelector("#task-description").value,
			disciplinaId: disciplinaSelecionada ? Number(disciplinaSelecionada) : null,
			prazo: document.querySelector("#task-due-date").value,
			prioridade: document.querySelector("#task-priority").value,
		};
		if (!editando) {
			payload.tipo = document.querySelector("#task-type").value;
		}

		try {
			const csrf = await obterCsrf();
			const tarefa = await requisitarApi(
				editando ? `/api/v1/tarefas/${tarefaAtiva.id}` : "/api/v1/tarefas",
				{
					method: editando ? "PUT" : "POST",
					headers: { [csrf.headerName]: csrf.token },
					body: JSON.stringify(payload),
				}
			);
			mostrarDetalhes(tarefa, editando ? "Alterações salvas com sucesso." : "Tarefa criada com sucesso.");
		} catch (error) {
			definirFeedback(taskFormMessage, error.message, "error");
		} finally {
			botaoSalvar.disabled = false;
			botaoSalvar.textContent = "Salvar tarefa";
		}
	}

	function rotuloEstadoSubtarefa(estado) {
		return ({ PENDENTE: "Pendente", EM_ANDAMENTO: "Em andamento", CONCLUIDA: "Concluída" })[estado] || "Não definido";
	}

	function criarCartaoCompartilhada(tarefa) {
		const card = document.createElement("article");
		card.className = "task-card";

		const top = document.createElement("div");
		top.className = "task-card-top";
		top.append(
			criarBadge("Compartilhada", "task-type-badge task-type-shared"),
			criarBadge(rotuloEstado(tarefa.estado), `task-status-badge ${classeEstado(tarefa.estado)}`)
		);

		const title = document.createElement("h2");
		title.className = "task-card-title";
		title.textContent = tarefa.titulo;

		const description = document.createElement("p");
		description.className = "task-card-description";
		description.textContent = tarefa.descricao || "Sem descrição.";

		const metadata = document.createElement("div");
		metadata.className = "task-card-metadata";
		metadata.append(
			criarMetadado("Responsável principal", tarefa.criadorNome || "Não identificado"),
			criarMetadado("Prazo", formatarDataLocal(tarefa.prazo)),
			criarMetadado("Disciplina", tarefa.disciplinaNome || "Sem disciplina"),
			criarMetadado("Prioridade", rotuloPrioridade(tarefa.prioridade))
		);

		const actions = document.createElement("div");
		actions.className = "task-card-actions";
		const openButton = document.createElement("button");
		openButton.type = "button";
		openButton.className = "button-primary";
		openButton.dataset.sharedAction = "open";
		openButton.dataset.taskId = tarefa.id;
		openButton.textContent = "Ver grupo e progresso";
		actions.append(openButton);
		card.append(top, title, description, metadata, actions);
		return card;
	}

	async function carregarTarefasCompartilhadas() {
		definirFeedback(sharedListMessage, "Carregando tarefas compartilhadas…");
		sharedTaskList.setAttribute("aria-busy", "true");
		sharedTaskList.replaceChildren();
		try {
			const tarefas = await requisitarApi("/api/v1/tarefas?tipo=COMPARTILHADA");
			if (!Array.isArray(tarefas)) {
				throw new Error("A API retornou uma lista de tarefas inválida.");
			}
			tarefas.forEach((tarefa) => sharedTaskList.append(criarCartaoCompartilhada(tarefa)));
			definirFeedback(sharedListMessage, tarefas.length === 0
					? "Não há tarefas compartilhadas acessíveis para sua conta."
					: `${tarefas.length} ${tarefas.length === 1 ? "tarefa compartilhada encontrada" : "tarefas compartilhadas encontradas"}.`);
		} catch (error) {
			definirFeedback(sharedListMessage, error.message, "error");
		} finally {
			sharedTaskList.setAttribute("aria-busy", "false");
		}
	}

	async function mostrarListaCompartilhadas() {
		sharedListView.hidden = false;
		sharedDetailView.hidden = true;
		tarefaCompartilhadaAtiva = null;
		await carregarTarefasCompartilhadas();
		document.querySelector("#heading-compartilhadas").focus({ preventScroll: true });
	}

	function ehCriadorDaCompartilhada() {
		return Boolean(contaAtual && tarefaCompartilhadaAtiva
				&& String(contaAtual.id) === String(tarefaCompartilhadaAtiva.criadorId));
	}

	function adicionarOpcaoResponsavel(select, id, nome) {
		const option = document.createElement("option");
		option.value = String(id);
		option.textContent = nome;
		select.append(option);
	}

	function preencherResponsaveisSubtarefa(responsavelId = null) {
		const select = document.querySelector("#shared-subtask-assignee");
		select.replaceChildren();
		const semResponsavel = document.createElement("option");
		semResponsavel.value = "";
		semResponsavel.textContent = "Sem responsável";
		select.append(semResponsavel);
		adicionarOpcaoResponsavel(select, tarefaCompartilhadaAtiva.criadorId, `${tarefaCompartilhadaAtiva.criadorNome} (principal)`);
		participantesCompartilhada.forEach((participante) => {
			adicionarOpcaoResponsavel(select, participante.usuarioId, participante.nome);
		});
		select.value = responsavelId == null ? "" : String(responsavelId);
	}

	function renderizarParticipantes(convitesPendentes) {
		const owner = ehCriadorDaCompartilhada();
		const lista = document.querySelector("#shared-participants-list");
		lista.replaceChildren();
		document.querySelector("#shared-participant-count").textContent = String(participantesCompartilhada.length);
		document.querySelector("#shared-participants-message").textContent = participantesCompartilhada.length === 0
				? "Ainda não há participantes com convite aceito."
				: "Estas pessoas têm acesso ativo à tarefa.";

		participantesCompartilhada.forEach((participante) => {
			const item = document.createElement("li");
			item.className = "shared-person-item";
			const name = document.createElement("span");
			name.className = "shared-person-name";
			name.textContent = participante.nome;
			const role = document.createElement("span");
			role.className = "shared-person-role";
			role.textContent = "Participante";
			const copy = document.createElement("div");
			copy.className = "shared-person-copy";
			copy.append(name, role);
			item.append(copy);
			if (owner && tarefaCompartilhadaAtiva.estado === "ABERTA") {
				const remove = document.createElement("button");
				remove.type = "button";
				remove.className = "button-text shared-remove-button";
				remove.dataset.sharedAction = "remove-participant";
				remove.dataset.participantId = participante.usuarioId;
				remove.textContent = "Remover";
				remove.setAttribute("aria-label", `Remover ${participante.nome} da tarefa`);
				item.append(remove);
			}
			lista.append(item);
		});

		const invitesPanel = document.querySelector("#shared-invites-panel");
		invitesPanel.hidden = !owner;
		document.querySelector("#shared-invite-form").hidden = !owner || tarefaCompartilhadaAtiva.estado !== "ABERTA";
		const invitesList = document.querySelector("#shared-invites-list");
		invitesList.replaceChildren();
		document.querySelector("#shared-invite-count").textContent = String(convitesPendentes.length);
		document.querySelector("#shared-invites-message").textContent = convitesPendentes.length === 0
				? "Não há convites aguardando resposta."
				: "Somente o criador pode consultar ou cancelar estes convites.";
		convitesPendentes.forEach((convite) => {
			const item = document.createElement("li");
			item.className = "shared-person-item";
			const copy = document.createElement("div");
			copy.className = "shared-person-copy";
			const email = document.createElement("span");
			email.className = "shared-person-name";
			email.textContent = convite.emailConvidado;
			const status = document.createElement("span");
			status.className = "shared-person-role";
			status.textContent = "Pendente";
			copy.append(email, status);
			item.append(copy);
			if (tarefaCompartilhadaAtiva.estado === "ABERTA") {
				const cancel = document.createElement("button");
				cancel.type = "button";
				cancel.className = "button-text shared-remove-button";
				cancel.dataset.sharedAction = "cancel-invite";
				cancel.dataset.inviteId = convite.id;
				cancel.textContent = "Cancelar";
				cancel.setAttribute("aria-label", `Cancelar convite para ${convite.emailConvidado}`);
				item.append(cancel);
			}
			invitesList.append(item);
		});
	}

	function criarOpcaoEstadoSubtarefa(estadoAtual) {
		const select = document.createElement("select");
		select.className = "shared-status-select";
		select.setAttribute("aria-label", "Novo status da subtarefa");
		["PENDENTE", "EM_ANDAMENTO", "CONCLUIDA"].forEach((estado) => {
			const option = document.createElement("option");
			option.value = estado;
			option.textContent = rotuloEstadoSubtarefa(estado);
			select.append(option);
		});
		select.value = estadoAtual;
		return select;
	}

	function renderizarSubtarefas() {
		const lista = document.querySelector("#shared-subtask-list");
		const total = subtarefasCompartilhada.length;
		const concluidas = subtarefasCompartilhada.filter((subtarefa) => subtarefa.estado === "CONCLUIDA").length;
		const percentual = total === 0 ? 0 : Math.round((concluidas / total) * 100);
		const progress = document.querySelector("#shared-progress-bar");
		progress.value = percentual;
		progress.textContent = `${percentual}%`;
		document.querySelector("#shared-progress-copy").textContent = total === 0
				? "Nenhuma subtarefa definida"
				: `${concluidas} de ${total} concluídas · ${percentual}%`;
		document.querySelector("#shared-subtasks-message").textContent = total === 0
				? "O progresso é calculado pelas subtarefas concluídas; ele não altera o status geral da tarefa."
				: "O status geral da tarefa permanece independente deste progresso.";
		lista.replaceChildren();

		const owner = ehCriadorDaCompartilhada();
		const tarefaAberta = tarefaCompartilhadaAtiva.estado === "ABERTA";
		subtarefasCompartilhada.forEach((subtarefa) => {
			const card = document.createElement("article");
			card.className = "shared-subtask-card";			card.dataset.subtaskId = subtarefa.id;
			const top = document.createElement("div");
			top.className = "shared-subtask-top";
			const title = document.createElement("h3");
			title.textContent = subtarefa.titulo;
			const state = criarBadge(rotuloEstadoSubtarefa(subtarefa.estado), `task-status-badge ${subtarefa.estado === "CONCLUIDA" ? "task-status-completed" : "task-status-open"}`);
			top.append(title, state);
			const description = document.createElement("p");
			description.className = "shared-subtask-description";
			description.textContent = subtarefa.descricao || "Sem descrição.";
			const responsible = document.createElement("p");
			responsible.className = "shared-subtask-responsible";
			responsible.textContent = `Responsável: ${subtarefa.responsavelNome || "Não atribuída"}`;
			card.append(top, description, responsible);

			const actions = document.createElement("div");
			actions.className = "shared-subtask-actions";
			if (tarefaAberta && (owner || String(subtarefa.responsavelId) === String(contaAtual?.id))) {
				const statusSelect = criarOpcaoEstadoSubtarefa(subtarefa.estado);
				const update = document.createElement("button");
				update.type = "button";
				update.className = "button-secondary";
				update.dataset.sharedAction = "update-progress";
				update.dataset.subtaskId = subtarefa.id;
				update.textContent = "Atualizar progresso";
				actions.append(statusSelect, update);
			}
			if (owner && tarefaAberta) {
				const edit = document.createElement("button");
				edit.type = "button";
				edit.className = "button-text";
				edit.dataset.sharedAction = "edit-subtask";
				edit.dataset.subtaskId = subtarefa.id;
				edit.textContent = "Editar atribuição";
				const remove = document.createElement("button");
				remove.type = "button";
				remove.className = "button-text shared-remove-button";
				remove.dataset.sharedAction = "delete-subtask";
				remove.dataset.subtaskId = subtarefa.id;
				remove.textContent = "Excluir";
				actions.append(edit, remove);
			}
			if (actions.childElementCount > 0) {
				card.append(actions);
			}
			lista.append(card);
		});

		sharedSubtaskForm.hidden = !owner || !tarefaAberta;
		if (!owner || !tarefaAberta) {
			resetarFormularioSubtarefa();
		}
	}

	function renderizarDetalhesCompartilhada(convitesPendentes, mensagem = "") {
		const tarefa = tarefaCompartilhadaAtiva;
		document.querySelector("#shared-detail-title").textContent = tarefa.titulo;
		document.querySelector("#shared-task-title").textContent = tarefa.titulo;
		document.querySelector("#shared-task-description").textContent = tarefa.descricao || "Sem descrição informada.";
		document.querySelector("#shared-task-owner").textContent = tarefa.criadorNome || "Não identificado";
		document.querySelector("#shared-task-discipline").textContent = tarefa.disciplinaNome || "Sem disciplina";
		document.querySelector("#shared-task-deadline").textContent = formatarDataLocal(tarefa.prazo);
		document.querySelector("#shared-task-priority").textContent = rotuloPrioridade(tarefa.prioridade);
		const status = document.querySelector("#shared-task-status");
		status.textContent = rotuloEstado(tarefa.estado);
		status.className = `task-status-badge ${classeEstado(tarefa.estado)}`;
		renderizarParticipantes(convitesPendentes);
		preencherResponsaveisSubtarefa();
		renderizarSubtarefas();
		definirFeedback(sharedDetailMessage, mensagem, mensagem ? "success" : "info");
		sharedDetailContent.hidden = false;
		document.querySelector("#shared-task-title").focus({ preventScroll: true });
	}

	async function abrirDetalhesCompartilhada(tarefaId, mensagem = "") {
		sharedListView.hidden = true;
		sharedDetailView.hidden = false;
		sharedDetailContent.hidden = true;
		definirFeedback(sharedDetailMessage, "Carregando participantes, convites e subtarefas…");
		document.querySelector("#shared-detail-title").focus({ preventScroll: true });
		try {
			const tarefa = await requisitarApi(`/api/v1/tarefas/${tarefaId}`);
			if (tarefa.tipo !== "COMPARTILHADA") {
				throw new Error("Esta tarefa não é compartilhada.");
			}
			const [participantes, subtarefas] = await Promise.all([
				requisitarApi(`/api/v1/tarefas/${tarefaId}/participantes`),
				requisitarApi(`/api/v1/tarefas/${tarefaId}/subtarefas`),
			]);
			const souCriador = contaAtual && String(contaAtual.id) === String(tarefa.criadorId);
			const convites = souCriador
					? await requisitarApi(`/api/v1/tarefas/${tarefaId}/convites`)
					: [];
			tarefaCompartilhadaAtiva = tarefa;
			participantesCompartilhada = Array.isArray(participantes) ? participantes : [];
			subtarefasCompartilhada = Array.isArray(subtarefas) ? subtarefas : [];
			renderizarDetalhesCompartilhada(convites.filter((convite) => convite.estado === "PENDENTE"), mensagem);
		} catch (error) {
			tarefaCompartilhadaAtiva = null;
			sharedDetailContent.hidden = true;
			definirFeedback(sharedDetailMessage, error.message, "error");
		}
	}

	async function alterarDadosCompartilhada(caminho, metodo, payload, sucesso) {
		const csrf = await obterCsrf();
		const opcoes = { method: metodo, headers: { [csrf.headerName]: csrf.token } };
		if (payload !== undefined) {
			opcoes.body = JSON.stringify(payload);
		}
		await requisitarApi(caminho, opcoes);
		await abrirDetalhesCompartilhada(tarefaCompartilhadaAtiva.id, sucesso);
	}

	function resetarFormularioSubtarefa() {
		sharedSubtaskForm.reset();
		subtarefaEmEdicaoId = null;
		document.querySelector("#shared-subtask-form-title").textContent = "Nova subtarefa";
		document.querySelector("#save-shared-subtask").textContent = "Adicionar subtarefa";
		document.querySelector("#cancel-shared-subtask-edit").hidden = true;
		if (tarefaCompartilhadaAtiva) {
			preencherResponsaveisSubtarefa();
		}
		definirFeedback(sharedSubtaskFormMessage, "");
	}

	function editarSubtarefaNoFormulario(subtarefaId) {
		const subtarefa = subtarefasCompartilhada.find((item) => String(item.id) === String(subtarefaId));
		if (!subtarefa) {
			return;
		}
		subtarefaEmEdicaoId = subtarefa.id;
		document.querySelector("#shared-subtask-title").value = subtarefa.titulo;
		document.querySelector("#shared-subtask-description").value = subtarefa.descricao || "";
		preencherResponsaveisSubtarefa(subtarefa.responsavelId);
		document.querySelector("#shared-subtask-form-title").textContent = "Editar subtarefa";
		document.querySelector("#save-shared-subtask").textContent = "Salvar alterações";
		document.querySelector("#cancel-shared-subtask-edit").hidden = false;
		document.querySelector("#shared-subtask-title").focus();
	}

	sharedSubtaskForm.addEventListener("submit", async (event) => {
		event.preventDefault();
		if (!sharedSubtaskForm.reportValidity() || !tarefaCompartilhadaAtiva) {
			return;
		}
		const button = document.querySelector("#save-shared-subtask");
		button.disabled = true;
		const payload = {
			titulo: document.querySelector("#shared-subtask-title").value,
			descricao: document.querySelector("#shared-subtask-description").value,
			responsavelId: document.querySelector("#shared-subtask-assignee").value
					? Number(document.querySelector("#shared-subtask-assignee").value) : null,
		};
		const editando = subtarefaEmEdicaoId !== null;
		const caminho = editando
				? `/api/v1/tarefas/${tarefaCompartilhadaAtiva.id}/subtarefas/${subtarefaEmEdicaoId}`
				: `/api/v1/tarefas/${tarefaCompartilhadaAtiva.id}/subtarefas`;
		try {
			await alterarDadosCompartilhada(caminho, editando ? "PUT" : "POST", payload,
					editando ? "Subtarefa atualizada." : "Subtarefa adicionada.");
			resetarFormularioSubtarefa();
		} catch (error) {
			definirFeedback(sharedSubtaskFormMessage, error.message, "error");
		} finally {
			button.disabled = false;
		}
	});

	document.querySelector("#shared-invite-form").addEventListener("submit", async (event) => {
		event.preventDefault();
		const form = event.currentTarget;
		if (!form.reportValidity() || !tarefaCompartilhadaAtiva) {
			return;
		}
		const button = document.querySelector("#send-shared-invite");
		button.disabled = true;
		try {
			await alterarDadosCompartilhada(`/api/v1/tarefas/${tarefaCompartilhadaAtiva.id}/convites`, "POST", {
				email: document.querySelector("#shared-invite-email").value,
			}, "Convite enviado.");
			form.reset();
		} catch (error) {
			definirFeedback(sharedDetailMessage, error.message, "error");
		} finally {
			button.disabled = false;
		}
	});

	sharedTaskList.addEventListener("click", (event) => {
		const button = event.target.closest('button[data-shared-action="open"]');
		if (button) {
			void abrirDetalhesCompartilhada(button.dataset.taskId);
		}
	});

	sharedDetailView.addEventListener("click", async (event) => {
		const button = event.target.closest("button[data-shared-action]");
		if (!button || !tarefaCompartilhadaAtiva) {
			return;
		}
		const action = button.dataset.sharedAction;
		try {
			if (action === "remove-participant") {
				if (!window.confirm("Remover esta pessoa? O acesso será revogado e as subtarefas ficarão sem responsável.")) return;
				await alterarDadosCompartilhada(`/api/v1/tarefas/${tarefaCompartilhadaAtiva.id}/participantes/${button.dataset.participantId}`,
						"DELETE", undefined, "Participante removido.");
			} else if (action === "cancel-invite") {
				if (!window.confirm("Cancelar este convite pendente?")) return;
				await alterarDadosCompartilhada(`/api/v1/tarefas/${tarefaCompartilhadaAtiva.id}/convites/${button.dataset.inviteId}`,
						"DELETE", undefined, "Convite cancelado.");
			} else if (action === "edit-subtask") {
				editarSubtarefaNoFormulario(button.dataset.subtaskId);
			} else if (action === "delete-subtask") {
				if (!window.confirm("Excluir esta subtarefa? Esta ação não pode ser desfeita.")) return;
				await alterarDadosCompartilhada(`/api/v1/tarefas/${tarefaCompartilhadaAtiva.id}/subtarefas/${button.dataset.subtaskId}`,
						"DELETE", undefined, "Subtarefa excluída.");
			} else if (action === "update-progress") {
				const card = button.closest(".shared-subtask-card");
				const estado = card.querySelector(".shared-status-select").value;
				await alterarDadosCompartilhada(`/api/v1/tarefas/${tarefaCompartilhadaAtiva.id}/subtarefas/${button.dataset.subtaskId}/progresso`,
						"PATCH", { estado }, "Progresso atualizado.");
			}
		} catch (error) {
			definirFeedback(sharedDetailMessage, error.message, "error");
		}
	});

	document.querySelector("#refresh-shared-list").addEventListener("click", () => {
		void mostrarListaCompartilhadas();
	});
	document.querySelector("#back-to-shared-list").addEventListener("click", () => {
		void mostrarListaCompartilhadas();
	});
	document.querySelector("#cancel-shared-subtask-edit").addEventListener("click", resetarFormularioSubtarefa);

	document.querySelector("#create-task-button").addEventListener("click", () => {
		void abrirFormulario();
	});
	document.querySelector("#cancel-task-form").addEventListener("click", () => {
		void mostrarListaTarefas();
	});
	document.querySelector("#cancel-task-form-bottom").addEventListener("click", () => {
		void mostrarListaTarefas();
	});
	document.querySelector("#back-to-task-list").addEventListener("click", () => {
		void mostrarListaTarefas();
	});
	document.querySelector("#edit-task-button").addEventListener("click", () => {
		if (tarefaAtiva) {
			void abrirFormulario(tarefaAtiva);
		}
	});
	taskForm.addEventListener("submit", salvarTarefa);
	taskList.addEventListener("click", async (event) => {
		const button = event.target.closest("button[data-task-action]");
		if (!button) {
			return;
		}
		if (button.dataset.taskAction === "view") {
			await abrirDetalhes(button.dataset.taskId);
			return;
		}
		if (button.dataset.taskAction === "edit") {
			try {
				const tarefa = await requisitarApi(`/api/v1/tarefas/${button.dataset.taskId}`);
				await abrirFormulario(tarefa);
			} catch (error) {
				definirFeedback(taskListMessage, error.message, "error");
			}
		}
	});

	pageLinks.forEach((link) => {
		link.addEventListener("click", () => {
			window.requestAnimationFrame(() => showPage({ focusHeading: true }));
		});
	});

	window.addEventListener("hashchange", () => showPage({ focusHeading: true }));

	menuToggle.addEventListener("click", () => {
		const isOpen = menuToggle.getAttribute("aria-expanded") === "true";
		menuToggle.setAttribute("aria-expanded", String(!isOpen));
		menuToggle.setAttribute("aria-label", isOpen ? "Abrir menu" : "Fechar menu");
		sidebar.classList.toggle("is-open", !isOpen);
		sidebarBackdrop.hidden = isOpen;
	});

	sidebarBackdrop.addEventListener("click", () => closeMenu({ returnFocus: true }));
	document.addEventListener("keydown", (event) => {
		if (event.key === "Escape" && menuToggle.getAttribute("aria-expanded") === "true") {
			closeMenu({ returnFocus: true });
		}
	});

	showPage();
	carregarContaAtual();
	carregarPainel();
})();
