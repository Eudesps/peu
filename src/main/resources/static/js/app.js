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
