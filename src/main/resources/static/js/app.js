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
	const taskFormView = document.querySelector("#task-form-view");
	const taskForm = document.querySelector("#task-form");
	const taskFormMessage = document.querySelector("#task-form-message");
	const taskDetailView = document.querySelector("#task-detail-view");
	const taskDetailCard = document.querySelector("#task-detail-card");
	const taskDetailMessage = document.querySelector("#task-detail-message");
	let ultimaPaginaAtiva = null;
	let tarefaAtiva = null;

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
			accountName.textContent = account.nome || "Conta conectada";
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
		definirFeedback(taskListMessage, "Carregando tarefas…");
		taskList.setAttribute("aria-busy", "true");
		taskList.replaceChildren();
		try {
			const tarefas = await requisitarApi("/api/v1/tarefas");
			if (!Array.isArray(tarefas)) {
				throw new Error("A API retornou uma lista de tarefas inválida.");
			}
			tarefas.forEach((tarefa) => taskList.append(criarCartaoTarefa(tarefa)));
			definirFeedback(taskListMessage, tarefas.length === 0
					? "Você ainda não tem tarefas acessíveis. Crie uma para começar."
					: `${tarefas.length} ${tarefas.length === 1 ? "tarefa encontrada" : "tarefas encontradas"}.`);
		} catch (error) {
			definirFeedback(taskListMessage, error.message, "error");
		} finally {
			taskList.setAttribute("aria-busy", "false");
		}
	}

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
